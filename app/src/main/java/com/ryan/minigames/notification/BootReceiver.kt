package com.ryan.minigames.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            NotificationHelper.createNotificationChannels(context)
            NotificationHelper.scheduleDailyStreakReminder(context)
            NotificationHelper.scheduleChatPollAlarm(context)
        }
    }
}

