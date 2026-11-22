package com.ryan.minigames.ui.friends

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ryan.minigames.data.repository.FriendRequest
import com.ryan.minigames.databinding.ItemFriendRequestBinding

class FriendRequestsAdapter(
    private val onAccept: (FriendRequest) -> Unit,
    private val onReject: (FriendRequest) -> Unit
) : ListAdapter<FriendRequest, FriendRequestsAdapter.RequestViewHolder>(RequestDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RequestViewHolder {
        val binding = ItemFriendRequestBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return RequestViewHolder(binding, onAccept, onReject)
    }

    override fun onBindViewHolder(holder: RequestViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class RequestViewHolder(
        private val binding: ItemFriendRequestBinding,
        private val onAccept: (FriendRequest) -> Unit,
        private val onReject: (FriendRequest) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: FriendRequest) {
            binding.tvReqUsername.text = "@${item.fromUsername}"
            binding.tvReqDesc.text = "Mengajak berteman"

            if (!item.fromAvatarBase64.isNullOrEmpty()) {
                try {
                    val bytes = android.util.Base64.decode(item.fromAvatarBase64, android.util.Base64.DEFAULT)
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        binding.ivReqAvatar.setImageBitmap(bmp)
                        binding.ivReqAvatar.visibility = android.view.View.VISIBLE
                        binding.tvReqAvatarInitial.visibility = android.view.View.GONE
                    } else {
                        binding.ivReqAvatar.visibility = android.view.View.GONE
                        binding.tvReqAvatarInitial.visibility = android.view.View.VISIBLE
                        binding.tvReqAvatarInitial.text = item.fromUsername.take(1).uppercase()
                    }
                } catch (e: Exception) {
                    binding.ivReqAvatar.visibility = android.view.View.GONE
                    binding.tvReqAvatarInitial.visibility = android.view.View.VISIBLE
                    binding.tvReqAvatarInitial.text = item.fromUsername.take(1).uppercase()
                }
            } else {
                binding.ivReqAvatar.visibility = android.view.View.GONE
                binding.tvReqAvatarInitial.visibility = android.view.View.VISIBLE
                binding.tvReqAvatarInitial.text = item.fromUsername.take(1).uppercase()
            }

            binding.btnAcceptRequest.setOnClickListener {
                onAccept(item)
            }

            binding.btnRejectRequest.setOnClickListener {
                onReject(item)
            }
        }
    }

    class RequestDiffCallback : DiffUtil.ItemCallback<FriendRequest>() {
        override fun areItemsTheSame(oldItem: FriendRequest, newItem: FriendRequest): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: FriendRequest, newItem: FriendRequest): Boolean {
            return oldItem == newItem
        }
    }
}

