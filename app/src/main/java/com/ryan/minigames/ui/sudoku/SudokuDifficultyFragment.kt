package com.ryan.minigames.ui.sudoku

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentSudokuDifficultyBinding
import com.ryan.minigames.game.sudoku.SudokuDifficulty

class SudokuDifficultyFragment : Fragment() {

    private var _binding: FragmentSudokuDifficultyBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSudokuDifficultyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnDiffEasy.setOnClickListener {
            launchClassic(SudokuDifficulty.EASY)
        }
        binding.btnDiffMedium.setOnClickListener {
            launchClassic(SudokuDifficulty.MEDIUM)
        }
        binding.btnDiffHard.setOnClickListener {
            launchClassic(SudokuDifficulty.HARD)
        }
        binding.btnDiffExpert.setOnClickListener {
            launchClassic(SudokuDifficulty.EXPERT)
        }
        binding.btnDiffMaster.setOnClickListener {
            launchClassic(SudokuDifficulty.MASTER)
        }
        binding.btnDiffExtreme.setOnClickListener {
            launchClassic(SudokuDifficulty.EXTREME)
        }
    }

    private fun launchClassic(difficulty: SudokuDifficulty) {
        parentFragmentManager.popBackStack()
        parentFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            .replace(
                R.id.nav_host_fragment,
                SudokuGameFragment.newInstance(difficulty.name, continueExisting = false)
            )
            .addToBackStack(null)
            .commit()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
