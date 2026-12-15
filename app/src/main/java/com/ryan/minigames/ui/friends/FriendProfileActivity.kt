package com.ryan.minigames.ui.friends

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.databinding.ActivityFriendProfileBinding
import com.ryan.minigames.ui.common.ChartSlice
import com.ryan.minigames.ui.common.FullGameStatsReport
import com.ryan.minigames.ui.common.GameStatsSection
import com.ryan.minigames.ui.common.StatRow
import kotlinx.coroutines.launch

class FriendProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFriendProfileBinding
    private val app get() = application as MiniGamesApplication

    private val inkColor = Color.parseColor("#231E1A")
    private val ivoryColor = Color.parseColor("#F9F4EA")
    private val oatSandColor = Color.parseColor("#E3D9C6")
    private val altRowColor = Color.parseColor("#EFE7D8")
    private val terracottaColor = Color.parseColor("#C45A3D")
    private val umberColor = Color.parseColor("#5B5147")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFriendProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val friendUid = intent.getStringExtra(EXTRA_UID) ?: ""
        val fallbackUsername = intent.getStringExtra(EXTRA_USERNAME) ?: ""
        val fallbackDisplayName = intent.getStringExtra(EXTRA_DISPLAY_NAME) ?: fallbackUsername
        val fallbackStreak = intent.getIntExtra(EXTRA_STREAK, 0)
        val fromChat = intent.getBooleanExtra(EXTRA_FROM_CHAT, false)

        // Immediate preview while loading fresh profile + full stats from Firestore
        binding.tvFpDisplayName.text = fallbackDisplayName.ifBlank { fallbackUsername }
        binding.tvFpUsername.text = "@$fallbackUsername"
        binding.tvFpInitial.text = fallbackUsername.take(1).uppercase().ifBlank { "?" }
        binding.tvFpStreak.text = "$fallbackStreak HARI"

        binding.btnFriendProfileBack.setOnClickListener { finish() }

        var resolvedUsername = fallbackUsername
        var resolvedStreak = fallbackStreak

        binding.btnFpChat.setOnClickListener {
            if (fromChat) {
                finish()
            } else {
                ChatActivity.start(this, friendUid, resolvedUsername, resolvedStreak)
            }
        }

        lifecycleScope.launch {
            val profile = app.authAndSocialRepository.fetchFriendFullProfile(friendUid)
            if (isFinishing || isDestroyed) return@launch
            binding.progressFpStats.visibility = View.GONE

            if (profile != null) {
                resolvedUsername = profile.username.ifBlank { fallbackUsername }
                resolvedStreak = profile.streakCount
                binding.tvFpDisplayName.text = profile.displayName.ifBlank { resolvedUsername }
                binding.tvFpUsername.text = "@$resolvedUsername"
                binding.tvFpInitial.text = resolvedUsername.take(1).uppercase().ifBlank { "?" }

                if (!profile.avatarBase64.isNullOrEmpty()) {
                    try {
                        val bytes = Base64.decode(profile.avatarBase64, Base64.DEFAULT)
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) {
                            binding.ivFpAvatar.setImageBitmap(bmp)
                            binding.ivFpAvatar.visibility = View.VISIBLE
                            binding.tvFpInitial.visibility = View.GONE
                        }
                    } catch (_: Exception) {
                    }
                }

                val streakLabel = if (profile.isStreakActiveToday) {
                    "${profile.streakCount} HARI (AKTIF)"
                } else {
                    "${profile.streakCount} HARI"
                }
                binding.tvFpStreak.text = streakLabel
                binding.ivFpFlame.imageTintList = ColorStateList.valueOf(
                    if (profile.isStreakActiveToday) terracottaColor else umberColor
                )

                val report = profile.statsReport
                if (report != null && report.sections.isNotEmpty()) {
                    binding.tvFpNoStats.visibility = View.GONE
                    binding.layoutFpStatsRoot.visibility = View.VISIBLE
                    renderFullStats(report)
                } else {
                    binding.tvFpNoStats.visibility = View.VISIBLE
                    binding.layoutFpStatsRoot.visibility = View.GONE
                }
            } else {
                binding.tvFpNoStats.visibility = View.VISIBLE
                binding.layoutFpStatsRoot.visibility = View.GONE
            }
        }
    }

    private fun renderFullStats(report: FullGameStatsReport) {
        val slices = report.activitySlices()
        binding.chartFpActivity.setData(slices)
        buildLegend(slices)
        binding.layoutFpGameCards.removeAllViews()
        report.sections.forEach { section ->
            binding.layoutFpGameCards.addView(buildGameCard(section))
        }
    }

    private fun buildGameCard(section: GameStatsSection) = MaterialCardView(this).apply {
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        radius = dp(12).toFloat()
        cardElevation = 0f
        strokeColor = inkColor
        strokeWidth = dp(2)
        setCardBackgroundColor(ivoryColor)

        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        body.addView(label(section.game.title, 15f, true, ivoryColor).apply {
            setBackgroundColor(section.game.color)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        })
        section.rows.forEachIndexed { index, entry -> body.addView(buildRow(entry, index)) }
        for (group in section.groups) {
            body.addView(label(group.name, 13f, true).apply {
                setBackgroundColor(oatSandColor)
                setPadding(dp(14), dp(8), dp(14), dp(8))
            })
            group.rows.forEachIndexed { index, entry -> body.addView(buildRow(entry, index)) }
        }
        addView(body)
    }

    private fun buildRow(entry: StatRow, index: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(6), dp(14), dp(6))
        if (index % 2 != 0) setBackgroundColor(altRowColor)
        addView(label(entry.label, 13f), LinearLayout.LayoutParams(0, -2, 1f))
        addView(label(entry.value, 13f, true).apply {
            setPadding(dp(10), 0, 0, 0)
        })
    }

    private fun buildLegend(slices: List<ChartSlice>) {
        val legend = binding.layoutFpLegend
        legend.removeAllViews()
        if (slices.isEmpty()) {
            legend.addView(label("Belum ada ronde yang tercatat.", 13f, false, umberColor))
            return
        }
        for (slice in slices.sortedByDescending { it.value }) {
            legend.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
                addView(View(context).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(4).toFloat()
                        setColor(slice.color)
                        setStroke(dp(1), inkColor)
                    }
                }, LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(8) })
                addView(label(slice.label, 13f), LinearLayout.LayoutParams(0, -2, 1f))
                addView(label(slice.value.toInt().toString(), 13f, true))
            })
        }
    }

    private fun label(value: String, size: Float, bold: Boolean = false, color: Int = inkColor) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private const val EXTRA_UID = "extra_uid"
        private const val EXTRA_USERNAME = "extra_username"
        private const val EXTRA_DISPLAY_NAME = "extra_display_name"
        private const val EXTRA_STREAK = "extra_streak"
        private const val EXTRA_FROM_CHAT = "extra_from_chat"

        fun start(
            context: Context,
            uid: String,
            username: String,
            displayName: String = username,
            streakCount: Int = 0,
            fromChat: Boolean = false
        ) {
            val intent = Intent(context, FriendProfileActivity::class.java).apply {
                putExtra(EXTRA_UID, uid)
                putExtra(EXTRA_USERNAME, username)
                putExtra(EXTRA_DISPLAY_NAME, displayName)
                putExtra(EXTRA_STREAK, streakCount)
                putExtra(EXTRA_FROM_CHAT, fromChat)
            }
            context.startActivity(intent)
        }
    }
}
