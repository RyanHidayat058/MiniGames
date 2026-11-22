package com.ryan.minigames.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.firestore.Source
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.GamePreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalTime

class ChatPollReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val app = context.applicationContext as MiniGamesApplication
        app.applicationScope.launch {
            try {
                withTimeoutOrNull(8_000L) {
                    val prefs = GamePreferences(app)
                    val session = prefs.userSession.first() ?: return@withTimeoutOrNull
                    val snapshot = ChatNotifications.query(session.userId).get(Source.SERVER).await()
                    ChatNotifications.deliver(app, session.userId, snapshot)
                    if (LocalTime.now().hour >= 21 && !prefs.streakInfo.first().isActiveToday) {
                        NotificationHelper.showStreakReminderNotification(app)
                    }
                }
            } catch (e: Exception) {
                Log.w("ChatPollReceiver", "Chat check failed", e)
            } finally {
                NotificationHelper.scheduleChatPollAlarm(app)
                pendingResult.finish()
            }
        }
    }
}
