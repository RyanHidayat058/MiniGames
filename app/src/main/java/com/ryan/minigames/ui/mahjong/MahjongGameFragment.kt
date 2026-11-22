package com.ryan.minigames.ui.mahjong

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
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentMahjongGameBinding
import com.ryan.minigames.ui.ViewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MahjongGameFragment : Fragment() {

    private var _binding: FragmentMahjongGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MahjongViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeVictoryDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMahjongGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupButtons()
        observeViewModel()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveCurrentState()
    }

    private fun setupButtons() {
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnShuffle.setOnClickListener {
            viewModel.shuffle()
        }

        binding.btnHint.setOnClickListener {
            viewModel.showHint()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.MAHJONG
            )
        }

        binding.boardView.onTileMatchedListener = {
            viewModel.onTileMatched()
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.tvRemainingTiles.text = engine.getRemainingTilesCount().toString()

            val pairs = engine.findAvailablePairs().size
            binding.tvAvailablePairs.text = pairs.toString()

            binding.boardView.engine = engine
        }

        viewModel.gameWonEvent.observe(viewLifecycleOwner) { isWon ->
            if (isWon == true) {
                viewLifecycleOwner.lifecycleScope.launch {
                    delay(320L)
                    if (viewModel.engine.isWon) showVictoryDialog()
                }
            }
        }
    }

    private fun showVictoryDialog() {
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

        tvTitle.text = "MEJA MAHJONG BERSIH!"
        tvTitle.setTextColor(Color.parseColor("#000000"))
        tvMessage.text = "Hebat! Semua pasangan batu Mahjong berhasil dicocokkan dan meja kini bersih!\n\nStreak harianmu tetap terjaga!"

        btnPrimary.text = "MAIN LAGI"
        btnSecondary.text = "DASHBOARD"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            viewModel.nextRound()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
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
        _binding = null
    }
}
