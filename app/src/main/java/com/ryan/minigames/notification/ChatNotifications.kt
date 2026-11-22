package com.ryan.minigames.notification

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.ryan.minigames.data.preferences.ChatUpdate
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.ui.friends.ChatActivity
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

internal object ChatNotifications {
    private val delivery = Mutex()

    fun query(userId: String): Query = FirebaseFirestore.getInstance().collection("chats")
        .whereArrayContains("participants", userId)

    suspend fun listen(context: Context, userId: String): Nothing = coroutineScope {
        val registration = query(userId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                Log.w("ChatNotifications", "Chat listener stopped", error)
            } else if (snapshot != null && !snapshot.metadata.isFromCache) {
                launch {
                    try {
                        deliver(context, userId, snapshot)
                    } catch (e: IOException) {
                        Log.w("ChatNotifications", "Could not save chat notifications", e)
                    }
                }
            }
        }
        try {
            awaitCancellation()
        } finally {
            registration.remove()
        }
    }

    suspend fun deliver(context: Context, userId: String, snapshot: QuerySnapshot) = delivery.withLock {
        val updates = snapshot.documents.mapNotNull { doc ->
            if (doc.metadata.hasPendingWrites()) return@mapNotNull null
            val sender = doc.getString("lastSenderUid") ?: return@mapNotNull null
            val timestamp = doc.getLong("lastTimestamp")?.takeIf { it > 0 } ?: return@mapNotNull null
            ChatUpdate(
                chatId = doc.id,
                sender = sender,
                timestamp = timestamp,
                senderName = doc.getString("lastSenderUsername") ?: "Teman",
                body = doc.getString("lastMessage").orEmpty()
            )
        }
        val prefs = GamePreferences(context)
        val arrivals = prefs.chatNotifications.claim(userId, updates, System.currentTimeMillis())
        for (update in arrivals) {
            if (ChatActivity.activeChatPartnerUid == update.sender) continue
            NotificationHelper.showChatNotification(
                context = context,
                friendUid = update.sender,
                friendUsername = update.senderName,
                messageText = update.body,
                isInvite = update.body.startsWith("[INVITE_TICTACTOE:"),
                timestamp = update.timestamp
            )
        }
    }
}
