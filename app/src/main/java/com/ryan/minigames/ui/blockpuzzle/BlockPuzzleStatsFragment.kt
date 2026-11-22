package com.ryan.minigames.ui.blockpuzzle

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.entity.BlockPuzzleGameEntity
import com.ryan.minigames.databinding.FragmentBlockPuzzleStatsBinding
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BlockPuzzleStatsFragment : Fragment() {

    private var _binding: FragmentBlockPuzzleStatsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBlockPuzzleStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val repo = (requireActivity().application as MiniGamesApplication).blockPuzzleRepository

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.rvBpHistory.layoutManager = LinearLayoutManager(requireContext())

        viewLifecycleOwner.lifecycleScope.launch {
            val best = repo.bestScore.first() ?: 0
            val completedList = repo.completedGames.first()

            binding.tvBpBestScore.text = best.toString()
            binding.tvBpTotalGames.text = completedList.size.toString()

            binding.rvBpHistory.adapter = HistoryAdapter(completedList)
        }
    }

    class HistoryAdapter(private val items: List<BlockPuzzleGameEntity>) :
        RecyclerView.Adapter<HistoryAdapter.ViewHolder>() {

        class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val tvScore: TextView = v.findViewById(R.id.tv_item_score)
            val tvDetails: TextView = v.findViewById(R.id.tv_item_details)
            val tvTime: TextView = v.findViewById(R.id.tv_item_time)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_bp_history, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.tvScore.text = "Score: ${item.score}"
            holder.tvDetails.text = "Lines: ${item.linesCleared} • Lv. ${item.level}"
            val mins = item.elapsedTimeSeconds / 60
            val secs = item.elapsedTimeSeconds % 60
            holder.tvTime.text = String.format("%02d:%02d", mins, secs)
        }

        override fun getItemCount(): Int = items.size
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
