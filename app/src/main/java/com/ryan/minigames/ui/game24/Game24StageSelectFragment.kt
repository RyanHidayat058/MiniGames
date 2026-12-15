package com.ryan.minigames.ui.game24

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
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.databinding.FragmentBeadSortStageSelectBinding
import com.ryan.minigames.game.game24.Game24Stages
import com.ryan.minigames.ui.common.arcadeGuide
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class Game24StageSelectFragment : Fragment() {

    private var _binding: FragmentBeadSortStageSelectBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: Game24StageAdapter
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
        binding.tvStageSelectTitle.text = "GAME 24"
        binding.tvStageInfoBanner.text =
            "Susun 4 kartu angka & 3 kalibataku agar hasilnya = 24! Kelipatan 10 (★) adalah Stage Sulit."

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            showGuideDialog()
        }

        adapter = Game24StageAdapter { selectedStage ->
            val isCompleted = selectedStage in completedStages
            if (isCompleted) {
                openStage(selectedStage, continueExisting = false, showcaseCompleted = true)
            } else {
                val prefs = (requireActivity().application as MiniGamesApplication).preferences
                viewLifecycleOwner.lifecycleScope.launch {
                    val savedJson = prefs.game24SavedState.firstOrNull()
                    val savedStageNum = if (!savedJson.isNullOrEmpty()) {
                        Regex("\"stage\":\\s*(\\d+)").find(savedJson)?.groupValues?.get(1)?.toIntOrNull()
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
            val unlocked = prefs.game24HighestUnlocked.first()
            val completed = prefs.game24CompletedStages.first()
            completedStages = completed

            adapter.updateProgress(unlocked, completed)
            binding.tvStageSummary.text =
                "Selesai: ${completed.size} / ${Game24Stages.TOTAL_STAGES} Stage • Terbuka: $unlocked"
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
                Game24Fragment.newInstance(stage, continueExisting, showcaseCompleted)
            )
            .addToBackStack("game24_game")
            .commit()
    }

    private fun showResumeOrRestartDialog(stage: Int) {
        if (!isAdded || isStateSaved) return
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "STAGE $stage TERSIMPAN"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = "Kamu memiliki progres di Stage $stage. Ingin melanjutkan atau mulai ulang dari awal?"
        btnPrimary.text = "LANJUTKAN"
        btnSecondary.text = "ULANG BARU"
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
        val width = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (300 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showGuideDialog() {
        if (!isAdded || isStateSaved) return
        val guide = arcadeGuide(TrackedGame.GAME_24)
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "PANDUAN GAME 24"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = buildString {
            append(guide.goal)
            append("\n\n")
            guide.steps.forEachIndexed { idx, step ->
                append("${idx + 1}. $step")
                if (idx < guide.steps.lastIndex) append("\n\n")
            }
        }
        btnPrimary.text = "MENGERTI"
        btnSecondary.visibility = View.GONE
        btnPrimary.setOnClickListener { dialog.dismiss() }

        dialog.show()
        val width = (resources.displayMetrics.widthPixels * 0.90).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (430 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance(): Game24StageSelectFragment = Game24StageSelectFragment()
    }
}
