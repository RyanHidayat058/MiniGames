package com.ryan.minigames.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ryan.minigames.data.preferences.GamePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class StreakReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val preferences = GamePreferences(context)
        CoroutineScope(Dispatchers.IO).launch {
            val streakInfo = preferences.streakInfo.firstOrNull()
            // If the user hasn't completed any game today, warn them 2 hours before midnight!
            if (streakInfo == null || !streakInfo.isActiveToday) {
                NotificationHelper.showStreakReminderNotification(context)
            }
            // Re-schedule for the next day
            NotificationHelper.scheduleDailyStreakReminder(context)
        }
    }
}
