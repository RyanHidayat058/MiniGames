package com.ryan.minigames.ui.minesweeper

import android.app.Dialog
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
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentMinesweeperGameBinding
import com.ryan.minigames.game.minesweeper.MinesweeperDifficulty
import com.ryan.minigames.game.minesweeper.MinesweeperGameStatus
import com.ryan.minigames.game.minesweeper.MinesweeperInteractionMode
import com.ryan.minigames.ui.ViewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MinesweeperGameFragment : Fragment() {

    private var _binding: FragmentMinesweeperGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MinesweeperViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeResultDialog: Dialog? = null
    private var activeDiffDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMinesweeperGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (savedInstanceState == null) {
            val continueExisting = arguments?.getBoolean(ARG_CONTINUE_EXISTING, true) ?: true
            val diffStr = arguments?.getString(ARG_DIFFICULTY)
            if (!continueExisting && diffStr != null) {
                val diff = MinesweeperDifficulty.fromName(diffStr)
                viewModel.selectDifficulty(diff)
            }
        }

        setupListeners()
        observeViewModel()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveCurrentState()
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnRestart.setOnClickListener {
            viewModel.restartGame()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.MINESWEEPER
            )
        }

        binding.cardDifficultyBadge.setOnClickListener {
            showDifficultyDialog()
        }

        binding.btnToggleMode.setOnClickListener {
            viewModel.toggleInteractionMode()
        }

        binding.minesweeperBoardView.onCellClickListener = { r, c ->
            binding.minesweeperBoardView.animateCellAction(r, c) { viewModel.onCellClicked(r, c) }
        }

        binding.minesweeperBoardView.onCellLongClickListener = { r, c ->
            binding.minesweeperBoardView.animateCellAction(r, c) { viewModel.onCellLongClicked(r, c) }
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.minesweeperBoardView.engine = engine
            binding.tvMinesLeft.text = engine.remainingMines.toString()
            binding.tvDifficultyLabel.text = "${engine.difficulty.label.uppercase()} ▼"

            val badgeColor = when (engine.difficulty) {
                MinesweeperDifficulty.EASY -> Color.parseColor("#D9A64C")
                MinesweeperDifficulty.MEDIUM -> Color.parseColor("#D9A64C")
                MinesweeperDifficulty.HARD -> Color.parseColor("#D9A64C")
            }
            binding.cardDifficultyBadge.setCardBackgroundColor(badgeColor)
        }

        viewModel.interactionMode.observe(viewLifecycleOwner) { mode ->
            binding.minesweeperBoardView.interactionMode = mode
            if (mode == MinesweeperInteractionMode.DIG) {
                binding.btnToggleMode.text = "MODE GALI"
                binding.btnToggleMode.setIconResource(R.drawable.ic_shovel)
                binding.btnToggleMode.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#D9A64C"))
            } else {
                binding.btnToggleMode.text = "MODE BENDERA"
                binding.btnToggleMode.setIconResource(R.drawable.ic_flag)
                binding.btnToggleMode.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#D9A64C"))
            }
        }

        viewModel.timerSeconds.observe(viewLifecycleOwner) { secs ->
            val minutes = secs / 60
            val seconds = secs % 60
            binding.tvTimer.text = String.format("%02d:%02d", minutes, seconds)
        }

        viewModel.gameWonEvent.observe(viewLifecycleOwner) { elapsedSecs ->
            if (elapsedSecs != null) {
                viewModel.consumeWonEvent()
                viewLifecycleOwner.lifecycleScope.launch {
                    delay(440L)
                    if (viewModel.engineState.value?.status == MinesweeperGameStatus.WON) showVictoryDialog(elapsedSecs)
                }
            }
        }

        viewModel.gameOverEvent.observe(viewLifecycleOwner) { lost ->
            if (lost == true) {
                viewModel.consumeGameOverEvent()
                viewLifecycleOwner.lifecycleScope.launch {
                    delay(440L)
                    if (viewModel.engineState.value?.status == MinesweeperGameStatus.LOST) showGameOverDialog()
                }
            }
        }
    }

    private fun showDifficultyDialog() {
        if (!isAdded || isStateSaved) return
        activeDiffDialog?.dismiss()

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_minesweeper_difficulty)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val btnEasy = dialog.findViewById<MaterialButton>(R.id.btn_diff_easy)
        val btnMedium = dialog.findViewById<MaterialButton>(R.id.btn_diff_medium)
        val btnHard = dialog.findViewById<MaterialButton>(R.id.btn_diff_hard)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_diff)

        btnEasy.setOnClickListener {
            dialog.dismiss()
            activeDiffDialog = null
            viewModel.selectDifficulty(MinesweeperDifficulty.EASY)
        }
        btnMedium.setOnClickListener {
            dialog.dismiss()
            activeDiffDialog = null
            viewModel.selectDifficulty(MinesweeperDifficulty.MEDIUM)
        }
        btnHard.setOnClickListener {
            dialog.dismiss()
            activeDiffDialog = null
            viewModel.selectDifficulty(MinesweeperDifficulty.HARD)
        }
        btnCancel.setOnClickListener {
            dialog.dismiss()
            activeDiffDialog = null
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeDiffDialog = dialog
    }

    private fun showVictoryDialog(elapsedSecs: Long) {
        if (!isAdded || isStateSaved) return
        activeResultDialog?.dismiss()

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        val minutes = elapsedSecs / 60
        val seconds = elapsedSecs % 60
        val timeFormatted = String.format("%02d:%02d", minutes, seconds)

        tvTitle.text = "KAMU MENANG!"
        tvTitle.setTextColor(Color.parseColor("#231E1A"))
        tvMessage.text = "Luar biasa! Seluruh area ranjau berhasil kamu bersihkan dengan selamat!\n\nWaktu Selesai: $timeFormatted\nStreak harianmu bertambah!"

        btnPrimary.text = "MAIN LAGI"
        btnSecondary.text = "DASHBOARD"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeResultDialog = null
            viewModel.restartGame()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeResultDialog = null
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

    private fun showGameOverDialog() {
        if (!isAdded || isStateSaved) return
        activeResultDialog?.dismiss()

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "BOOOM! KENA RANJAU!"
        tvTitle.setTextColor(Color.parseColor("#231E1A"))
        tvMessage.text = "Sayang sekali, kamu menginjak ranjau aktif! Jangan menyerah, coba lagi dengan lebih hati-hati!"

        btnPrimary.text = "COBA LAGI"
        btnSecondary.text = "DASHBOARD"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeResultDialog = null
            viewModel.restartGame()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeResultDialog = null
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
        super.onDestroyView()
        activeResultDialog?.dismiss()
        activeResultDialog = null
        activeDiffDialog?.dismiss()
        activeDiffDialog = null
        _binding = null
    }

    companion object {
        const val ARG_DIFFICULTY = "arg_difficulty"
        const val ARG_CONTINUE_EXISTING = "arg_continue_existing"

        fun newInstance(
            difficulty: MinesweeperDifficulty? = null,
            continueExisting: Boolean = true
        ): MinesweeperGameFragment = MinesweeperGameFragment().apply {
            arguments = Bundle().apply {
                difficulty?.let { putString(ARG_DIFFICULTY, it.name) }
                putBoolean(ARG_CONTINUE_EXISTING, continueExisting)
            }
        }
    }
}

