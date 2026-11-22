package com.ryan.minigames.ui.dashboard

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.ryan.minigames.R

data class DashboardGameItem(
    val id: String,
    val title: String,
    val iconResId: Int,
    val accentColor: Int,
    val isPlayable: Boolean = true,
    val hasActiveGame: Boolean = false,
    val badgeText: String = "PLAY",
    val onPlayClick: () -> Unit,
    val onStatsClick: (() -> Unit)? = null
)

class DashboardGameAdapter : ListAdapter<DashboardGameItem, DashboardGameAdapter.GameViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GameViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_dashboard_game, parent, false)
        return GameViewHolder(view)
    }

    override fun onBindViewHolder(holder: GameViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class GameViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val rootCard: View = itemView.findViewById(R.id.card_game_root)
        private val iconContainer: MaterialCardView = itemView.findViewById(R.id.icon_container)
        private val ivGameIcon: ImageView = itemView.findViewById(R.id.iv_game_icon)
        private val tvGameTitle: TextView = itemView.findViewById(R.id.tv_game_title)
        private val tvGameBadge: TextView = itemView.findViewById(R.id.tv_game_badge)

        fun bind(item: DashboardGameItem) {
            val hasCustomIcon = item.id in listOf(
                "block_blast",
                "block_puzzle",
                "flow_free",
                "hashi",
                "killer_sudoku"
            )

            tvGameTitle.text = item.title
            ivGameIcon.setImageResource(item.iconResId)

            if (hasCustomIcon) {
                // Direct full custom icon without any outer background color or border
                iconContainer.setCardBackgroundColor(Color.TRANSPARENT)
                iconContainer.strokeWidth = 0
                ivGameIcon.setPadding(0, 0, 0, 0)
                ivGameIcon.scaleType = ImageView.ScaleType.FIT_CENTER
            } else {
                // Fallback for placeholder vector icons until rest are provided
                iconContainer.setCardBackgroundColor(item.accentColor)
                iconContainer.strokeWidth = (1.5f * itemView.resources.displayMetrics.density).toInt()
                iconContainer.strokeColor = Color.BLACK
                val pad = (8 * itemView.resources.displayMetrics.density).toInt()
                ivGameIcon.setPadding(pad, pad, pad, pad)
                ivGameIcon.scaleType = ImageView.ScaleType.FIT_CENTER
            }

            // Status Badge UI
            tvGameBadge.text = item.badgeText
            when {
                item.hasActiveGame -> {
                    // Bright Warning / Amber Resume Badge
                    tvGameBadge.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#B9E4E8"))
                    tvGameBadge.setTextColor(Color.BLACK)
                }
                item.isPlayable -> {
                    // Accent Play Badge
                    tvGameBadge.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#B9E4E8"))
                    tvGameBadge.setTextColor(Color.BLACK)
                }
                else -> {
                    // Gray Coming Soon Badge
                    tvGameBadge.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFFFFF"))
                    tvGameBadge.setTextColor(Color.parseColor("#000000"))
                }
            }

            // Card Click
            rootCard.setOnClickListener {
                item.onPlayClick.invoke()
            }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<DashboardGameItem>() {
        override fun areItemsTheSame(oldItem: DashboardGameItem, newItem: DashboardGameItem): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: DashboardGameItem, newItem: DashboardGameItem): Boolean =
            oldItem.title == newItem.title &&
            oldItem.hasActiveGame == newItem.hasActiveGame &&
            oldItem.badgeText == newItem.badgeText &&
            oldItem.isPlayable == newItem.isPlayable
    }
}

