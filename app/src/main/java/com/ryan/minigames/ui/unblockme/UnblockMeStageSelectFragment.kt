package com.ryan.minigames.ui.unblockme

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentBeadSortStageSelectBinding
import com.ryan.minigames.game.unblockme.UnblockMeEngine
import com.ryan.minigames.ui.common.GameGuideHelper
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class UnblockMeStageSelectFragment : Fragment() {

    private var _binding: FragmentBeadSortStageSelectBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: StageAdapter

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

        binding.tvStageSelectTitle.text = "UNBLOCK ME"
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnGuide.setOnClickListener {
            GameGuideHelper.showGuideDialog(requireContext(), GameGuideHelper.GameType.UNBLOCK_ME)
        }

        adapter = StageAdapter { stageNum ->
            parentFragmentManager.beginTransaction()
                .setCustomAnimations(
                    android.R.anim.fade_in,
                    android.R.anim.fade_out,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
                .replace(R.id.nav_host_fragment, UnblockMeGameFragment.newInstance(stageNum))
                .addToBackStack("unblock_me_game")
                .commit()
        }

        val spanCount = if (resources.configuration.smallestScreenWidthDp >= 600) 6 else 4
        binding.rvStages.layoutManager = GridLayoutManager(requireContext(), spanCount)
        binding.rvStages.adapter = adapter

        val prefs = (requireActivity().application as MiniGamesApplication).preferences
        viewLifecycleOwner.lifecycleScope.launch {
            combine(
                prefs.unblockMeHighestUnlocked,
                prefs.unblockMeCompletedStages
            ) { highest, completed -> highest to completed }
                .collect { (highest, completed) ->
                    adapter.updateState(highest, completed)
                    binding.tvStageSummary.text =
                        "Selesai: ${completed.size} / ${UnblockMeEngine.TOTAL_STAGES} Stage • Terbuka: $highest"
                }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class StageAdapter(
        private val onStageClicked: (Int) -> Unit
    ) : RecyclerView.Adapter<StageAdapter.VH>() {

        private var highestUnlocked = 1
        private var completedStages: Set<Int> = emptySet()

        fun updateState(highest: Int, completed: Set<Int>) {
            highestUnlocked = highest
            completedStages = completed
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = UnblockMeEngine.TOTAL_STAGES

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_bead_sort_stage, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val stage = position + 1
            val isBoss = stage % 10 == 0
            val isCompleted = stage in completedStages
            val isUnlocked = stage <= highestUnlocked || isCompleted

            holder.ivBoss.visibility = if (isBoss) View.VISIBLE else View.GONE
            holder.tvNumber.text = stage.toString()

            when {
                isCompleted -> {
                    holder.container.setBackgroundResource(R.drawable.bg_bead_stage_card)
                    holder.tvStatus.text = "SELESAI ✓"
                    holder.tvNumber.alpha = 1f
                    holder.ivBoss.alpha = 1f
                    holder.tvStatus.alpha = 1f
                }
                isUnlocked -> {
                    holder.container.setBackgroundResource(R.drawable.bg_bead_stage_card_active)
                    holder.tvStatus.text = "MAIN"
                    holder.tvNumber.alpha = 1f
                    holder.ivBoss.alpha = 1f
                    holder.tvStatus.alpha = 1f
                }
                else -> {
                    holder.container.setBackgroundResource(R.drawable.bg_bead_stage_card_locked)
                    holder.tvStatus.text = "\uD83D\uDD12 KUNCI"
                    holder.tvNumber.alpha = 0.5f
                    holder.ivBoss.alpha = 0.55f
                    holder.tvStatus.alpha = 0.6f
                }
            }

            holder.itemView.setOnClickListener {
                if (isUnlocked) {
                    onStageClicked(stage)
                } else {
                    Toast.makeText(
                        holder.itemView.context,
                        "Stage $stage masih terkunci! Selesaikan stage sebelumnya.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val container: View = itemView.findViewById(R.id.card_stage_container)
            val ivBoss: ImageView = itemView.findViewById(R.id.iv_stage_boss)
            val tvNumber: TextView = itemView.findViewById(R.id.tv_stage_number)
            val tvStatus: TextView = itemView.findViewById(R.id.tv_stage_status)
        }
    }

    companion object {
        fun newInstance() = UnblockMeStageSelectFragment()
    }
}
