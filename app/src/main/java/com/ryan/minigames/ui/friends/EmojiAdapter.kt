package com.ryan.minigames.ui.friends

import android.view.Gravity
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class EmojiAdapter(
    private var emojis: List<String>,
    private val onEmojiClick: (String) -> Unit
) : RecyclerView.Adapter<EmojiAdapter.EmojiViewHolder>() {

    fun setEmojis(newEmojis: List<String>) {
        this.emojis = newEmojis
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EmojiViewHolder {
        val tv = TextView(parent.context).apply {
            textSize = 24f
            gravity = Gravity.CENTER
            val density = resources.displayMetrics.density
            val size = (42 * density).toInt()
            layoutParams = ViewGroup.LayoutParams(size, size)
            isClickable = true
            isFocusable = true
        }
        return EmojiViewHolder(tv, onEmojiClick)
    }

    override fun onBindViewHolder(holder: EmojiViewHolder, position: Int) {
        holder.bind(emojis[position])
    }

    override fun getItemCount(): Int = emojis.size

    class EmojiViewHolder(
        private val textView: TextView,
        private val onEmojiClick: (String) -> Unit
    ) : RecyclerView.ViewHolder(textView) {
        fun bind(emoji: String) {
            textView.text = emoji
            textView.setOnClickListener {
                onEmojiClick(emoji)
            }
        }
    }
}

