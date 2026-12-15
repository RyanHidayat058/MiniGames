package com.ryan.minigames.ui.monopoly

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.data.repository.MonopolyLobby
import com.ryan.minigames.data.repository.OperationResult
import com.ryan.minigames.databinding.ActivityMonopolyBinding
import com.ryan.minigames.game.monopoly.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MonopolyActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMonopolyBinding
    private val app get() = application as MiniGamesApplication
    private val handler = Handler(Looper.getMainLooper())

    private var isOnline = false
    private var isHost = true
    private var lobbyId = ""
    private var localPlayerId = "local_player"
    private var localPlayerName = "Kamu"

    private var engine: MonopolyEngine? = null
    private var currentLobby: MonopolyLobby? = null
    private var lastSyncedRevision = -1L
    private var lastAnimatedMoveSeq = 0L
    private var isAnimatingMove = false
    private var frozenDisplayPlayers: List<MonopolyPlayer>? = null
    private var statsRecorded = false
    private var shownTradeOfferId: String? = null
    private var victoryDialogShown = false
    private var hasLeftOnlineRoom = false

    private val ink = 0xFF231E1A.toInt()
    private val ivory = 0xFFF9F4EA.toInt()
    private val oatSand = 0xFFE3D9C6.toInt()
    private val umber = 0xFF5B5147.toInt()
    private val terracotta = 0xFFC45A3D.toInt()
    private val forest = 0xFF3A6E53.toInt()
    private val ochre = 0xFFC98C32.toInt()

    private val botRunnable = Runnable { runBotTick() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMonopolyBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isOnline = intent.getBooleanExtra(EXTRA_IS_ONLINE, false)
        isHost = intent.getBooleanExtra(EXTRA_IS_HOST, true)
        lobbyId = intent.getStringExtra(EXTRA_LOBBY_ID) ?: ""
        val offlineBots = intent.getIntExtra(EXTRA_BOT_COUNT, 1).coerceIn(1, 3)

        setupBackHandler()
        setupListeners()

        lifecycleScope.launch {
            val session = app.preferences.userSession.firstOrNull()
            if (session != null) {
                localPlayerId = session.userId
                localPlayerName = session.username
            }
            if (isOnline) {
                binding.layoutLobby.visibility = View.VISIBLE
                binding.layoutGame.visibility = View.GONE
                observeOnlineLobby()
            } else {
                startOfflineGame(offlineBots)
            }
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                confirmLeaveGame()
            }
        })
    }

    private fun setupListeners() {
        binding.btnGameBack.setOnClickListener { confirmLeaveGame() }
        binding.btnLobbyLeave.setOnClickListener { confirmLeaveGame() }
        binding.btnGameGuide.setOnClickListener { showMonopolyGuideDialog() }

        binding.tvLobbyRoomCode.setOnClickListener {
            val code = currentLobby?.roomCode ?: lobbyId
            if (code.isNotEmpty()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Kode Monopoli", code))
                Toast.makeText(this, "Kode room $code disalin!", Toast.LENGTH_SHORT).show()
            }
        }

        // HOST ONLY buttons
        binding.btnLobbyAddBot.setOnClickListener {
            if (!isHost) return@setOnClickListener
            lifecycleScope.launch {
                val res = app.monopolyLobbyRepository.addBotToLobby(lobbyId)
                if (res is OperationResult.Error) {
                    Toast.makeText(this@MonopolyActivity, res.message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnLobbyInviteFriend.setOnClickListener {
            if (!isHost) return@setOnClickListener
            openInviteFriendPicker()
        }

        binding.btnLobbyStart.setOnClickListener {
            if (!isHost) return@setOnClickListener
            lifecycleScope.launch {
                val res = app.monopolyLobbyRepository.startGame(lobbyId, localPlayerId)
                if (res is OperationResult.Error) {
                    Toast.makeText(this@MonopolyActivity, res.message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnLobbyReady.setOnClickListener {
            if (isHost) return@setOnClickListener
            binding.btnLobbyReady.isEnabled = false
            lifecycleScope.launch {
                val res = app.monopolyLobbyRepository.toggleGuestReady(lobbyId, localPlayerId)
                binding.btnLobbyReady.isEnabled = true
                if (res is OperationResult.Error) {
                    Toast.makeText(this@MonopolyActivity, res.message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.monopolyBoardView.onTileTapped = { tileIdx ->
            showTileDeedDialog(tileIdx)
        }

        binding.btnPrimaryAction.setOnClickListener { handlePrimaryAction() }
        binding.btnSecondaryAction.setOnClickListener { handleSecondaryAction() }
        binding.btnMyProperties.setOnClickListener { showMyPropertiesDialog() }
        binding.btnTrade.setOnClickListener { showProposeTradeDialog() }
    }

    // ==================== OFFLINE SETUP ====================
    private fun startOfflineGame(botCount: Int) {
        val botNames = listOf("Bot Budi", "Bot Siti", "Bot Agus")
        val players = mutableListOf(
            MonopolyPlayer(
                id = localPlayerId,
                name = localPlayerName,
                isBot = false,
                pawnColor = PawnColor.RED
            )
        )
        for (i in 0 until botCount) {
            players.add(
                MonopolyPlayer(
                    id = "bot_$i",
                    name = botNames[i],
                    isBot = true,
                    pawnColor = PawnColor.fromIndex(i + 1)
                )
            )
        }
        engine = MonopolyEngine(players)
        binding.layoutLobby.visibility = View.GONE
        binding.layoutGame.visibility = View.VISIBLE
        binding.monopolyBoardView.localPlayerId = localPlayerId
        binding.monopolyBoardView.engine = engine
        renderGameState()
    }

    // ==================== ONLINE LOBBY & SYNC ====================
    private fun observeOnlineLobby() {
        lifecycleScope.launch {
            app.monopolyLobbyRepository.observeLobby(lobbyId).collectLatest { lobby ->
                if (lobby == null) {
                    if (!hasLeftOnlineRoom && !isFinishing) {
                        Toast.makeText(this@MonopolyActivity, "Room ditutup oleh Host.", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    return@collectLatest
                }
                currentLobby = lobby
                isHost = (lobby.hostUid == localPlayerId)

                when (lobby.status) {
                    "CLOSED" -> {
                        if (!hasLeftOnlineRoom && !isFinishing) {
                            Toast.makeText(this@MonopolyActivity, "Host menutup room.", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                    "WAITING" -> {
                        binding.layoutLobby.visibility = View.VISIBLE
                        binding.layoutGame.visibility = View.GONE
                        renderLobby(lobby)
                    }
                    "PLAYING", "FINISHED" -> {
                        binding.layoutLobby.visibility = View.GONE
                        binding.layoutGame.visibility = View.VISIBLE
                        if (lobby.revision > lastSyncedRevision && lobby.serializedState.isNotEmpty()) {
                            val parsed = MonopolyEngine.deserializeState(lobby.serializedState)
                            if (parsed != null) {
                                lastSyncedRevision = lobby.revision
                                val hasNewRemoteMove = lobby.lastActorUid != localPlayerId &&
                                    parsed.lastMoveSeq > lastAnimatedMoveSeq &&
                                    parsed.lastMoverId.isNotEmpty() &&
                                    parsed.lastMoveFrom >= 0
                                val remoteSound = runCatching { MonopolySoundEvent.valueOf(lobby.lastSound) }.getOrNull()

                                // Freeze previous scoreboard snapshot & hold remote pawn BEFORE assigning new engine so zero spoiler!
                                if (hasNewRemoteMove) {
                                    frozenDisplayPlayers = engine?.players?.map { it.copy() }
                                    binding.monopolyBoardView.holdPawnAt(parsed.lastMoverId, parsed.lastMoveFrom)
                                }
                                engine = parsed
                                binding.monopolyBoardView.localPlayerId = localPlayerId
                                binding.monopolyBoardView.engine = parsed

                                if (hasNewRemoteMove) {
                                    playMoveSequence(
                                        eng = parsed,
                                        isRemoteOrBot = true,
                                        finalSound = remoteSound
                                    ) {
                                        frozenDisplayPlayers = null
                                        renderGameState()
                                        checkIncomingTradePopup()
                                        scheduleBotIfNeeded()
                                    }
                                } else {
                                    if (lobby.lastActorUid != localPlayerId && remoteSound != null) {
                                        playSound(remoteSound)
                                    }
                                    renderGameState()
                                    checkIncomingTradePopup()
                                    scheduleBotIfNeeded()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun renderLobby(lobby: MonopolyLobby) {
        binding.tvLobbyRoomCode.text = "KODE: ${lobby.roomCode}"

        // Show local player's pawn color clearly in Lobby
        val mySlot = lobby.slots.firstOrNull { it.id == localPlayerId }
        val myPawn = PawnColor.fromIndex(mySlot?.pawnIndex ?: 0)
        binding.tvLobbyYourPawn.text = "Pion Kamu: ${myPawn.label.uppercase()}"
        binding.tvLobbyYourPawn.setTextColor(myPawn.colorInt)

        // HOST ONLY: Add Bot & Invite & Start! Hidden completely for Guests!
        val allGuestsReady = lobby.slots.all { it.isBot || it.id == lobby.hostUid || it.isReady }
        binding.layoutHostControls.visibility = if (isHost) View.VISIBLE else View.GONE
        binding.layoutGuestControls.visibility = if (isHost) View.GONE else View.VISIBLE
        binding.btnLobbyAddBot.isEnabled = lobby.slots.size < 4
        binding.btnLobbyStart.isEnabled = lobby.slots.size >= 2 && allGuestsReady
        binding.btnLobbyStart.text = when {
            lobby.slots.size < 2 -> "BUTUH MIN. 2 PEMAIN"
            !allGuestsReady -> "MENUNGGU TAMU SIAP..."
            else -> "MULAI PERMAINAN"
        }

        if (!isHost) {
            val amReady = mySlot?.isReady == true
            binding.btnLobbyReady.text = if (amReady) "BATAL SIAP (READY ✓)" else "SIAP (READY)"
            binding.btnLobbyReady.backgroundTintList = ColorStateList.valueOf(if (amReady) ochre else forest)
            binding.btnLobbyReady.setTextColor(if (amReady) ink else ivory)
            binding.tvGuestWaiting.text = if (amReady) {
                "Kamu sudah SIAP ✓ Menunggu Host memulai..."
            } else {
                "Tekan tombol SIAP agar Host bisa memulai permainan."
            }
        }

        val container = binding.layoutLobbySlots
        container.removeAllViews()
        for (i in 0 until 4) {
            val slot = lobby.slots.getOrNull(i)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(7), dp(10), dp(7))
                background = GradientDrawable().apply {
                    setColor(if (slot != null) ivory else oatSand)
                    setStroke(dp(1.5f), ink)
                    cornerRadius = dp(10).toFloat()
                }
            }
            val pawnColor = PawnColor.fromIndex(slot?.pawnIndex ?: i)
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (slot != null) pawnColor.colorInt else 0xFFC4B69F.toInt())
                    setStroke(dp(1.5f), ink)
                }
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) })

            val titleText = when {
                slot == null -> "Slot ${i + 1} • Kosong (Pion ${pawnColor.label})"
                slot.id == localPlayerId -> "${slot.name} (Kamu • Pion ${pawnColor.label})"
                slot.isBot -> "${slot.name} (AI Bot • Pion ${pawnColor.label})"
                else -> "${slot.name} (Pion ${pawnColor.label})"
            }
            val tv = TextView(this).apply {
                text = titleText
                textSize = 12f
                setTextColor(if (slot != null) ink else umber)
                typeface = if (slot != null) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            row.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))

            // Host-only remove bot button OR Ready status badge for humans!
            if (isHost && slot != null && slot.isBot) {
                val removeBtn = TextView(this).apply {
                    text = "HAPUS"
                    textSize = 10f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(ivory)
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                    background = GradientDrawable().apply {
                        setColor(terracotta)
                        setStroke(dp(1), ink)
                        cornerRadius = dp(6).toFloat()
                    }
                    setOnClickListener {
                        lifecycleScope.launch {
                            app.monopolyLobbyRepository.removeBotFromLobby(lobbyId, slot.id)
                        }
                    }
                }
                row.addView(removeBtn)
            } else if (slot != null && !slot.isBot) {
                val isSlotHost = slot.id == lobby.hostUid
                val badgeText = when {
                    isSlotHost -> "HOST"
                    slot.isReady -> "SIAP ✓"
                    else -> "BELUM SIAP"
                }
                val badgeBg = when {
                    isSlotHost -> ochre
                    slot.isReady -> forest
                    else -> oatSand
                }
                val badgeFg = if (isSlotHost || !slot.isReady) ink else ivory
                val badge = TextView(this).apply {
                    text = badgeText
                    textSize = 9.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(badgeFg)
                    setPadding(dp(7), dp(3), dp(7), dp(3))
                    background = GradientDrawable().apply {
                        setColor(badgeBg)
                        setStroke(dp(1), ink)
                        cornerRadius = dp(6).toFloat()
                    }
                }
                row.addView(badge)
            }

            container.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                if (i > 0) topMargin = dp(6)
            })
        }
    }

    private fun openInviteFriendPicker() {
        lifecycleScope.launch {
            val friends = app.authAndSocialRepository.getFriendsList()
            if (friends.isEmpty()) {
                Toast.makeText(this@MonopolyActivity, "Belum ada teman. Bagikan kode room saja!", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val names = friends.map { "@${it.username}" }.toTypedArray()
            AlertDialog.Builder(this@MonopolyActivity)
                .setTitle("Undang Teman ke Monopoli")
                .setItems(names) { _, which ->
                    val friend = friends[which]
                    lifecycleScope.launch {
                        val res = app.monopolyLobbyRepository.inviteFriendToLobby(lobbyId, friend.uid)
                        val msg = if (res is OperationResult.Success) "Undangan dikirim ke @${friend.username}!" else "Gagal mengundang"
                        Toast.makeText(this@MonopolyActivity, msg, Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Tutup", null)
                .show()
        }
    }

    // ==================== GAME RENDERING & ACTIONS ====================
    private fun renderGameState() {
        val eng = engine ?: return
        binding.monopolyBoardView.engine = eng
        binding.monopolyBoardView.invalidate()

        // 1. Local Player Pawn Identity Badge
        val me = eng.playerById(localPlayerId)
        if (me != null) {
            binding.tvMyPawnLabel.text = "Pion Kamu: ${me.pawnColor.label}"
            binding.viewMyPawnDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(me.pawnColor.colorInt)
                setStroke(dp(1.5f), ink)
            }
        }

        // 2. Player Scoreboard Cards (use frozen snapshot while animating so cash/status NEVER spoils early!)
        val list = binding.layoutPlayersList
        list.removeAllViews()
        val displayPlayers = if (isAnimatingMove && frozenDisplayPlayers != null) {
            frozenDisplayPlayers!!
        } else {
            eng.players
        }
        for (p in displayPlayers) {
            val isTurn = !p.isBankrupt && eng.currentPlayer.id == p.id && eng.phase != TurnPhase.GAME_OVER
            val isMe = p.id == localPlayerId
            val ownedCount = eng.properties.values.count { it.ownerId == p.id }

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(6), dp(8), dp(6))
                background = GradientDrawable().apply {
                    setColor(
                        when {
                            p.isBankrupt -> oatSand
                            isTurn -> 0xFFF2E2C2.toInt()
                            else -> ivory
                        }
                    )
                    setStroke(dp(if (isTurn) 2.2f else 1.2f), if (isTurn) terracotta else ink)
                    cornerRadius = dp(9).toFloat()
                }
                alpha = if (p.isBankrupt) 0.55f else 1f
            }

            // Pawn dot
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(p.pawnColor.colorInt)
                    setStroke(dp(1.5f), ink)
                }
            }
            card.addView(dot, LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) })

            // Name & status
            val infoCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val nameRow = buildString {
                append(p.name)
                if (isMe) append(" (KAMU)")
                append(" • ${p.pawnColor.label}")
            }
            infoCol.addView(TextView(this).apply {
                text = nameRow
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(ink)
                maxLines = 1
            })
            val statusSub = when {
                p.isBankrupt -> if (p.hasLeft) "Keluar (Bangkrut)" else "BANGKRUT"
                p.inJail -> "Di Penjara (${p.jailTurns}/3) • $ownedCount aset"
                isTurn -> "Sedang Giliran • $ownedCount aset"
                else -> "$ownedCount aset"
            }
            infoCol.addView(TextView(this).apply {
                text = statusSub
                textSize = 10f
                setTextColor(if (isTurn) terracotta else umber)
                maxLines = 1
            })
            card.addView(infoCol, LinearLayout.LayoutParams(0, -2, 1f))

            // Cash display
            card.addView(TextView(this).apply {
                text = if (p.isBankrupt) "-" else MonopolyBoardData.formatRp(p.cash)
                textSize = 12f
                typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
                setTextColor(if (p.cash < 0) terracotta else forest)
            })

            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })
        }

        // 3. Event Log (hide outcome spoiler while dice are rolling & pawn is moving!)
        if (isAnimatingMove) {
            val moverName = eng.playerById(eng.lastMoverId)?.name ?: eng.currentPlayer.name
            binding.tvEventLog.text = "$moverName sedang mengocok dadu & melangkah..."
        } else {
            binding.tvEventLog.text = eng.lastLog
        }

        // 4. Context-sensitive Action Buttons
        val isMyTurn = !isAnimatingMove && eng.phase != TurnPhase.GAME_OVER && eng.currentPlayer.id == localPlayerId && !eng.currentPlayer.isBankrupt
        val pendingTrade = eng.pendingTrade

        binding.btnSecondaryAction.visibility = View.GONE
        binding.btnPrimaryAction.isEnabled = isMyTurn && pendingTrade == null
        binding.btnTrade.isEnabled = isMyTurn && pendingTrade == null &&
            (eng.phase == TurnPhase.WAITING_ROLL || eng.phase == TurnPhase.TURN_ENDED)
        binding.btnMyProperties.isEnabled = (me?.isBankrupt == false)

        when {
            eng.phase == TurnPhase.GAME_OVER -> {
                binding.btnPrimaryAction.text = "PERMAINAN SELESAI"
                binding.btnPrimaryAction.isEnabled = false
                binding.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(forest)
                onGameFinished(eng)
            }
            !isMyTurn -> {
                binding.btnPrimaryAction.text = "GILIRAN ${eng.currentPlayer.name.uppercase()}..."
                binding.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(oatSand)
                binding.btnPrimaryAction.setTextColor(umber)
            }
            eng.phase == TurnPhase.WAITING_ROLL -> {
                binding.btnPrimaryAction.text = if (eng.currentPlayer.inJail) "KOCOK (CARI KEMBAR)" else "KOCOK DADU"
                binding.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(terracotta)
                binding.btnPrimaryAction.setTextColor(ivory)
                if (eng.currentPlayer.inJail) {
                    binding.btnSecondaryAction.visibility = View.VISIBLE
                    binding.btnSecondaryAction.text = if (eng.currentPlayer.jailFreeCards > 0) "PAKAI KARTU" else "DENDA 50rb"
                }
            }
            eng.phase == TurnPhase.AWAITING_BUY -> {
                val tile = MonopolyBoardData.tiles[eng.currentPlayer.position]
                val canAfford = eng.currentPlayer.cash >= tile.price
                binding.btnPrimaryAction.isEnabled = isMyTurn && pendingTrade == null && canAfford
                if (canAfford) {
                    binding.btnPrimaryAction.text = "BELI ${tile.shortName.uppercase()} (${MonopolyBoardData.formatRp(tile.price)})"
                    binding.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(forest)
                    binding.btnPrimaryAction.setTextColor(ivory)
                } else {
                    binding.btnPrimaryAction.text = "SALDO KURANG • JUAL/GADAI ASET"
                    binding.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(oatSand)
                    binding.btnPrimaryAction.setTextColor(terracotta)
                }
                binding.btnSecondaryAction.visibility = View.VISIBLE
                binding.btnSecondaryAction.text = "LEWATI"
            }
            eng.phase == TurnPhase.AWAITING_DEBT -> {
                binding.btnPrimaryAction.text = "NYATAKAN BANGKRUT"
                binding.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(terracotta)
                binding.btnPrimaryAction.setTextColor(ivory)
                binding.btnSecondaryAction.visibility = View.VISIBLE
                binding.btnSecondaryAction.text = "JUAL / GADAI"
            }
            eng.phase == TurnPhase.TURN_ENDED -> {
                binding.btnPrimaryAction.text = "AKHIRI GILIRAN"
                binding.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(forest)
                binding.btnPrimaryAction.setTextColor(ivory)
            }
        }
    }

    private fun handlePrimaryAction() {
        val eng = engine ?: return
        if (isAnimatingMove || eng.currentPlayer.id != localPlayerId) return

        when (eng.phase) {
            TurnPhase.WAITING_ROLL -> {
                // Freeze scoreboard snapshot BEFORE rolling so cash changes NEVER spoil before animation finishes!
                frozenDisplayPlayers = eng.players.map { it.copy() }
                val fb = eng.rollDice()
                // Hold pawn at starting tile BEFORE rendering so it never flashes at destination!
                if (eng.lastMoverId.isNotEmpty() && eng.lastMoveFrom >= 0) {
                    binding.monopolyBoardView.holdPawnAt(eng.lastMoverId, eng.lastMoveFrom)
                }
                playMoveSequence(
                    eng = eng,
                    isRemoteOrBot = false,
                    finalSound = fb.sound
                ) {
                    frozenDisplayPlayers = null
                    commitState(fb.sound)
                }
            }
            TurnPhase.AWAITING_BUY -> {
                val fb = eng.buyCurrentProperty()
                fb.sound?.let { playSound(it) }
                commitState(fb.sound)
            }
            TurnPhase.AWAITING_DEBT -> {
                AlertDialog.Builder(this)
                    .setTitle("Konfirmasi Bangkrut")
                    .setMessage("Yakin menyatakan Bangkrut? Semua propertimu akan diserahkan dan kamu keluar dari permainan.")
                    .setPositiveButton("YA, BANGKRUT") { _, _ ->
                        val fb = eng.declareBankruptcy(localPlayerId)
                        fb.sound?.let { playSound(it) }
                        commitState(fb.sound)
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
            TurnPhase.TURN_ENDED -> {
                val fb = eng.endTurn()
                commitState(fb.sound)
            }
            TurnPhase.GAME_OVER -> Unit
        }
    }

    private fun handleSecondaryAction() {
        val eng = engine ?: return
        if (isAnimatingMove || eng.currentPlayer.id != localPlayerId) return
        when (eng.phase) {
            TurnPhase.WAITING_ROLL -> {
                if (eng.currentPlayer.inJail) {
                    val fb = if (eng.currentPlayer.jailFreeCards > 0) eng.useJailFreeCard() else eng.payJailFine()
                    fb.sound?.let { playSound(it) }
                    commitState(fb.sound)
                }
            }
            TurnPhase.AWAITING_BUY -> {
                val fb = eng.skipBuyProperty()
                commitState(fb.sound)
            }
            TurnPhase.AWAITING_DEBT -> {
                showMyPropertiesDialog()
            }
            else -> Unit
        }
    }

    private fun commitState(sound: MonopolySoundEvent?) {
        val eng = engine ?: return
        renderGameState()
        if (isOnline) {
            lastSyncedRevision = eng.revision
            lifecycleScope.launch {
                app.monopolyLobbyRepository.pushEngineState(
                    lobbyId = lobbyId,
                    engine = eng,
                    actorUid = localPlayerId,
                    soundName = sound?.name ?: ""
                )
            }
        }
        scheduleBotIfNeeded()
    }

    private fun scheduleBotIfNeeded() {
        handler.removeCallbacks(botRunnable)
        val eng = engine ?: return
        if (eng.phase == TurnPhase.GAME_OVER || eng.pendingTrade != null) return
        val canDriveBot = !isOnline || isHost
        if (canDriveBot && eng.currentPlayer.isBot) {
            handler.postDelayed(botRunnable, 1200L)
        }
    }

    private fun runBotTick() {
        val eng = engine ?: return
        if (isFinishing || eng.phase == TurnPhase.GAME_OVER || !eng.currentPlayer.isBot) return
        if (isOnline && !isHost) return

        val wasWaitingRoll = eng.phase == TurnPhase.WAITING_ROLL
        if (wasWaitingRoll) {
            frozenDisplayPlayers = eng.players.map { it.copy() }
        }
        val fb = eng.executeBotStep()
        if (wasWaitingRoll && eng.lastMoverId.isNotEmpty() && eng.lastMoveFrom >= 0) {
            binding.monopolyBoardView.holdPawnAt(eng.lastMoverId, eng.lastMoveFrom)
            playMoveSequence(
                eng = eng,
                isRemoteOrBot = true,
                finalSound = fb.sound
            ) {
                frozenDisplayPlayers = null
                commitState(fb.sound)
            }
        } else {
            frozenDisplayPlayers = null
            fb.sound?.let { playSound(it) }
            commitState(fb.sound)
        }
    }

    private fun playMoveSequence(
        eng: MonopolyEngine,
        isRemoteOrBot: Boolean,
        finalSound: MonopolySoundEvent?,
        onAllDone: () -> Unit
    ) {
        lastAnimatedMoveSeq = eng.lastMoveSeq
        isAnimatingMove = true
        playSound(MonopolySoundEvent.DICE)
        // Lock buttons while animating without letting pawn jump
        renderGameState()

        val hasCard = eng.lastCardTile >= 0 && eng.lastCardTitle.isNotEmpty()
        val hasGoToJailLeg = !hasCard && eng.lastIntermediateTile >= 0 && eng.lastMoveTo >= 0 && eng.lastIntermediateTile != eng.lastMoveTo
        val firstStop = when {
            hasCard -> eng.lastCardTile
            hasGoToJailLeg -> eng.lastIntermediateTile
            else -> eng.lastMoveTo
        }
        val hasSecondCardLeg = hasCard && eng.lastMoveTo >= 0 && eng.lastMoveTo != eng.lastCardTile

        binding.monopolyBoardView.animateDiceAndMove(
            d1 = eng.lastDice1,
            d2 = eng.lastDice2,
            playerId = eng.lastMoverId,
            fromTile = eng.lastMoveFrom,
            toTile = firstStop,
            keepHeldAtEnd = hasCard || hasGoToJailLeg,
            onStepSound = { step -> app.soundManager.playMonopolyStep(step) },
            onComplete = {
                if (isFinishing || isDestroyed) return@animateDiceAndMove
                if (hasGoToJailLeg) {
                    // Landed on tile 30 (MASUK PENJARA) first -> siren + pause -> then move to Jail (10)!
                    playSound(MonopolySoundEvent.JAIL)
                    binding.tvEventLog.text = "MASUK PENJARA! Memindahkan pion ke Penjara..."
                    handler.postDelayed({
                        if (isFinishing || isDestroyed) return@postDelayed
                        binding.monopolyBoardView.animatePawnOnly(
                            playerId = eng.lastMoverId,
                            fromTile = eng.lastIntermediateTile,
                            toTile = eng.lastMoveTo,
                            keepHeldAtEnd = false,
                            onStepSound = { step -> app.soundManager.playMonopolyStep(step) },
                            onComplete = {
                                isAnimatingMove = false
                                onAllDone()
                            }
                        )
                    }, 550L)
                } else if (hasCard) {
                    playSound(MonopolySoundEvent.CARD)
                    showAnimatedCardShuffleDialog(
                        finalTitle = eng.lastCardTitle,
                        finalBody = eng.lastCardBody,
                        autoDismiss = isRemoteOrBot
                    ) {
                        if (isFinishing || isDestroyed) return@showAnimatedCardShuffleDialog
                        if (hasSecondCardLeg) {
                            binding.monopolyBoardView.animatePawnOnly(
                                playerId = eng.lastMoverId,
                                fromTile = eng.lastCardTile,
                                toTile = eng.lastMoveTo,
                                keepHeldAtEnd = false,
                                onStepSound = { step -> app.soundManager.playMonopolyStep(step) },
                                onComplete = {
                                    isAnimatingMove = false
                                    finalSound?.takeIf { it != MonopolySoundEvent.STEP && it != MonopolySoundEvent.CARD }?.let { playSound(it) }
                                    onAllDone()
                                }
                            )
                        } else {
                            binding.monopolyBoardView.releaseHeldPawn()
                            isAnimatingMove = false
                            finalSound?.takeIf { it != MonopolySoundEvent.STEP && it != MonopolySoundEvent.CARD }?.let { playSound(it) }
                            onAllDone()
                        }
                    }
                } else {
                    isAnimatingMove = false
                    finalSound?.takeIf { it != MonopolySoundEvent.STEP }?.let { playSound(it) }
                    onAllDone()
                }
            }
        )
    }

    private fun showAnimatedCardShuffleDialog(
        finalTitle: String,
        finalBody: String,
        autoDismiss: Boolean,
        onClosed: () -> Unit
    ) {
        if (isFinishing || isDestroyed) {
            onClosed()
            return
        }
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        val isChance = finalTitle.startsWith("KESEMPATAN", ignoreCase = true)
        val deckLabel = if (isChance) "KARTU KESEMPATAN" else "KARTU DANA UMUM"
        val pool = if (isChance) MonopolyBoardData.chanceCards else MonopolyBoardData.communityCards

        tvTitle.text = "MENGACAK $deckLabel..."
        tvTitle.setTextColor(terracotta)
        tvMessage.text = "..."
        btnPrimary.text = "MENGACAK..."
        btnPrimary.isEnabled = false
        btnSecondary.visibility = View.GONE

        var closed = false
        fun finishDialog() {
            if (closed) return
            closed = true
            if (dialog.isShowing) dialog.dismiss()
            onClosed()
        }

        btnPrimary.setOnClickListener { finishDialog() }
        dialog.show()
        val width = minOf((resources.displayMetrics.widthPixels * 0.62f).toInt(), dp(400))
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)

        // Shuffle animation: cycle 10 random card titles (95ms each = ~0.95s) before revealing the drawn card
        val totalTicks = 10
        var tick = 0
        val shuffleRunnable = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed || !dialog.isShowing) return
                if (tick < totalTicks) {
                    val sample = pool[(tick * 3 + finalTitle.length) % pool.size]
                    tvMessage.text = "🎲 ${sample.title}"
                    app.soundManager.playMonopolyStep(tick)
                    tick++
                    handler.postDelayed(this, 95L)
                } else {
                    tvTitle.text = finalTitle
                    tvTitle.setTextColor(ink)
                    tvMessage.text = finalBody
                    btnPrimary.text = "LANJUT"
                    btnPrimary.isEnabled = true
                    app.soundManager.playMonopolyCard()
                    if (autoDismiss) {
                        handler.postDelayed({ finishDialog() }, 1500L)
                    }
                }
            }
        }
        handler.post(shuffleRunnable)
    }

    // ==================== DIALOGS: DEED, MY PROPERTIES, TRADE, CARD, VICTORY ====================
    private fun showTileDeedDialog(tileIndex: Int) {
        val eng = engine ?: return
        val tile = MonopolyBoardData.tiles[tileIndex]
        val prop = eng.properties[tileIndex]
        val owner = prop?.ownerId?.let { eng.playerById(it) }
        val isMyTurn = eng.currentPlayer.id == localPlayerId && eng.phase != TurnPhase.GAME_OVER

        val details = buildString {
            if (tile.group != ColorGroup.NONE) append("Komplek: ${tile.group.label}\n")
            if (tile.price > 0) append("Harga Beli: ${MonopolyBoardData.formatRp(tile.price)}\n")
            if (owner != null) {
                append("Pemilik: ${owner.name} (Pion ${owner.pawnColor.label})\n")
            } else if (prop != null) {
                append("Status: Tersedia (Belum dibeli)\n")
            }
            if (prop?.isMortgaged == true) append("STATUS: SEDANG DIGADAIKAN (Bebas Sewa)\n")
            if (tile.type == TileType.PROPERTY) {
                append("\nTarif Sewa:\n")
                append("• Tanah Kosong: ${MonopolyBoardData.formatRp(tile.rents[0])} (2× jika 1 komplek)\n")
                append("• 1 Rumah: ${MonopolyBoardData.formatRp(tile.rents[1])} | 2 Rumah: ${MonopolyBoardData.formatRp(tile.rents[2])}\n")
                append("• 3 Rumah: ${MonopolyBoardData.formatRp(tile.rents[3])} | 4 Rumah: ${MonopolyBoardData.formatRp(tile.rents[4])}\n")
                append("• Hotel: ${MonopolyBoardData.formatRp(tile.rents[5])}\n")
                append("Biaya Bangun: ${MonopolyBoardData.formatRp(tile.houseCost)} / rumah")
                if (prop != null && prop.houses > 0) {
                    val bLabel = if (prop.houses == 5) "1 Hotel" else "${prop.houses} Rumah"
                    append("\nBangunan saat ini: $bLabel")
                }
            } else if (tile.type == TileType.STATION) {
                append("\nSewa: 1 Stasiun = 25rb • 2 = 50rb • 3 = 100rb • 4 = 200rb")
            } else if (tile.type == TileType.UTILITY) {
                append("\nSewa: 1 Utilitas = 4× dadu • 2 Utilitas = 10× dadu")
            }
        }

        val builder = AlertDialog.Builder(this)
            .setTitle(tile.name)
            .setMessage(details)
            .setNegativeButton("Tutup", null)

        if (isMyTurn && prop?.ownerId == localPlayerId) {
            if (eng.canBuildHouse(localPlayerId, tileIndex)) {
                builder.setPositiveButton("BANGUN (${tile.houseCost}rb)") { _, _ ->
                    val fb = eng.buildHouse(localPlayerId, tileIndex)
                    fb.sound?.let { playSound(it) }
                    commitState(fb.sound)
                }
            } else if (eng.canUnmortgage(localPlayerId, tileIndex)) {
                val cost = ((tile.price / 2) * 1.1).toInt()
                builder.setPositiveButton("TEBUS (${cost}rb)") { _, _ ->
                    val fb = eng.unmortgageProperty(localPlayerId, tileIndex)
                    fb.sound?.let { playSound(it) }
                    commitState(fb.sound)
                }
            }
            if (eng.canSellHouse(localPlayerId, tileIndex)) {
                builder.setNeutralButton("JUAL RUMAH (+${tile.houseCost / 2}rb)") { _, _ ->
                    val fb = eng.sellHouse(localPlayerId, tileIndex)
                    fb.sound?.let { playSound(it) }
                    commitState(fb.sound)
                }
            } else if (eng.canMortgage(localPlayerId, tileIndex)) {
                builder.setNeutralButton("GADAIKAN (+${tile.price / 2}rb)") { _, _ ->
                    val fb = eng.mortgageProperty(localPlayerId, tileIndex)
                    fb.sound?.let { playSound(it) }
                    commitState(fb.sound)
                }
            }
        }
        builder.show()
    }

    private fun showMyPropertiesDialog() {
        val eng = engine ?: return
        val owned = MonopolyBoardData.tiles.filter { eng.properties[it.index]?.ownerId == localPlayerId }
        if (owned.isEmpty()) {
            Toast.makeText(this, "Kamu belum memiliki properti.", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = owned.map { tile ->
            val st = eng.properties[tile.index]!!
            val tag = when {
                st.isMortgaged -> " [GADAI]"
                st.houses == 5 -> " [HOTEL]"
                st.houses > 0 -> " [${st.houses} Rumah]"
                else -> ""
            }
            "${tile.name}$tag"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Properti Kamu (${owned.size})")
            .setItems(labels) { _, which ->
                showTileDeedDialog(owned[which].index)
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showProposeTradeDialog() {
        val eng = engine ?: return
        if (eng.currentPlayer.id != localPlayerId) return
        val targets = eng.activePlayers().filter { it.id != localPlayerId }
        if (targets.isEmpty()) return

        val targetNames = targets.map { "${it.name} (Pion ${it.pawnColor.label} • ${MonopolyBoardData.formatRp(it.cash)})" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Pilih Pemain Tujuan Tukar (Trade)")
            .setItems(targetNames) { _, which ->
                openTradeComposer(targets[which])
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun openTradeComposer(target: MonopolyPlayer) {
        val eng = engine ?: return
        val me = eng.playerById(localPlayerId) ?: return
        val myProps = eng.tradablePropertiesFor(me.id)
        val theirProps = eng.tradablePropertiesFor(target.id)

        val selectedOffer = mutableSetOf<Int>()
        val selectedRequest = mutableSetOf<Int>()
        var offerCash = 0
        var requestCash = 0

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        scroll.addView(root)

        fun sectionHeader(txt: String) = TextView(this).apply {
            text = txt
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(4))
        }

        // My Offer section
        root.addView(sectionHeader("Yang Kamu Tawarkan (${me.name}):"))
        if (myProps.isEmpty()) {
            root.addView(TextView(this).apply { text = "• Tidak ada properti bebas bangunan"; textSize = 11f; setTextColor(umber) })
        } else {
            for (tile in myProps) {
                root.addView(CheckBox(this).apply {
                    text = "${tile.name} (${tile.price}rb)"
                    textSize = 12f
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selectedOffer.add(tile.index) else selectedOffer.remove(tile.index)
                    }
                })
            }
        }
        val tvOfferCash = TextView(this).apply {
            text = "Uang ditawarkan: ${MonopolyBoardData.formatRp(0)} (Saldo: ${MonopolyBoardData.formatRp(me.cash)})"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(forest)
        }
        root.addView(tvOfferCash)
        root.addView(cashAdjustRow(me.cash, { offerCash }) { v ->
            offerCash = v
            tvOfferCash.text = "Uang ditawarkan: ${MonopolyBoardData.formatRp(offerCash)} (Saldo: ${MonopolyBoardData.formatRp(me.cash)})"
        })

        // Target Request section
        root.addView(sectionHeader("Yang Kamu Minta dari ${target.name}:"))
        if (theirProps.isEmpty()) {
            root.addView(TextView(this).apply { text = "• Lawan tidak punya properti bebas bangunan"; textSize = 11f; setTextColor(umber) })
        } else {
            for (tile in theirProps) {
                root.addView(CheckBox(this).apply {
                    text = "${tile.name} (${tile.price}rb)"
                    textSize = 12f
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selectedRequest.add(tile.index) else selectedRequest.remove(tile.index)
                    }
                })
            }
        }
        val tvReqCash = TextView(this).apply {
            text = "Uang diminta: ${MonopolyBoardData.formatRp(0)} (Saldo lawan: ${MonopolyBoardData.formatRp(target.cash)})"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(terracotta)
        }
        root.addView(tvReqCash)
        root.addView(cashAdjustRow(target.cash, { requestCash }) { v ->
            requestCash = v
            tvReqCash.text = "Uang diminta: ${MonopolyBoardData.formatRp(requestCash)} (Saldo lawan: ${MonopolyBoardData.formatRp(target.cash)})"
        })

        AlertDialog.Builder(this)
            .setTitle("Tukar Aset dengan ${target.name}")
            .setView(scroll)
            .setPositiveButton("KIRIM TAWARAN") { _, _ ->
                val offer = MonopolyTradeOffer(
                    offerId = java.util.UUID.randomUUID().toString(),
                    fromPlayerId = me.id,
                    toPlayerId = target.id,
                    offeredTiles = selectedOffer.toList(),
                    requestedTiles = selectedRequest.toList(),
                    offeredCash = offerCash,
                    requestedCash = requestCash
                )
                val fb = eng.proposeTrade(offer)
                fb.sound?.let { playSound(it) }
                Toast.makeText(this, fb.message, Toast.LENGTH_SHORT).show()
                commitState(fb.sound)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun cashAdjustRow(maxCash: Int, getter: () -> Int, setter: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(4))
        }
        for ((label, delta) in listOf("+50rb" to 50, "+100rb" to 100, "Reset" to -999999)) {
            row.addView(MaterialButton(this).apply {
                text = label
                textSize = 11f
                setTextColor(ink)
                backgroundTintList = ColorStateList.valueOf(oatSand)
                strokeColor = ColorStateList.valueOf(ink)
                strokeWidth = dp(1)
                cornerRadius = dp(8)
                minWidth = 0
                setPadding(dp(10), dp(4), dp(10), dp(4))
                setOnClickListener {
                    val next = if (delta < 0) 0 else (getter() + delta).coerceAtMost(maxCash.coerceAtLeast(0))
                    setter(next)
                }
            }, LinearLayout.LayoutParams(-2, dp(34)).apply { marginEnd = dp(6) })
        }
        return row
    }

    private fun checkIncomingTradePopup() {
        val eng = engine ?: return
        val offer = eng.pendingTrade ?: return
        if (offer.toPlayerId != localPlayerId) return
        if (shownTradeOfferId == offer.offerId) return
        shownTradeOfferId = offer.offerId

        val fromName = eng.playerById(offer.fromPlayerId)?.name ?: "Pemain"
        val offeredList = offer.offeredTiles.joinToString(", ") { MonopolyBoardData.tiles[it].name }.ifEmpty { "-" }
        val requestedList = offer.requestedTiles.joinToString(", ") { MonopolyBoardData.tiles[it].name }.ifEmpty { "-" }

        val msg = "$fromName menawarkan:\n" +
            "• Properti: $offeredList\n" +
            "• Uang: ${MonopolyBoardData.formatRp(offer.offeredCash)}\n\n" +
            "Meminta darimu:\n" +
            "• Properti: $requestedList\n" +
            "• Uang: ${MonopolyBoardData.formatRp(offer.requestedCash)}"

        AlertDialog.Builder(this)
            .setTitle("Penawaran Tukar (Trade)")
            .setMessage(msg)
            .setCancelable(false)
            .setPositiveButton("TERIMA") { _, _ ->
                val fb = eng.respondTrade(accept = true)
                fb.sound?.let { playSound(it) }
                commitState(fb.sound)
            }
            .setNegativeButton("TOLAK") { _, _ ->
                val fb = eng.respondTrade(accept = false)
                fb.sound?.let { playSound(it) }
                commitState(fb.sound)
            }
            .show()
    }

    private fun showCardPopup(title: String, body: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showMonopolyGuideDialog() {
        AlertDialog.Builder(this)
            .setTitle("Panduan Monopoli Nusantara")
            .setMessage(
                "• Kocok 2 dadu di giliranmu. Dadu kembar dapat kocok lagi (3× kembar = Penjara).\n" +
                    "• Beli kota-kota Indonesia saat mendarat di petak kosong.\n" +
                    "• Kumpulkan 1 komplek warna untuk membangun Rumah (1–4) hingga Hotel.\n" +
                    "• Ketuk petak mana saja di papan (atau tombol PROPERTI) untuk melihat sewa, membangun, atau menggadaikan.\n" +
                    "• Gunakan tombol TUKAR (TRADE) untuk bertukar properti/uang dengan pemain lain atau Bot.\n" +
                    "• Pemain terakhir yang tidak bangkrut (Last Player Standing) adalah Pemenangnya!"
            )
            .setPositiveButton("Mengerti", null)
            .show()
    }

    private fun onGameFinished(eng: MonopolyEngine) {
        if (!statsRecorded) {
            statsRecorded = true
            val won = eng.winnerId == localPlayerId
            val mode = if (isOnline) "Online" else "Solo vs Bot"
            app.applicationScope.launch {
                app.preferences.gameResults.record(
                    TrackedGame.MONOPOLY,
                    if (won) RoundOutcome.WON else RoundOutcome.LOST,
                    mode
                )
                if (won) {
                    app.preferences.recordDailyCompletion()
                    app.authAndSocialRepository.syncCurrentStreakToCloud()
                }
            }
        }
        if (victoryDialogShown || isFinishing) return
        victoryDialogShown = true
        playSound(MonopolySoundEvent.WIN)

        val winner = eng.winnerId?.let { eng.playerById(it) }
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMsg = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        val isMeWinner = winner?.id == localPlayerId
        tvTitle.text = if (isMeWinner) "KAMU MENANG!" else "PERMAINAN SELESAI"
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
        tvMsg.text = if (winner != null) {
            "${winner.name} (Pion ${winner.pawnColor.label}) menjadi penguasa Monopoli Nusantara!"
        } else {
            "Permainan telah berakhir."
        }
        btnPrimary.text = "KEMBALI KE DASHBOARD"
        btnSecondary.visibility = View.GONE
        btnPrimary.setOnClickListener {
            dialog.dismiss()
            leaveAndFinish()
        }
        dialog.show()
        val width = minOf((resources.displayMetrics.widthPixels * 0.65f).toInt(), dp(420))
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun confirmLeaveGame() {
        if (isOnline && currentLobby?.status == "PLAYING") {
            AlertDialog.Builder(this)
                .setTitle("Keluar Permainan?")
                .setMessage(
                    "Pilih 'Keluar Sementara' jika ingin ke menu dan nanti masuk lagi pakai kode room (${currentLobby?.roomCode ?: lobbyId}), " +
                    "atau 'Menyerah (Bangkrut)' untuk keluar permanen."
                )
                .setPositiveButton("KELUAR SEMENTARA") { _, _ ->
                    leaveAndFinish(forfeitInGame = false)
                }
                .setNeutralButton("MENYERAH (BANGKRUT)") { _, _ ->
                    leaveAndFinish(forfeitInGame = true)
                }
                .setNegativeButton("Batal", null)
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Keluar Lobby?")
            .setMessage("Yakin ingin keluar dari Monopoli Nusantara?")
            .setPositiveButton("KELUAR") { _, _ -> leaveAndFinish(forfeitInGame = true) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun leaveAndFinish(forfeitInGame: Boolean = true) {
        handler.removeCallbacks(botRunnable)
        if (isOnline && !hasLeftOnlineRoom) {
            hasLeftOnlineRoom = true
            val wasWaiting = currentLobby?.status == "WAITING" || currentLobby == null
            if (wasWaiting || forfeitInGame) {
                // Await Firestore slot removal cleanly (max 1.5s) so Host immediately sees Guest leave!
                lifecycleScope.launch {
                    withTimeoutOrNull(1500L) {
                        app.monopolyLobbyRepository.leaveLobby(
                            lobbyId = lobbyId,
                            userId = localPlayerId,
                            isHost = isHost,
                            forfeitInGame = forfeitInGame
                        )
                    }
                    if (!isFinishing) finish()
                }
                return
            }
        }
        finish()
    }

    private fun playSound(event: MonopolySoundEvent) {
        val sm = app.soundManager
        when (event) {
            MonopolySoundEvent.DICE -> sm.playMonopolyDice()
            MonopolySoundEvent.STEP -> sm.playMonopolyStep(0)
            MonopolySoundEvent.BUY -> sm.playMonopolyBuy()
            MonopolySoundEvent.RENT -> sm.playMonopolyRent()
            MonopolySoundEvent.BUILD -> sm.playMonopolyBuild()
            MonopolySoundEvent.CARD -> sm.playMonopolyCard()
            MonopolySoundEvent.JAIL -> sm.playMonopolyJail()
            MonopolySoundEvent.BANKRUPT -> sm.playMonopolyBankrupt()
            MonopolySoundEvent.WIN -> sm.playMonopolyWin()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(botRunnable)
        if (isFinishing && isOnline && !hasLeftOnlineRoom && currentLobby?.status == "WAITING") {
            hasLeftOnlineRoom = true
            app.applicationScope.launch {
                app.monopolyLobbyRepository.leaveLobby(lobbyId, localPlayerId, isHost, forfeitInGame = false)
            }
        }
        app.soundManager.unloadGameSfx()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
    private fun dp(v: Float) = (v * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private const val EXTRA_IS_ONLINE = "extra_is_online"
        private const val EXTRA_IS_HOST = "extra_is_host"
        private const val EXTRA_LOBBY_ID = "extra_lobby_id"
        private const val EXTRA_BOT_COUNT = "extra_bot_count"

        fun startOffline(context: Context, botCount: Int = 1) {
            val intent = Intent(context, MonopolyActivity::class.java).apply {
                putExtra(EXTRA_IS_ONLINE, false)
                putExtra(EXTRA_BOT_COUNT, botCount.coerceIn(1, 3))
            }
            context.startActivity(intent)
        }

        fun startOnline(context: Context, lobbyId: String, isHost: Boolean) {
            val intent = Intent(context, MonopolyActivity::class.java).apply {
                putExtra(EXTRA_IS_ONLINE, true)
                putExtra(EXTRA_LOBBY_ID, lobbyId)
                putExtra(EXTRA_IS_HOST, isHost)
            }
            context.startActivity(intent)
        }
    }
}
