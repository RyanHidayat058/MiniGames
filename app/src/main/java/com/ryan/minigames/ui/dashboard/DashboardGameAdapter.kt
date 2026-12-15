package com.ryan.minigames.ui.dashboard

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ryan.minigames.R

data class DashboardGameItem(
    val id: String,
    val title: String,
    val bannerResId: Int,
    val isMultiplayer: Boolean = false,
    val isPlayable: Boolean = true,
    val hasActiveGame: Boolean = false,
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
        private val ivGameBanner: ImageView = itemView.findViewById(R.id.iv_game_banner)
        private val tvGameTitle: TextView = itemView.findViewById(R.id.tv_game_title)
        private val tvGameBadge: TextView = itemView.findViewById(R.id.tv_game_badge)

        fun bind(item: DashboardGameItem) {
            val ctx = itemView.context
            tvGameTitle.text = item.title
            ivGameBanner.setImageResource(item.bannerResId)

            when {
                item.hasActiveGame -> {
                    tvGameBadge.visibility = View.VISIBLE
                    tvGameBadge.text = "LANJUT"
                    tvGameBadge.backgroundTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(ctx, R.color.accent_forest)
                    )
                    tvGameBadge.setTextColor(ContextCompat.getColor(ctx, R.color.surface))
                }
                item.isMultiplayer -> {
                    tvGameBadge.visibility = View.VISIBLE
                    tvGameBadge.text = "ONLINE"
                    tvGameBadge.backgroundTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(ctx, R.color.accent_terracotta)
                    )
                    tvGameBadge.setTextColor(ContextCompat.getColor(ctx, R.color.surface))
                }
                else -> {
                    tvGameBadge.visibility = View.GONE
                }
            }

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
                oldItem.bannerResId == newItem.bannerResId &&
                oldItem.isMultiplayer == newItem.isMultiplayer &&
                oldItem.hasActiveGame == newItem.hasActiveGame &&
                oldItem.isPlayable == newItem.isPlayable
    }
}
