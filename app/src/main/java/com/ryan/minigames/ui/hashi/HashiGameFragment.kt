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
import com.ryan.minigames.game.hashi.HashiDifficulty
import com.ryan.minigames.ui.ViewModelFactory

class HashiGameFragment : Fragment() {

    private var _binding: FragmentHashiGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HashiViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeVictoryDialog: Dialog? = null
    private var activeDiffDialog: Dialog? = null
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

        val diffName = arguments?.getString(ARG_DIFFICULTY) ?: "MEDIUM"
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, true) ?: true
        val diff = try {
            HashiDifficulty.valueOf(diffName)
        } catch (e: Exception) {
            HashiDifficulty.MEDIUM
        }
        viewModel.initializeGame(diff, continueExisting)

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
            parentFragmentManager.popBackStack()
        }

        binding.btnDifficulty.setOnClickListener {
            showDifficultyDialog()
        }

        binding.btnUndo.setOnClickListener {
            viewModel.undo()
        }

        binding.btnReset.setOnClickListener {
            viewModel.restart()
            android.widget.Toast.makeText(
                requireContext(),
                "Jembatan direset! Garis telah diputus.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.HASHI
            )
        }

        binding.boardView.onBridgeToggledListener = {
            viewModel.onBridgeToggled()
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.tvDifficultyBadge.text = "Tingkat: ${engine.difficulty.displayName} • ${engine.level.rows}x${engine.level.cols} ▾"

            val satisfied = engine.level.islands.count { engine.getConnectedBridgesCount(it.id) == it.requiredBridges }
            binding.tvIslandsStatus.text = "$satisfied/${engine.level.islands.size} Pulau Terpenuhi"

            binding.btnUndo.isEnabled = engine.canUndo()
            binding.boardView.engine = engine
        }

        viewModel.gameWonEvent.observe(viewLifecycleOwner) { isWon ->
            if (isWon == true) {
                showVictoryDialog()
            }
        }
    }

    private fun showDifficultyDialog() {
        if (!isAdded) return
        activeDiffDialog?.dismiss()

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_hashi_difficulty)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val btnEasy = dialog.findViewById<MaterialButton>(R.id.btn_hashi_diff_easy)
        val btnMedium = dialog.findViewById<MaterialButton>(R.id.btn_hashi_diff_medium)
        val btnHard = dialog.findViewById<MaterialButton>(R.id.btn_hashi_diff_hard)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_hashi_diff)

        btnEasy.setOnClickListener {
            dialog.dismiss()
            activeDiffDialog = null
            viewModel.selectDifficulty(HashiDifficulty.EASY)
        }

        btnMedium.setOnClickListener {
            dialog.dismiss()
            activeDiffDialog = null
            viewModel.selectDifficulty(HashiDifficulty.MEDIUM)
        }

        btnHard.setOnClickListener {
            dialog.dismiss()
            activeDiffDialog = null
            viewModel.selectDifficulty(HashiDifficulty.HARD)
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

    private fun showVictoryDialog() {
        if (!isAdded || isStateSaved) return
        activeVictoryDialog?.dismiss()

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_hashi_victory)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_hashi_victory_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_hashi_victory_message)
        val btnContinue = dialog.findViewById<MaterialButton>(R.id.btn_hashi_victory_continue)
        val btnChangeDiff = dialog.findViewById<MaterialButton>(R.id.btn_hashi_victory_change_diff)
        val btnDashboard = dialog.findViewById<MaterialButton>(R.id.btn_hashi_victory_dashboard)

        tvTitle.text = "SEMUA JEMBATAN TERHUBUNG!"
        tvMessage.text = "Hebat! Semua pulau pada tingkat ${viewModel.engine.difficulty.displayName} berhasil terhubung sempurna sesuai jumlah jembatannya!\n\nStreak harianmu tetap terjaga!"

        // 1. Lanjut Main: round berikutnya dengan tingkat kesulitan sama
        btnContinue.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            viewModel.nextBoard()
        }

        // 2. Pilih Tingkat: ganti tingkat kesulitan
        btnChangeDiff.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            showDifficultyDialog()
        }

        // 3. Ke Dashboard: keluar ke halaman utama
        btnDashboard.setOnClickListener {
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
        activeDiffDialog?.dismiss()
        activeDiffDialog = null
        _binding = null
    }

    companion object {
        private const val ARG_DIFFICULTY = "arg_difficulty"
        private const val ARG_CONTINUE = "arg_continue"

        fun newInstance(difficulty: String? = null, continueExisting: Boolean = true): HashiGameFragment =
            HashiGameFragment().apply {
                arguments = Bundle().apply {
                    difficulty?.let { putString(ARG_DIFFICULTY, it) }
                    putBoolean(ARG_CONTINUE, continueExisting)
                }
            }
    }
}
