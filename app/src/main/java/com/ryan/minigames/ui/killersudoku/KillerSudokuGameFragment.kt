package com.ryan.minigames.ui.killersudoku

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentKillerSudokuGameBinding
import com.ryan.minigames.game.killersudoku.KillerSudokuDifficulty
import com.ryan.minigames.game.killersudoku.KillerSudokuEngine
import com.ryan.minigames.ui.ViewModelFactory

class KillerSudokuGameFragment : Fragment() {

    private var _binding: FragmentKillerSudokuGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: KillerSudokuViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeResultDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKillerSudokuGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val diffName = arguments?.getString(ARG_DIFFICULTY) ?: KillerSudokuDifficulty.MEDIUM.name
        val difficulty = KillerSudokuDifficulty.valueOf(diffName)
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, false) ?: false

        viewModel.initializeGame(difficulty, continueExisting)

        setupListeners()
        observeViewModel()
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnRestart.setOnClickListener {
            restartGame()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.KILLER_SUDOKU
            )
        }

        val activeTint = Color.rgb(88, 169, 195)
        val actionTint = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf(android.R.attr.state_pressed), intArrayOf()),
            intArrayOf(activeTint, activeTint, ContextCompat.getColor(requireContext(), R.color.surface))
        )
        binding.btnPencil.backgroundTintList = actionTint
        binding.btnErase.backgroundTintList = actionTint
        binding.btnPencil.setOnClickListener { viewModel.togglePencilMode() }

        val eraseButton = binding.btnErase
        val clearEraseHighlight = Runnable { eraseButton.isSelected = false }
        eraseButton.setOnClickListener {
            eraseButton.removeCallbacks(clearEraseHighlight)
            eraseButton.isSelected = true
            eraseButton.postDelayed(clearEraseHighlight, 240L)
            viewModel.clearCell()
        }

        val sound = (requireActivity().application as MiniGamesApplication).soundManager

        binding.btnHint.tag = "no_ui_click"
        binding.btnHint.setOnClickListener {
            val prevHints = viewModel.engineState.value?.hintsUsed ?: 0
            viewModel.useHint()
            val eng = viewModel.engineState.value ?: return@setOnClickListener
            if (eng.hintsUsed > prevHints) {
                when {
                    eng.isWon -> sound.playKsWin()
                    eng.lastCompletedUnitsCount > 0 -> sound.playKsUnitComplete(eng.lastCompletedUnitsCount)
                    else -> sound.playKsCorrect()
                }
            }
        }

        binding.boardView.onCellSelectedListener = { _, _ ->
            viewModel.engineState.value?.let { updateNumpadHighlight(it) }
        }

        fun handleDigit(d: Int) {
            val eng = viewModel.engineState.value ?: return
            val r = eng.selectedRow
            val c = eng.selectedCol

            val cell = eng.getCell(r, c)
            if (cell == null) {
                sound.playKsTap(isNote = false)
                return
            }
            val previousValue = cell.value
            if (!viewModel.inputDigit(d)) {
                sound.playKsTap(isNote = false)
                return
            }

            if (eng.isPencilMode) {
                sound.playKsTap(isNote = true)
                updateNumpadHighlight(eng, d)
            } else {
                if (cell.value != previousValue) {
                    binding.boardView.animateNumberPop(r, c)
                }
                when {
                    eng.isWon -> sound.playKsWin()
                    cell.isError -> sound.playKsWrong()
                    eng.lastCompletedUnitsCount > 0 -> sound.playKsUnitComplete(eng.lastCompletedUnitsCount)
                    else -> sound.playKsCorrect()
                }
            }
        }

        listOf(
            binding.btnNum1, binding.btnNum2, binding.btnNum3,
            binding.btnNum4, binding.btnNum5, binding.btnNum6,
            binding.btnNum7, binding.btnNum8, binding.btnNum9
        ).forEachIndexed { index, button ->
            button.tag = "no_ui_click"
            button.setOnClickListener { handleDigit(index + 1) }
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            engine.onStructureCompletedListener = binding.boardView::animateStructureCompletion

            binding.tvDiffBadge.text = "${engine.difficulty.displayName} • 9x9 Cages"
            val satisfiedCount = engine.countSatisfiedCages()
            val totalCages = engine.cages.size
            binding.tvCagesProgress.text = "$satisfiedCount/$totalCages"

            val limit = KillerSudokuEngine.MAX_MISTAKES
            binding.tvMistakes.text = "${engine.mistakes.coerceAtMost(limit)}/$limit"

            val hintsRemaining = engine.hintsRemaining
            binding.tvHintBadge.text = hintsRemaining.toString()
            binding.btnHint.isEnabled = hintsRemaining > 0
            binding.btnHint.alpha = if (hintsRemaining > 0) 1f else 0.4f
            binding.tvHintBadge.visibility = if (hintsRemaining > 0) View.VISIBLE else View.GONE

            binding.btnPencil.isSelected = engine.isPencilMode
            binding.btnPencil.contentDescription = if (engine.isPencilMode) "Catatan pensil aktif" else "Catatan pensil nonaktif"
            updateNumpadHighlight(engine)
            binding.boardView.engine = engine
            if (engine.isLost) showResultDialog(isWon = false)
        }

        viewModel.timerText.observe(viewLifecycleOwner) { text ->
            binding.tvTimer.text = text
        }

        viewModel.gameWonEvent.observe(viewLifecycleOwner) { isWon ->
            if (isWon == true) {
                binding.boardView.animateVictory {
                    if (viewModel.engine.isWon) {
                        showResultDialog(isWon = true)
                    }
                }
            }
        }
    }

    private fun restartGame() {
        binding.boardView.clearAnimations()
        viewModel.restartGame()
    }

    private fun updateNumpadHighlight(engine: KillerSudokuEngine, activeDigit: Int = 0) {
        val numButtons = listOf(
            binding.btnNum1, binding.btnNum2, binding.btnNum3,
            binding.btnNum4, binding.btnNum5, binding.btnNum6,
            binding.btnNum7, binding.btnNum8, binding.btnNum9
        )

        val targetNum = if (activeDigit in 1..9) {
            activeDigit
        } else {
            engine.getCell(engine.selectedRow, engine.selectedCol)?.takeUnless { it.isError }?.value ?: 0
        }

        val defaultBg = ContextCompat.getColor(requireContext(), R.color.surface)
        val defaultText = ContextCompat.getColor(requireContext(), R.color.text_primary)
        val defaultBorder = ContextCompat.getColor(requireContext(), R.color.border_color)

        val activeBg = Color.parseColor("#D9A64C")
        val activeText = 0xFF231E1A.toInt()
        val activeBorder = 0xFF231E1A.toInt()

        for (i in 1..9) {
            val btn = numButtons[i - 1]
            if (targetNum == i) {
                btn.backgroundTintList = ColorStateList.valueOf(activeBg)
                btn.setTextColor(activeText)
                btn.strokeColor = ColorStateList.valueOf(activeBorder)
            } else {
                btn.backgroundTintList = ColorStateList.valueOf(defaultBg)
                btn.setTextColor(defaultText)
                btn.strokeColor = ColorStateList.valueOf(defaultBorder)
            }
        }
    }

    private fun showResultDialog(isWon: Boolean) {
        if (!isAdded || isStateSaved || activeResultDialog?.isShowing == true) return

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = if (isWon) "KILLER SUDOKU SELESAI!" else "KAMU KALAH!"
        tvTitle.setTextColor(Color.parseColor("#231E1A"))
        tvMessage.text = if (isWon) {
            "Luar biasa! Seluruh kandang jumlah dan petak 9x9 berhasil diisi dengan sempurna!\n\nWaktu: ${binding.tvTimer.text}\nStreak harianmu bertambah!"
        } else {
            "Kamu sudah membuat ${KillerSudokuEngine.MAX_MISTAKES} kesalahan."
        }

        btnPrimary.text = "MAIN LAGI"
        btnSecondary.text = "DASHBOARD"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            restartGame()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            parentFragmentManager.popBackStack()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeResultDialog = dialog
    }

    override fun onDestroyView() {
        viewModel.engineState.value?.onStructureCompletedListener = null
        activeResultDialog?.dismiss()
        activeResultDialog = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val ARG_DIFFICULTY = "arg_difficulty"
        private const val ARG_CONTINUE = "arg_continue"

        fun newInstance(difficulty: String = KillerSudokuDifficulty.MEDIUM.name, continueExisting: Boolean = false): KillerSudokuGameFragment {
            return KillerSudokuGameFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_DIFFICULTY, difficulty)
                    putBoolean(ARG_CONTINUE, continueExisting)
                }
            }
        }
    }
}
