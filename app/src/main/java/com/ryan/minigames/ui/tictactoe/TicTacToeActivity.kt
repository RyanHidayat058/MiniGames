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

    private var lobbyListener: ListenerRegistration? = null
    private var currentLobby: TicTacToeLobby? = null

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

            if (mode == MODE_BOT) {
                setupBotMode()
            } else {
                setupOnlineMode()
            }
        }
    }

    private fun setupButtons() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                this,
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.TIC_TAC_TOE
            )
        }

        binding.btnGameLeave.setOnClickListener {
            finish()
        }

        binding.btnGameRestart.setOnClickListener {
            if (mode == MODE_BOT) {
                showBotTurnChoiceDialog()
            } else {
                lifecycleScope.launch {
                    app.authAndSocialRepository.rematchLobby(lobbyId)
                }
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
            lifecycleScope.launch {
                app.preferences.recordDailyCompletion()
                app.authAndSocialRepository.syncCurrentStreakToCloud()
            }
            showResultDialog("KAMU MENANG!", "#000000", "Hebat! Kamu berhasil mengalahkan Bot Pintar!")
        } else if (winner == "DRAW") {
            showResultDialog("PERMAINAN SERI!", "#000000", "Pertandingan yang sengit, tidak ada pemenang.")
        } else {
            showResultDialog("KAMU KALAH!", "#000000", "Jangan menyerah, coba lagi strategi lain!")
        }
    }

    // ==========================================
    // 2. ONLINE MULTIPLAYER IMPLEMENTATION
    // ==========================================
    private fun setupOnlineMode() {
        binding.tvModeSubtitle.text = "Duel Teman Online"
        binding.tvLobbyIdBanner.text = "Kode Ruangan: #$lobbyId"

        if (isHost) {
            binding.btnHostStart.visibility = View.VISIBLE
            binding.btnGuestReady.visibility = View.GONE
            binding.btnHostStart.setOnClickListener {
                lifecycleScope.launch {
                    app.authAndSocialRepository.startLobbyGame(lobbyId)
                }
            }
        } else {
            binding.btnHostStart.visibility = View.GONE
            binding.btnGuestReady.visibility = View.VISIBLE
            binding.btnGuestReady.setOnClickListener {
                val currentReady = currentLobby?.guestReady ?: false
                lifecycleScope.launch {
                    app.authAndSocialRepository.setGuestReady(lobbyId, !currentReady)
                }
            }
        }

        listenLobby()
    }

    private fun listenLobby() {
        lobbyListener?.remove()
        lobbyListener = app.authAndSocialRepository.observeLobby(lobbyId) { lobby ->
            if (lobby == null) {
                Toast.makeText(this, "Lobby tidak ditemukan atau telah ditutup", Toast.LENGTH_SHORT).show()
                finish()
                return@observeLobby
            }
            currentLobby = lobby
            updateLobbyAndGameUI(lobby)
        }
    }

    private fun updateLobbyAndGameUI(lobby: TicTacToeLobby) {
        val mySymbol = if (isHost) "X" else "O"

        // Update Lobby views
        binding.tvHostName.text = "@${lobby.hostUsername} (Host - X)"
        binding.tvGuestName.text = if (lobby.guestUsername.isNotEmpty()) "@${lobby.guestUsername} (Tamu - O)" else "Menunggu teman bergabung..."

        if (lobby.guestReady) {
            binding.tvGuestReadyStatus.text = "SIAP"
            binding.tvGuestReadyStatus.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#B9E4E8"))
            binding.tvGuestReadyStatus.setTextColor(Color.parseColor("#000000"))
            binding.btnHostStart.isEnabled = true
            binding.tvLobbyHint.text = "Teman sudah siap! Host dapat memulai permainan."
        } else {
            binding.tvGuestReadyStatus.text = "BELUM SIAP"
            binding.tvGuestReadyStatus.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFFFFF"))
            binding.tvGuestReadyStatus.setTextColor(Color.parseColor("#000000"))
            binding.btnHostStart.isEnabled = false
            binding.tvLobbyHint.text = "Menunggu teman menekan tombol siap..."
        }

        if (!isHost) {
            binding.btnGuestReady.text = if (lobby.guestReady) "BATALKAN SIAP" else "SAYA SIAP (READY)"
            binding.btnGuestReady.backgroundTintList = ColorStateList.valueOf(
                Color.parseColor(if (lobby.guestReady) "#FFFFFF" else "#B9E4E8")
            )
        }

        // Switch between Lobby and Game Board
        if (lobby.status == "WAITING") {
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
                handleOnlineGameEnd(lobby.winner, mySymbol, lobby.board.count { it.isNotEmpty() }, lobby.roundId)
            }
        }
    }

    private fun onOnlineCellClicked(index: Int) {
        val lobby = currentLobby ?: return
        if (lobby.status != "PLAYING") return

        val mySymbol = if (isHost) "X" else "O"
        if (lobby.currentTurn != mySymbol || lobby.board[index].isNotEmpty()) return

        val newBoard = lobby.board.toMutableList()
        newBoard[index] = mySymbol

        val nextTurn = if (mySymbol == "X") "O" else "X"
        val winner = TicTacToeEngine.checkWinner(newBoard)

        lifecycleScope.launch {
            app.authAndSocialRepository.makeLobbyMove(
                lobbyId = lobbyId,
                board = newBoard,
                nextTurn = nextTurn,
                winner = winner ?: "",
                isFinished = (winner != null)
            )
        }
    }

    private fun handleOnlineGameEnd(winner: String, mySymbol: String, moves: Int, roundId: String) {
        recordMatch(winner, mySymbol, "Online", moves, "$myUserId/$lobbyId/$roundId")
        if (activeResultDialog?.isShowing == true) return

        if (winner == mySymbol) {
            lifecycleScope.launch {
                app.preferences.recordDailyCompletion()
                app.authAndSocialRepository.syncCurrentStreakToCloud()
            }
            showResultDialog("KAMU MENANG!", "#000000", "Selamat! Kamu berhasil mengalahkan temanmu!")
        } else if (winner == "DRAW") {
            showResultDialog("PERMAINAN SERI!", "#000000", "Pertandingan berakhir dengan hasil seri!")
        } else {
            showResultDialog("KAMU KALAH!", "#000000", "Temanmu berhasil memenangkan pertandingan ini!")
        }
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
                else -> Color.BLACK to Color.rgb(255, 249, 235)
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
        activeResultDialog?.dismiss()
        activeResultDialog = null
        activeTurnChoiceDialog?.dismiss()
        activeTurnChoiceDialog = null
        lobbyListener?.remove()
        lobbyListener = null
    }
}

