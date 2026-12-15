package com.ryan.minigames.ui.unblockme

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentUnblockMeGameBinding
import com.ryan.minigames.ui.ViewModelFactory

class UnblockMeGameFragment : Fragment() {

    private var _binding: FragmentUnblockMeGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: UnblockMeViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeVictoryDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentUnblockMeGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val forceLevel = arguments?.getInt(ARG_LEVEL, -1) ?: -1
        if (savedInstanceState == null && forceLevel > 0) {
            viewModel.selectLevel(forceLevel)
        }

        setupButtons()
        observeViewModel()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveCurrentState()
    }

    private fun setupButtons() {
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnUndo.setOnClickListener {
            viewModel.undo()
        }

        binding.btnRestart.setOnClickListener {
            viewModel.restart()
        }

        binding.btnNextLevel.setOnClickListener {
            viewModel.nextLevel()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.UNBLOCK_ME
            )
        }

        binding.boardView.onMoveListener = {
            viewModel.onMoveMade()
        }
        binding.boardView.onExitAnimationFinished = viewModel::showVictory
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.tvLevelBadge.text = "Stage ${engine.currentLevel}"
            binding.tvMoves.text = "${engine.movesCount} Langkah"
            binding.btnUndo.isEnabled = engine.canUndo()
            binding.boardView.engine = engine
            if (engine.isWon && !binding.boardView.isExitAnimating) viewModel.showVictory()
        }

        viewModel.gameWonEvent.observe(viewLifecycleOwner) { moves ->
            if (moves != null) {
                showVictoryDialog(moves)
            }
        }
    }

    private fun showVictoryDialog(moves: Int) {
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

        tvTitle.text = "STAGE SELESAI!"
        tvTitle.setTextColor(Color.parseColor("#231E1A"))
        tvMessage.text = "Hebat! Balok merah berhasil keluar dengan sempurna!\n\nLangkah: $moves\nStreak harianmu tetap terjaga!"

        btnPrimary.text = "STAGE BERIKUTNYA"
        btnSecondary.text = "PILIH STAGE"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            viewModel.nextLevel()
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

    override fun onDestroyView() {
        super.onDestroyView()
        activeVictoryDialog?.dismiss()
        activeVictoryDialog = null
        _binding = null
    }

    companion object {
        private const val ARG_LEVEL = "arg_level"

        fun newInstance(level: Int? = null): UnblockMeGameFragment =
            UnblockMeGameFragment().apply {
                arguments = Bundle().apply {
                    level?.let { putInt(ARG_LEVEL, it) }
                }
            }
    }
}

