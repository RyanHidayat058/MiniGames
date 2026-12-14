package com.ryan.minigames.ui.beadsort

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.ryan.minigames.R
import com.ryan.minigames.game.beadsort.BeadSortStages

class BeadSortStageAdapter(
    private var highestUnlocked: Int = 1,
    private var completedStages: Set<Int> = emptySet(),
    private val onStageClicked: (Int) -> Unit
) : RecyclerView.Adapter<BeadSortStageAdapter.StageViewHolder>() {

    fun updateProgress(unlocked: Int, completed: Set<Int>) {
        highestUnlocked = unlocked
        completedStages = completed
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = BeadSortStages.TOTAL_STAGES

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StageViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_bead_sort_stage, parent, false)
        return StageViewHolder(view)
    }

    override fun onBindViewHolder(holder: StageViewHolder, position: Int) {
        val stageNum = position + 1 // 1-based index (1 to 100)
        holder.bind(stageNum, highestUnlocked, completedStages, onStageClicked)
    }

    class StageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val container: View = itemView.findViewById(R.id.card_stage_container)
        private val ivBoss: ImageView = itemView.findViewById(R.id.iv_stage_boss)
        private val tvNumber: TextView = itemView.findViewById(R.id.tv_stage_number)
        private val tvStatus: TextView = itemView.findViewById(R.id.tv_stage_status)

        fun bind(
            stageNum: Int,
            highestUnlocked: Int,
            completedStages: Set<Int>,
            onStageClicked: (Int) -> Unit
        ) {
            val isBoss = stageNum % 10 == 0
            ivBoss.visibility = if (isBoss) View.VISIBLE else View.GONE
            tvNumber.text = stageNum.toString()
            val isCompleted = completedStages.contains(stageNum)
            val isUnlocked = stageNum <= highestUnlocked || isCompleted

            when {
                isCompleted -> {
                    container.setBackgroundResource(R.drawable.bg_bead_stage_card)
                    tvStatus.text = "SELESAI ✓"
                    tvNumber.alpha = 1f
                    ivBoss.alpha = 1f
                    tvStatus.alpha = 1f
                }
                isUnlocked -> {
                    container.setBackgroundResource(R.drawable.bg_bead_stage_card_active)
                    tvStatus.text = "MAIN"
                    tvNumber.alpha = 1f
                    ivBoss.alpha = 1f
                    tvStatus.alpha = 1f
                }
                else -> {
                    container.setBackgroundResource(R.drawable.bg_bead_stage_card_locked)
                    tvStatus.text = "\uD83D\uDD12 KUNCI"
                    tvNumber.alpha = 0.5f
                    ivBoss.alpha = 0.55f
                    tvStatus.alpha = 0.6f
                }
            }

            itemView.setOnClickListener {
                if (isUnlocked) {
                    onStageClicked(stageNum)
                } else {
                    Toast.makeText(
                        itemView.context,
                        "Stage $stageNum masih terkunci! Selesaikan stage sebelumnya.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
}
