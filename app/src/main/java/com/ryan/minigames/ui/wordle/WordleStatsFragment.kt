package com.ryan.minigames.ui.wordle

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.asLiveData
import androidx.lifecycle.lifecycleScope
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentWordleStatsBinding
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WordleStatsFragment : Fragment() {

    private var _binding: FragmentWordleStatsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWordleStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val repo = (requireActivity().application as MiniGamesApplication).wordleRepository

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val total = repo.totalGamesCount.first()
            val wins = repo.winsCount.first()
            val bestSecs = repo.bestTime.first()
            val completed = repo.completedGames.first()

            binding.tvStatPlayed.text = total.toString()
            val winPct = if (total > 0) (wins * 100) / total else 0
            binding.tvStatWinRate.text = "$winPct%"

            if (bestSecs != null) {
                val mins = bestSecs / 60
                val secs = bestSecs % 60
                binding.tvStatBestTime.text = String.format("%02d:%02d", mins, secs)
            } else {
                binding.tvStatBestTime.text = "--:--"
            }

            // Calculate guess distribution (1..6)
            val dist = IntArray(7)
            completed.filter { it.status == "WON" }.forEach { g ->
                val attempt = g.guesses.size.coerceIn(1, 6)
                dist[attempt]++
            }

            renderDistribution(dist)
        }
    }

    private fun renderDistribution(dist: IntArray) {
        binding.distributionContainer.removeAllViews()
        val maxVal = (1..6).maxOfOrNull { dist[it] } ?: 1
        val safeMax = if (maxVal > 0) maxVal else 1
        val density = resources.displayMetrics.density

        for (attempt in 1..6) {
            val count = dist[attempt]

            val row = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (26 * density).toInt()
                ).apply {
                    bottomMargin = (6 * density).toInt()
                }
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val label = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams((20 * density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
                text = attempt.toString()
                textColorHex(R.color.text_primary)
                textSize = 13f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            row.addView(label)

            val bar = ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal).apply {
                layoutParams = LinearLayout.LayoutParams(0, (16 * density).toInt(), 1f).apply {
                    marginStart = (8 * density).toInt()
                    marginEnd = (8 * density).toInt()
                }
                max = safeMax
                progress = count
                progressTintList = ContextCompat.getColorStateList(requireContext(), R.color.accent_wordle)
            }
            row.addView(bar)

            val valText = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams((32 * density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
                text = count.toString()
                textColorHex(R.color.text_secondary)
                textSize = 12f
                gravity = Gravity.END
            }
            row.addView(valText)

            binding.distributionContainer.addView(row)
        }
    }

    private fun TextView.textColorHex(colorRes: Int) {
        setTextColor(ContextCompat.getColor(context, colorRes))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
