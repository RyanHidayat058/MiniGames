package com.ryan.minigames.ui.shikaku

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
import com.ryan.minigames.databinding.FragmentQueensGameBinding
import com.ryan.minigames.game.shikaku.ShikakuBoard
import com.ryan.minigames.game.shikaku.ShikakuGame
import com.ryan.minigames.game.shikaku.ShikakuStages
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.arcadeGuide
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class ShikakuFragment : Fragment() {

    private var _binding: FragmentQueensGameBinding? = null
    private val binding get() = _binding!!

    private var game: ShikakuGame? = null
    private var boardView: ShikakuBoard? = null
    private var activeVictoryDialog: Dialog? = null
    private var victoryRecorded = false

    private val app: MiniGamesApplication
        get() = requireActivity().application as MiniGamesApplication

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentQueensGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvGameTitle.text = "SHIKAKU"

        val targetStage = arguments?.getInt(ARG_STAGE, 1) ?: 1
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, false) ?: false

        binding.btnBack.setOnClickListener {
            saveCurrentState()
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            showGuideDialog()
        }

        binding.btnUndo.setOnClickListener {
            boardView?.performUndo()
        }

        binding.btnReset.setOnClickListener {
            boardView?.performReset()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val loaded = if (continueExisting) {
                val saved = app.preferences.shikakuSavedState.firstOrNull()
                if (!saved.isNullOrEmpty()) ShikakuGame.fromSavedJson(saved)
                    ?: ShikakuGame.forStage(targetStage)
                else ShikakuGame.forStage(targetStage)
            } else {
                app.preferences.saveShikakuSavedState(null)
                ShikakuGame.forStage(targetStage)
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

    private fun mountGame(newGame: ShikakuGame) {
        game = newGame
        victoryRecorded = false

        val spec = ShikakuStages.get(newGame.stageNumber)
        val diff = ShikakuStages.difficultyLabel(spec.stage)
        binding.tvStageBadge.text = "Stage ${spec.stage} • $diff • ${spec.size}×${spec.size}"

        val board = ShikakuBoard(requireContext(), newGame).apply {
            onProgress = {
                updateHud()
                saveCurrentState()
            }
            onResultReady = { result ->
                if (result == ArcadeResult.WON) {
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
        binding.tvQueensStatus.text = "${g.rectangles.size}/${g.clueCount} Area Terisi"
        binding.tvMoves.text = "${g.moves} Langkah"
        binding.btnUndo.isEnabled = g.canUndo
        binding.btnUndo.alpha = if (g.canUndo) 1f else 0.45f
        binding.btnReset.isEnabled = g.rectangles.isNotEmpty() && !g.won
        binding.btnReset.alpha = if (g.rectangles.isNotEmpty() && !g.won) 1f else 0.45f
    }

    private fun saveCurrentState() {
        val g = game ?: return
        val json = if (g.won) null else g.snapshot().toString()
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            app.preferences.saveShikakuSavedState(json)
        }
    }

    private fun onStageWon(wonGame: ShikakuGame) {
        if (victoryRecorded) return
        victoryRecorded = true
        updateHud()

        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            app.preferences.saveShikakuCompletedStage(wonGame.stageNumber)
            app.preferences.saveShikakuSavedState(null)
            app.preferences.gameResults.record(
                TrackedGame.SHIKAKU,
                RoundOutcome.WON,
                ShikakuStages.difficultyLabel(wonGame.stageNumber),
                mapOf(RoundMetric.MOVES to wonGame.moves.toLong())
            )
            app.preferences.recordDailyCompletion()
            app.authAndSocialRepository.syncCurrentStreakToCloud()
        }

        showVictoryDialog(wonGame)
    }

    private fun showVictoryDialog(wonGame: ShikakuGame) {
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

        val hasNext = wonGame.stageNumber < ShikakuStages.TOTAL_STAGES
        tvTitle.text = "STAGE ${wonGame.stageNumber} SELESAI!"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = "Semua area persegi panjang terisi sempurna dalam ${wonGame.moves} langkah!"

        if (hasNext) {
            btnPrimary.text = "STAGE BERIKUTNYA"
            btnSecondary.text = "PILIH STAGE"
            btnSecondary.visibility = View.VISIBLE
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                mountGame(ShikakuGame.forStage(wonGame.stageNumber + 1))
            }
            btnSecondary.setOnClickListener {
                dialog.dismiss()
                parentFragmentManager.popBackStack()
            }
        } else {
            btnPrimary.text = "PILIH STAGE"
            btnSecondary.visibility = View.GONE
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                parentFragmentManager.popBackStack()
            }
        }

        activeVictoryDialog = dialog
        dialog.show()
        val width = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (300 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showGuideDialog() {
        if (!isAdded || isStateSaved) return
        val guide = arcadeGuide(TrackedGame.SHIKAKU)
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "PANDUAN SHIKAKU"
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
        activeVictoryDialog?.dismiss()
        activeVictoryDialog = null
        boardView?.runFrames(false)
        boardView = null
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_STAGE = "arg_stage"
        private const val ARG_CONTINUE = "arg_continue"

        fun newInstance(stage: Int, continueExisting: Boolean = false): ShikakuFragment {
            return ShikakuFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_STAGE, stage)
                    putBoolean(ARG_CONTINUE, continueExisting)
                }
            }
        }
    }
}
