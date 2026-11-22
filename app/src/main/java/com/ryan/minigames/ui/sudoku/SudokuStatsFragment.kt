package com.ryan.minigames.ui.sudoku

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.databinding.FragmentSudokuStatsBinding
import com.ryan.minigames.game.sudoku.SudokuDifficulty
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SudokuStatsFragment : Fragment() {

    private var _binding: FragmentSudokuStatsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSudokuStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val repo = (requireActivity().application as MiniGamesApplication).sudokuRepository

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val total = repo.totalGamesCount.first()
            val wins = repo.winsCount.first()

            binding.tvSudokuPlayed.text = total.toString()
            binding.tvSudokuWon.text = wins.toString()
            val winPct = if (total > 0) (wins * 100) / total else 0
            binding.tvSudokuWinRate.text = "$winPct%"

            // Best times by difficulty
            loadBestTime(SudokuDifficulty.EASY.name, binding.tvBestEasy)
            loadBestTime(SudokuDifficulty.MEDIUM.name, binding.tvBestMedium)
            loadBestTime(SudokuDifficulty.HARD.name, binding.tvBestHard)
            loadBestTime(SudokuDifficulty.EXPERT.name, binding.tvBestExpert)
            loadBestTime(SudokuDifficulty.MASTER.name, binding.tvBestMaster)
            loadBestTime(SudokuDifficulty.EXTREME.name, binding.tvBestExtreme)
        }
    }

    private fun loadBestTime(difficulty: String, textView: TextView) {
        val repo = (requireActivity().application as MiniGamesApplication).sudokuRepository
        viewLifecycleOwner.lifecycleScope.launch {
            val bestSecs = repo.getBestTimeForDifficulty(difficulty).first()
            if (bestSecs != null) {
                val mins = bestSecs / 60
                val secs = bestSecs % 60
                textView.text = String.format("%02d:%02d", mins, secs)
            } else {
                textView.text = "--:--"
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
