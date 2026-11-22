package com.ryan.minigames.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.ryan.minigames.data.database.MiniGamesDatabase
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.data.preferences.StreakState
import com.ryan.minigames.data.preferences.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

data class FriendProfile(
    val uid: String,
    val username: String,
    val displayName: String,
    val streakCount: Int,
    val isStreakActiveToday: Boolean,
    val lastCompletedDate: String,
    val avatarBase64: String? = null
)

data class FriendRequest(
    val id: String = "",
    val fromUid: String = "",
    val fromUsername: String = "",
    val fromDisplayName: String = "",
    val toUid: String = "",
    val toUsername: String = "",
    val status: String = "PENDING",
    val timestamp: Long = System.currentTimeMillis(),
    val fromAvatarBase64: String? = null
)

data class ChatMessage(
    val id: String = "",
    val senderUid: String = "",
    val senderUsername: String = "",
    val text: String = "",
    val isEmote: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class TicTacToeLobby(
    val lobbyId: String = "",
    val hostUid: String = "",
    val hostUsername: String = "",
    val guestUid: String = "",
    val guestUsername: String = "",
    val status: String = "WAITING", // WAITING, PLAYING, FINISHED
    val hostReady: Boolean = true,
    val guestReady: Boolean = false,
    val board: List<String> = List(9) { "" },
    val currentTurn: String = "X",
    val winner: String = "",
    val roundId: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

fun getChatId(uidA: String, uidB: String): String {
    return if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"
}

sealed class AuthResult {
    data class Success(val session: UserSession) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

sealed class OperationResult {
    data class Success(val message: String) : OperationResult()
    data class Error(val message: String) : OperationResult()
}

class AuthAndSocialRepository(
    private val context: Context,
    private val preferences: GamePreferences,
    private val database: MiniGamesDatabase
) {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun hashString(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private suspend fun ensureAuth() {
        if (auth.currentUser == null) {
            try {
                auth.signInAnonymously().await()
            } catch (e: Exception) {
                // Anonymous auth fallback
            }
        }
    }

    suspend fun register(
        rawUsername: String,
        rawPassword: String,
        rawPin: String
    ): AuthResult = withContext(Dispatchers.IO) {
        val username = rawUsername.trim().lowercase()
        if (username.length < 3) {
            return@withContext AuthResult.Error("Username minimal 3 karakter.")
        }
        if (!username.matches(Regex("^[a-z0-9_.]+$"))) {
            return@withContext AuthResult.Error("Username hanya boleh huruf, angka, titik, atau underscore.")
        }
        if (rawPassword.length < 4) {
            return@withContext AuthResult.Error("Password minimal 4 karakter.")
        }
        if (rawPin.length != 4 || !rawPin.all { it.isDigit() }) {
            return@withContext AuthResult.Error("PIN Pemulihan harus berupa 4 angka.")
        }

        try {
            ensureAuth()
            val existing = firestore.collection("users")
                .whereEqualTo("username", username)
                .get()
                .await()

            if (!existing.isEmpty) {
                return@withContext AuthResult.Error("Username '$username' sudah terdaftar. Silakan pilih username lain.")
            }

            // Create new user document
            val userDocRef = firestore.collection("users").document()
            val userId = userDocRef.id
            val passwordHash = hashString(rawPassword)
            val pinHash = hashString(rawPin)

            val userData = hashMapOf(
                "userId" to userId,
                "username" to username,
                "displayName" to username,
                "passwordHash" to passwordHash,
                "pinHash" to pinHash,
                "createdAt" to System.currentTimeMillis(),
                "streakCount" to 0,
                "isStreakActiveToday" to false,
                "lastCompletedDate" to "",
                "friends" to emptyList<String>()
            )

            userDocRef.set(userData).await()

            // Reset local stats so new user starts completely fresh with 0
            database.clearAllTables()
            preferences.resetStreak()

            val session = UserSession(userId, username, username)
            preferences.saveUserSession(session.userId, session.username, session.displayName)

            AuthResult.Success(session)
        } catch (e: Exception) {
            e.printStackTrace()
            AuthResult.Error("Gagal mendaftar: ${e.localizedMessage ?: "Koneksi bermasalah"}")
        }
    }

    suspend fun login(
        rawUsername: String,
        rawPassword: String
    ): AuthResult = withContext(Dispatchers.IO) {
        val username = rawUsername.trim().lowercase()
        val passwordHash = hashString(rawPassword)

        try {
            ensureAuth()
            val query = firestore.collection("users")
                .whereEqualTo("username", username)
                .whereEqualTo("passwordHash", passwordHash)
                .get()
                .await()

            if (query.isEmpty) {
                return@withContext AuthResult.Error("Username atau password salah.")
            }

            val doc = query.documents[0]
            val userId = doc.getString("userId") ?: doc.id
            val displayName = doc.getString("displayName") ?: username
            preferences.saveStreakState(readStreakFromProfile(doc))

            // Restore cloud avatar if available
            val avatarBase64 = doc.getString("avatarBase64")
            if (!avatarBase64.isNullOrEmpty()) {
                try {
                    val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
                    val avatarDir = File(context.filesDir, "avatars").apply { mkdirs() }
                    val avatarFile = File(avatarDir, "avatar_${userId}.jpg")
                    avatarFile.writeBytes(bytes)
                    preferences.saveAvatarPath(avatarFile.absolutePath)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            val session = UserSession(userId, username, displayName)
            preferences.saveUserSession(session.userId, session.username, session.displayName)

            AuthResult.Success(session)
        } catch (e: Exception) {
            e.printStackTrace()
            AuthResult.Error("Gagal masuk: ${e.localizedMessage ?: "Koneksi bermasalah"}")
        }
    }

    suspend fun resetPassword(
        rawUsername: String,
        rawPin: String,
        newRawPassword: String
    ): OperationResult = withContext(Dispatchers.IO) {
        val username = rawUsername.trim().lowercase()
        val pinHash = hashString(rawPin)

        if (newRawPassword.length < 4) {
            return@withContext OperationResult.Error("Password baru minimal 4 karakter.")
        }

        try {
            ensureAuth()
            val query = firestore.collection("users")
                .whereEqualTo("username", username)
                .whereEqualTo("pinHash", pinHash)
                .get()
                .await()

            if (query.isEmpty) {
                return@withContext OperationResult.Error("Username atau PIN Pemulihan tidak cocok.")
            }

            val docId = query.documents[0].id
            val newPasswordHash = hashString(newRawPassword)

            firestore.collection("users").document(docId)
                .update("passwordHash", newPasswordHash)
                .await()

            OperationResult.Success("Password berhasil diubah! Silakan masuk dengan password baru.")
        } catch (e: Exception) {
            e.printStackTrace()
            OperationResult.Error("Gagal mereset password: ${e.localizedMessage ?: "Terjadi kesalahan"}")
        }
    }

    suspend fun updateDisplayName(newDisplayName: String): OperationResult = withContext(Dispatchers.IO) {
        val currentSession = preferences.userSession.firstOrNull()
            ?: return@withContext OperationResult.Error("Belum masuk akun.")
        val trimmed = newDisplayName.trim()
        if (trimmed.isEmpty()) return@withContext OperationResult.Error("Nama tidak boleh kosong.")

        try {
            ensureAuth()
            firestore.collection("users").document(currentSession.userId)
                .update("displayName", trimmed).await()
            preferences.saveUserSession(currentSession.userId, currentSession.username, trimmed)
            OperationResult.Success("Nama tampilan berhasil diperbarui!")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal memperbarui nama")
        }
    }

    suspend fun updateAvatar(bitmap: Bitmap): OperationResult = withContext(Dispatchers.IO) {
        val currentSession = preferences.userSession.firstOrNull()
            ?: return@withContext OperationResult.Error("Belum masuk akun.")

        try {
            ensureAuth()
            val targetSize = 256
            val scaled = if (bitmap.width != targetSize || bitmap.height != targetSize) {
                Bitmap.createScaledBitmap(bitmap, targetSize, targetSize, true)
            } else {
                bitmap
            }

            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            val bytes = baos.toByteArray()

            val avatarDir = File(context.filesDir, "avatars").apply { mkdirs() }
            // Delete old avatar files for this user to keep storage clean
            avatarDir.listFiles()?.filter { it.name.startsWith("avatar_${currentSession.userId}") }?.forEach { it.delete() }
            val avatarFile = File(avatarDir, "avatar_${currentSession.userId}_${System.currentTimeMillis()}.jpg")
            avatarFile.writeBytes(bytes)
            preferences.saveAvatarPath(avatarFile.absolutePath)

            val base64Str = Base64.encodeToString(bytes, Base64.NO_WRAP)
            firestore.collection("users").document(currentSession.userId)
                .set(mapOf(
                    "avatarBase64" to base64Str,
                    "avatarUpdatedAt" to System.currentTimeMillis()
                ), SetOptions.merge())
                .await()

            OperationResult.Success("Foto profil berhasil diperbarui!")
        } catch (e: Exception) {
            e.printStackTrace()
            OperationResult.Error(e.localizedMessage ?: "Gagal memperbarui foto profil")
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        preferences.clearUserSession()
        preferences.resetStreak()
        database.clearAllTables()
    }

    suspend fun addFriend(targetUsername: String) = sendFriendRequest(targetUsername)
    suspend fun getIncomingFriendRequests() = getPendingFriendRequests()

    suspend fun sendFriendRequest(targetUsername: String): OperationResult = withContext(Dispatchers.IO) {
        val currentSession = preferences.userSession.firstOrNull()
            ?: return@withContext OperationResult.Error("Silakan masuk akun terlebih dahulu.")

        val target = targetUsername.trim().lowercase()
        if (target == currentSession.username.lowercase()) {
            return@withContext OperationResult.Error("Kamu tidak bisa menambahkan dirimu sendiri.")
        }

        try {
            ensureAuth()
            // Find target user
            val targetQuery = firestore.collection("users")
                .whereEqualTo("username", target)
                .get()
                .await()

            if (targetQuery.isEmpty) {
                return@withContext OperationResult.Error("Pengguna @$target tidak ditemukan.")
            }

            val targetDoc = targetQuery.documents[0]
            val targetUid = targetDoc.getString("userId") ?: targetDoc.id

            // Check if already friends
            @Suppress("UNCHECKED_CAST")
            val targetFriends = targetDoc.get("friends") as? List<String> ?: emptyList()
            if (targetFriends.contains(currentSession.userId)) {
                return@withContext OperationResult.Error("Kamu dan @$target sudah berteman.")
            }

            // Check if pending request already exists
            val existingReq = firestore.collection("friend_requests")
                .whereEqualTo("fromUid", currentSession.userId)
                .whereEqualTo("toUid", targetUid)
                .whereEqualTo("status", "PENDING")
                .get()
                .await()

            if (!existingReq.isEmpty) {
                return@withContext OperationResult.Error("Permintaan pertemanan sudah pernah dikirim sebelumnya.")
            }

            val reqRef = firestore.collection("friend_requests").document()
            val request = FriendRequest(
                id = reqRef.id,
                fromUid = currentSession.userId,
                fromUsername = currentSession.username,
                fromDisplayName = currentSession.displayName,
                toUid = targetUid,
                toUsername = target,
                status = "PENDING",
                timestamp = System.currentTimeMillis()
            )
            reqRef.set(request).await()

            OperationResult.Success("Permintaan pertemanan berhasil dikirim ke @$target!")
        } catch (e: Exception) {
            e.printStackTrace()
            OperationResult.Error("Gagal mengirim permintaan: ${e.localizedMessage ?: "Terjadi kesalahan"}")
        }
    }

    suspend fun getPendingFriendRequests(): List<FriendRequest> = withContext(Dispatchers.IO) {
        val currentSession = preferences.userSession.firstOrNull() ?: return@withContext emptyList()
        try {
            ensureAuth()
            val query = firestore.collection("friend_requests")
                .whereEqualTo("toUid", currentSession.userId)
                .whereEqualTo("status", "PENDING")
                .get()
                .await()

            query.documents.mapNotNull { doc ->
                val req = doc.toObject(FriendRequest::class.java)?.copy(id = doc.id)
                if (req != null) {
                    val senderDoc = try {
                        firestore.collection("users").document(req.fromUid).get().await()
                    } catch (e: Exception) { null }
                    req.copy(fromAvatarBase64 = senderDoc?.getString("avatarBase64"))
                } else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun acceptFriendRequest(requestId: String, fromUid: String, fromUsername: String): OperationResult = withContext(Dispatchers.IO) {
        val currentSession = preferences.userSession.firstOrNull()
            ?: return@withContext OperationResult.Error("Silakan masuk akun terlebih dahulu.")

        try {
            ensureAuth()
            // Mark request as accepted
            firestore.collection("friend_requests").document(requestId)
                .update("status", "ACCEPTED").await()

            // Add each other to friends array
            firestore.collection("users").document(currentSession.userId)
                .update("friends", FieldValue.arrayUnion(fromUid)).await()

            firestore.collection("users").document(fromUid)
                .update("friends", FieldValue.arrayUnion(currentSession.userId)).await()

            OperationResult.Success("Permintaan diterima! Kamu dan @$fromUsername sekarang berteman.")
        } catch (e: Exception) {
            e.printStackTrace()
            OperationResult.Error("Gagal menerima permintaan: ${e.localizedMessage ?: "Terjadi kesalahan"}")
        }
    }

    suspend fun rejectFriendRequest(requestId: String): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            firestore.collection("friend_requests").document(requestId)
                .update("status", "REJECTED").await()
            OperationResult.Success("Permintaan pertemanan ditolak.")
        } catch (e: Exception) {
            e.printStackTrace()
            OperationResult.Error("Gagal menolak permintaan: ${e.localizedMessage ?: "Terjadi kesalahan"}")
        }
    }

    fun observeIncomingRequestsCount(
        userId: String,
        onCountChanged: (Int) -> Unit
    ): ListenerRegistration {
        return firestore.collection("friend_requests")
            .whereEqualTo("toUid", userId)
            .whereEqualTo("status", "PENDING")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val count = snapshot?.size() ?: 0
                onCountChanged(count)
            }
    }

    suspend fun sendMessage(friendUid: String, text: String, isEmote: Boolean = false): OperationResult = withContext(Dispatchers.IO) {
        val currentSession = preferences.userSession.firstOrNull()
            ?: return@withContext OperationResult.Error("Belum masuk akun.")
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@withContext OperationResult.Error("Pesan tidak boleh kosong.")

        try {
            ensureAuth()
            val chatId = getChatId(currentSession.userId, friendUid)
            val msgRef = firestore.collection("chats").document(chatId).collection("messages").document()
            val msgTime = System.currentTimeMillis()
            val msg = mapOf(
                "id" to msgRef.id,
                "senderUid" to currentSession.userId,
                "senderUsername" to currentSession.username,
                "text" to trimmed,
                "isEmote" to isEmote,
                "timestamp" to msgTime
            )
            val chatMetadata = mapOf(
                "lastMessage" to trimmed,
                "lastSenderUid" to currentSession.userId,
                "lastSenderUsername" to currentSession.username,
                "lastTimestamp" to msgTime,
                "participants" to listOf(currentSession.userId, friendUid)
            )
            val chatRef = firestore.collection("chats").document(chatId)
            firestore.batch()
                .set(msgRef, msg)
                .set(chatRef, chatMetadata, SetOptions.merge())
                .commit()
                .await()

            OperationResult.Success("Terkirim")
        } catch (e: Exception) {
            e.printStackTrace()
            OperationResult.Error("Gagal mengirim pesan: ${e.localizedMessage ?: "Terjadi kesalahan"}")
        }
    }

    fun observeMessages(
        currentUserId: String,
        friendUid: String,
        onMessagesReceived: (List<ChatMessage>) -> Unit
    ): ListenerRegistration {
        val chatId = getChatId(currentUserId, friendUid)
        return firestore.collection("chats")
            .document(chatId)
            .collection("messages")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { doc ->
                    val id = doc.getString("id") ?: doc.id
                    val senderUid = doc.getString("senderUid") ?: return@mapNotNull null
                    val senderUsername = doc.getString("senderUsername") ?: ""
                    val text = doc.getString("text") ?: ""
                    val isEmote = doc.getBoolean("isEmote") ?: false
                    val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                    ChatMessage(id, senderUid, senderUsername, text, isEmote, timestamp)
                } ?: emptyList()
                onMessagesReceived(list)
            }
    }

    suspend fun getFriendsList(): List<FriendProfile> = withContext(Dispatchers.IO) {
        val currentSession = preferences.userSession.firstOrNull() ?: return@withContext emptyList()
        try {
            val currentUserDoc = firestore.collection("users").document(currentSession.userId).get().await()
            @Suppress("UNCHECKED_CAST")
            val friendUids = currentUserDoc.get("friends") as? List<String> ?: emptyList()

            if (friendUids.isEmpty()) return@withContext emptyList()

            val resultList = mutableListOf<FriendProfile>()
            for (fUid in friendUids) {
                try {
                    val fDoc = try {
                        firestore.collection("users").document(fUid).get(com.google.firebase.firestore.Source.SERVER).await()
                    } catch (e: Exception) {
                        firestore.collection("users").document(fUid).get().await()
                    }
                    if (fDoc.exists()) {
                        val streak = readStreakFromProfile(fDoc).info(LocalDate.now())
                        resultList.add(
                            FriendProfile(
                                uid = fUid,
                                username = fDoc.getString("username") ?: "",
                                displayName = fDoc.getString("displayName") ?: "",
                                streakCount = streak.count,
                                isStreakActiveToday = streak.isActiveToday,
                                lastCompletedDate = fDoc.getString("lastCompletedDate") ?: "",
                                avatarBase64 = fDoc.getString("avatarBase64")
                            )
                        )
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            resultList
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun syncCurrentStreakToCloud() = withContext(Dispatchers.IO) {
        val session = preferences.userSession.firstOrNull() ?: return@withContext
        val state = preferences.streakState.firstOrNull() ?: return@withContext
        val streak = state.info(LocalDate.now())

        try {
            firestore.collection("users").document(session.userId).set(
                mapOf(
                    "streakCount" to streak.count,
                    "isStreakActiveToday" to streak.isActiveToday,
                    "lastCompletedDate" to state.lastCompleted?.toString().orEmpty(),
                    "streakProgressCount" to state.count,
                    "streakCoveredDate" to state.coveredThrough?.toString().orEmpty(),
                    "streakRecoveryCount" to (state.recovery?.count ?: 0),
                    "streakRecoveryEnded" to state.recovery?.endedOn?.toString().orEmpty(),
                    "streakRestoreMonth" to state.restoreMonth?.toString().orEmpty(),
                    "streakRestoresUsed" to state.restoresUsed
                ),
                SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun readStreakFromProfile(doc: DocumentSnapshot): StreakState = StreakState.decode(
        count = (doc.getLong("streakProgressCount") ?: doc.getLong("streakCount") ?: 0L).toInt(),
        lastCompleted = doc.getString("lastCompletedDate"),
        coveredThrough = doc.getString("streakCoveredDate"),
        recoveryCount = doc.getLong("streakRecoveryCount")?.toInt() ?: 0,
        recoveryEnded = doc.getString("streakRecoveryEnded"),
        restoreMonth = doc.getString("streakRestoreMonth"),
        restoresUsed = doc.getLong("streakRestoresUsed")?.toInt() ?: 0
    )

    suspend fun createTicTacToeLobby(friendUid: String, friendUsername: String): Pair<OperationResult, String?> = withContext(Dispatchers.IO) {
        val currentSession = preferences.userSession.firstOrNull()
            ?: return@withContext Pair(OperationResult.Error("Belum masuk akun."), null)

        val lobbyId = java.util.UUID.randomUUID().toString().substring(0, 8)
        try {
            ensureAuth()
            val lobbyData = hashMapOf(
                "lobbyId" to lobbyId,
                "hostUid" to currentSession.userId,
                "hostUsername" to currentSession.username,
                "guestUid" to friendUid,
                "guestUsername" to friendUsername,
                "status" to "WAITING",
                "hostReady" to true,
                "guestReady" to false,
                "board" to List(9) { "" },
                "currentTurn" to "X",
                "winner" to "",
                "roundId" to java.util.UUID.randomUUID().toString(),
                "timestamp" to System.currentTimeMillis()
            )

            firestore.collection("tictactoe_lobbies").document(lobbyId).set(lobbyData).await()

            // Send invite link in chat
            sendMessage(friendUid, "[INVITE_TICTACTOE:$lobbyId]", isEmote = false)

            Pair(OperationResult.Success("Undangan dikirim!"), lobbyId)
        } catch (e: Exception) {
            e.printStackTrace()
            Pair(OperationResult.Error("Gagal membuat lobby: ${e.localizedMessage ?: "Terjadi kesalahan"}"), null)
        }
    }

    fun observeLobby(lobbyId: String, onUpdate: (TicTacToeLobby?) -> Unit): ListenerRegistration {
        return firestore.collection("tictactoe_lobbies").document(lobbyId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) {
                    onUpdate(null)
                    return@addSnapshotListener
                }
                val lobby = snapshot.toObject(TicTacToeLobby::class.java)
                onUpdate(lobby)
            }
    }

    suspend fun setGuestReady(lobbyId: String, ready: Boolean): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            firestore.collection("tictactoe_lobbies").document(lobbyId)
                .update("guestReady", ready)
                .await()
            OperationResult.Success("OK")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal")
        }
    }

    suspend fun startLobbyGame(lobbyId: String): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            firestore.collection("tictactoe_lobbies").document(lobbyId)
                .update("status", "PLAYING")
                .await()
            OperationResult.Success("OK")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal")
        }
    }

    suspend fun makeLobbyMove(
        lobbyId: String,
        board: List<String>,
        nextTurn: String,
        winner: String,
        isFinished: Boolean
    ): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            val updates = mutableMapOf<String, Any>(
                "board" to board,
                "currentTurn" to nextTurn
            )
            if (isFinished) {
                updates["status"] = "FINISHED"
                updates["winner"] = winner
            }
            firestore.collection("tictactoe_lobbies").document(lobbyId)
                .update(updates)
                .await()
            OperationResult.Success("OK")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal")
        }
    }

    suspend fun rematchLobby(lobbyId: String): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            val updates = mapOf<String, Any>(
                "board" to List(9) { "" },
                "currentTurn" to "X",
                "winner" to "",
                "status" to "PLAYING",
                "roundId" to java.util.UUID.randomUUID().toString()
            )
            val lobby = firestore.collection("tictactoe_lobbies").document(lobbyId)
            firestore.runTransaction { transaction ->
                if (transaction.get(lobby).getString("status") == "FINISHED") {
                    transaction.update(lobby, updates)
                }
            }.await()
            OperationResult.Success("OK")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal")
        }
    }
}
