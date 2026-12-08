package com.ryan.minigames.notification

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.ryan.minigames.data.preferences.ChatNotificationStore
import com.ryan.minigames.data.preferences.ChatUpdate
import com.ryan.minigames.data.preferences.GamePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ChatNotificationStoreTest {
    @get:Rule val temporary = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val data by lazy {
        PreferenceDataStoreFactory.create(scope = scope) {
            temporary.root.resolve("chats.preferences_pb")
        }
    }
    private val store by lazy { ChatNotificationStore(data) }

    @After
    fun close() {
        scope.cancel()
    }

    @Test
    fun onlyOnePathClaimsTheSameMessage() = runBlocking {
        data.edit { it[GamePreferences.KEY_USER_ID] = "me" }
        store.claim("me", emptyList(), now = 100)
        val newMessage = update("first", 110)
        val listener = async { store.claim("me", listOf(newMessage), now = 120) }
        val poller = async { store.claim("me", listOf(newMessage), now = 130) }
        assertEquals(listOf(newMessage), listener.await() + poller.await())
    }

    @Test
    fun independentChatsAndReconnectKeepTheirOwnCursors() = runBlocking {
        data.edit {
            it[GamePreferences.KEY_USER_ID] = "me"
            it[GamePreferences.KEY_LAST_SEEN_CHAT_TIMESTAMP] = 100L
        }
        assertEquals(emptyList<ChatUpdate>(), store.claim("me", listOf(update("old", 75)), 250))

        val ownReply = update("first", 300, sender = "me")
        val newMessage = update("old", 85)
        assertEquals(listOf(newMessage), store.claim("me", listOf(ownReply, newMessage), 310))
        val beforeReply = update("first", 200)
        assertEquals(emptyList<ChatUpdate>(), store.claim("me", listOf(beforeReply, newMessage), 320))
    }

    @Test
    fun lateCallbacksFromPreviousAccountsAreIgnored() = runBlocking {
        data.edit { it[GamePreferences.KEY_USER_ID] = "other" }
        val incoming = update("first", 110)
        assertEquals(emptyList<ChatUpdate>(), store.claim("me", listOf(incoming), 120))
        assertEquals(emptyList<ChatUpdate>(), store.claim("other", listOf(incoming), 120))
        assertEquals(listOf(update("first", 130)), store.claim("other", listOf(update("first", 130)), 140))
    }

    private fun update(chatId: String, timestamp: Long, sender: String = "friend") =
        ChatUpdate(chatId, sender, timestamp, "Teman", "Halo")
}
