package com.ryan.minigames.ui.flowfree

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
import com.ryan.minigames.databinding.FragmentFlowFreeGameBinding
import com.ryan.minigames.game.flowfree.FlowFreeLevels
import com.ryan.minigames.ui.ViewModelFactory

class FlowFreeGameFragment : Fragment() {

    private var _binding: FragmentFlowFreeGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FlowFreeViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeVictoryDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFlowFreeGameBinding.inflate(inflater, container, false)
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
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.FLOW_FREE
            )
        }

        binding.boardView.onPipeChangedListener = {
            viewModel.onPipeUpdated()
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.tvLevelBadge.text = "Level ${engine.currentLevel} • ${engine.level.size}x${engine.level.size} Grid"

            val distinctColors = engine.level.dots.map { it.colorId }.distinct()
            val connected = distinctColors.count { engine.isConnected(it) }
            binding.tvPipesConnected.text = "$connected/${distinctColors.size}"

            val covPercent = (engine.getGridCoverage() * 100).toInt()
            binding.tvCoverage.text = "$covPercent%"

            binding.btnUndo.isEnabled = engine.canUndo()
            binding.boardView.engine = engine
        }

        viewModel.gameWonEvent.observe(viewLifecycleOwner) { isWon ->
            if (isWon == true) {
                showVictoryDialog()
            }
        }
    }

    private fun showVictoryDialog() {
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

        val covPercent = (viewModel.engine.getGridCoverage() * 100).toInt()
        if (covPercent >= 100) {
            tvTitle.text = "SEMPURNA (100% FLOW)!"
            tvTitle.setTextColor(Color.parseColor("#000000"))
            tvMessage.text = "Luar biasa! Semua titik warna terhubung dan seluruh papan terisi penuh!\n\nStreak harianmu tetap terjaga!"
        } else {
            tvTitle.text = "LEVEL SELESAI!"
            tvTitle.setTextColor(Color.parseColor("#000000"))
            tvMessage.text = "Bagus sekali! Semua pipa warna berhasil terhubung dengan $covPercent% papan terisi!\n\nStreak harianmu tetap terjaga!"
        }

        btnPrimary.text = "LEVEL BERIKUTNYA"
        btnSecondary.text = "DASHBOARD"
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

        fun newInstance(level: Int? = null): FlowFreeGameFragment =
            FlowFreeGameFragment().apply {
                arguments = Bundle().apply {
                    level?.let { putInt(ARG_LEVEL, it) }
                }
            }
    }
}

