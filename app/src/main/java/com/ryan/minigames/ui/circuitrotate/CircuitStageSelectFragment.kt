package com.ryan.minigames.ui.circuitrotate

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentBeadSortStageSelectBinding
import com.ryan.minigames.game.circuitrotate.CircuitStages
import com.ryan.minigames.ui.common.GameGuideHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class CircuitStageSelectFragment : Fragment() {

    private var _binding: FragmentBeadSortStageSelectBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: CircuitStageAdapter
    private var completedStages: Set<Int> = emptySet()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBeadSortStageSelectBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
        loadProgress()
    }

    private fun setupUI() {
        binding.tvStageSelectTitle.text = "CIRCUIT ROTATE"
        binding.tvStageInfoBanner.text = "Stage 1–9 meningkat dari Mudah ke Menengah • Kelipatan 10 (★) adalah Stage Sulit!"

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            GameGuideHelper.showGuideDialog(requireContext(), GameGuideHelper.GameType.CIRCUIT_ROTATE)
        }

        adapter = CircuitStageAdapter { selectedStage ->
            val isCompleted = selectedStage in completedStages
            if (isCompleted) {
                openStage(selectedStage, continueExisting = false, showcaseCompleted = true)
            } else {
                val prefs = (requireActivity().application as MiniGamesApplication).preferences
                viewLifecycleOwner.lifecycleScope.launch {
                    val savedJson = prefs.circuitSavedState.firstOrNull()
                    val savedStageNum = if (!savedJson.isNullOrEmpty()) {
                        Regex("\"stageNumber\":\\s*(\\d+)").find(savedJson)?.groupValues?.get(1)?.toIntOrNull()
                    } else null

                    if (savedStageNum == selectedStage) {
                        showResumeOrRestartDialog(selectedStage)
                    } else {
                        openStage(selectedStage, continueExisting = false, showcaseCompleted = false)
                    }
                }
            }
        }

        binding.rvStages.layoutManager = GridLayoutManager(requireContext(), 4)
        binding.rvStages.adapter = adapter
    }

    private fun loadProgress() {
        val prefs = (requireActivity().application as MiniGamesApplication).preferences
        viewLifecycleOwner.lifecycleScope.launch {
            val unlocked = prefs.circuitHighestUnlocked.first()
            val completed = prefs.circuitCompletedStages.first()
            completedStages = completed

            adapter.updateProgress(unlocked, completed)
            binding.tvStageSummary.text = "Selesai: ${completed.size} / ${CircuitStages.TOTAL_STAGES} Stage • Terbuka: $unlocked"
        }
    }

    private fun openStage(stage: Int, continueExisting: Boolean, showcaseCompleted: Boolean) {
        parentFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            .replace(
                R.id.nav_host_fragment,
                CircuitRotateGameFragment.newInstance(
                    stage = stage,
                    continueExisting = continueExisting,
                    showcaseCompleted = showcaseCompleted
                )
            )
            .addToBackStack(null)
            .commit()
    }

    private fun showResumeOrRestartDialog(stage: Int) {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "Stage $stage Belum Selesai"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = "Kamu memiliki progress tersimpan di Stage $stage. Ingin melanjutkan atau mulai dari awal?"

        btnPrimary.text = "LANJUT STAGE"
        btnSecondary.text = "MULAI DARI 0"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            openStage(stage, continueExisting = true, showcaseCompleted = false)
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            openStage(stage, continueExisting = false, showcaseCompleted = false)
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance(): CircuitStageSelectFragment = CircuitStageSelectFragment()
    }
}
