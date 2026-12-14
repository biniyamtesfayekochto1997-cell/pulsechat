package com.aistudio.pulsechat.kxmvcp

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

interface ChatRepository {
    suspend fun syncCurrentUserProfile(
        uid: String,
        displayName: String,
        photoUrl: String?,
        phoneNumber: String? = null
    ): Result<Unit>

    fun observeUserProfile(uid: String): Flow<UserProfile?>

    suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        username: String,
        statusBio: String,
        phoneNumber: String,
        avatarBadge: String
    ): Result<Unit>

    suspend fun updateUsername(uid: String, rawUsername: String): Result<String>

    suspend fun claimBonusCoins(uid: String, amount: Long = 100L): Result<Unit>

    suspend fun resolveRecipient(query: String): Result<DirectoryEntry?>

    fun observeContacts(uid: String): Flow<List<SavedContact>>

    suspend fun saveContact(
        uid: String,
        contactId: String?,
        name: String,
        phoneNumber: String,
        username: String
    ): Result<Unit>

    suspend fun deleteContact(uid: String, contactId: String): Result<Unit>

    suspend fun ensureDefaultRoom(
        uid: String,
        senderName: String,
        defaultRoomName: String,
        welcomeMessage: String
    ): Result<Unit>

    fun observeRooms(uid: String): Flow<List<ChatRoom>>

    fun observeRoom(roomId: String): Flow<ChatRoom?>

    fun observeMessages(roomId: String, uid: String): Flow<List<RoomMessage>>

    suspend fun createRoom(
        uid: String,
        senderName: String,
        roomName: String,
        welcomeMessage: String
    ): Result<String>

    suspend fun openOrCreateDirectRoom(
        uid: String,
        senderName: String,
        recipientUid: String,
        recipientName: String
    ): Result<String>

    suspend fun addMemberToRoom(
        uid: String,
        roomId: String,
        phoneOrUsername: String
    ): Result<String>

    suspend fun joinRoomByCode(uid: String, rawCode: String): Result<String>

    suspend fun renameRoom(uid: String, roomId: String, newName: String): Result<Unit>

    suspend fun leaveRoom(uid: String, roomId: String): Result<Unit>

    suspend fun sendMessage(
        roomId: String,
        uid: String,
        senderName: String,
        text: String,
        memberUids: List<String>
    ): Result<Unit>

    suspend fun sendGift(
        roomId: String,
        uid: String,
        senderName: String,
        gift: PulseGift,
        memberUids: List<String>,
        currentCoins: Long
    ): Result<Unit>

    suspend fun deleteMessage(roomId: String, messageId: String): Result<Unit>

    suspend fun toggleReaction(
        roomId: String,
        messageId: String,
        uid: String,
        emoji: String,
        currentReactions: Map<String, List<String>>
    ): Result<Unit>
}

class FirestoreChatRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ChatRepository {

    private val usersCollection = firestore.collection("users")
    private val directoryCollection = firestore.collection("directory")
    private val roomsCollection = firestore.collection("rooms")

    private fun contactsCollection(uid: String) =
        usersCollection.document(uid).collection("contacts")

    private fun messagesCollection(roomId: String) =
        roomsCollection.document(roomId).collection("messages")

    override suspend fun syncCurrentUserProfile(
        uid: String,
        displayName: String,
        photoUrl: String?,
        phoneNumber: String?
    ): Result<Unit> = runCatching {
        val cleanName = displayName.trim().ifBlank { "Pulse User" }
        val cleanPhone = phoneNumber?.trim().orEmpty()
        val userDocRef = usersCollection.document(uid)
        val snap = userDocRef.get().await()

        val existingCoins = snap.getLong("coins") ?: 100L
        val existingUsername = snap.getString("username").orEmpty()
        val existingBio = snap.getString("statusBio").orEmpty()
        val existingBadge = snap.getString("avatarBadge").orEmpty()
        val existingPhone = snap.getString("phoneNumber").orEmpty().ifBlank { cleanPhone }

        val updates = mutableMapOf<String, Any>(
            "uid" to uid,
            "displayName" to cleanName,
            "coins" to existingCoins,
            "username" to existingUsername,
            "statusBio" to existingBio,
            "phoneNumber" to existingPhone,
            "avatarBadge" to existingBadge,
            "updatedAt" to System.currentTimeMillis()
        )
        if (!photoUrl.isNullOrBlank()) {
            updates["photoUrl"] = photoUrl
        }
        if (!snap.exists()) {
            updates["createdAt"] = System.currentTimeMillis()
        }

        userDocRef.set(updates, SetOptions.merge()).await()

        val dirDoc = mutableMapOf<String, Any>(
            "uid" to uid,
            "displayName" to cleanName,
            "username" to existingUsername,
            "phoneNumber" to existingPhone,
            "updatedAt" to System.currentTimeMillis()
        )
        directoryCollection.document(uid).set(dirDoc, SetOptions.merge()).await()
    }

    override fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        if (uid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = usersCollection.document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(null)
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(null)
                return@addSnapshotListener
            }
            trySend(
                UserProfile(
                    uid = snapshot.getString("uid").orEmpty().ifBlank { uid },
                    displayName = snapshot.getString("displayName").orEmpty().ifBlank { "Pulse User" },
                    username = snapshot.getString("username").orEmpty(),
                    statusBio = snapshot.getString("statusBio").orEmpty(),
                    phoneNumber = snapshot.getString("phoneNumber").orEmpty(),
                    avatarBadge = snapshot.getString("avatarBadge").orEmpty(),
                    coins = snapshot.getLong("coins") ?: 0L
                )
            )
        }
        awaitClose { listener.remove() }
    }

    override suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        username: String,
        statusBio: String,
        phoneNumber: String,
        avatarBadge: String
    ): Result<Unit> = runCatching {
        val cleanName = displayName.trim().ifBlank { "Pulse User" }
        val cleanUsername = username.trim().removePrefix("@").lowercase()
        val cleanBio = statusBio.trim()
        val cleanPhone = phoneNumber.trim()
        val cleanBadge = avatarBadge.trim()

        usersCollection.document(uid).set(
            mapOf(
                "displayName" to cleanName,
                "username" to cleanUsername,
                "statusBio" to cleanBio,
                "phoneNumber" to cleanPhone,
                "avatarBadge" to cleanBadge,
                "updatedAt" to System.currentTimeMillis()
            ),
            SetOptions.merge()
        ).await()

        directoryCollection.document(uid).set(
            mapOf(
                "uid" to uid,
                "displayName" to cleanName,
                "username" to cleanUsername,
                "phoneNumber" to cleanPhone,
                "updatedAt" to System.currentTimeMillis()
            ),
            SetOptions.merge()
        ).await()
    }

    override suspend fun updateUsername(uid: String, rawUsername: String): Result<String> =
        runCatching {
            val clean = rawUsername.trim().removePrefix("@").lowercase()
            require(clean.matches(Regex("^[a-z0-9_]{3,24}$"))) {
                "Username must be 3-24 lowercase letters, numbers, or underscores"
            }
            usersCollection.document(uid).set(
                mapOf("username" to clean, "updatedAt" to System.currentTimeMillis()),
                SetOptions.merge()
            ).await()
            directoryCollection.document(uid).set(
                mapOf("uid" to uid, "username" to clean),
                SetOptions.merge()
            ).await()
            clean
        }

    override suspend fun claimBonusCoins(uid: String, amount: Long): Result<Unit> = runCatching {
        firestore.runTransaction { tx ->
            val ref = usersCollection.document(uid)
            val current = tx.get(ref).getLong("coins") ?: 0L
            tx.set(
                ref,
                mapOf("coins" to (current + amount), "updatedAt" to System.currentTimeMillis()),
                SetOptions.merge()
            )
        }.await()
    }

    override suspend fun resolveRecipient(query: String): Result<DirectoryEntry?> = runCatching {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@runCatching null

        val normalizedUsername = trimmed.removePrefix("@").lowercase()
        val byUsername = directoryCollection
            .whereEqualTo("username", normalizedUsername)
            .limit(1)
            .get()
            .await()
        byUsername.documents.firstOrNull()?.let { doc ->
            return@runCatching DirectoryEntry(
                uid = doc.getString("uid").orEmpty().ifBlank { doc.id },
                displayName = doc.getString("displayName").orEmpty().ifBlank { normalizedUsername },
                username = doc.getString("username").orEmpty(),
                phoneNumber = doc.getString("phoneNumber").orEmpty()
            )
        }

        val byPhone = directoryCollection
            .whereEqualTo("phoneNumber", trimmed)
            .limit(1)
            .get()
            .await()
        byPhone.documents.firstOrNull()?.let { doc ->
            return@runCatching DirectoryEntry(
                uid = doc.getString("uid").orEmpty().ifBlank { doc.id },
                displayName = doc.getString("displayName").orEmpty().ifBlank { trimmed },
                username = doc.getString("username").orEmpty(),
                phoneNumber = doc.getString("phoneNumber").orEmpty()
            )
        }

        null
    }

    override fun observeContacts(uid: String): Flow<List<SavedContact>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = contactsCollection(uid)
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.map { doc ->
                    SavedContact(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        username = doc.getString("username").orEmpty()
                    )
                }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun saveContact(
        uid: String,
        contactId: String?,
        name: String,
        phoneNumber: String,
        username: String
    ): Result<Unit> = runCatching {
        val docId = contactId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        contactsCollection(uid).document(docId).set(
            mapOf(
                "name" to name.trim(),
                "phoneNumber" to phoneNumber.trim(),
                "username" to username.trim().removePrefix("@").lowercase(),
                "updatedAt" to System.currentTimeMillis()
            ),
            SetOptions.merge()
        ).await()
    }

    override suspend fun deleteContact(uid: String, contactId: String): Result<Unit> = runCatching {
        contactsCollection(uid).document(contactId).delete().await()
    }

    override suspend fun ensureDefaultRoom(
        uid: String,
        senderName: String,
        defaultRoomName: String,
        welcomeMessage: String
    ): Result<Unit> = runCatching {
        val existing = roomsCollection
            .whereArrayContains("memberUids", uid)
            .limit(1)
            .get()
            .await()
        if (existing.isEmpty) {
            createRoom(
                uid = uid,
                senderName = senderName,
                roomName = defaultRoomName,
                welcomeMessage = welcomeMessage
            ).getOrThrow()
        }
    }

    override fun observeRooms(uid: String): Flow<List<ChatRoom>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = roomsCollection
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val rooms = snapshot?.documents?.mapNotNull { doc ->
                    val name = doc.getString("name").orEmpty().ifBlank { "Channel" }
                    @Suppress("UNCHECKED_CAST")
                    val members = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                    val ts = doc.getTimestamp("lastMessageAt")
                    ChatRoom(
                        id = doc.id,
                        name = name,
                        memberUids = members,
                        lastMessageAt = ts
                    )
                }.orEmpty()
                trySend(rooms)
            }
        awaitClose { listener.remove() }
    }

    override fun observeRoom(roomId: String): Flow<ChatRoom?> = callbackFlow {
        if (roomId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = roomsCollection.document(roomId).addSnapshotListener { doc, error ->
            if (error != null || doc == null || !doc.exists()) {
                trySend(null)
                return@addSnapshotListener
            }
            @Suppress("UNCHECKED_CAST")
            val members = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            trySend(
                ChatRoom(
                    id = doc.id,
                    name = doc.getString("name").orEmpty().ifBlank { "Channel" },
                    memberUids = members,
                    lastMessageAt = doc.getTimestamp("lastMessageAt")
                )
            )
        }
        awaitClose { listener.remove() }
    }

    override fun observeMessages(roomId: String, uid: String): Flow<List<RoomMessage>> = callbackFlow {
        if (roomId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = messagesCollection(roomId)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val msgs = snapshot?.documents?.map { doc ->
                    @Suppress("UNCHECKED_CAST")
                    val rawReactions = doc.get("reactions") as? Map<String, List<String>> ?: emptyMap()
                    RoomMessage(
                        id = doc.id,
                        senderName = doc.getString("senderName").orEmpty().ifBlank { "User" },
                        text = doc.getString("text").orEmpty(),
                        reactions = rawReactions
                    )
                }.orEmpty()
                trySend(msgs)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun createRoom(
        uid: String,
        senderName: String,
        roomName: String,
        welcomeMessage: String
    ): Result<String> = runCatching {
        val roomId = UUID.randomUUID().toString().take(8).uppercase()
        val code = UUID.randomUUID().toString().take(6).uppercase()
        val cleanName = roomName.trim().ifBlank { "General" }
        val now = System.currentTimeMillis()

        roomsCollection.document(roomId).set(
            mapOf(
                "id" to roomId,
                "name" to cleanName,
                "code" to code,
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "lastMessage" to welcomeMessage.trim(),
                "lastMessageAt" to Timestamp.now(),
                "createdAt" to now
            )
        ).await()

        if (welcomeMessage.isNotBlank()) {
            val msgId = UUID.randomUUID().toString()
            messagesCollection(roomId).document(msgId).set(
                mapOf(
                    "id" to msgId,
                    "roomId" to roomId,
                    "senderUid" to "system",
                    "senderName" to "System",
                    "text" to welcomeMessage.trim(),
                    "timestamp" to now,
                    "isSystem" to true
                )
            ).await()
        }

        roomId
    }

    override suspend fun openOrCreateDirectRoom(
        uid: String,
        senderName: String,
        recipientUid: String,
        recipientName: String
    ): Result<String> = runCatching {
        val pairId = listOf(uid, recipientUid).sorted().joinToString("_")
        val roomId = "dm_${pairId.take(24)}"
        val ref = roomsCollection.document(roomId)
        val snap = ref.get().await()
        if (!snap.exists()) {
            val now = System.currentTimeMillis()
            ref.set(
                mapOf(
                    "id" to roomId,
                    "name" to recipientName.trim().ifBlank { "Direct Chat" },
                    "code" to roomId.takeLast(6).uppercase(),
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid, recipientUid).distinct(),
                    "lastMessage" to "",
                    "lastMessageAt" to Timestamp.now(),
                    "createdAt" to now
                )
            ).await()
        }
        roomId
    }

    override suspend fun addMemberToRoom(
        uid: String,
        roomId: String,
        phoneOrUsername: String
    ): Result<String> = runCatching {
        val target = resolveRecipient(phoneOrUsername).getOrNull()
        val targetUid = target?.uid ?: phoneOrUsername.trim()
        val targetLabel = target?.displayName?.takeIf { it.isNotBlank() } ?: phoneOrUsername.trim()
        require(targetUid.isNotBlank()) { "Recipient not found" }

        firestore.runTransaction { tx ->
            val ref = roomsCollection.document(roomId)
            val snap = tx.get(ref)
            @Suppress("UNCHECKED_CAST")
            val current = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            tx.update(ref, "memberUids", (current + targetUid).distinct())
        }.await()

        targetLabel
    }

    override suspend fun joinRoomByCode(uid: String, rawCode: String): Result<String> = runCatching {
        val cleanCode = rawCode.trim().uppercase()
        require(cleanCode.isNotBlank()) { "Room code is required" }

        val query = roomsCollection.whereEqualTo("code", cleanCode).limit(1).get().await()
        val doc = query.documents.firstOrNull()
            ?: roomsCollection.document(cleanCode).get().await().takeIf { it.exists() }
            ?: error("Room not found")

        firestore.runTransaction { tx ->
            @Suppress("UNCHECKED_CAST")
            val current = (tx.get(doc.reference).get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }.orEmpty()
            tx.update(doc.reference, "memberUids", (current + uid).distinct())
        }.await()

        doc.id
    }

    override suspend fun renameRoom(uid: String, roomId: String, newName: String): Result<Unit> =
        runCatching {
            val clean = newName.trim()
            require(clean.isNotBlank()) { "Name cannot be empty" }
            roomsCollection.document(roomId).set(
                mapOf("name" to clean, "updatedAt" to System.currentTimeMillis()),
                SetOptions.merge()
            ).await()
        }

    override suspend fun leaveRoom(uid: String, roomId: String): Result<Unit> = runCatching {
        firestore.runTransaction { tx ->
            val ref = roomsCollection.document(roomId)
            val snap = tx.get(ref)
            @Suppress("UNCHECKED_CAST")
            val current = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            tx.update(ref, "memberUids", current.filterNot { it == uid })
        }.await()
    }

    override suspend fun sendMessage(
        roomId: String,
        uid: String,
        senderName: String,
        text: String,
        memberUids: List<String>
    ): Result<Unit> = runCatching {
        val clean = text.trim()
        if (clean.isBlank()) return@runCatching
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()

        messagesCollection(roomId).document(msgId).set(
            mapOf(
                "id" to msgId,
                "roomId" to roomId,
                "senderUid" to uid,
                "senderName" to senderName.ifBlank { "User" },
                "text" to clean,
                "timestamp" to now,
                "isSystem" to false
            )
        ).await()

        roomsCollection.document(roomId).set(
            mapOf("lastMessage" to clean, "lastMessageAt" to Timestamp.now()),
            SetOptions.merge()
        ).await()
    }

    private fun resolveGiftCost(gift: PulseGift): Long {
        val prop = runCatching {
            val field = gift.javaClass.declaredFields.firstOrNull {
                it.name.contains("coin", ignoreCase = true) ||
                    it.name.contains("cost", ignoreCase = true) ||
                    it.name.contains("price", ignoreCase = true)
            }
            field?.isAccessible = true
            when (val value = field?.get(gift)) {
                is Number -> value.toLong()
                else -> null
            }
        }.getOrNull()
        return prop ?: 10L
    }

    private fun resolveGiftLabel(gift: PulseGift): String {
        val prop = runCatching {
            val field = gift.javaClass.declaredFields.firstOrNull {
                it.name.equals("name", ignoreCase = true) ||
                    it.name.equals("title", ignoreCase = true) ||
                    it.name.equals("label", ignoreCase = true)
            }
            field?.isAccessible = true
            field?.get(gift)?.toString()
        }.getOrNull()
        return prop?.takeIf { it.isNotBlank() } ?: "Gift"
    }

    override suspend fun sendGift(
        roomId: String,
        uid: String,
        senderName: String,
        gift: PulseGift,
        memberUids: List<String>,
        currentCoins: Long
    ): Result<Unit> = runCatching {
        val giftCost = resolveGiftCost(gift)
        val giftLabel = resolveGiftLabel(gift)
        require(currentCoins >= giftCost) { "Not enough coins" }
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val caption = "${gift.emoji} $giftLabel"

        firestore.runTransaction { tx ->
            val userRef = usersCollection.document(uid)
            val coinsNow = tx.get(userRef).getLong("coins") ?: currentCoins
            require(coinsNow >= giftCost) { "Not enough coins" }
            tx.update(userRef, "coins", coinsNow - giftCost)

            tx.set(
                messagesCollection(roomId).document(msgId),
                mapOf(
                    "id" to msgId,
                    "roomId" to roomId,
                    "senderUid" to uid,
                    "senderName" to senderName.ifBlank { "User" },
                    "text" to caption,
                    "timestamp" to now,
                    "isSystem" to false,
                    "giftName" to giftLabel,
                    "giftEmoji" to gift.emoji,
                    "giftCoins" to giftCost
                )
            )
            tx.set(
                roomsCollection.document(roomId),
                mapOf("lastMessage" to caption, "lastMessageAt" to Timestamp.now()),
                SetOptions.merge()
            )
        }.await()
    }

    override suspend fun deleteMessage(roomId: String, messageId: String): Result<Unit> =
        runCatching {
            messagesCollection(roomId).document(messageId).delete().await()
        }

    override suspend fun toggleReaction(
        roomId: String,
        messageId: String,
        uid: String,
        emoji: String,
        currentReactions: Map<String, List<String>>
    ): Result<Unit> = runCatching {
        val updated = currentReactions.mapValues { it.value.toMutableList() }.toMutableMap()
        val list = updated[emoji].orEmpty().toMutableList()
        if (list.contains(uid)) {
            list.remove(uid)
        } else {
            list.add(uid)
        }
        if (list.isEmpty()) updated.remove(emoji) else updated[emoji] = list

        messagesCollection(roomId).document(messageId).set(
            mapOf("reactions" to updated),
            SetOptions.merge()
        ).await()
    }
}
