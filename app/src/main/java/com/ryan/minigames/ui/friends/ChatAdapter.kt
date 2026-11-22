package com.ryan.minigames.ui.friends

import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ryan.minigames.data.repository.ChatMessage
import com.ryan.minigames.databinding.ItemChatMessageBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatAdapter(
    private val currentUserId: String,
    private val onInviteClick: ((lobbyId: String) -> Unit)? = null,
    private val onStickerClick: ((msg: ChatMessage, sticker: GameSticker) -> Unit)? = null
) : ListAdapter<ChatMessage, ChatAdapter.MessageViewHolder>(MessageDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val binding = ItemChatMessageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MessageViewHolder(binding, currentUserId, onInviteClick, onStickerClick)
    }

    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class MessageViewHolder(
        private val binding: ItemChatMessageBinding,
        private val currentUserId: String,
        private val onInviteClick: ((lobbyId: String) -> Unit)?,
        private val onStickerClick: ((msg: ChatMessage, sticker: GameSticker) -> Unit)?
    ) : RecyclerView.ViewHolder(binding.root) {

        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        fun bind(msg: ChatMessage) {
            val timeStr = timeFormat.format(Date(msg.timestamp))
            val isMine = msg.senderUid == currentUserId

            if (msg.text.startsWith("[INVITE_TICTACTOE:")) {
                val lobbyId = msg.text.substringAfter("[INVITE_TICTACTOE:").substringBefore("]")
                binding.layoutOutgoing.visibility = View.GONE
                binding.layoutIncoming.visibility = View.GONE
                binding.layoutStickerOutgoing.visibility = View.GONE
                binding.layoutStickerIncoming.visibility = View.GONE
                binding.cardGameInvite.visibility = View.VISIBLE

                if (isMine) {
                    binding.tvInviteDesc.text = "Kamu mengundang teman bermain Tic-Tac-Toe!"
                    binding.btnAcceptInvite.text = "MASUK KE LOBBY"
                } else {
                    binding.tvInviteDesc.text = "@${msg.senderUsername} mengajakmu bertanding Tic-Tac-Toe bersama!"
                    binding.btnAcceptInvite.text = "TERIMA & GABUNG"
                }

                binding.btnAcceptInvite.setOnClickListener {
                    onInviteClick?.invoke(lobbyId)
                }
                return
            }

            binding.cardGameInvite.visibility = View.GONE

            val sticker = StickerHelper.parseSticker(msg.text)
            if (sticker != null) {
                binding.layoutOutgoing.visibility = View.GONE
                binding.layoutIncoming.visibility = View.GONE

                val bgColor = try {
                    Color.parseColor(sticker.bgColorHex)
                } catch (e: Exception) {
                    Color.parseColor("#B9E4E8")
                }

                if (isMine) {
                    binding.layoutStickerOutgoing.visibility = View.VISIBLE
                    binding.layoutStickerIncoming.visibility = View.GONE
                    binding.tvStickerTimeOutgoing.text = timeStr

                    if (sticker.isImage) {
                        binding.cardStickerOutgoing.visibility = View.GONE
                        binding.cardStickerImageOutgoing.visibility = View.VISIBLE
                        try {
                            val bytes = Base64.decode(sticker.imageBase64, Base64.DEFAULT)
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            binding.ivStickerImageOutgoing.setImageBitmap(bmp)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    } else {
                        binding.cardStickerImageOutgoing.visibility = View.GONE
                        binding.cardStickerOutgoing.visibility = View.VISIBLE
                        binding.cardStickerOutgoing.backgroundTintList = ColorStateList.valueOf(bgColor)
                        binding.tvStickerEmojiOutgoing.text = sticker.emoji
                        binding.tvStickerTitleOutgoing.text = sticker.title
                        binding.tvStickerSubtitleOutgoing.text = sticker.subtitle
                    }

                    binding.layoutStickerOutgoing.setOnClickListener {
                        onStickerClick?.invoke(msg, sticker)
                    }
                    binding.layoutStickerOutgoing.setOnLongClickListener {
                        onStickerClick?.invoke(msg, sticker)
                        true
                    }
                } else {
                    binding.layoutStickerOutgoing.visibility = View.GONE
                    binding.layoutStickerIncoming.visibility = View.VISIBLE
                    binding.tvStickerSenderIncoming.text = "@${msg.senderUsername}"
                    binding.tvStickerTimeIncoming.text = timeStr

                    if (sticker.isImage) {
                        binding.cardStickerIncoming.visibility = View.GONE
                        binding.cardStickerImageIncoming.visibility = View.VISIBLE
                        try {
                            val bytes = Base64.decode(sticker.imageBase64, Base64.DEFAULT)
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            binding.ivStickerImageIncoming.setImageBitmap(bmp)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    } else {
                        binding.cardStickerImageIncoming.visibility = View.GONE
                        binding.cardStickerIncoming.visibility = View.VISIBLE
                        binding.cardStickerIncoming.backgroundTintList = ColorStateList.valueOf(bgColor)
                        binding.tvStickerEmojiIncoming.text = sticker.emoji
                        binding.tvStickerTitleIncoming.text = sticker.title
                        binding.tvStickerSubtitleIncoming.text = sticker.subtitle
                    }

                    binding.layoutStickerIncoming.setOnClickListener {
                        onStickerClick?.invoke(msg, sticker)
                    }
                    binding.layoutStickerIncoming.setOnLongClickListener {
                        onStickerClick?.invoke(msg, sticker)
                        true
                    }
                }
                return
            }

            binding.layoutStickerOutgoing.visibility = View.GONE
            binding.layoutStickerIncoming.visibility = View.GONE

            if (isMine) {
                binding.layoutOutgoing.visibility = View.VISIBLE
                binding.layoutIncoming.visibility = View.GONE
                binding.tvTextOutgoing.text = msg.text
                binding.tvTimeOutgoing.text = timeStr

                if (msg.isEmote) {
                    binding.tvTextOutgoing.textSize = 28f
                } else {
                    binding.tvTextOutgoing.textSize = 14f
                }
            } else {
                binding.layoutOutgoing.visibility = View.GONE
                binding.layoutIncoming.visibility = View.VISIBLE
                binding.tvSenderIncoming.text = "@${msg.senderUsername}"
                binding.tvTextIncoming.text = msg.text
                binding.tvTimeIncoming.text = timeStr

                if (msg.isEmote) {
                    binding.tvTextIncoming.textSize = 28f
                } else {
                    binding.tvTextIncoming.textSize = 14f
                }
            }
        }
    }

    class MessageDiffCallback : DiffUtil.ItemCallback<ChatMessage>() {
        override fun areItemsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
            return oldItem == newItem
        }
    }
}
