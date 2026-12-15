package com.ryan.minigames.ui.circuitrotate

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
import com.ryan.minigames.game.circuitrotate.CircuitBoard
import com.ryan.minigames.game.circuitrotate.CircuitGame
import com.ryan.minigames.game.circuitrotate.CircuitStages
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.GameGuideHelper
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class CircuitRotateGameFragment : Fragment() {

    private var _binding: FragmentCircuitRotateGameBinding? = null
    private val binding get() = _binding!!

    private var game: CircuitGame? = null
    private var boardView: CircuitBoard? = null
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

        val targetStage = arguments?.getInt(ARG_STAGE, 1) ?: 1
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, false) ?: false
        val showcaseCompleted = arguments?.getBoolean(ARG_SHOWCASE, false) ?: false

        binding.btnBack.setOnClickListener {
            saveCurrentState()
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            GameGuideHelper.showGuideDialog(requireContext(), GameGuideHelper.GameType.CIRCUIT_ROTATE)
        }

        binding.btnRetryStage.setOnClickListener {
            val current = game ?: return@setOnClickListener
            val nextSeed = CircuitStages.pickRandomScrambleSeed(current.stageNumber, current.scrambleSeed)
            MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                app.preferences.saveCircuitSavedState(null)
            }
            mountGame(CircuitGame.forStage(current.stageNumber, scrambleSeed = nextSeed, showcase = false))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val loaded = when {
                showcaseCompleted -> CircuitGame.forStage(targetStage, showcase = true)
                continueExisting -> {
                    val saved = app.preferences.circuitSavedState.firstOrNull()
                    if (!saved.isNullOrEmpty()) CircuitGame.fromSavedJson(saved)
                        ?: CircuitGame.forStage(targetStage, showcase = false)
                    else CircuitGame.forStage(targetStage, showcase = false)
                }
                else -> {
                    app.preferences.saveCircuitSavedState(null)
                    CircuitGame.forStage(targetStage, showcase = false)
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

    private fun mountGame(newGame: CircuitGame) {
        game = newGame
        victoryRecorded = false

        val def = CircuitStages.getStage(newGame.stageNumber)
        binding.tvStageBadge.text = "Stage ${def.stageNumber} • ${def.difficulty.label} • ${def.size}×${def.size}"
        binding.btnRetryStage.visibility = if (newGame.isShowcaseMode) View.VISIBLE else View.GONE

        val board = CircuitBoard(requireContext(), newGame).apply {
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
        if (g.isShowcaseMode) {
            binding.tvCircuitStatus.text = "SELESAI ✓ • Semua terminal menyala"
            binding.tvMoves.text = "SELESAI ✓"
        } else {
            binding.tvCircuitStatus.text = "${g.activeTerminals}/${g.terminals.size} terminal • ${g.leakCount} bocor"
            binding.tvMoves.text = "${g.moves} Putaran"
        }
    }

    private fun saveCurrentState() {
        val g = game ?: return
        if (g.isShowcaseMode) return
        val won = g.result == ArcadeResult.WON
        val moves = g.moves
        val json = if (!won && moves > 0) g.snapshot().toString() else null
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (won) {
                app.preferences.saveCircuitSavedState(null)
            } else if (json != null) {
                app.preferences.saveCircuitSavedState(json)
            }
        }
    }

    private fun onStageWon(g: CircuitGame) {
        if (victoryRecorded) return
        victoryRecorded = true
        val stageNum = g.stageNumber
        val moves = g.moves

        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            app.preferences.saveCircuitCompletedStage(stageNum)
            app.preferences.saveCircuitSavedState(null)
            app.preferences.gameResults.record(
                TrackedGame.CIRCUIT_ROTATE,
                RoundOutcome.WON,
                CircuitStages.getStage(stageNum).difficulty.label,
                mapOf(RoundMetric.MOVES to moves.toLong())
            )
            app.preferences.recordDailyCompletion()
            app.authAndSocialRepository.syncCurrentStreakToCloud()
        }

        showVictoryDialog(stageNum, moves)
    }

    private fun showVictoryDialog(stageNum: Int, moves: Int) {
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
        tvMessage.text = "Semua terminal menyala sempurna tanpa kebocoran!\n\nPutaran: $moves\nStreak harianmu bertambah!"

        val nextStage = if (stageNum < CircuitStages.TOTAL_STAGES) stageNum + 1 else 1
        btnPrimary.text = if (stageNum < CircuitStages.TOTAL_STAGES) "STAGE BERIKUTNYA" else "MAIN LAGI STAGE 1"
        btnSecondary.text = "PILIH STAGE"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            mountGame(CircuitGame.forStage(nextStage, showcase = false))
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            parentFragmentManager.beginTransaction()
                .setCustomAnimations(
                    android.R.anim.fade_in,
                    android.R.anim.fade_out,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
                .replace(R.id.nav_host_fragment, CircuitStageSelectFragment.newInstance())
                .commit()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeVictoryDialog = dialog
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
        ): CircuitRotateGameFragment =
            CircuitRotateGameFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_STAGE, stage)
                    putBoolean(ARG_CONTINUE, continueExisting)
                    putBoolean(ARG_SHOWCASE, showcaseCompleted)
                }
            }
    }
}
