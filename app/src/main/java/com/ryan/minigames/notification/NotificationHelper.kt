package com.ryan.minigames.notification

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ryan.minigames.MainActivity
import com.ryan.minigames.R
import com.ryan.minigames.ui.friends.ChatActivity
import java.util.Calendar

object NotificationHelper {

    const val CHANNEL_CHAT = "channel_chat_messages"
    const val CHANNEL_STREAK = "channel_streak_reminders"
    const val CHANNEL_INVITES = "channel_game_invitations"

    private const val NOTIF_ID_STREAK = 9901
    private const val NOTIF_ID_TEST = 9902

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // 1. Chat Messages Channel (High Importance, heads-up)
            val chatChannel = NotificationChannel(
                CHANNEL_CHAT,
                "Pesan Teman",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi pesan obrolan langsung dari teman"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 250, 250)
                setShowBadge(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            // 2. Game Invites Channel (High Importance)
            val invitesChannel = NotificationChannel(
                CHANNEL_INVITES,
                "Undangan Permainan",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi ajakan bermain game dari teman"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 250, 250)
                setShowBadge(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            // 3. Streak Reminder Channel (High Importance)
            val streakChannel = NotificationChannel(
                CHANNEL_STREAK,
                "Pengingat Streak Harian",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Pengingat 2 jam sebelum streak harian padam"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 250, 250)
                setShowBadge(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            notificationManager.createNotificationChannels(listOf(chatChannel, invitesChannel, streakChannel))
        }
    }

    fun showChatNotification(
        context: Context,
        friendUid: String,
        friendUsername: String,
        messageText: String,
        isInvite: Boolean,
        timestamp: Long
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        val channelId = if (isInvite) CHANNEL_INVITES else CHANNEL_CHAT
        val title = if (isInvite) "Undangan Main dari @$friendUsername" else "@$friendUsername"
        val body = when {
            isInvite -> "Mengajakmu bermain Tic-Tac-Toe bersama! Ketuk untuk bermain."
            messageText.startsWith("[STICKER:") || messageText.startsWith("[STICKER_CUSTOM:") ||
                messageText.startsWith("[STICKER_IMAGE:") -> "Mengirim stiker"
            else -> messageText
        }

        val intent = Intent(context, ChatActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ChatActivity.EXTRA_FRIEND_UID, friendUid)
            putExtra(ChatActivity.EXTRA_FRIEND_USERNAME, friendUsername)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            friendUid.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setWhen(timestamp)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        val notificationId = (friendUid.hashCode() and 0x7FFFFFFF)
        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    fun showStreakReminderNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_STREAK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_STREAK)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("🔥 Streak Harianmu Hampir Padam!")
            .setContentText("Tinggal 2 jam lagi sebelum hari berganti! Selesaikan 1 game sekarang agar apimu tetap menyala!")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Tinggal 2 jam lagi sebelum hari berganti! Selesaikan 1 game sekarang agar nyala api streak-mu tidak terputus!"
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        NotificationManagerCompat.from(context).notify(NOTIF_ID_STREAK, builder.build())
    }

    fun sendTestNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_TEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_STREAK)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("🎮 Uji Coba Notifikasi Mini Games")
            .setContentText("Notifikasi berhasil aktif! Kamu akan menerima pesan chat dan pengingat streak dengan lancar.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Notifikasi berhasil diuji coba dan berfungsi dengan baik. Kamu akan menerima update pesan teman dan pengingat streak harian!"
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        NotificationManagerCompat.from(context).notify(NOTIF_ID_TEST, builder.build())
    }

    fun scheduleDailyStreakReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // 2 hours before midnight is 22:00:00 (10:00 PM)
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 22)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // If 22:00 has already passed today, schedule for tomorrow
        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val intent = Intent(context, StreakReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIF_ID_STREAK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private const val NOTIF_ID_CHAT_POLL = 9903

    fun ensureChatPollAlarm(context: Context) {
        val existing = PendingIntent.getBroadcast(
            context,
            NOTIF_ID_CHAT_POLL,
            Intent(context, ChatPollReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing == null) scheduleChatPollAlarm(context)
    }

    fun scheduleChatPollAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ChatPollReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIF_ID_CHAT_POLL,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Ask for another check in two minutes. Android may defer it while idle.
        val triggerTime = System.currentTimeMillis() + 2 * 60 * 1000
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
