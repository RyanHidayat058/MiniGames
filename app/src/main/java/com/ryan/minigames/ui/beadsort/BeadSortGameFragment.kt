package com.ryan.minigames.ui.beadsort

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
import com.ryan.minigames.databinding.FragmentBeadSortGameBinding
import com.ryan.minigames.ui.ViewModelFactory
import com.ryan.minigames.ui.common.GameGuideHelper

class BeadSortGameFragment : Fragment() {

    private var _binding: FragmentBeadSortGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BeadSortViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeVictoryDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBeadSortGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val targetStage = arguments?.getInt(ARG_STAGE, 1) ?: 1
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, true) ?: true
        val showcaseCompleted = arguments?.getBoolean(ARG_SHOWCASE, false) ?: false

        if (savedInstanceState == null) {
            viewModel.initGame(
                requestedStage = targetStage,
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
        // Keluar button: save progress and go back
        binding.btnBack.setOnClickListener {
            viewModel.saveCurrentState()
            parentFragmentManager.popBackStack()
        }

        // Buku Panduan button ONLY
        binding.btnGuide.setOnClickListener {
            GameGuideHelper.showGuideDialog(
                requireContext(),
                GameGuideHelper.GameType.BEAD_SORT
            )
        }

        binding.btnRetryStage.setOnClickListener {
            viewModel.retryCurrentStageRandom()
            binding.boardView.engine = viewModel.engine
        }

        binding.btnResetZoom.setOnClickListener {
            binding.boardView.resetZoom(notify = true)
        }

        binding.boardView.onZoomChangedListener = { scale ->
            binding.btnResetZoom.visibility = if (scale > 1.05f) View.VISIBLE else View.GONE
        }

        binding.boardView.onMoveListener = {
            viewModel.onMoveMade()
        }

        binding.boardView.onVictoryListener = {
            val moves = viewModel.engine.movesCount
            showVictoryDialog(moves)
        }

        binding.boardView.onDeadlockListener = {
            showDeadlockDialog()
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.tvStageBadge.text = "Stage ${engine.stageNumber} • ${engine.stage.title}"
            if (engine.isShowcaseMode) {
                binding.tvMoves.text = "SELESAI ✓"
                binding.pbStageProgress.progress = 100
                binding.tvProgressPercent.text = "100%"
                binding.btnRetryStage.visibility = View.VISIBLE
            } else {
                binding.tvMoves.text = "${engine.movesCount} Langkah"
                binding.pbStageProgress.progress = engine.progressPercent
                binding.tvProgressPercent.text = "${engine.progressPercent}%"
                binding.btnRetryStage.visibility = View.GONE
            }
            if (binding.boardView.engine !== engine) {
                binding.boardView.engine = engine
            }
        }
    }

    private fun showDeadlockDialog() {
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

        tvTitle.text = "WADAH PENUH!"
        tvTitle.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_primary))
        tvMessage.text = "Wadah 18 slot sudah penuh dan tidak ada warna yang bisa dipindahkan ke papan.\n\nUlangi stage ini untuk menyusun ulang langkahmu!"

        btnPrimary.text = "ULANGI STAGE"
        btnSecondary.text = "PILIH STAGE"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            viewModel.selectStage(viewModel.engine.stageNumber, startFresh = true)
            binding.boardView.engine = viewModel.engine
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
                .replace(R.id.nav_host_fragment, BeadSortStageSelectFragment.newInstance())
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
        tvTitle.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_primary))
        tvMessage.text = "Luar biasa! Seluruh manik telah tersusun sempurna sesuai pola!\n\nLangkah: $moves\nStreak harianmu bertambah!"

        btnPrimary.text = "STAGE BERIKUTNYA"
        btnSecondary.text = "PILIH STAGE"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            viewModel.nextStage()
            binding.boardView.engine = viewModel.engine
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
                .replace(R.id.nav_host_fragment, BeadSortStageSelectFragment.newInstance())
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
        private const val ARG_STAGE = "arg_stage"
        private const val ARG_CONTINUE = "arg_continue"
        private const val ARG_SHOWCASE = "arg_showcase"

        fun newInstance(
            stage: Int = 1,
            continueExisting: Boolean = true,
            showcaseCompleted: Boolean = false
        ): BeadSortGameFragment =
            BeadSortGameFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_STAGE, stage)
                    putBoolean(ARG_CONTINUE, continueExisting)
                    putBoolean(ARG_SHOWCASE, showcaseCompleted)
                }
            }
    }
}
