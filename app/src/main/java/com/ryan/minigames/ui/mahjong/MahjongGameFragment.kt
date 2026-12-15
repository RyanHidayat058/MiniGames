package com.ryan.minigames.ui.mahjong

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
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentMahjongGameBinding
import com.ryan.minigames.game.mahjong.MahjongStages
import com.ryan.minigames.ui.ViewModelFactory
import com.ryan.minigames.ui.common.GameGuideHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MahjongGameFragment : Fragment() {

    private var _binding: FragmentMahjongGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MahjongViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeVictoryDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMahjongGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val targetStage = arguments?.getInt(ARG_STAGE, 1) ?: 1
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, false) ?: false
        viewModel.initializeStage(targetStage, continueExisting)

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
            viewModel.restartStage()
        }

        binding.btnGuide.setOnClickListener {
            GameGuideHelper.showGuideDialog(requireContext(), GameGuideHelper.GameType.MAHJONG)
        }

        binding.boardView.onTileMatchedListener = {
            viewModel.onTileMatched()
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            val star = if (MahjongStages.isBossStage(engine.currentRound)) " ★" else ""
            binding.tvStageBadge.text =
                "Stage ${engine.currentRound}$star • ${engine.difficulty.label} • ${engine.tiles.size} Kartu"
            binding.tvRemainingTiles.text = engine.getRemainingTilesCount().toString()
            binding.tvAvailablePairs.text = engine.findAvailablePairs().size.toString()
            binding.btnUndo.isEnabled = engine.canUndo()
            binding.btnUndo.alpha = if (engine.canUndo()) 1f else 0.45f
            binding.boardView.engine = engine
        }

        viewModel.gameWonEvent.observe(viewLifecycleOwner) { isWon ->
            if (isWon == true) {
                viewLifecycleOwner.lifecycleScope.launch {
                    delay(320L)
                    if (isAdded && viewModel.engine.isWon) showVictoryDialog()
                }
            }
        }
    }

    private fun showVictoryDialog() {
        if (!isAdded || isStateSaved) return
        activeVictoryDialog?.dismiss()

        val stageNum = viewModel.engine.currentRound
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
            "Meja Mahjong (${viewModel.engine.tiles.size} kartu) bersih sempurna!\n\nStreak harianmu bertambah!"

        btnPrimary.text = if (stageNum < MahjongStages.TOTAL_STAGES) "STAGE BERIKUTNYA" else "MAIN LAGI STAGE 1"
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

        fun newInstance(stage: Int = 1, continueExisting: Boolean = false): MahjongGameFragment =
            MahjongGameFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_STAGE, stage)
                    putBoolean(ARG_CONTINUE, continueExisting)
                }
            }
    }
}
