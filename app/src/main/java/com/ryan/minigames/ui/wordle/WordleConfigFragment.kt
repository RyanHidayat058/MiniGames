package com.ryan.minigames.ui.wordle

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentWordleConfigBinding
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WordleConfigFragment : Fragment() {

    private var _binding: FragmentWordleConfigBinding? = null
    private val binding get() = _binding!!

    private var selectedLang: String = "id"
    private var selectedLength: Int = 5

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWordleConfigBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = (requireActivity().application as MiniGamesApplication).preferences

        // Load saved preferences
        viewLifecycleOwner.lifecycleScope.launch {
            selectedLang = prefs.wordleLanguage.first()
            selectedLength = prefs.wordleWordLength.first()
            updateLanguageUI()
            updateLengthUI()
        }

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        // Language selection
        binding.btnLangId.setOnClickListener {
            selectedLang = "id"
            updateLanguageUI()
        }
        binding.btnLangEn.setOnClickListener {
            selectedLang = "en"
            updateLanguageUI()
        }

        // Length selection
        binding.btnLen4.setOnClickListener {
            selectedLength = 4
            updateLengthUI()
        }
        binding.btnLen5.setOnClickListener {
            selectedLength = 5
            updateLengthUI()
        }
        binding.btnLen6.setOnClickListener {
            selectedLength = 6
            updateLengthUI()
        }

        binding.btnStartGame.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                prefs.saveWordleConfig(selectedLang, selectedLength)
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
                        WordleGameFragment.newInstance(selectedLang, selectedLength, continueExisting = false)
                    )
                    .addToBackStack(null)
                    .commit()
            }
        }
    }

    private fun updateLanguageUI() {
        val selectedBg = ContextCompat.getDrawable(requireContext(), R.drawable.bg_segment_selected)
        val selectedColor = ContextCompat.getColor(requireContext(), R.color.text_primary)
        val unselectedColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)

        if (selectedLang == "id") {
            binding.btnLangId.background = selectedBg
            binding.btnLangId.setTextColor(selectedColor)
            binding.btnLangEn.background = null
            binding.btnLangEn.setTextColor(unselectedColor)
        } else {
            binding.btnLangEn.background = selectedBg
            binding.btnLangEn.setTextColor(selectedColor)
            binding.btnLangId.background = null
            binding.btnLangId.setTextColor(unselectedColor)
        }
    }

    private fun updateLengthUI() {
        val selectedBg = ContextCompat.getDrawable(requireContext(), R.drawable.bg_segment_selected)
        val selectedColor = ContextCompat.getColor(requireContext(), R.color.text_primary)
        val unselectedColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)

        binding.btnLen4.background = if (selectedLength == 4) selectedBg else null
        binding.btnLen4.setTextColor(if (selectedLength == 4) selectedColor else unselectedColor)

        binding.btnLen5.background = if (selectedLength == 5) selectedBg else null
        binding.btnLen5.setTextColor(if (selectedLength == 5) selectedColor else unselectedColor)

        binding.btnLen6.background = if (selectedLength == 6) selectedBg else null
        binding.btnLen6.setTextColor(if (selectedLength == 6) selectedColor else unselectedColor)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
