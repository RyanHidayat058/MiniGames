package com.ryan.minigames.ui.game24

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.databinding.FragmentCircuitRotateGameBinding
import com.ryan.minigames.game.game24.Game24
import com.ryan.minigames.game.game24.Game24Board
import com.ryan.minigames.game.game24.Game24Stages
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.arcadeGuide
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class Game24Fragment : Fragment() {

    private var _binding: FragmentCircuitRotateGameBinding? = null
    private val binding get() = _binding!!

    private var game: Game24? = null
    private var boardView: Game24Board? = null
    private var activeVictoryDialog: Dialog? = null
    private var victoryRecorded = false

    private val app: MiniGamesApplication
        get() = requireActivity().application as MiniGamesApplication

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCircuitRotateGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvGameTitle.text = "GAME 24"

        val targetStage = arguments?.getInt(ARG_STAGE, 1) ?: 1
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, false) ?: false
        val showcaseCompleted = arguments?.getBoolean(ARG_SHOWCASE, false) ?: false

        binding.btnBack.setOnClickListener {
            saveCurrentState()
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            showGuideDialog()
        }

        binding.btnRetryStage.setOnClickListener {
            val current = game ?: return@setOnClickListener
            if (current.isShowcaseMode) {
                MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    app.preferences.saveGame24SavedState(null)
                }
                mountGame(Game24.forStage(current.stageNumber, showcase = false))
            } else {
                boardView?.restart()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val loaded = when {
                showcaseCompleted -> Game24.forStage(targetStage, showcase = true)
                continueExisting -> {
                    val saved = app.preferences.game24SavedState.firstOrNull()
                    if (!saved.isNullOrEmpty()) Game24.fromSavedJson(saved)
                        ?: Game24.forStage(targetStage, showcase = false)
                    else Game24.forStage(targetStage, showcase = false)
                }
                else -> {
                    app.preferences.saveGame24SavedState(null)
                    Game24.forStage(targetStage, showcase = false)
                }
            }
            if (isAdded && _binding != null) {
                mountGame(loaded)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        boardView?.runFrames(true)
    }

    override fun onPause() {
        super.onPause()
        boardView?.runFrames(false)
        saveCurrentState()
    }

    private fun mountGame(newGame: Game24) {
        game = newGame
        victoryRecorded = false

        val def = Game24Stages.getStage(newGame.stageNumber)
        val bossMark = if (def.stageNumber % 10 == 0) " ★" else ""
        binding.tvStageBadge.text = "Stage ${def.stageNumber}$bossMark • ${def.difficulty.label}"
        binding.btnRetryStage.visibility = View.VISIBLE
        binding.btnRetryStage.text = if (newGame.isShowcaseMode) "COBA LAGI" else "ULANG"

        val board = Game24Board(requireContext(), newGame).apply {
            onProgress = {
                updateHud()
                saveCurrentState()
            }
            onResultReady = { result ->
                if (result == ArcadeResult.WON && !newGame.isShowcaseMode) {
                    onStageWon(newGame)
                }
            }
        }
        boardView = board

        binding.boardContainer.removeAllViews()
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
            Gravity.CENTER
        )
        binding.boardContainer.addView(board, lp)
        board.runFrames(true)
        updateHud()
    }

    private fun updateHud() {
        val g = game ?: return
        val b = boardView ?: return
        if (g.isShowcaseMode) {
            binding.tvCircuitStatus.text = "SELESAI ✓ • ${g.expressionString} = 24"
            binding.tvMoves.text = "SELESAI ✓"
        } else {
            binding.tvCircuitStatus.text = b.status
            binding.tvMoves.text = "${g.moves} Langkah"
        }
    }

    private fun saveCurrentState() {
        val g = game ?: return
        if (g.isShowcaseMode) return
        val won = g.won
        val moves = g.moves
        val json = if (!won && moves > 0) g.snapshot().toString() else null
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (won) {
                app.preferences.saveGame24SavedState(null)
            } else if (json != null) {
                app.preferences.saveGame24SavedState(json)
            }
        }
    }

    private fun onStageWon(g: Game24) {
        if (victoryRecorded) return
        victoryRecorded = true
        val stageNum = g.stageNumber
        val moves = g.moves
        val expr = g.expressionString

        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            app.preferences.saveGame24CompletedStage(stageNum)
            app.preferences.saveGame24SavedState(null)
            app.preferences.gameResults.record(
                TrackedGame.GAME_24,
                RoundOutcome.WON,
                Game24Stages.getStage(stageNum).difficulty.label,
                mapOf(RoundMetric.MOVES to moves.toLong())
            )
            app.preferences.recordDailyCompletion()
            app.authAndSocialRepository.syncCurrentStreakToCloud()
        }

        showVictoryDialog(stageNum, moves, expr)
    }

    private fun showVictoryDialog(stageNum: Int, moves: Int, expression: String) {
        if (!isAdded || isStateSaved) return
        activeVictoryDialog?.dismiss()

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "STAGE $stageNum SELESAI!"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = "$expression = 24\n\nLangkah: $moves\nStreak harianmu bertambah!"

        val nextStage = if (stageNum < Game24Stages.TOTAL_STAGES) stageNum + 1 else 1
        btnPrimary.text = if (stageNum < Game24Stages.TOTAL_STAGES) "STAGE BERIKUTNYA" else "MAIN LAGI STAGE 1"
        btnSecondary.text = "PILIH STAGE"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            mountGame(Game24.forStage(nextStage, showcase = false))
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            parentFragmentManager.popBackStack()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeVictoryDialog = dialog
    }

    private fun showGuideDialog() {
        if (!isAdded || isStateSaved) return
        val guide = arcadeGuide(TrackedGame.GAME_24)
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "PANDUAN GAME 24"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = buildString {
            append(guide.goal)
            append("\n\n")
            guide.steps.forEachIndexed { idx, step ->
                append("${idx + 1}. $step")
                if (idx < guide.steps.lastIndex) append("\n\n")
            }
        }
        btnPrimary.text = "MENGERTI"
        btnSecondary.visibility = View.GONE
        btnPrimary.setOnClickListener { dialog.dismiss() }

        dialog.show()
        val width = (resources.displayMetrics.widthPixels * 0.90).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (430 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeVictoryDialog?.dismiss()
        activeVictoryDialog = null
        boardView = null
        _binding = null
    }

    companion object {
        private const val ARG_STAGE = "arg_stage"
        private const val ARG_CONTINUE = "arg_continue"
        private const val ARG_SHOWCASE = "arg_showcase"

        fun newInstance(
            stage: Int = 1,
            continueExisting: Boolean = false,
            showcaseCompleted: Boolean = false
        ): Game24Fragment =
            Game24Fragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_STAGE, stage)
                    putBoolean(ARG_CONTINUE, continueExisting)
                    putBoolean(ARG_SHOWCASE, showcaseCompleted)
                }
            }
    }
}
