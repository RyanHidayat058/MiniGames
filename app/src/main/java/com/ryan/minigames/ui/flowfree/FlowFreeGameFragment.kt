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

        val targetLevel = arguments?.getInt(ARG_LEVEL, 1)?.coerceAtLeast(1) ?: 1
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, false) ?: false
        val showcaseCompleted = arguments?.getBoolean(ARG_SHOWCASE, false) ?: false

        if (savedInstanceState == null) {
            viewModel.initGame(
                requestedLevel = targetLevel,
                continueExisting = continueExisting,
                showcaseCompleted = showcaseCompleted
            )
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
            viewModel.saveCurrentState()
            parentFragmentManager.popBackStack()
        }

        binding.btnUndo.setOnClickListener {
            viewModel.undo()
        }

        binding.btnRestart.setOnClickListener {
            viewModel.restart()
        }

        binding.btnNextLevel.setOnClickListener {
            viewModel.saveCurrentState()
            parentFragmentManager.beginTransaction()
                .setCustomAnimations(
                    android.R.anim.fade_in,
                    android.R.anim.fade_out,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
                .replace(R.id.nav_host_fragment, FlowFreeStageSelectFragment.newInstance())
                .commit()
        }

        binding.btnRetryStage.setOnClickListener {
            viewModel.restart()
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
            binding.tvLevelBadge.text = "Stage ${engine.currentLevel} • ${engine.level.difficulty.label} • ${engine.level.size}×${engine.level.size}"

            val distinctColors = engine.level.dots.map { it.colorId }.distinct()
            val connected = distinctColors.count { engine.isConnected(it) }
            binding.tvPipesConnected.text = "$connected/${distinctColors.size}"

            val covPercent = (engine.getGridCoverage() * 100).toInt()
            binding.tvCoverage.text = "$covPercent%"

            if (engine.isShowcaseMode) {
                binding.layoutPlayActions.visibility = View.GONE
                binding.btnRetryStage.visibility = View.VISIBLE
            } else {
                binding.layoutPlayActions.visibility = View.VISIBLE
                binding.btnRetryStage.visibility = View.GONE
                binding.btnUndo.isEnabled = engine.canUndo()
            }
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

        val stageNum = viewModel.engine.currentLevel
        tvTitle.text = "STAGE $stageNum SELESAI!"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = "Luar biasa! Seluruh pipa terhubung dan 100% kotak papan terisi penuh!\n\nStreak harianmu bertambah!"

        btnPrimary.text = if (stageNum < FlowFreeLevels.TOTAL_STAGES) "STAGE BERIKUTNYA" else "MAIN LAGI STAGE 1"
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
            parentFragmentManager.beginTransaction()
                .setCustomAnimations(
                    android.R.anim.fade_in,
                    android.R.anim.fade_out,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
                .replace(R.id.nav_host_fragment, FlowFreeStageSelectFragment.newInstance())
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
        _binding = null
    }

    companion object {
        private const val ARG_LEVEL = "arg_level"
        private const val ARG_CONTINUE = "arg_continue"
        private const val ARG_SHOWCASE = "arg_showcase"

        fun newInstance(
            level: Int = 1,
            continueExisting: Boolean = false,
            showcaseCompleted: Boolean = false
        ): FlowFreeGameFragment =
            FlowFreeGameFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_LEVEL, level)
                    putBoolean(ARG_CONTINUE, continueExisting)
                    putBoolean(ARG_SHOWCASE, showcaseCompleted)
                }
            }
    }
}
