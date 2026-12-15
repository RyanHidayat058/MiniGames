package com.ryan.minigames.ui.snake

import android.app.Dialog
import android.content.res.ColorStateList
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
import com.ryan.minigames.databinding.FragmentSnakeGameBinding
import com.ryan.minigames.game.snake.SnakeBoard
import com.ryan.minigames.game.snake.SnakeDirection
import com.ryan.minigames.game.snake.SnakeGame
import com.ryan.minigames.game.snake.SnakeLossReason
import com.ryan.minigames.game.snake.SnakeStages
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.arcadeGuide
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

class SnakeFragment : Fragment() {

    private var _binding: FragmentSnakeGameBinding? = null
    private val binding get() = _binding!!

    private var wraps: Boolean = true
    private var infiniteMode: Boolean = false
    private var currentStage: Int = 1

    private var game: SnakeGame? = null
    private var boardView: SnakeBoard? = null
    private var activeDialog: Dialog? = null
    private var resultHandled = false

    private val app: MiniGamesApplication
        get() = requireActivity().application as MiniGamesApplication

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSnakeGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        wraps = arguments?.getBoolean(ARG_WRAPS, true) ?: true
        infiniteMode = arguments?.getBoolean(ARG_INFINITE, false) ?: false
        currentStage = arguments?.getInt(ARG_STAGE, 1) ?: 1

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            setPaused(true)
            showGuideDialog()
        }

        binding.btnPausePlay.setOnClickListener {
            val b = boardView ?: return@setOnClickListener
            if (game?.result == ArcadeResult.PLAYING) {
                setPaused(!b.isPaused)
            }
        }

        binding.btnLeft.setOnClickListener { boardView?.steer(SnakeDirection.LEFT) }
        binding.btnUp.setOnClickListener { boardView?.steer(SnakeDirection.UP) }
        binding.btnDown.setOnClickListener { boardView?.steer(SnakeDirection.DOWN) }
        binding.btnRight.setOnClickListener { boardView?.steer(SnakeDirection.RIGHT) }

        mountRound(currentStage)
    }

    override fun onResume() {
        super.onResume()
        boardView?.runFrames(true)
    }

    override fun onPause() {
        super.onPause()
        setPaused(true)
        boardView?.runFrames(false)
    }

    private fun mountRound(stage: Int) {
        currentStage = stage
        resultHandled = false
        val newGame = if (infiniteMode) {
            SnakeGame.forInfinite(wraps)
        } else {
            SnakeGame.forStage(wraps, stage)
        }
        game = newGame

        val ruleLabel = if (wraps) "TEMBUS" else "NABRAK"
        binding.tvRuleBadge.text = ruleLabel
        binding.tvStageBadge.text = if (infiniteMode) {
            "Infinite • $ruleLabel"
        } else {
            "Stage $stage • ${SnakeStages.difficultyLabel(stage)}"
        }

        val board = SnakeBoard(requireContext(), newGame, restored = false).apply {
            isPaused = true
            onAutoResume = { setPaused(false) }
            onProgress = { updateHud() }
            onResultReady = { res -> onRoundFinished(newGame, res) }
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
        updatePauseButton(true)
        updateHud()
    }

    private fun setPaused(pause: Boolean) {
        val b = boardView ?: return
        b.isPaused = pause
        updatePauseButton(pause)
    }

    private fun updatePauseButton(isPaused: Boolean) {
        if (_binding == null) return
        binding.btnPausePlay.text = if (isPaused) "PLAY" else "PAUSE"
        binding.btnPausePlay.backgroundTintList = ColorStateList.valueOf(
            Color.parseColor(if (isPaused) "#A7E9AF" else "#FFE58F")
        )
    }

    private fun updateHud() {
        val g = game ?: return
        if (infiniteMode) {
            binding.tvFruitStatus.text = "Buah: ${g.eaten} • Panjang: ${g.segments.size}/${g.playableCells}"
        } else {
            binding.tvFruitStatus.text = "Buah: ${g.eaten}/${g.goal}"
        }
    }

    private fun onRoundFinished(finished: SnakeGame, result: ArcadeResult) {
        if (resultHandled) return
        resultHandled = true
        updateHud()

        val modeLabel = buildString {
            append(if (wraps) "Tembus" else "Nabrak")
            append(if (infiniteMode) " Infinite" else " Stage")
        }

        MiniGamesApplication.instance.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (infiniteMode) {
                app.preferences.saveSnakeInfiniteBest(wraps, finished.eaten)
            } else if (result == ArcadeResult.WON) {
                app.preferences.saveSnakeCompletedStage(wraps, finished.stageNumber)
            }
            app.preferences.gameResults.record(
                TrackedGame.SNAKE,
                if (result == ArcadeResult.WON) RoundOutcome.WON else RoundOutcome.LOST,
                modeLabel,
                mapOf(RoundMetric.FRUIT to finished.eaten.toLong())
            )
            if (result == ArcadeResult.WON) {
                app.preferences.recordDailyCompletion()
                app.authAndSocialRepository.syncCurrentStreakToCloud()
            }
        }

        showResultDialog(finished, result)
    }

    private fun showResultDialog(finished: SnakeGame, result: ArcadeResult) {
        if (!isAdded || isStateSaved) return
        activeDialog?.dismiss()

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.setTextColor(0xFF231E1A.toInt())
        btnSecondary.visibility = View.VISIBLE

        if (result == ArcadeResult.WON) {
            if (infiniteMode) {
                tvTitle.text = "PAPAN PENUH! MENANG!"
                tvMessage.text = "Luar biasa! Ular berhasil memakan semua ${finished.eaten} buah hingga seluruh papan penuh!"
                btnPrimary.text = "MAIN LAGI"
                btnSecondary.text = "MENU"
                btnPrimary.setOnClickListener {
                    dialog.dismiss()
                    mountRound(1)
                }
                btnSecondary.setOnClickListener {
                    dialog.dismiss()
                    parentFragmentManager.popBackStack()
                }
            } else {
                val hasNext = finished.stageNumber < SnakeStages.TOTAL_STAGES
                tvTitle.text = "STAGE ${finished.stageNumber} SELESAI!"
                tvMessage.text = "Hebat! Semua ${finished.goal} buah berhasil dimakan!"
                if (hasNext) {
                    btnPrimary.text = "STAGE BERIKUTNYA"
                    btnSecondary.text = "PILIH STAGE"
                    btnPrimary.setOnClickListener {
                        dialog.dismiss()
                        mountRound(finished.stageNumber + 1)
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
            }
        } else {
            tvTitle.text = "GAME OVER"
            val cause = when (finished.lossReason) {
                SnakeLossReason.SELF_BITE -> "Ular menggigit tubuhnya sendiri!"
                SnakeLossReason.WALL_OR_OBSTACLE -> "Ular menabrak rintangan!"
                SnakeLossReason.NONE -> "Ronde berakhir."
            }
            tvMessage.text = if (infiniteMode) {
                "$cause\nBuah dimakan: ${finished.eaten}"
            } else {
                "$cause\nBuah: ${finished.eaten}/${finished.goal}"
            }
            btnPrimary.text = "COBA LAGI"
            btnSecondary.text = if (infiniteMode) "MENU" else "PILIH STAGE"
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                mountRound(currentStage)
            }
            btnSecondary.setOnClickListener {
                dialog.dismiss()
                parentFragmentManager.popBackStack()
            }
        }

        activeDialog = dialog
        dialog.show()
        val width = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (300 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showGuideDialog() {
        if (!isAdded || isStateSaved) return
        val guide = arcadeGuide(TrackedGame.SNAKE)
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "PANDUAN SNAKE"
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
        activeDialog?.dismiss()
        activeDialog = null
        boardView?.runFrames(false)
        boardView = null
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_WRAPS = "arg_wraps"
        private const val ARG_INFINITE = "arg_infinite"
        private const val ARG_STAGE = "arg_stage"

        fun newInstanceStage(wraps: Boolean, stage: Int): SnakeFragment =
            SnakeFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_WRAPS, wraps)
                    putBoolean(ARG_INFINITE, false)
                    putInt(ARG_STAGE, stage)
                }
            }

        fun newInstanceInfinite(wraps: Boolean): SnakeFragment =
            SnakeFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_WRAPS, wraps)
                    putBoolean(ARG_INFINITE, true)
                    putInt(ARG_STAGE, 0)
                }
            }
    }
}
