package com.ryan.minigames.ui.marbleorbit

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
import com.ryan.minigames.game.marbleorbit.OrbitStages
import com.ryan.minigames.ui.common.arcadeGuide
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MarbleOrbitStageSelectFragment : Fragment() {

    private var _binding: FragmentBeadSortStageSelectBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: MarbleOrbitStageAdapter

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
        binding.tvStageSelectTitle.text = "MARBLE ORBIT"
        binding.tvStageInfoBanner.text =
            "Ledakkan semua planet sebelum terseret Black Hole! Stage x4–x9 punya 2 White Hole & kelipatan 10 (★) adalah Spiral Sulit."

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            showGuideDialog()
        }

        adapter = MarbleOrbitStageAdapter { selectedStage ->
            parentFragmentManager.beginTransaction()
                .setCustomAnimations(
                    android.R.anim.fade_in,
                    android.R.anim.fade_out,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
                .replace(
                    R.id.nav_host_fragment,
                    MarbleOrbitFragment.newInstance(selectedStage)
                )
                .addToBackStack("marble_orbit_game")
                .commit()
        }

        binding.rvStages.layoutManager = GridLayoutManager(requireContext(), 4)
        binding.rvStages.adapter = adapter
    }

    private fun loadProgress() {
        val prefs = (requireActivity().application as MiniGamesApplication).preferences
        viewLifecycleOwner.lifecycleScope.launch {
            val unlocked = prefs.marbleHighestUnlocked.first()
            val completed = prefs.marbleCompletedStages.first()
            adapter.updateProgress(unlocked, completed)
            binding.tvStageSummary.text =
                "Selesai: ${completed.size} / ${OrbitStages.TOTAL_STAGES} Stage • Terbuka: $unlocked"
        }
    }

    private fun showGuideDialog() {
        if (!isAdded || isStateSaved) return
        val guide = arcadeGuide(TrackedGame.MARBLE_ORBIT)
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "PANDUAN MARBLE ORBIT"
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
        fun newInstance(): MarbleOrbitStageSelectFragment = MarbleOrbitStageSelectFragment()
    }
}
