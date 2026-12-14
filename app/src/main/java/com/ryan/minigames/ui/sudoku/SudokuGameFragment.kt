package com.ryan.minigames.ui.sudoku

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
import com.ryan.minigames.databinding.FragmentSudokuGameBinding
import com.ryan.minigames.game.sudoku.SudokuDifficulty
import com.ryan.minigames.game.sudoku.SudokuEngine
import com.ryan.minigames.game.sudoku.SudokuGameStatus
import com.ryan.minigames.ui.ViewModelFactory
import kotlinx.coroutines.launch

class SudokuGameFragment : Fragment() {

    private var _binding: FragmentSudokuGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SudokuViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var difficultyName: String = "MEDIUM"
    private var continueExisting: Boolean = true
    private var activeDialog: Dialog? = null

    private lateinit var numButtons: List<MaterialButton>
    private var hiddenDigits: Set<Int> = emptySet()

    companion object {
        private const val ARG_DIFF = "arg_diff"
        private const val ARG_CONTINUE = "arg_continue"

        fun newInstance(diff: String, continueExisting: Boolean = true): SudokuGameFragment {
            val f = SudokuGameFragment()
            val args = Bundle().apply {
                putString(ARG_DIFF, diff)
                putBoolean(ARG_CONTINUE, continueExisting)
            }
            f.arguments = args
            return f
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            difficultyName = it.getString(ARG_DIFF, "MEDIUM")
            continueExisting = it.getBoolean(ARG_CONTINUE, true)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSudokuGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val diff = try {
            SudokuDifficulty.valueOf(difficultyName)
        } catch (e: Exception) {
            SudokuDifficulty.MEDIUM
        }

        if (viewModel.engine == null) viewModel.initGame(diff, continueExisting)

        binding.tvDifficulty.text = diff.displayName

        numButtons = listOf(
            binding.btnNum1,
            binding.btnNum2,
            binding.btnNum3,
            binding.btnNum4,
            binding.btnNum5,
            binding.btnNum6,
            binding.btnNum7,
            binding.btnNum8,
            binding.btnNum9
        )

        // Number Pad Click Listeners
        for (i in 1..9) {
            numButtons[i - 1].setOnClickListener {
                val engine = viewModel.engine
                val sound = MiniGamesApplication.instance.soundManager
                if (engine == null || !engine.canEnterNumber) {
                    viewModel.inputNumber(i)
                    return@setOnClickListener
                }
                if (engine.isPencilMode) {
                    sound.playKsTap(isNote = true)
                    viewModel.inputNumber(i)
                } else {
                    val oldMistakes = engine.mistakes
                    val oldStatus = engine.status
                    val idx = engine.selectedRow * 9 + engine.selectedCol
                    val oldVal = engine.cells[idx].value
                    val oldErr = engine.cells[idx].isError
                    viewModel.inputNumber(i)
                    when {
                        engine.status == SudokuGameStatus.WON && oldStatus != SudokuGameStatus.WON ->
                            sound.playKsWin()
                        engine.mistakes > oldMistakes ->
                            sound.playKsWrong()
                        engine.lastCompletedStructureCount >= 1 && (oldVal != i || oldErr) ->
                            sound.playKsUnitComplete(engine.lastCompletedStructureCount)
                        engine.cells[idx].value == i && !engine.cells[idx].isError && (oldVal != i || oldErr) ->
                            sound.playKsCorrect()
                        else -> sound.playKsTap()
                    }
                }
            }
        }

        // Cell Selection from Canvas View
        binding.sudokuBoardView.onCellSelectedListener = { r, c ->
            MiniGamesApplication.instance.soundManager.playKsTap()
            viewModel.selectCell(r, c)
        }

        binding.btnBack.setOnClickListener {
            handleBackNavigation()
        }

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBackNavigation()
            }
        })

        binding.btnEraser.setOnClickListener {
            MiniGamesApplication.instance.soundManager.playKsTap()
            viewModel.erase()
        }

        binding.btnPencil.setOnClickListener {
            MiniGamesApplication.instance.soundManager.playKsTap()
            viewModel.togglePencilMode()
        }

        binding.btnHint.setOnClickListener {
            val engine = viewModel.engine
            val oldStatus = engine?.status
            val oldHints = engine?.hintsUsed ?: 0
            viewModel.useHint()
            if (engine != null && engine.hintsUsed > oldHints) {
                val sound = MiniGamesApplication.instance.soundManager
                when {
                    engine.status == SudokuGameStatus.WON && oldStatus != SudokuGameStatus.WON ->
                        sound.playKsWin()
                    engine.lastCompletedStructureCount >= 1 ->
                        sound.playKsUnitComplete(engine.lastCompletedStructureCount)
                    else -> sound.playKsCorrect()
                }
            }
        }

        binding.btnPause.setOnClickListener {
            showPauseDialog()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.SUDOKU
            )
        }

        viewModel.timerText.observe(viewLifecycleOwner) { timeStr ->
            binding.tvTimer.text = timeStr
        }

        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            val playing = engine?.status == SudokuGameStatus.IN_PROGRESS
            binding.sudokuBoardView.bindEngine(engine)
            binding.sudokuBoardView.isEnabled = playing
            binding.btnPause.isEnabled = playing
            binding.btnPencil.isEnabled = playing
            binding.btnEraser.isEnabled = playing
            updateNumbersPad(engine)
            updatePencilButtonUI(engine?.isPencilMode == true)

            if (engine == null) {
                binding.tvMistakes.setText(R.string.sudoku_preparing_board)
                binding.btnHint.isEnabled = false
                binding.tvHintBadge.visibility = View.GONE
                return@observe
            }

            engine.onStructureCompletedListener = { cells, isBoardComplete ->
                binding.sudokuBoardView.animateStructureCompletion(cells, isBoardComplete)
            }
            binding.tvDifficulty.text = engine.difficulty.displayName
            binding.tvMistakes.text = getString(R.string.sudoku_mistakes, engine.mistakes)
            
            val hintsRemaining = (engine.maxHints - engine.hintsUsed).coerceAtLeast(0)
            binding.tvHintBadge.text = hintsRemaining.toString()
            binding.btnHint.isEnabled = playing && hintsRemaining > 0
            binding.btnHint.alpha = if (hintsRemaining > 0) 1f else 0.4f
            binding.tvHintBadge.visibility = if (hintsRemaining > 0) View.VISIBLE else View.GONE

        }

        viewModel.gameWonEvent.observe(viewLifecycleOwner) { won ->
            if (won == true) {
                // Allow victory wave animation to flourish before showing victory dialog
                binding.root.postDelayed({
                    if (_binding != null && isAdded && !isStateSaved) {
                        showWinDialog()
                    }
                }, 1000L)
            }
        }

        viewModel.gameOverEvent.observe(viewLifecycleOwner) { lost ->
            if (lost == true) {
                showGameOverDialog()
            }
        }
    }

    private fun updatePencilButtonUI(isPencilMode: Boolean) {
        if (isPencilMode) {
            binding.btnPencil.backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#B9E4E8"))
            binding.btnPencil.iconTint = android.content.res.ColorStateList.valueOf(android.graphics.Color.BLACK)
        } else {
            binding.btnPencil.backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.TRANSPARENT)
            binding.btnPencil.iconTint = ContextCompat.getColorStateList(requireContext(), R.color.text_primary)
        }
    }

    private fun updateNumbersPad(engine: SudokuEngine?) {
        val completed = if (engine != null && !engine.isPencilMode) engine.completedNumbers.toSet() else emptySet()
        numButtons.forEachIndexed { index, btn ->
            val digit = index + 1
            val hide = digit in completed
            btn.isEnabled = !hide && engine?.canEnterNumber == true
            if (hide != (digit in hiddenDigits)) {
                btn.animate().cancel()
                if (hide) {
                    btn.animate().alpha(0f).setDuration(250).withEndAction {
                        btn.visibility = View.INVISIBLE
                    }.start()
                } else {
                    btn.visibility = View.VISIBLE
                    btn.animate().alpha(1f).setDuration(250).start()
                }
            }
        }
        hiddenDigits = completed
    }

    private fun showPauseDialog() {
        if (!isAdded || isStateSaved) return
        activeDialog?.dismiss()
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
        message.text = "Take your time. Ready to continue?"
        btnPrimary.text = getString(R.string.btn_resume)
        btnSecondary.text = getString(R.string.btn_dashboard)

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            viewModel.resumeGame()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showWinDialog() {
        if (!isAdded || isStateSaved) return
        val engine = viewModel.engine ?: return
        activeDialog?.dismiss()
        (requireActivity().application as? MiniGamesApplication)?.let { app ->
            app.applicationScope.launch {
                app.preferences.recordDailyCompletion()
                app.authAndSocialRepository.syncCurrentStreakToCloud()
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

        title.text = getString(R.string.sudoku_win_title)
        title.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_sudoku))
        message.text = "Difficulty: ${engine.difficulty.displayName}\nTime: ${viewModel.timerText.value}\nMistakes: ${engine.mistakes}/3\nHints Used: ${engine.hintsUsed}/2"
        btnPrimary.text = getString(R.string.btn_new_game)
        btnSecondary.text = getString(R.string.btn_dashboard)

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
            parentFragmentManager.beginTransaction()
                .setCustomAnimations(
                    android.R.anim.fade_in,
                    android.R.anim.fade_out,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
                .replace(R.id.nav_host_fragment, SudokuDifficultyFragment())
                .addToBackStack(null)
                .commit()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showGameOverDialog() {
        val engine = viewModel.engine ?: return
        val dialog = Dialog(requireContext())
        activeDialog = dialog
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val title = dialog.findViewById<TextView>(R.id.dialog_title)
        val message = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        title.text = getString(R.string.sudoku_lose_title)
        title.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_error))
        message.text = "You reached 3 mistakes.\nDifficulty: ${engine.difficulty.displayName}\nTime: ${viewModel.timerText.value}"
        btnPrimary.text = getString(R.string.btn_retry)
        btnSecondary.text = getString(R.string.btn_dashboard)

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            viewModel.initGame(engine.difficulty, continueExisting = false)
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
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
        parentFragmentManager.popBackStack()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onScreenResumed(pauseDialogShowing = activeDialog?.isShowing == true)
    }

    override fun onPause() {
        viewModel.onScreenPaused()
        super.onPause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeDialog?.dismiss()
        activeDialog = null
        viewModel.engine?.onStructureCompletedListener = null
        hiddenDigits = emptySet()
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
        activeDialog?.dismiss()
        activeDialog = null
    }
}
