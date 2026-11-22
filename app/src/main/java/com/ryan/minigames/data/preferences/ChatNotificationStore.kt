package com.ryan.minigames.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey

internal data class ChatUpdate(
    val chatId: String,
    val sender: String,
    val timestamp: Long,
    val senderName: String,
    val body: String
)

internal class ChatNotificationStore(private val dataStore: DataStore<Preferences>) {
    suspend fun claim(userId: String, updates: List<ChatUpdate>, now: Long): List<ChatUpdate> {
        val arrivals = mutableListOf<ChatUpdate>()
        dataStore.edit { prefs ->
            if (prefs[GamePreferences.KEY_USER_ID] != userId) return@edit

            val initializedKey = booleanPreferencesKey("chat_notification_cursor_v2_$userId")
            val initialCutoff = if (prefs[initializedKey] != true) {
                val legacyTimestamp = prefs[GamePreferences.KEY_LAST_SEEN_CHAT_TIMESTAMP]
                prefs.remove(GamePreferences.KEY_LAST_SEEN_CHAT_TIMESTAMP)
                legacyTimestamp?.takeIf { it > 0 } ?: now
            } else 0L
            prefs[initializedKey] = true

            for (update in updates) {
                val key = longPreferencesKey("chat_notification_v2_${userId}_${update.chatId}")
                val previous = prefs[key]
                if (previous != null && update.timestamp <= previous) continue
                prefs[key] = update.timestamp
                if (update.sender != userId && update.timestamp > (previous ?: initialCutoff)) {
                    arrivals.add(update)
                }
            }
        }
        return arrivals
    }
}
