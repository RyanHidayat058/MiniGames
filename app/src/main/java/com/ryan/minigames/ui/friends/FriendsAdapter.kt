package com.ryan.minigames.ui.friends

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ryan.minigames.data.repository.FriendProfile
import com.ryan.minigames.databinding.ItemFriendBinding

class FriendsAdapter(
    private val onPokeClicked: (FriendProfile) -> Unit,
    private val onChatClicked: (FriendProfile) -> Unit
) : ListAdapter<FriendProfile, FriendsAdapter.FriendViewHolder>(FriendDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FriendViewHolder {
        val binding = ItemFriendBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FriendViewHolder(binding, onPokeClicked, onChatClicked)
    }

    override fun onBindViewHolder(holder: FriendViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class FriendViewHolder(
        private val binding: ItemFriendBinding,
        private val onPokeClicked: (FriendProfile) -> Unit,
        private val onChatClicked: (FriendProfile) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: FriendProfile) {
            binding.tvFriendName.text = "@${item.username}"

            if (!item.avatarBase64.isNullOrEmpty()) {
                try {
                    val bytes = android.util.Base64.decode(item.avatarBase64, android.util.Base64.DEFAULT)
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        binding.ivFriendAvatar.setImageBitmap(bmp)
                        binding.ivFriendAvatar.visibility = android.view.View.VISIBLE
                        binding.tvAvatarInitial.visibility = android.view.View.GONE
                    } else {
                        binding.ivFriendAvatar.visibility = android.view.View.GONE
                        binding.tvAvatarInitial.visibility = android.view.View.VISIBLE
                        binding.tvAvatarInitial.text = item.username.take(1).uppercase()
                    }
                } catch (e: Exception) {
                    binding.ivFriendAvatar.visibility = android.view.View.GONE
                    binding.tvAvatarInitial.visibility = android.view.View.VISIBLE
                    binding.tvAvatarInitial.text = item.username.take(1).uppercase()
                }
            } else {
                binding.ivFriendAvatar.visibility = android.view.View.GONE
                binding.tvAvatarInitial.visibility = android.view.View.VISIBLE
                binding.tvAvatarInitial.text = item.username.take(1).uppercase()
            }

            if (item.isStreakActiveToday) {
                binding.tvFriendStreak.text = "${item.streakCount} Hari (Aktif)"
                binding.pillFriendStreak.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#B9E4E8"))
            } else {
                if (item.streakCount > 0) {
                    binding.tvFriendStreak.text = "${item.streakCount} Hari (Belum Main)"
                } else {
                    binding.tvFriendStreak.text = "0 Hari (Belum Main)"
                }
                binding.pillFriendStreak.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFFFFF"))
            }

            binding.btnPokeFriend.setOnClickListener {
                onPokeClicked(item)
            }

            binding.btnChatFriend.setOnClickListener {
                onChatClicked(item)
            }

            binding.root.setOnClickListener {
                onChatClicked(item)
            }
        }
    }

    class FriendDiffCallback : DiffUtil.ItemCallback<FriendProfile>() {
        override fun areItemsTheSame(oldItem: FriendProfile, newItem: FriendProfile): Boolean {
            return oldItem.uid == newItem.uid
        }

        override fun areContentsTheSame(oldItem: FriendProfile, newItem: FriendProfile): Boolean {
            return oldItem == newItem
        }
    }
}

