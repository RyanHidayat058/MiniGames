package com.ryan.minigames.ui.snake

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.databinding.FragmentSnakeMenuBinding
import com.ryan.minigames.game.snake.SnakeStages
import com.ryan.minigames.ui.common.arcadeGuide
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SnakeMenuFragment : Fragment() {

    private var _binding: FragmentSnakeMenuBinding? = null
    private val binding get() = _binding!!

    // null = Step 1 (Tembus vs Nabrak), non-null = Step 2 (Stage vs Infinite)
    private var selectedWraps: Boolean? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSnakeMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener {
            if (selectedWraps != null) {
                selectedWraps = null
                renderStep()
            } else {
                parentFragmentManager.popBackStack()
            }
        }

        binding.btnGuide.setOnClickListener {
            showGuideDialog()
        }

        binding.btnOptionPrimary.setOnClickListener {
            val wraps = selectedWraps
            if (wraps == null) {
                selectedWraps = true
                renderStep()
            } else {
                parentFragmentManager.beginTransaction()
                    .setCustomAnimations(
                        android.R.anim.fade_in,
                        android.R.anim.fade_out,
                        android.R.anim.fade_in,
                        android.R.anim.fade_out
                    )
                    .replace(R.id.nav_host_fragment, SnakeStageSelectFragment.newInstance(wraps))
                    .addToBackStack("snake_stage_select")
                    .commit()
            }
        }

        binding.btnOptionSecondary.setOnClickListener {
            val wraps = selectedWraps
            if (wraps == null) {
                selectedWraps = false
                renderStep()
            } else {
                parentFragmentManager.beginTransaction()
                    .setCustomAnimations(
                        android.R.anim.fade_in,
                        android.R.anim.fade_out,
                        android.R.anim.fade_in,
                        android.R.anim.fade_out
                    )
                    .replace(R.id.nav_host_fragment, SnakeFragment.newInstanceInfinite(wraps))
                    .addToBackStack("snake_infinite")
                    .commit()
            }
        }

        renderStep()
    }

    private fun renderStep() {
        val wraps = selectedWraps
        val prefs = (requireActivity().application as MiniGamesApplication).preferences

        if (wraps == null) {
            binding.tvMenuTitle.text = "SNAKE"
            binding.tvMenuSubtitle.text = "Langkah 1 • Pilih aturan tembok"
            binding.btnOptionPrimary.text = "TEMBUS TEMBOK"
            binding.btnOptionPrimary.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#A7E9AF"))
            binding.btnOptionSecondary.text = "NABRAK TEMBOK"
            binding.btnOptionSecondary.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFD166"))
            viewLifecycleOwner.lifecycleScope.launch {
                val wrapDone = prefs.snakeCompletedStages(true).first().size
                val solidDone = prefs.snakeCompletedStages(false).first().size
                if (_binding != null && selectedWraps == null) {
                    binding.tvOptionProgress.text =
                        "Tembus: $wrapDone/${SnakeStages.TOTAL_STAGES} Stage  •  Nabrak: $solidDone/${SnakeStages.TOTAL_STAGES} Stage"
                }
            }
        } else {
            val modeName = if (wraps) "TEMBUS TEMBOK" else "NABRAK TEMBOK"
            binding.tvMenuTitle.text = "SNAKE"
            binding.tvMenuSubtitle.text = "Langkah 2 • $modeName"
            binding.btnOptionPrimary.text = "STAGE (1 - 100)"
            binding.btnOptionPrimary.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#97DDE9"))
            binding.btnOptionSecondary.text = "INFINITE"
            binding.btnOptionSecondary.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#F5B8C8"))
            viewLifecycleOwner.lifecycleScope.launch {
                val done = prefs.snakeCompletedStages(wraps).first().size
                val bestInf = prefs.snakeInfiniteBest(wraps).first()
                if (_binding != null && selectedWraps == wraps) {
                    binding.tvOptionProgress.text =
                        "Stage Selesai: $done/${SnakeStages.TOTAL_STAGES}  •  Rekor Infinite: $bestInf Buah"
                }
            }
        }
    }

    private fun showGuideDialog() {
        if (!isAdded || isStateSaved) return
        val guide = arcadeGuide(TrackedGame.SNAKE)
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "PANDUAN SNAKE"
        tvTitle.setTextColor(0xFF231E1A.toInt())
        tvMessage.text = buildString {
            append(guide.goal)
            append("\n\n")
            guide.steps.forEachIndexed { idx, step ->
                append("${idx + 1}. $step")
                if (idx < guide.steps.lastIndex) append("\n\n")
            }
            append("\n\n• Mode Stage: Hindari dinding, batu, dan kolam air.")
            append("\n• Mode Infinite: Makan buah hingga seluruh papan penuh oleh tubuh ular!")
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
        fun newInstance(): SnakeMenuFragment = SnakeMenuFragment()
    }
}
