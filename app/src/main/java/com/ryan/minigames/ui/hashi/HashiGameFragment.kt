package com.ryan.minigames.ui.hashi

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentHashiGameBinding
import com.ryan.minigames.game.hashi.HashiStages
import com.ryan.minigames.ui.ViewModelFactory
import com.ryan.minigames.ui.common.GameGuideHelper

class HashiGameFragment : Fragment() {

    private var _binding: FragmentHashiGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HashiViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeVictoryDialog: Dialog? = null
    private var previousSystemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHashiGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val stageNum = arguments?.getInt(ARG_STAGE, 1) ?: 1
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, false) ?: false
        val showcaseCompleted = arguments?.getBoolean(ARG_SHOWCASE, false) ?: false
        viewModel.initializeStage(stageNum, continueExisting, showcaseCompleted)

        setupButtons()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        val window = requireActivity().window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        previousSystemBarsBehavior = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }

    override fun onPause() {
        super.onPause()
        val window = requireActivity().window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.navigationBars())
        controller.systemBarsBehavior = previousSystemBarsBehavior
        viewModel.saveCurrentState()
    }

    private fun setupButtons() {
        binding.btnBack.setOnClickListener {
            viewModel.saveCurrentState()
            parentFragmentManager.popBackStack()
        }

        binding.btnDifficulty.isClickable = false
        binding.btnDifficulty.isFocusable = false

        binding.btnUndo.setOnClickListener {
            viewModel.undo()
        }

        binding.btnReset.setOnClickListener {
            val wasShowcase = viewModel.engine.isShowcaseMode
            viewModel.restart()
            if (!wasShowcase) {
                android.widget.Toast.makeText(
                    requireContext(),
                    "Jembatan direset! Garis telah diputus.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }

        binding.btnGuide.setOnClickListener {
            GameGuideHelper.showGuideDialog(requireContext(), GameGuideHelper.GameType.HASHI)
        }

        binding.boardView.onBridgeToggledListener = {
            viewModel.onBridgeToggled()
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            val star = if (HashiStages.isExtremeStage(engine.stageNumber)) " ★" else ""
            binding.tvDifficultyBadge.text =
                "Stage ${engine.stageNumber}$star • ${engine.difficulty.displayName} • ${engine.level.rows}×${engine.level.cols}"

            val satisfied = engine.level.islands.count { engine.getConnectedBridgesCount(it.id) == it.requiredBridges }
            binding.tvIslandsStatus.text = if (engine.isShowcaseMode) {
                "SELESAI ✓ • ${engine.level.islands.size}/${engine.level.islands.size} Pulau"
            } else {
                "$satisfied/${engine.level.islands.size} Pulau Terpenuhi"
            }

            if (engine.isShowcaseMode) {
                binding.btnUndo.visibility = View.GONE
                binding.btnReset.text = "COBA LAGI"
            } else {
                binding.btnUndo.visibility = View.VISIBLE
                binding.btnUndo.isEnabled = engine.canUndo()
                binding.btnReset.text = "RESET JEMBATAN"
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

        val stageNum = viewModel.engine.stageNumber
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "STAGE $stageNum SELESAI!"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text =
            "Semua ${viewModel.engine.level.islands.size} pulau (${viewModel.engine.difficulty.displayName}) terhubung sempurna!\n\nStreak harianmu bertambah!"

        btnPrimary.text = if (stageNum < HashiStages.TOTAL_STAGES) "STAGE BERIKUTNYA" else "MAIN LAGI STAGE 1"
        btnSecondary.text = "PILIH STAGE"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            viewModel.nextStage()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            viewModel.clearGameWonEvent()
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
        private const val ARG_STAGE = "arg_stage"
        private const val ARG_CONTINUE = "arg_continue"
        private const val ARG_SHOWCASE = "arg_showcase"

        fun newInstance(
            stage: Int = 1,
            continueExisting: Boolean = false,
            showcaseCompleted: Boolean = false
        ): HashiGameFragment =
            HashiGameFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_STAGE, stage)
                    putBoolean(ARG_CONTINUE, continueExisting)
                    putBoolean(ARG_SHOWCASE, showcaseCompleted)
                }
            }
    }
}
