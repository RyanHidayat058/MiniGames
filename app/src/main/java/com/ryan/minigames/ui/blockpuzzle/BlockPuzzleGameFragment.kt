package com.ryan.minigames.ui.blockpuzzle

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentBlockPuzzleGameBinding
import com.ryan.minigames.game.blockpuzzle.BlockPuzzleEngine
import com.ryan.minigames.ui.ViewModelFactory
import kotlinx.coroutines.launch

class BlockPuzzleGameFragment : Fragment() {

    private var _binding: FragmentBlockPuzzleGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BlockPuzzleViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var continueExisting: Boolean = true
    private var activeDialog: Dialog? = null

    companion object {
        private const val ARG_CONTINUE = "arg_continue"

        fun newInstance(continueExisting: Boolean = true): BlockPuzzleGameFragment {
            val f = BlockPuzzleGameFragment()
            val args = Bundle().apply {
                putBoolean(ARG_CONTINUE, continueExisting)
            }
            f.arguments = args
            return f
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            continueExisting = it.getBoolean(ARG_CONTINUE, true)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBlockPuzzleGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.initGame(continueExisting)
        binding.bpBoardView.bindEngine(viewModel.engine)

        binding.btnBack.setOnClickListener {
            handleBackNavigation()
        }

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBackNavigation()
            }
        })

        binding.btnPause.setOnClickListener {
            showPauseDialog()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.BLOCK_PUZZLE
            )
        }

        // Gamepad Controls (custom in-game SFX, no generic UI click)
        val sound = MiniGamesApplication.instance.soundManager
        binding.btnBpLeft.setOnClickListener {
            sound.playBpMove()
            viewModel.moveLeft()
            binding.bpBoardView.invalidate()
        }

        binding.btnBpRight.setOnClickListener {
            sound.playBpMove()
            viewModel.moveRight()
            binding.bpBoardView.invalidate()
        }

        binding.btnBpRotate.setOnClickListener {
            sound.playBpRotate()
            viewModel.rotate()
            binding.bpBoardView.invalidate()
        }

        binding.btnBpDown.setOnClickListener {
            sound.playBpMove()
            viewModel.softDrop()
            binding.bpBoardView.invalidate()
        }

        binding.btnBpHardDrop.setOnClickListener {
            viewModel.hardDrop()
            binding.bpBoardView.invalidate()
        }

        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            engine.onPieceLockedListener = {
                sound.playBpLock()
            }
            engine.onLineClearListener = { event ->
                sound.playBpClear(event.clearedRows.size, event.chainReactionCount)
                binding.bpBoardView.triggerLineClearAnimation(event.clearedRows)
            }
            engine.onRisingRowListener = {
                sound.playBpRise()
            }
            binding.bpBoardView.bindEngine(engine)
            binding.tvScore.text = "Score: ${engine.score}"
            binding.tvBestScore.text = "Best: ${engine.bestScore}"
            binding.tvLines.text = "Lines: ${engine.linesCleared}"

            val riseSecs = engine.timeUntilNextRiseSeconds.coerceAtLeast(0)
            binding.tvRiseIndicator.text = getString(R.string.bp_next_rise, riseSecs)
            binding.pbRiseProgress.progress = riseSecs

            if (riseSecs <= 3) {
                binding.tvRiseIndicator.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_error))
                binding.pbRiseProgress.progressTintList = ContextCompat.getColorStateList(requireContext(), R.color.color_error)
            } else {
                binding.tvRiseIndicator.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                binding.pbRiseProgress.progressTintList = ContextCompat.getColorStateList(requireContext(), R.color.accent_block_puzzle)
            }
        }

        viewModel.gameOverEvent.observe(viewLifecycleOwner) { isGameOver ->
            if (isGameOver == true) {
                showGameOverDialog()
            }
        }
    }

    private fun showPauseDialog() {
        if (!isAdded || isStateSaved) return
        activeDialog?.dismiss()
        activeDialog = null

        viewModel.pauseGame()
        val dialog = Dialog(requireContext())
        activeDialog = dialog
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val title = dialog.findViewById<TextView>(R.id.dialog_title)
        val message = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        title.text = "Game Paused"
        message.text = "Score: ${viewModel.engine.score}\nLines: ${viewModel.engine.linesCleared}\nLevel: ${viewModel.engine.level}"
        btnPrimary.text = getString(R.string.btn_resume)
        btnSecondary.text = getString(R.string.btn_dashboard)

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeDialog = null
            viewModel.resumeGame()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeDialog = null
            if (isAdded) {
                parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
            }
        }

        dialog.setOnDismissListener {
            if (activeDialog === dialog) {
                activeDialog = null
            }
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showGameOverDialog() {
        if (!isAdded || isStateSaved) return
        viewModel.consumeGameOverEvent()

        activeDialog?.dismiss()
        activeDialog = null

        if (viewModel.engine.score > 0) {
            (requireActivity().application as? MiniGamesApplication)?.let { app ->
                app.applicationScope.launch {
                    app.preferences.recordDailyCompletion()
                    app.authAndSocialRepository.syncCurrentStreakToCloud()
                }
            }
        }
        val dialog = Dialog(requireContext())
        activeDialog = dialog
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val title = dialog.findViewById<TextView>(R.id.dialog_title)
        val message = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        title.text = getString(R.string.bp_game_over)
        title.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_error))
        message.text = "Final Score: ${viewModel.engine.score}\nBest Score: ${viewModel.engine.bestScore}\nLines Cleared: ${viewModel.engine.linesCleared}\nLevel Reached: ${viewModel.engine.level}"
        btnPrimary.text = getString(R.string.btn_retry)
        btnSecondary.text = getString(R.string.btn_dashboard)

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeDialog = null
            viewModel.initGame(continueExisting = false)
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeDialog = null
            if (isAdded) {
                parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
            }
        }

        dialog.setOnDismissListener {
            if (activeDialog === dialog) {
                activeDialog = null
            }
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun handleBackNavigation() {
        activeDialog?.dismiss()
        activeDialog = null
        viewModel.pauseAndSaveSync()
        parentFragmentManager.popBackStack()
    }

    override fun onPause() {
        super.onPause()
        viewModel.pauseAndSaveSync()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeDialog?.dismiss()
        activeDialog = null
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
        activeDialog?.dismiss()
        activeDialog = null
    }
}
