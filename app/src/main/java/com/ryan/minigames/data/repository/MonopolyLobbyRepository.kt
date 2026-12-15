package com.ryan.minigames.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.game.monopoly.MonopolyEngine
import com.ryan.minigames.game.monopoly.MonopolyPlayer
import com.ryan.minigames.game.monopoly.PawnColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class MonopolySlot(
    val id: String = "",
    val name: String = "",
    val isBot: Boolean = false,
    val pawnIndex: Int = 0,
    val isReady: Boolean = false
)

data class MonopolyLobby(
    val lobbyId: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val hostUsername: String = "",
    val status: String = "WAITING", // WAITING, PLAYING, FINISHED, CLOSED
    val slots: List<MonopolySlot> = emptyList(),
    val invitedUids: List<String> = emptyList(),
    val serializedState: String = "",
    val revision: Long = 0L,
    val lastActorUid: String = "",
    val lastSound: String = "",
    val createdAt: Long = 0L
)

class MonopolyLobbyRepository(
    private val preferences: GamePreferences
) {
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private suspend fun ensureAuth() {
        if (auth.currentUser == null) {
            try {
                auth.signInAnonymously().await()
            } catch (_: Exception) {
            }
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }

    private fun parseLobby(id: String, data: Map<String, Any>?): MonopolyLobby? {
        if (data == null) return null
        val hostUid = data["hostUid"] as? String ?: ""
        val rawSlots = data["slots"] as? List<*> ?: emptyList<Any>()
        val slots = rawSlots.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val slotId = m["id"] as? String ?: ""
            val isBot = m["isBot"] as? Boolean ?: false
            val defaultReady = isBot || slotId == hostUid
            MonopolySlot(
                id = slotId,
                name = m["name"] as? String ?: "Pemain",
                isBot = isBot,
                pawnIndex = (m["pawnIndex"] as? Number)?.toInt() ?: idx,
                isReady = m["isReady"] as? Boolean ?: defaultReady
            )
        }
        val invited = (data["invitedUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return MonopolyLobby(
            lobbyId = id,
            roomCode = data["roomCode"] as? String ?: id,
            hostUid = hostUid,
            hostUsername = data["hostUsername"] as? String ?: "",
            status = data["status"] as? String ?: "WAITING",
            slots = slots,
            invitedUids = invited,
            serializedState = data["serializedState"] as? String ?: "",
            revision = (data["revision"] as? Number)?.toLong() ?: 0L,
            lastActorUid = data["lastActorUid"] as? String ?: "",
            lastSound = data["lastSound"] as? String ?: "",
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun slotToMap(slot: MonopolySlot): Map<String, Any> = mapOf(
        "id" to slot.id,
        "name" to slot.name,
        "isBot" to slot.isBot,
        "pawnIndex" to slot.pawnIndex,
        "isReady" to slot.isReady
    )

    suspend fun createLobby(invitedFriends: List<FriendProfile> = emptyList()): Pair<OperationResult, String?> =
        withContext(Dispatchers.IO) {
            try {
                ensureAuth()
                val session = preferences.userSession.firstOrNull()
                    ?: return@withContext OperationResult.Error("Silakan login terlebih dahulu") to null
                val roomCode = generateRoomCode()
                val hostSlot = MonopolySlot(
                    id = session.userId,
                    name = session.username,
                    isBot = false,
                    pawnIndex = 0,
                    isReady = true
                )
                val data = hashMapOf<String, Any>(
                    "roomCode" to roomCode,
                    "hostUid" to session.userId,
                    "hostUsername" to session.username,
                    "status" to "WAITING",
                    "slots" to listOf(slotToMap(hostSlot)),
                    "invitedUids" to invitedFriends.map { it.uid },
                    "serializedState" to "",
                    "revision" to 0L,
                    "lastActorUid" to session.userId,
                    "lastSound" to "",
                    "createdAt" to System.currentTimeMillis()
                )
                firestore.collection("monopoly_lobbies").document(roomCode).set(data).await()
                OperationResult.Success("Room Monopoli $roomCode dibuat!") to roomCode
            } catch (e: Exception) {
                OperationResult.Error(e.localizedMessage ?: "Gagal membuat room Monopoli") to null
            }
        }

    suspend fun inviteFriendToLobby(lobbyId: String, friendUid: String): OperationResult =
        withContext(Dispatchers.IO) {
            try {
                ensureAuth()
                firestore.collection("monopoly_lobbies").document(lobbyId)
                    .update("invitedUids", FieldValue.arrayUnion(friendUid))
                    .await()
                OperationResult.Success("Undangan terkirim!")
            } catch (e: Exception) {
                OperationResult.Error(e.localizedMessage ?: "Gagal mengundang teman")
            }
        }

    suspend fun joinLobbyByCode(code: String): Pair<OperationResult, MonopolyLobby?> =
        withContext(Dispatchers.IO) {
            try {
                ensureAuth()
                val session = preferences.userSession.firstOrNull()
                    ?: return@withContext OperationResult.Error("Silakan login terlebih dahulu") to null
                val clean = code.trim().uppercase()
                if (clean.isEmpty()) return@withContext OperationResult.Error("Kode room kosong") to null

                val ref = firestore.collection("monopoly_lobbies").document(clean)
                var joinedLobby: MonopolyLobby? = null
                var errMsg: String? = null

                firestore.runTransaction { tx ->
                    val snap = tx.get(ref)
                    if (!snap.exists()) {
                        errMsg = "Room $clean tidak ditemukan."
                        return@runTransaction
                    }
                    val lobby = parseLobby(snap.id, snap.data)
                    if (lobby == null) {
                        errMsg = "Data room tidak valid."
                        return@runTransaction
                    }
                    if (lobby.status == "CLOSED") {
                        errMsg = "Room sudah ditutup oleh Host."
                        return@runTransaction
                    }
                    val alreadyIn = lobby.slots.any { it.id == session.userId }
                    if (alreadyIn) {
                        joinedLobby = lobby
                        return@runTransaction
                    }
                    if (lobby.status != "WAITING") {
                        errMsg = "Permainan di room ini sudah berjalan."
                        return@runTransaction
                    }
                    if (lobby.slots.size >= 4) {
                        errMsg = "Room sudah penuh (maksimal 4 pemain)."
                        return@runTransaction
                    }
                    val usedPawns = lobby.slots.map { it.pawnIndex }.toSet()
                    val nextPawn = (0..3).firstOrNull { it !in usedPawns } ?: lobby.slots.size
                    val newSlot = MonopolySlot(
                        id = session.userId,
                        name = session.username,
                        isBot = false,
                        pawnIndex = nextPawn,
                        isReady = false // Guest must explicitly press READY before Host can start!
                    )
                    val updatedSlots = lobby.slots + newSlot
                    tx.update(ref, "slots", updatedSlots.map(::slotToMap))
                    joinedLobby = lobby.copy(slots = updatedSlots)
                }.await()

                if (errMsg != null) {
                    OperationResult.Error(errMsg!!) to null
                } else {
                    OperationResult.Success("Berhasil masuk room!") to joinedLobby
                }
            } catch (e: Exception) {
                OperationResult.Error(e.localizedMessage ?: "Gagal gabung room") to null
            }
        }

    suspend fun addBotToLobby(lobbyId: String): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            val ref = firestore.collection("monopoly_lobbies").document(lobbyId)
            val botNames = listOf("Bot Budi", "Bot Siti", "Bot Agus", "Bot Dewi")
            var errMsg: String? = null
            firestore.runTransaction { tx ->
                val snap = tx.get(ref)
                val lobby = parseLobby(snap.id, snap.data) ?: return@runTransaction
                if (lobby.status != "WAITING") return@runTransaction
                if (lobby.slots.size >= 4) {
                    errMsg = "Room sudah penuh (4 pemain)."
                    return@runTransaction
                }
                val usedPawns = lobby.slots.map { it.pawnIndex }.toSet()
                val nextPawn = (0..3).firstOrNull { it !in usedPawns } ?: lobby.slots.size
                val botNum = lobby.slots.count { it.isBot } + 1
                val usedNames = lobby.slots.map { it.name }.toSet()
                val botName = botNames.firstOrNull { it !in usedNames } ?: "Bot $botNum"
                val botSlot = MonopolySlot(
                    id = "bot_${System.currentTimeMillis()}_$nextPawn",
                    name = botName,
                    isBot = true,
                    pawnIndex = nextPawn,
                    isReady = true
                )
                val updated = lobby.slots + botSlot
                tx.update(ref, "slots", updated.map(::slotToMap))
            }.await()
            if (errMsg != null) OperationResult.Error(errMsg!!) else OperationResult.Success("Bot ditambahkan")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal menambah bot")
        }
    }

    suspend fun removeBotFromLobby(lobbyId: String, botId: String): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            val ref = firestore.collection("monopoly_lobbies").document(lobbyId)
            firestore.runTransaction { tx ->
                val snap = tx.get(ref)
                val lobby = parseLobby(snap.id, snap.data) ?: return@runTransaction
                if (lobby.status != "WAITING") return@runTransaction
                val updated = lobby.slots.filterNot { it.id == botId && it.isBot }
                tx.update(ref, "slots", updated.map(::slotToMap))
            }.await()
            OperationResult.Success("Bot dihapus")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal menghapus bot")
        }
    }

    suspend fun toggleGuestReady(lobbyId: String, userId: String): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            val ref = firestore.collection("monopoly_lobbies").document(lobbyId)
            firestore.runTransaction { tx ->
                val snap = tx.get(ref)
                val lobby = parseLobby(snap.id, snap.data) ?: return@runTransaction
                if (lobby.status != "WAITING") return@runTransaction
                val updated = lobby.slots.map { slot ->
                    if (slot.id == userId && !slot.isBot && slot.id != lobby.hostUid) {
                        slot.copy(isReady = !slot.isReady)
                    } else slot
                }
                tx.update(ref, "slots", updated.map(::slotToMap))
            }.await()
            OperationResult.Success("Status siap diperbarui")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal mengubah status siap")
        }
    }

    suspend fun startGame(lobbyId: String, hostUid: String): OperationResult = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            val ref = firestore.collection("monopoly_lobbies").document(lobbyId)
            var errMsg: String? = null
            firestore.runTransaction { tx ->
                val snap = tx.get(ref)
                val lobby = parseLobby(snap.id, snap.data) ?: return@runTransaction
                if (lobby.slots.size < 2) {
                    errMsg = "Minimal 2 pemain untuk memulai!"
                    return@runTransaction
                }
                val unreadyGuests = lobby.slots.filter { !it.isBot && it.id != lobby.hostUid && !it.isReady }
                if (unreadyGuests.isNotEmpty()) {
                    errMsg = "Menunggu semua tamu menekan tombol SIAP!"
                    return@runTransaction
                }
                val players = lobby.slots.map { slot ->
                    MonopolyPlayer(
                        id = slot.id,
                        name = slot.name,
                        isBot = slot.isBot,
                        pawnColor = PawnColor.fromIndex(slot.pawnIndex)
                    )
                }
                val engine = MonopolyEngine(players)
                tx.update(
                    ref,
                    mapOf(
                        "status" to "PLAYING",
                        "serializedState" to engine.serializeState(),
                        "revision" to engine.revision,
                        "lastActorUid" to hostUid,
                        "lastSound" to ""
                    )
                )
            }.await()
            if (errMsg != null) OperationResult.Error(errMsg!!) else OperationResult.Success("Game dimulai!")
        } catch (e: Exception) {
            OperationResult.Error(e.localizedMessage ?: "Gagal memulai game")
        }
    }

    suspend fun pushEngineState(
        lobbyId: String,
        engine: MonopolyEngine,
        actorUid: String,
        soundName: String = ""
    ) = withContext(Dispatchers.IO) {
        try {
            ensureAuth()
            val nextStatus = if (engine.winnerId != null) "FINISHED" else "PLAYING"
            firestore.collection("monopoly_lobbies").document(lobbyId)
                .update(
                    mapOf(
                        "status" to nextStatus,
                        "serializedState" to engine.serializeState(),
                        "revision" to engine.revision,
                        "lastActorUid" to actorUid,
                        "lastSound" to soundName
                    )
                )
                .await()
        } catch (_: Exception) {
        }
    }

    suspend fun leaveLobby(
        lobbyId: String,
        userId: String,
        isHost: Boolean,
        forfeitInGame: Boolean = true
    ) = withContext(Dispatchers.IO) {
        if (lobbyId.isEmpty()) return@withContext
        try {
            ensureAuth()
            val ref = firestore.collection("monopoly_lobbies").document(lobbyId)
            var shouldDelete = false
            firestore.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction
                val lobby = parseLobby(snap.id, snap.data) ?: return@runTransaction
                when (lobby.status) {
                    "WAITING" -> {
                        if (isHost) {
                            val remainingHumans = lobby.slots.count { !it.isBot && it.id != userId }
                            if (remainingHumans == 0) {
                                shouldDelete = true
                            } else {
                                tx.update(ref, "status", "CLOSED")
                            }
                        } else {
                            val updatedSlots = lobby.slots.filterNot { it.id == userId }
                            val updatedInvites = lobby.invitedUids.filterNot { it == userId }
                            tx.update(
                                ref,
                                mapOf(
                                    "slots" to updatedSlots.map(::slotToMap),
                                    "invitedUids" to updatedInvites
                                )
                            )
                        }
                    }
                    "PLAYING" -> {
                        if (!forfeitInGame) {
                            // Temporary exit to menu: keep player active so they can rejoin with room code!
                            return@runTransaction
                        }
                        // Forfeit / permanent leave: mark leaving player bankrupt; remaining keep playing!
                        val engine = MonopolyEngine.deserializeState(lobby.serializedState)
                        if (engine != null) {
                            engine.declareBankruptcy(userId, dueToLeave = true)
                            val nextStatus = if (engine.winnerId != null) "FINISHED" else "PLAYING"
                            tx.update(
                                ref,
                                mapOf(
                                    "status" to nextStatus,
                                    "serializedState" to engine.serializeState(),
                                    "revision" to engine.revision,
                                    "lastActorUid" to userId,
                                    "lastSound" to "BANKRUPT"
                                )
                            )
                        }
                    }
                    else -> {
                        if (isHost) shouldDelete = true
                    }
                }
            }.await()
            if (shouldDelete) {
                ref.delete().await()
            }
        } catch (_: Exception) {
        }
    }

    fun observeLobby(lobbyId: String): Flow<MonopolyLobby?> = callbackFlow {
        val listener = firestore.collection("monopoly_lobbies").document(lobbyId)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                if (snap == null) return@addSnapshotListener
                if (!snap.exists()) {
                    // Ignore initial stale local cache miss right after Guest joins a room!
                    if (snap.metadata.isFromCache) return@addSnapshotListener
                    trySend(null)
                } else {
                    trySend(parseLobby(snap.id, snap.data))
                }
            }
        awaitClose { listener.remove() }
    }

    fun observeIncomingInvites(myUid: String): Flow<List<MonopolyLobby>> = callbackFlow {
        if (myUid.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = firestore.collection("monopoly_lobbies")
            .whereArrayContains("invitedUids", myUid)
            .addSnapshotListener { snaps, err ->
                if (err != null) return@addSnapshotListener
                val now = System.currentTimeMillis()
                val invites = snaps?.documents?.mapNotNull { doc ->
                    val lobby = parseLobby(doc.id, doc.data) ?: return@mapNotNull null
                    val recent = (now - lobby.createdAt) < 10 * 60 * 1000L
                    val alreadyJoined = lobby.slots.any { it.id == myUid }
                    if (lobby.status == "WAITING" && recent && !alreadyJoined && lobby.slots.size < 4) lobby else null
                } ?: emptyList()
                trySend(invites)
            }
        awaitClose { listener.remove() }
    }
}
