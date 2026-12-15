package com.ryan.minigames.ui.marbleorbit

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
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.databinding.FragmentCircuitRotateGameBinding
import com.ryan.minigames.game.marbleorbit.OrbitBoard
import com.ryan.minigames.game.marbleorbit.OrbitGame
import com.ryan.minigames.game.marbleorbit.OrbitStages
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.arcadeGuide
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

class MarbleOrbitFragment : Fragment() {

    private var _binding: FragmentCircuitRotateGameBinding? = null
    private val binding get() = _binding!!

    private var game: OrbitGame? = null
    private var boardView: OrbitBoard? = null
    private var activeResultDialog: Dialog? = null
    private var resultRecorded = false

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

        binding.tvGameTitle.text = "MARBLE ORBIT"

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            showGuideDialog()
        }

        binding.btnRetryStage.tag = "no_ui_click"
        binding.btnRetryStage.setOnClickListener {
            boardView?.swap()
        }

        val targetStage = arguments?.getInt(ARG_STAGE, 1) ?: 1
        mountStage(targetStage)
    }

    override fun onResume() {
        super.onResume()
        boardView?.runFrames(true)
    }

    override fun onPause() {
        super.onPause()
        boardView?.runFrames(false)
    }

    private fun mountStage(stageNumber: Int) {
        val newGame = OrbitGame.forStage(stageNumber)
        game = newGame
        resultRecorded = false

        val cfg = OrbitStages.getStage(stageNumber)
        val star = if (OrbitStages.isBossStage(stageNumber)) " ★" else ""
        val whText = "${cfg.entrances} White Hole"
        binding.tvStageBadge.text = "Stage ${cfg.stageNumber}$star • ${cfg.difficulty.label} • $whText"
        binding.btnRetryStage.visibility = View.VISIBLE
        binding.btnRetryStage.text = "TUKAR PLANET"

        val board = OrbitBoard(requireContext(), newGame).apply {
            onProgress = { updateHud() }
            onRoundEnd = { res, _ ->
                if (!resultRecorded) {
                    resultRecorded = true
                    recordResult(newGame, res)
                }
            }
            onResultReady = { res ->
                showResultDialog(newGame, res)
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
        binding.tvCircuitStatus.text = "${g.ballsLeft} Planet tersisa"
        binding.tvMoves.text = "${g.score} Poin"
    }

    private fun recordResult(g: OrbitGame, res: ArcadeResult) {
        val stageNum = g.stage
        val diffLabel = OrbitStages.getStage(stageNum).difficulty.label
        val metrics = mapOf(
            RoundMetric.SCORE to g.score.toLong(),
            RoundMetric.COMBO to g.bestCombo.toLong(),
            RoundMetric.MARBLES to g.popped.toLong()
        )
        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (res == ArcadeResult.WON) {
                app.preferences.saveMarbleCompletedStage(stageNum)
                app.preferences.gameResults.record(TrackedGame.MARBLE_ORBIT, RoundOutcome.WON, diffLabel, metrics)
                app.preferences.recordDailyCompletion()
                app.authAndSocialRepository.syncCurrentStreakToCloud()
            } else {
                app.preferences.gameResults.record(TrackedGame.MARBLE_ORBIT, RoundOutcome.LOST, diffLabel, metrics)
            }
        }
    }

    private fun showResultDialog(g: OrbitGame, res: ArcadeResult) {
        if (!isAdded || isStateSaved) return
        activeResultDialog?.dismiss()

        val stageNum = g.stage
        val won = res == ArcadeResult.WON
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        if (won) {
            tvTitle.text = "STAGE $stageNum SELESAI!"
            tvMessage.text = "Semua planet di lintasan berhasil diledakkan!\n\nSkor: ${g.score} • Best Combo: ${g.bestCombo}x"
            val nextStage = if (stageNum < OrbitStages.TOTAL_STAGES) stageNum + 1 else 1
            btnPrimary.text = if (stageNum < OrbitStages.TOTAL_STAGES) "STAGE BERIKUTNYA" else "MAIN LAGI STAGE 1"
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                activeResultDialog = null
                mountStage(nextStage)
            }
        } else {
            tvTitle.text = "TERSERET BLACK HOLE!"
            tvMessage.text = "Planet keburu masuk ke Black Hole di Stage $stageNum.\n\nSkor: ${g.score} • Ayo coba lagi!"
            btnPrimary.text = "COBA LAGI"
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                activeResultDialog = null
                mountStage(stageNum)
            }
        }

        tvTitle.setTextColor(0xFF231E1A.toInt())
        btnSecondary.text = "PILIH STAGE"
        btnSecondary.visibility = View.VISIBLE
        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeResultDialog = null
            parentFragmentManager.popBackStack()
        }

        dialog.show()
        val width = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeResultDialog = dialog
    }

    private fun showGuideDialog() {
        if (!isAdded || isStateSaved) return
        val guide = arcadeGuide(TrackedGame.MARBLE_ORBIT)
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "PANDUAN MARBLE ORBIT"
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
        activeResultDialog?.dismiss()
        activeResultDialog = null
        boardView = null
        _binding = null
    }

    companion object {
        private const val ARG_STAGE = "arg_stage"

        fun newInstance(stage: Int = 1): MarbleOrbitFragment =
            MarbleOrbitFragment().apply {
                arguments = Bundle().apply { putInt(ARG_STAGE, stage) }
            }
    }
}
