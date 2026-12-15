package com.ryan.minigames.ui.tictactoe

import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.ListenerRegistration
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.repository.TicTacToeLobby
import com.ryan.minigames.databinding.ActivityTictactoeBinding
import com.ryan.minigames.game.tictactoe.TicTacToeEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class TicTacToeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTictactoeBinding
    private val app by lazy { MiniGamesApplication.instance }

    private var mode: String = MODE_BOT
    private var lobbyId: String = ""
    private var isHost: Boolean = true
    private var myUserId: String = ""
    private var myUsername: String = ""

    private var lobbyListener: ListenerRegistration? = null
    private var currentLobby: TicTacToeLobby? = null
    private var lastObservedBoard: List<String> = List(9) { "" }
    private var lastObservedRoundId: String = ""
    private var lastFinishedSoundRoundId: String = ""
    private var isSendingMove: Boolean = false
    private var guestMarkedEntered: Boolean = false
    private var guestWaitingForHostRematch: Boolean = false
    private var hasNotifiedLeave: Boolean = false
    private var lastGuestInRoom: Boolean = false

    // Local Bot Game State
    private var botBoard = MutableList(9) { "" }
    private var botCurrentTurn = "X"
    private var botPlayerSymbol = "X"
    private var botAiSymbol = "O"
    private var isBotGameFinished = false

    private lateinit var cells: List<MaterialButton>
    private var activeResultDialog: Dialog? = null
    private var activeTurnChoiceDialog: Dialog? = null

    companion object {
        const val MODE_BOT = "mode_bot"
        const val MODE_ONLINE = "mode_online"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_LOBBY_ID = "extra_lobby_id"
        const val EXTRA_IS_HOST = "extra_is_host"

        fun startBot(context: Context) {
            val intent = Intent(context, TicTacToeActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_BOT)
            }
            context.startActivity(intent)
        }

        fun startOnline(context: Context, lobbyId: String, isHost: Boolean) {
            val intent = Intent(context, TicTacToeActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_ONLINE)
                putExtra(EXTRA_LOBBY_ID, lobbyId)
                putExtra(EXTRA_IS_HOST, isHost)
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        binding = ActivityTictactoeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = true
        insetsController.isAppearanceLightNavigationBars = true

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            windowInsets
        }

        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_BOT
        lobbyId = intent.getStringExtra(EXTRA_LOBBY_ID) ?: ""
        isHost = intent.getBooleanExtra(EXTRA_IS_HOST, true)

        cells = listOf(
            binding.cell0, binding.cell1, binding.cell2,
            binding.cell3, binding.cell4, binding.cell5,
            binding.cell6, binding.cell7, binding.cell8
        )

        setupButtons()

        lifecycleScope.launch {
            val session = app.preferences.userSession.firstOrNull()
            myUserId = session?.userId ?: ""
            myUsername = session?.username ?: "Pemain"

            if (mode == MODE_BOT) {
                setupBotMode()
            } else {
                setupOnlineMode()
            }
        }

        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                requestLeaveActivity()
            }
        })
    }

    private fun setupButtons() {
        binding.btnBack.setOnClickListener {
            requestLeaveActivity()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                this,
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.TIC_TAC_TOE
            )
        }

        binding.btnGameLeave.setOnClickListener {
            requestLeaveActivity()
        }

        binding.btnGameRestart.setOnClickListener {
            if (mode == MODE_BOT) {
                showBotTurnChoiceDialog()
            }
        }

        for (i in 0 until 9) {
            cells[i].setOnClickListener {
                onCellClicked(i)
            }
        }
    }

    // ==========================================
    // 1. BOT MODE IMPLEMENTATION
    // ==========================================
    private fun setupBotMode() {
        binding.tvModeSubtitle.text = "Lawan Komputer (Bot)"
        binding.layoutLobby.visibility = View.GONE
        binding.layoutGame.visibility = View.VISIBLE
        binding.btnGameRestart.visibility = View.VISIBLE
        showBotTurnChoiceDialog()
    }

    private fun showBotTurnChoiceDialog() {
        if (isFinishing || isDestroyed) return
        activeTurnChoiceDialog?.dismiss()

        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_turn_choice)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val btnPlayerFirst = dialog.findViewById<MaterialButton>(R.id.btn_player_first)
        val btnBotFirst = dialog.findViewById<MaterialButton>(R.id.btn_bot_first)
        val btnRandom = dialog.findViewById<MaterialButton>(R.id.btn_turn_random)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_turn)

        btnPlayerFirst.setOnClickListener {
            dialog.dismiss()
            activeTurnChoiceDialog = null
            botPlayerSymbol = "X"
            botAiSymbol = "O"
            restartBotGame()
        }

        btnBotFirst.setOnClickListener {
            dialog.dismiss()
            activeTurnChoiceDialog = null
            botPlayerSymbol = "O"
            botAiSymbol = "X"
            restartBotGame()
        }

        btnRandom.setOnClickListener {
            dialog.dismiss()
            activeTurnChoiceDialog = null
            val playerGoesFirst = (0..1).random() == 0
            if (playerGoesFirst) {
                botPlayerSymbol = "X"
                botAiSymbol = "O"
            } else {
                botPlayerSymbol = "O"
                botAiSymbol = "X"
            }
            restartBotGame()
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
            activeTurnChoiceDialog = null
            if (botBoard.all { it.isEmpty() }) {
                finish()
            }
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeTurnChoiceDialog = dialog
    }

    private fun restartBotGame() {
        botBoard = MutableList(9) { "" }
        botCurrentTurn = "X"
        isBotGameFinished = false
        updateBoardUI(botBoard)

        val isMyTurn = (botCurrentTurn == botPlayerSymbol)
        val statusText = if (isMyTurn) "Giliranmu! Letakkan $botPlayerSymbol di papan" else "Bot sedang berpikir..."
        updateTurnBanner(isMyTurn, botCurrentTurn, statusText)
        binding.tvModeSubtitle.text = "Kamu: $botPlayerSymbol • Bot: $botAiSymbol"

        if (!isMyTurn) {
            triggerBotMove()
        }
    }

    private fun triggerBotMove() {
        lifecycleScope.launch {
            delay(450)
            if (isBotGameFinished || botCurrentTurn != botAiSymbol) return@launch

            val botIndex = TicTacToeEngine.getBestBotMove(botBoard, botAiSymbol)
            if (botIndex in 0 until 9 && botBoard[botIndex].isEmpty()) {
                botBoard[botIndex] = botAiSymbol
                app.soundManager.playTttMove(botAiSymbol)
                updateBoardUI(botBoard)

                val botWinner = TicTacToeEngine.checkWinner(botBoard)
                if (botWinner != null) {
                    isBotGameFinished = true
                    handleBotGameEnd(botWinner)
                } else {
                    botCurrentTurn = botPlayerSymbol
                    updateTurnBanner(isMyTurn = true, botPlayerSymbol, "Giliranmu! Letakkan $botPlayerSymbol di papan")
                }
            }
        }
    }

    private fun onBotCellClicked(index: Int) {
        if (isBotGameFinished || botCurrentTurn != botPlayerSymbol || botBoard[index].isNotEmpty()) return

        // Player move
        botBoard[index] = botPlayerSymbol
        app.soundManager.playTttMove(botPlayerSymbol)
        updateBoardUI(botBoard)

        val winner = TicTacToeEngine.checkWinner(botBoard)
        if (winner != null) {
            isBotGameFinished = true
            handleBotGameEnd(winner)
            return
        }

        // Bot move after short delay
        botCurrentTurn = botAiSymbol
        updateTurnBanner(isMyTurn = false, botAiSymbol, "Bot sedang berpikir...")
        triggerBotMove()
    }

    private fun handleBotGameEnd(winner: String) {
        recordMatch(winner, botPlayerSymbol, "Bot", botBoard.count { it.isNotEmpty() })
        if (winner == botPlayerSymbol) {
            app.soundManager.playTttWin()
            lifecycleScope.launch {
                app.preferences.recordDailyCompletion()
                app.authAndSocialRepository.syncCurrentStreakToCloud()
            }
            showResultDialog("KAMU MENANG!", "#231E1A", "Hebat! Kamu berhasil mengalahkan Bot Pintar!")
        } else if (winner == "DRAW") {
            app.soundManager.playTttDraw()
            showResultDialog("PERMAINAN SERI!", "#231E1A", "Pertandingan yang sengit, tidak ada pemenang.")
        } else {
            app.soundManager.playTttLose()
            showResultDialog("KAMU KALAH!", "#231E1A", "Jangan menyerah, coba lagi strategi lain!")
        }
    }

    private fun requestLeaveActivity() {
        if (mode == MODE_ONLINE && currentLobby?.status == "PLAYING") {
            val dialog = Dialog(this)
            dialog.setContentView(R.layout.dialog_game_result)
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            dialog.setCancelable(true)

            val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
            val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
            val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
            val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

            tvTitle.text = "KELUAR PERMAINAN?"
            tvTitle.setTextColor(0xFF231E1A.toInt())
            tvMessage.text = "Jika kamu keluar sekarang, lawan akan otomatis dinyatakan menang."
            btnPrimary.text = "KELUAR"
            btnSecondary.text = "BATAL"
            btnSecondary.visibility = View.VISIBLE

            btnPrimary.setOnClickListener {
                dialog.dismiss()
                notifyLeaveAndFinish()
            }
            btnSecondary.setOnClickListener {
                dialog.dismiss()
            }
            dialog.show()
            val width = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
                (300 * resources.displayMetrics.density).toInt(),
                (420 * resources.displayMetrics.density).toInt()
            )
            dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        } else {
            notifyLeaveAndFinish()
        }
    }

    private fun notifyLeaveAndFinish() {
        if (mode == MODE_ONLINE && lobbyId.isNotEmpty() && !hasNotifiedLeave) {
            hasNotifiedLeave = true
            val closingId = lobbyId
            val uid = myUserId
            val uname = myUsername
            val hostFlag = isHost
            app.applicationScope.launch {
                app.authAndSocialRepository.leaveLobby(closingId, uid, uname, hostFlag)
            }
        }
        finish()
    }

    // ==========================================
    // 2. ONLINE MULTIPLAYER IMPLEMENTATION
    // ==========================================
    private fun setupOnlineMode() {
        binding.tvModeSubtitle.text = "Duel Teman Online"
        binding.btnGameRestart.visibility = View.GONE
        binding.tvLobbyIdBanner.text = "Kode Room: #$lobbyId • Ketuk untuk salin"
        binding.tvLobbyIdBanner.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Room Code", lobbyId))
            Toast.makeText(this, "Kode Room #$lobbyId disalin!", Toast.LENGTH_SHORT).show()
        }

        binding.btnHostStart.setOnClickListener {
            val lobby = currentLobby ?: return@setOnClickListener
            if (!lobby.guestInRoom || !lobby.guestReady) {
                Toast.makeText(this, "Tunggu teman masuk & menekan SIAP terlebih dahulu!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            lifecycleScope.launch {
                val res = app.authAndSocialRepository.startLobbyGame(lobbyId)
                if (res is com.ryan.minigames.data.repository.OperationResult.Error) {
                    Toast.makeText(this@TicTacToeActivity, "Gagal memulai: ${res.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
        binding.btnGuestReady.setOnClickListener {
            val lobby = currentLobby ?: return@setOnClickListener
            if (lobby.status != "WAITING" || !lobby.hostInRoom) return@setOnClickListener
            lifecycleScope.launch {
                val res = app.authAndSocialRepository.setGuestReady(lobbyId, !lobby.guestReady)
                if (res is com.ryan.minigames.data.repository.OperationResult.Error) {
                    Toast.makeText(this@TicTacToeActivity, "Gagal update siap: ${res.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

        lifecycleScope.launch {
            app.authAndSocialRepository.ensureFirebaseReady()
            if (!isFinishing && !isDestroyed) {
                listenLobby()
            }
        }
    }

    private fun listenLobby() {
        lobbyListener?.remove()
        lobbyListener = app.authAndSocialRepository.observeLobby(lobbyId) { lobby, errorMsg ->
            if (errorMsg != null) {
                Toast.makeText(this, "Koneksi room bermasalah: $errorMsg", Toast.LENGTH_LONG).show()
                return@observeLobby
            }
            if (lobby == null) {
                hasNotifiedLeave = true
                Toast.makeText(this, "Room telah ditutup oleh Host.", Toast.LENGTH_SHORT).show()
                finish()
                return@observeLobby
            }
            if (lobby.status == "DECLINED") {
                hasNotifiedLeave = true
                Toast.makeText(this, "Undangan ditolak oleh teman.", Toast.LENGTH_SHORT).show()
                finish()
                return@observeLobby
            }

            // Always resolve host vs guest authoritatively from Firestore hostUid
            if (myUserId.isNotEmpty() && lobby.hostUid.isNotEmpty()) {
                isHost = (lobby.hostUid == myUserId)
            }

            // If Host closed the room, immediately inform Guest and return to Dashboard
            if (!isHost && (lobby.status == "CLOSED" || (!lobby.hostInRoom && lobby.status == "WAITING"))) {
                hasNotifiedLeave = true
                val hostLabel = if (lobby.hostUsername.isNotEmpty()) "@${lobby.hostUsername}" else "Host"
                Toast.makeText(this, "Host ($hostLabel) telah keluar, room ditutup.", Toast.LENGTH_LONG).show()
                finish()
                return@observeLobby
            }

            // If Guest was waiting for Host after FINISHED and Host chose to leave -> kick Guest cleanly
            if (!isHost && guestWaitingForHostRematch && !lobby.hostInRoom) {
                hasNotifiedLeave = true
                val hostLabel = if (lobby.hostUsername.isNotEmpty()) "@${lobby.hostUsername}" else "Host"
                Toast.makeText(this, "Host ($hostLabel) memilih keluar dari room.", Toast.LENGTH_LONG).show()
                finish()
                return@observeLobby
            }

            // Notify Host when Guest leaves the room
            if (isHost && lastGuestInRoom && !lobby.guestInRoom && lobby.status != "PLAYING") {
                val leftName = lobby.leftByUsername.ifEmpty { lobby.guestUsername.ifEmpty { "Teman" } }
                Toast.makeText(this, "@$leftName telah keluar dari room.", Toast.LENGTH_SHORT).show()
            }
            lastGuestInRoom = lobby.guestInRoom

            // Mark Guest presence in Firestore once upon entering
            if (!isHost && !guestMarkedEntered && myUserId.isNotEmpty() && lobby.status == "WAITING") {
                guestMarkedEntered = true
                lifecycleScope.launch {
                    app.authAndSocialRepository.markGuestEnteredLobby(lobbyId, myUserId, myUsername)
                }
            }

            // Reset guest waiting flag once Host returns room to WAITING
            if (lobby.status == "WAITING") {
                guestWaitingForHostRematch = false
            }

            // Play SFX whenever a new X or O appears on the board (mine or opponent's)
            if (lobby.roundId != lastObservedRoundId) {
                lastObservedRoundId = lobby.roundId
                lastObservedBoard = List(9) { "" }
            }
            for (i in 0 until 9) {
                val prev = lastObservedBoard.getOrElse(i) { "" }
                val curr = lobby.board.getOrElse(i) { "" }
                if (prev.isEmpty() && curr.isNotEmpty()) {
                    app.soundManager.playTttMove(curr)
                }
            }
            lastObservedBoard = lobby.board.toList()

            currentLobby = lobby
            updateLobbyAndGameUI(lobby)
        }
    }

    private fun updateLobbyAndGameUI(lobby: TicTacToeLobby) {
        val mySymbol = if (isHost) "X" else "O"

        binding.btnHostStart.visibility = if (isHost) View.VISIBLE else View.GONE
        binding.btnGuestReady.visibility = if (isHost) View.GONE else View.VISIBLE

        // Update Lobby views
        binding.tvHostName.text = "@${lobby.hostUsername} (Host - X)"

        val guestLeft = !lobby.guestInRoom && lobby.leftByUid.isNotEmpty() && lobby.leftByUid != lobby.hostUid
        when {
            !lobby.guestInRoom && guestLeft -> {
                binding.tvGuestName.text = "@${lobby.leftByUsername} (Keluar)"
                binding.tvGuestReadyStatus.text = "KELUAR"
                binding.tvGuestReadyStatus.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFB4B4"))
                binding.tvGuestReadyStatus.setTextColor(0xFF231E1A.toInt())
                binding.btnHostStart.isEnabled = false
                binding.btnHostStart.alpha = 0.45f
                binding.tvLobbyHint.text = "@${lobby.leftByUsername} keluar. Bagikan Kode Room #$lobbyId untuk ajak teman lain."
            }
            !lobby.guestInRoom -> {
                val targetName = if (lobby.guestUsername.isNotEmpty()) "@${lobby.guestUsername}" else "teman"
                binding.tvGuestName.text = "Menunggu $targetName masuk..."
                binding.tvGuestReadyStatus.text = "BELUM MASUK"
                binding.tvGuestReadyStatus.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#F9F4EA"))
                binding.tvGuestReadyStatus.setTextColor(0xFF231E1A.toInt())
                binding.btnHostStart.isEnabled = false
                binding.btnHostStart.alpha = 0.45f
                binding.tvLobbyHint.text = "Menunggu $targetName bergabung ke room..."
            }
            lobby.guestReady -> {
                binding.tvGuestName.text = "@${lobby.guestUsername} (Tamu - O)"
                binding.tvGuestReadyStatus.text = "SIAP ✓"
                binding.tvGuestReadyStatus.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#A7E9AF"))
                binding.tvGuestReadyStatus.setTextColor(0xFF231E1A.toInt())
                binding.btnHostStart.isEnabled = true
                binding.btnHostStart.alpha = 1f
                binding.tvLobbyHint.text = "@${lobby.guestUsername} sudah siap! Host bisa mulai permainan."
            }
            else -> {
                binding.tvGuestName.text = "@${lobby.guestUsername} (Tamu - O)"
                binding.tvGuestReadyStatus.text = "BELUM SIAP"
                binding.tvGuestReadyStatus.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFE58F"))
                binding.tvGuestReadyStatus.setTextColor(0xFF231E1A.toInt())
                binding.btnHostStart.isEnabled = false
                binding.btnHostStart.alpha = 0.45f
                binding.tvLobbyHint.text = "Menunggu @${lobby.guestUsername} menekan tombol SIAP..."
            }
        }

        if (!isHost) {
            if (guestWaitingForHostRematch && lobby.status == "FINISHED") {
                binding.btnGuestReady.isEnabled = false
                binding.btnGuestReady.alpha = 0.45f
                binding.btnGuestReady.text = "MENUNGGU HOST..."
                binding.btnGuestReady.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#F9F4EA"))
                binding.tvLobbyHint.text = "Menunggu @${lobby.hostUsername} memilih lanjut bermain atau keluar..."
            } else {
                binding.btnGuestReady.isEnabled = lobby.hostInRoom && lobby.status == "WAITING"
                binding.btnGuestReady.alpha = if (binding.btnGuestReady.isEnabled) 1f else 0.45f
                binding.btnGuestReady.text = if (lobby.guestReady) "BATALKAN SIAP" else "SAYA SIAP (READY)"
                binding.btnGuestReady.backgroundTintList = ColorStateList.valueOf(
                    Color.parseColor(if (lobby.guestReady) "#F9F4EA" else "#A7E9AF")
                )
            }
        }

        // Switch between Lobby and Game Board
        if (lobby.status == "WAITING" || (!isHost && guestWaitingForHostRematch && lobby.status == "FINISHED")) {
            binding.layoutLobby.visibility = View.VISIBLE
            binding.layoutGame.visibility = View.GONE
            activeResultDialog?.dismiss()
        } else {
            // PLAYING or FINISHED
            binding.layoutLobby.visibility = View.GONE
            binding.layoutGame.visibility = View.VISIBLE

            updateBoardUI(lobby.board)

            val isMyTurn = (lobby.currentTurn == mySymbol)
            if (lobby.status == "PLAYING") {
                activeResultDialog?.dismiss()
                val turnText = if (isMyTurn) "Giliranmu ($mySymbol)" else "Giliran Lawan (${lobby.currentTurn})..."
                updateTurnBanner(isMyTurn, lobby.currentTurn, turnText)
            } else if (lobby.status == "FINISHED") {
                handleOnlineGameEnd(lobby, mySymbol)
            }
        }
    }

    private fun onOnlineCellClicked(index: Int) {
        if (isSendingMove) return
        val lobby = currentLobby ?: return
        if (lobby.status != "PLAYING") return

        val mySymbol = if (isHost) "X" else "O"
        if (lobby.currentTurn != mySymbol || lobby.board[index].isNotEmpty()) return

        val newBoard = lobby.board.toMutableList()
        newBoard[index] = mySymbol

        val nextTurn = if (mySymbol == "X") "O" else "X"
        val winner = TicTacToeEngine.checkWinner(newBoard)

        isSendingMove = true
        lifecycleScope.launch {
            val res = app.authAndSocialRepository.makeLobbyMove(
                lobbyId = lobbyId,
                board = newBoard,
                nextTurn = nextTurn,
                winner = winner ?: "",
                isFinished = (winner != null)
            )
            isSendingMove = false
            if (res is com.ryan.minigames.data.repository.OperationResult.Error) {
                Toast.makeText(this@TicTacToeActivity, "Gagal kirim langkah: ${res.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleOnlineGameEnd(lobby: TicTacToeLobby, mySymbol: String) {
        val moves = lobby.board.count { it.isNotEmpty() }
        recordMatch(lobby.winner, mySymbol, "Online", moves, "$myUserId/$lobbyId/${lobby.roundId}")
        if (lastFinishedSoundRoundId != lobby.roundId) {
            lastFinishedSoundRoundId = lobby.roundId
            when (lobby.winner) {
                mySymbol -> app.soundManager.playTttWin()
                "DRAW" -> app.soundManager.playTttDraw()
                else -> app.soundManager.playTttLose()
            }
        }
        if (activeResultDialog?.isShowing == true) return

        val opponentLeftMidGame = lobby.leftByUid.isNotEmpty() && lobby.leftByUid != myUserId
        val leftName = lobby.leftByUsername.ifEmpty { if (isHost) lobby.guestUsername else lobby.hostUsername }

        val (title, msg) = when {
            opponentLeftMidGame && lobby.winner == mySymbol ->
                "KAMU MENANG!" to "@$leftName keluar dari permainan.\nKamu otomatis dinyatakan menang!"
            lobby.winner == mySymbol ->
                "KAMU MENANG!" to "Selamat! Kamu berhasil mengalahkan temanmu!"
            lobby.winner == "DRAW" ->
                "PERMAINAN SERI!" to "Pertandingan berakhir dengan hasil seri!"
            else ->
                "KAMU KALAH!" to "Temanmu berhasil memenangkan pertandingan ini!"
        }

        if (lobby.winner == mySymbol) {
            lifecycleScope.launch {
                app.preferences.recordDailyCompletion()
                app.authAndSocialRepository.syncCurrentStreakToCloud()
            }
        }

        showOnlineResultDialog(title, msg, hostStillInRoom = lobby.hostInRoom)
    }

    private fun showOnlineResultDialog(title: String, message: String, hostStillInRoom: Boolean) {
        activeResultDialog?.dismiss()

        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = title
        tvTitle.setTextColor(0xFF231E1A.toInt())

        if (!isHost && !hostStillInRoom) {
            tvMessage.text = "$message\n\nHost telah keluar dari room."
            btnPrimary.text = "KELUAR KE MENU"
            btnSecondary.visibility = View.GONE
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                activeResultDialog = null
                notifyLeaveAndFinish()
            }
        } else {
            tvMessage.text = message
            btnPrimary.text = "KEMBALI KE LOBBY"
            btnSecondary.text = "KELUAR"
            btnSecondary.visibility = View.VISIBLE

            btnPrimary.setOnClickListener {
                dialog.dismiss()
                activeResultDialog = null
                val latest = currentLobby
                if (isHost) {
                    lifecycleScope.launch {
                        val res = app.authAndSocialRepository.returnHostToLobby(lobbyId)
                        if (res is com.ryan.minigames.data.repository.OperationResult.Error) {
                            Toast.makeText(this@TicTacToeActivity, "Gagal kembali ke lobby: ${res.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    if (latest == null || !latest.hostInRoom || latest.status == "CLOSED") {
                        Toast.makeText(this, "Host telah keluar, room ditutup.", Toast.LENGTH_LONG).show()
                        notifyLeaveAndFinish()
                    } else if (latest.status == "WAITING") {
                        guestWaitingForHostRematch = false
                        updateLobbyAndGameUI(latest)
                    } else {
                        // Host hasn't clicked "Kembali ke Lobby" yet -> show waiting state in Lobby!
                        guestWaitingForHostRematch = true
                        updateLobbyAndGameUI(latest)
                    }
                }
            }

            btnSecondary.setOnClickListener {
                dialog.dismiss()
                activeResultDialog = null
                notifyLeaveAndFinish()
            }
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeResultDialog = dialog
    }

    private fun recordMatch(winner: String, player: String, mode: String, moves: Int, id: String? = null) {
        val outcome = when (winner) {
            player -> RoundOutcome.WON
            "DRAW" -> RoundOutcome.DRAW
            else -> RoundOutcome.LOST
        }
        app.applicationScope.launch {
            app.preferences.gameResults.record(
                TrackedGame.TIC_TAC_TOE, outcome, mode, mapOf(RoundMetric.MOVES to moves.toLong()), id
            )
        }
    }

    private fun onCellClicked(index: Int) {
        if (mode == MODE_BOT) {
            onBotCellClicked(index)
        } else {
            onOnlineCellClicked(index)
        }
    }

    private fun updateBoardUI(board: List<String>) {
        for (i in 0 until 9) {
            val cell = cells[i]
            val value = board.getOrElse(i) { "" }
            cell.text = value
            val (ink, surface) = when (value) {
                "X" -> Color.rgb(162, 38, 64) to Color.rgb(255, 213, 217)
                "O" -> Color.rgb(37, 68, 161) to Color.rgb(215, 226, 255)
                else -> 0xFF231E1A.toInt() to Color.rgb(255, 249, 235)
            }
            cell.setTextColor(ink)
            cell.backgroundTintList = ColorStateList.valueOf(surface)
        }
    }

    private fun updateTurnBanner(isMyTurn: Boolean, currentTurnSymbol: String, text: String) {
        binding.tvTurnBanner.text = text
        binding.tvTurnBanner.setTextColor(if (currentTurnSymbol == "X") Color.rgb(162, 38, 64) else Color.rgb(37, 68, 161))
        binding.tvTurnSubtitle.text = if (isMyTurn) "Ketuk salah satu kotak kosong ($currentTurnSymbol)" else "Harap menunggu giliran"
    }

    private fun showResultDialog(title: String, titleColor: String, message: String) {
        activeResultDialog?.dismiss()

        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = title
        tvTitle.setTextColor(Color.parseColor(titleColor))
        tvMessage.text = "$message\n\nStreak harianmu tetap aman!"

        btnPrimary.text = "MAIN LAGI"
        btnSecondary.text = "KELUAR"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeResultDialog = null
            if (mode == MODE_BOT) {
                showBotTurnChoiceDialog()
            } else {
                lifecycleScope.launch {
                    app.authAndSocialRepository.rematchLobby(lobbyId)
                }
            }
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeResultDialog = null
            finish()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeResultDialog = dialog
    }

    override fun onDestroy() {
        super.onDestroy()
        if (mode == MODE_ONLINE && lobbyId.isNotEmpty() && !hasNotifiedLeave && isFinishing) {
            hasNotifiedLeave = true
            val closingId = lobbyId
            val uid = myUserId
            val uname = myUsername
            val hostFlag = isHost
            app.applicationScope.launch {
                app.authAndSocialRepository.leaveLobby(closingId, uid, uname, hostFlag)
            }
        }
        activeResultDialog?.dismiss()
        activeResultDialog = null
        activeTurnChoiceDialog?.dismiss()
        activeTurnChoiceDialog = null
        lobbyListener?.remove()
        lobbyListener = null
    }
}

