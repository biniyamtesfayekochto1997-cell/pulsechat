package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.model.AvatarBadges
import com.example.model.ChatRoom
import com.example.model.DirectoryEntry
import com.example.model.DirectoryHelper
import com.example.model.MessageType
import com.example.model.PulseGift
import com.example.model.RoomMessage
import com.example.model.RoomType
import com.example.model.SavedContact
import com.example.model.UserProfile
import com.example.model.UsernameHelper
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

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
    suspend fun claimBonusCoins(uid: String, amount: Long = 50L): Result<Unit>

    suspend fun resolveRecipient(query: String): Result<DirectoryEntry?>
    fun observeContacts(uid: String): Flow<List<SavedContact>>
    suspend fun saveContact(
        uid: String,
        contactId: String? = null,
        name: String,
        phoneNumber: String,
        username: String = ""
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
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : ChatRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    override suspend fun syncCurrentUserProfile(
        uid: String,
        displayName: String,
        photoUrl: String?,
        phoneNumber: String?
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val safeName = displayName.trim().ifEmpty { "Pulse User" }.take(60)
            val safePhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }
            val safePhone = phoneNumber?.trim()?.take(24).orEmpty()

            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val resolvedName: String
            val resolvedUsername: String
            val resolvedPhone: String
            val resolvedBadge: String

            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>()
                val existingName = existing.getString("displayName").orEmpty()
                resolvedName = if (existingName.isBlank()) {
                    updates["displayName"] = safeName
                    safeName
                } else {
                    existingName
                }
                if (safePhoto != null && existing.getString("photoUrl").isNullOrBlank()) {
                    updates["photoUrl"] = safePhoto
                }
                val existingPhone = existing.getString("phoneNumber").orEmpty()
                resolvedPhone = if (safePhone.isNotEmpty() && existingPhone.isBlank()) {
                    updates["phoneNumber"] = safePhone
                    safePhone
                } else {
                    existingPhone
                }
                val existingBadge = existing.getString("avatarBadge").orEmpty()
                resolvedBadge = if (existingBadge.isBlank()) {
                    updates["avatarBadge"] = AvatarBadges.INITIAL_KEY
                    AvatarBadges.INITIAL_KEY
                } else {
                    existingBadge
                }
                if (existing.getLong("coins") == null) {
                    updates["coins"] = 100L
                }
                resolvedUsername = existing.getString("username").orEmpty()
                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    docRef.update(updates).await()
                }
            } else {
                resolvedName = safeName
                resolvedUsername = ""
                resolvedPhone = safePhone
                resolvedBadge = AvatarBadges.INITIAL_KEY
                val payload = mapOf(
                    "uid" to uid,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "phoneNumber" to safePhone,
                    "statusBio" to "",
                    "avatarBadge" to AvatarBadges.INITIAL_KEY,
                    "coins" to 100L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }

            syncDirectoryEntries(
                uid = uid,
                displayName = resolvedName,
                username = resolvedUsername,
                oldUsername = resolvedUsername,
                phoneNumber = resolvedPhone,
                oldPhoneNumber = resolvedPhone,
                avatarBadge = resolvedBadge
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        username: String,
        statusBio: String,
        phoneNumber: String,
        avatarBadge: String
    ): Result<Unit> {
        val cleanName = displayName.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            return Result.failure(IllegalArgumentException("Display name must be 1 to 60 characters."))
        }
        val cleanUsername = UsernameHelper.normalize(username)
        if (!UsernameHelper.isValidOrBlank(cleanUsername)) {
            return Result.failure(
                IllegalArgumentException("Username must be 3–24 characters using lowercase letters, numbers, or underscores.")
            )
        }
        val cleanBio = statusBio.trim().take(100)
        val cleanPhone = phoneNumber.trim().take(24)
        val cleanBadge = avatarBadge.trim().ifEmpty { AvatarBadges.INITIAL_KEY }.take(16)
        val path = "users/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }

            val userRef = db.collection("users").document(uid)
            var capturedOldUsername = ""
            var capturedOldPhone = ""
            db.runTransaction { transaction ->
                val userSnap = transaction.get(userRef)
                val oldUsername = userSnap.getString("username").orEmpty().trim().lowercase()
                capturedOldUsername = oldUsername
                capturedOldPhone = userSnap.getString("phoneNumber").orEmpty().trim()

                if (cleanUsername.isNotEmpty() && cleanUsername != oldUsername) {
                    val newClaimRef = db.collection("usernames").document(cleanUsername)
                    val newClaimSnap = transaction.get(newClaimRef)
                    if (newClaimSnap.exists() && newClaimSnap.getString("uid") != uid) {
                        throw IllegalStateException("That @username is already taken. Try another one.")
                    }
                }

                val oldClaimSnap = if (oldUsername.isNotEmpty() && oldUsername != cleanUsername) {
                    transaction.get(db.collection("usernames").document(oldUsername))
                } else {
                    null
                }

                if (oldClaimSnap != null && oldClaimSnap.exists() && oldClaimSnap.getString("uid") == uid) {
                    transaction.delete(db.collection("usernames").document(oldUsername))
                }
                if (cleanUsername.isNotEmpty()) {
                    transaction.set(
                        db.collection("usernames").document(cleanUsername),
                        mapOf(
                            "uid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanName,
                        "username" to cleanUsername,
                        "statusBio" to cleanBio,
                        "phoneNumber" to cleanPhone,
                        "avatarBadge" to cleanBadge,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            syncDirectoryEntries(
                uid = uid,
                displayName = cleanName,
                username = cleanUsername,
                oldUsername = capturedOldUsername,
                phoneNumber = cleanPhone,
                oldPhoneNumber = capturedOldPhone,
                avatarBadge = cleanBadge
            )

            runCatching {
                auth.currentUser?.updateProfile(
                    userProfileChangeRequest {
                        this.displayName = cleanName
                    }
                )?.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateUsername(uid: String, rawUsername: String): Result<String> {
        val cleanUsername = UsernameHelper.normalize(rawUsername)
        if (!UsernameHelper.isValidOrBlank(cleanUsername)) {
            return Result.failure(
                IllegalArgumentException("Username must be 3–24 characters using lowercase letters, numbers, or underscores.")
            )
        }
        val path = "users/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val userRef = db.collection("users").document(uid)
            var capturedOldUsername = ""
            var capturedDisplayName = "Pulse User"
            var capturedPhone = ""
            var capturedBadge = AvatarBadges.INITIAL_KEY

            db.runTransaction { transaction ->
                val userSnap = transaction.get(userRef)
                val oldUsername = userSnap.getString("username").orEmpty().trim().lowercase()
                capturedOldUsername = oldUsername
                capturedDisplayName = userSnap.getString("displayName").orEmpty().ifBlank { "Pulse User" }
                capturedPhone = userSnap.getString("phoneNumber").orEmpty()
                capturedBadge = userSnap.getString("avatarBadge").orEmpty().ifBlank { AvatarBadges.INITIAL_KEY }

                if (cleanUsername.isNotEmpty() && cleanUsername != oldUsername) {
                    val newClaimRef = db.collection("usernames").document(cleanUsername)
                    val newClaimSnap = transaction.get(newClaimRef)
                    if (newClaimSnap.exists() && newClaimSnap.getString("uid") != uid) {
                        throw IllegalStateException("That @username is already taken. Try another one.")
                    }
                }

                val oldClaimSnap = if (oldUsername.isNotEmpty() && oldUsername != cleanUsername) {
                    transaction.get(db.collection("usernames").document(oldUsername))
                } else {
                    null
                }

                if (oldClaimSnap != null && oldClaimSnap.exists() && oldClaimSnap.getString("uid") == uid) {
                    transaction.delete(db.collection("usernames").document(oldUsername))
                }
                if (cleanUsername.isNotEmpty()) {
                    transaction.set(
                        db.collection("usernames").document(cleanUsername),
                        mapOf(
                            "uid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.update(
                    userRef,
                    mapOf(
                        "username" to cleanUsername,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            syncDirectoryEntries(
                uid = uid,
                displayName = capturedDisplayName,
                username = cleanUsername,
                oldUsername = capturedOldUsername,
                phoneNumber = capturedPhone,
                oldPhoneNumber = capturedPhone,
                avatarBadge = capturedBadge
            )
            Result.success(cleanUsername)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncDirectoryEntries(
        uid: String,
        displayName: String,
        username: String,
        oldUsername: String,
        phoneNumber: String,
        oldPhoneNumber: String,
        avatarBadge: String
    ) {
        val safeName = displayName.trim().ifEmpty { "Pulse User" }.take(60)
        val safeUsername = UsernameHelper.normalize(username)
        val safeBadge = avatarBadge.trim().ifEmpty { AvatarBadges.INITIAL_KEY }.take(16)
        val entryPayload = mapOf(
            "uid" to uid,
            "displayName" to safeName,
            "username" to safeUsername,
            "avatarBadge" to safeBadge,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val oldUserKey = DirectoryHelper.usernameKey(oldUsername)
        val newUserKey = DirectoryHelper.usernameKey(safeUsername)
        if (oldUserKey != null && oldUserKey != newUserKey) {
            runCatching {
                val snap = db.collection("directory").document(oldUserKey).get().await()
                if (snap.exists() && snap.getString("uid") == uid) {
                    db.collection("directory").document(oldUserKey).delete().await()
                }
            }
        }
        if (newUserKey != null) {
            runCatching {
                val docRef = db.collection("directory").document(newUserKey)
                val snap = docRef.get().await()
                if (!snap.exists() || snap.getString("uid") == uid) {
                    docRef.set(entryPayload).await()
                }
            }
        }

        val oldPhoneKey = DirectoryHelper.phoneHashKey(oldPhoneNumber)
        val newPhoneKey = DirectoryHelper.phoneHashKey(phoneNumber)
        if (oldPhoneKey != null && oldPhoneKey != newPhoneKey) {
            runCatching {
                val snap = db.collection("directory").document(oldPhoneKey).get().await()
                if (snap.exists() && snap.getString("uid") == uid) {
                    db.collection("directory").document(oldPhoneKey).delete().await()
                }
            }
        }
        if (newPhoneKey != null) {
            runCatching {
                val docRef = db.collection("directory").document(newPhoneKey)
                val snap = docRef.get().await()
                if (!snap.exists() || snap.getString("uid") == uid) {
                    docRef.set(entryPayload).await()
                }
            }
        }
    }

    override suspend fun resolveRecipient(query: String): Result<DirectoryEntry?> {
        val keys = DirectoryHelper.lookupKeysForQuery(query)
        if (keys.isEmpty()) return Result.success(null)
        return try {
            requireUserId()
            for (key in keys) {
                val snap = db.collection("directory").document(key).get().await()
                if (snap.exists()) {
                    val entry = snap.toObject(
                        DirectoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (entry != null && entry.uid.isNotBlank()) {
                        return Result.success(entry)
                    }
                }
            }
            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "directory/${keys.first()}")
            Result.failure(e)
        }
    }

    override fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == uid) { "Signed-in user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun claimBonusCoins(uid: String, amount: Long): Result<Unit> {
        require(amount in 1L..50L) { "Bonus amount must be between 1 and 50 coins." }
        val path = "users/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to FieldValue.increment(amount),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeContacts(uid: String): Flow<List<SavedContact>> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == uid) { "Signed-in user mismatch." }
        val path = "users/$uid/contacts"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("contacts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedContact::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveContact(
        uid: String,
        contactId: String?,
        name: String,
        phoneNumber: String,
        username: String
    ): Result<Unit> {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            return Result.failure(IllegalArgumentException("Contact name must be 1 to 60 characters."))
        }
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.length < 3 || cleanPhone.length > 24) {
            return Result.failure(IllegalArgumentException("Enter a valid phone number."))
        }
        val cleanUsername = UsernameHelper.normalize(username)
        if (!UsernameHelper.isValidOrBlank(cleanUsername)) {
            return Result.failure(
                IllegalArgumentException("Username must be 3–24 characters using lowercase letters, numbers, or underscores.")
            )
        }
        val contactsRef = db.collection("users").document(uid).collection("contacts")
        val targetRef = contactId?.takeIf { it.isNotBlank() }?.let { contactsRef.document(it) }
            ?: contactsRef.document()
        val path = "users/$uid/contacts/${targetRef.id}"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }

            val resolvedUid = resolveRecipient(
                if (cleanUsername.isNotEmpty()) "@$cleanUsername" else cleanPhone
            ).getOrNull()?.uid.orEmpty()

            if (!contactId.isNullOrBlank()) {
                targetRef.update(
                    mapOf(
                        "name" to cleanName,
                        "phoneNumber" to cleanPhone,
                        "username" to cleanUsername,
                        "resolvedUid" to resolvedUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                targetRef.set(
                    mapOf(
                        "name" to cleanName,
                        "phoneNumber" to cleanPhone,
                        "username" to cleanUsername,
                        "resolvedUid" to resolvedUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteContact(uid: String, contactId: String): Result<Unit> {
        val path = "users/$uid/contacts/$contactId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            db.collection("users")
                .document(uid)
                .collection("contacts")
                .document(contactId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun ensureDefaultRoom(
        uid: String,
        senderName: String,
        defaultRoomName: String,
        welcomeMessage: String
    ): Result<Unit> {
        val roomsPath = "rooms"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val existingRooms = db.collection(roomsPath)
                .whereArrayContains("memberUids", uid)
                .limit(1)
                .get()
                .await()

            if (existingRooms.isEmpty) {
                createRoomWithId(
                    roomId = "GEN_${uid.take(8)}",
                    uid = uid,
                    senderName = senderName,
                    roomName = defaultRoomName,
                    welcomeMessage = welcomeMessage
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, roomsPath)
            Result.failure(e)
        }
    }

    override fun observeRooms(uid: String): Flow<List<ChatRoom>> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == uid) { "Signed-in user mismatch." }
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { room ->
                        (room.lastMessageAt ?: room.createdAt ?: Timestamp(0, 0)).seconds
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeRoom(roomId: String): Flow<ChatRoom?> = flow {
        val uid = requireUserId()
        require(roomId.isNotBlank()) { "Room ID must not be blank." }
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        ChatRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeMessages(roomId: String, uid: String): Flow<List<RoomMessage>> = flow {
        val signedInUid = requireUserId()
        check(signedInUid == uid) { "Signed-in user mismatch." }
        require(roomId.isNotBlank()) { "Room ID must not be blank." }
        val path = MESSAGES_COLLECTION
        emitAll(
            db.collection(MESSAGES_COLLECTION)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RoomMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.roomId == roomId }
                        .sortedWith(
                            compareBy<RoomMessage> { it.createdAt?.seconds ?: Long.MAX_VALUE }
                                .thenBy { it.createdAt?.nanoseconds ?: Int.MAX_VALUE }
                                .thenBy { it.id }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createRoom(
        uid: String,
        senderName: String,
        roomName: String,
        welcomeMessage: String
    ): Result<String> {
        val cleanName = roomName.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            return Result.failure(IllegalArgumentException("Channel name must be 1 to 60 characters."))
        }
        val joinCode = generateJoinCode()
        return createRoomWithId(
            roomId = joinCode,
            uid = uid,
            senderName = senderName,
            roomName = cleanName,
            welcomeMessage = welcomeMessage
        )
    }

    private suspend fun createRoomWithId(
        roomId: String,
        uid: String,
        senderName: String,
        roomName: String,
        welcomeMessage: String
    ): Result<String> {
        val roomPath = "rooms/$roomId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val safeRoomName = roomName.trim().take(60)
            val safeSender = senderName.trim().ifEmpty { "Pulse User" }.take(60)
            val safeWelcome = welcomeMessage.trim().take(1000)

            val roomRef = db.collection("rooms").document(roomId)
            val msgRef = db.collection(MESSAGES_COLLECTION).document()

            val batch = db.batch()
            batch.set(
                roomRef,
                mapOf(
                    "name" to safeRoomName,
                    "joinCode" to roomId,
                    "createdBy" to uid,
                    "memberUids" to listOf(uid),
                    "roomType" to RoomType.CHANNEL.name,
                    "participantNames" to mapOf(uid to safeSender),
                    "lastMessageText" to safeWelcome.take(200),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                msgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "type" to MessageType.SYSTEM.name,
                    "text" to safeWelcome,
                    "memberUids" to listOf(uid),
                    "reactions" to emptyMap<String, List<String>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomPath)
            Result.failure(e)
        }
    }

    override suspend fun openOrCreateDirectRoom(
        uid: String,
        senderName: String,
        recipientUid: String,
        recipientName: String
    ): Result<String> {
        if (recipientUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Recipient account ID is required."))
        }
        if (recipientUid == uid) {
            return Result.failure(IllegalArgumentException("Cannot open a direct chat with yourself."))
        }
        val roomId = DirectoryHelper.directRoomId(uid, recipientUid)
        val roomPath = "rooms/$roomId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val safeSender = senderName.trim().ifEmpty { "Pulse User" }.take(60)
            val safeRecipient = recipientName.trim().ifEmpty { "Pulse Contact" }.take(60)

            val roomRef = db.collection("rooms").document(roomId)
            val existing = roomRef.get().await()
            if (existing.exists()) {
                val room = existing.toObject(ChatRoom::class.java)
                if (room != null && room.participantNames[uid] != safeSender) {
                    runCatching {
                        roomRef.update(
                            mapOf(
                                "participantNames" to (room.participantNames + (uid to safeSender)),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                return Result.success(roomId)
            }

            val msgRef = db.collection(MESSAGES_COLLECTION).document()
            val starterText = "Direct chat started with $safeRecipient"
            val members = listOf(uid, recipientUid)
            val namesMap = mapOf(uid to safeSender, recipientUid to safeRecipient)

            val batch = db.batch()
            batch.set(
                roomRef,
                mapOf(
                    "name" to safeRecipient,
                    "joinCode" to roomId,
                    "createdBy" to uid,
                    "memberUids" to members,
                    "roomType" to RoomType.DIRECT.name,
                    "participantNames" to namesMap,
                    "lastMessageText" to starterText.take(200),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                msgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "type" to MessageType.SYSTEM.name,
                    "text" to starterText,
                    "memberUids" to members,
                    "reactions" to emptyMap<String, List<String>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomPath)
            Result.failure(e)
        }
    }

    override suspend fun addMemberToRoom(
        uid: String,
        roomId: String,
        phoneOrUsername: String
    ): Result<String> {
        val roomPath = "rooms/$roomId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val entry = resolveRecipient(phoneOrUsername).getOrThrow()
                ?: return Result.failure(
                    IllegalStateException("No PulseChat user found for \"$phoneOrUsername\". Ask them to sign in and set a @username or phone number.")
                )
            val roomRef = db.collection("rooms").document(roomId)
            val roomSnap = roomRef.get().await()
            val room = roomSnap.toObject(ChatRoom::class.java)
                ?: return Result.failure(IllegalStateException("Channel not found."))
            if (room.resolvedRoomType() == RoomType.DIRECT) {
                return Result.failure(IllegalStateException("Cannot add extra members to a 1:1 Direct chat."))
            }
            if (room.createdBy != uid) {
                return Result.failure(IllegalStateException("Only the channel creator can add members directly."))
            }
            if (entry.uid in room.memberUids) {
                return Result.success(entry.displayName)
            }
            if (room.memberUids.size >= 50) {
                return Result.failure(IllegalStateException("This channel has reached its 50-member limit."))
            }
            val updatedMembers = (room.memberUids + entry.uid).distinct()
            val existingMessages = db.collection(MESSAGES_COLLECTION)
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents
                .filter { it.getString("roomId") == roomId }

            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "memberUids" to updatedMembers,
                    "participantNames" to (room.participantNames + (entry.uid to entry.displayName)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            existingMessages.take(400).forEach { msgDoc ->
                @Suppress("UNCHECKED_CAST")
                val msgMembers = (msgDoc.get("memberUids") as? List<String>).orEmpty()
                val nextMsgMembers = (msgMembers + entry.uid).distinct().take(50)
                if (nextMsgMembers != msgMembers) {
                    batch.update(
                        msgDoc.reference,
                        mapOf(
                            "memberUids" to nextMsgMembers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(entry.displayName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomPath)
            Result.failure(e)
        }
    }

    override suspend fun joinRoomByCode(uid: String, rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        if (!ROOM_CODE_REGEX.matches(code)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid 4–32 character alphanumeric room code.")
            )
        }
        val roomPath = "rooms/$code"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val roomRef = db.collection("rooms").document(code)
            val snapshot = roomRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalStateException("No channel found with code $code."))
            }
            val room = snapshot.toObject(ChatRoom::class.java)
                ?: return Result.failure(IllegalStateException("Unable to read channel $code."))
            if (room.resolvedRoomType() == RoomType.DIRECT && uid !in room.memberUids) {
                return Result.failure(IllegalStateException("Direct chats cannot be joined with a code."))
            }
            if (uid in room.memberUids) {
                return Result.success(code)
            }
            if (room.memberUids.size >= 50) {
                return Result.failure(IllegalStateException("This channel has reached its 50-member limit."))
            }
            roomRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomPath)
            Result.failure(e)
        }
    }

    override suspend fun renameRoom(uid: String, roomId: String, newName: String): Result<Unit> {
        val cleanName = newName.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            return Result.failure(IllegalArgumentException("Channel name must be 1 to 60 characters."))
        }
        val roomPath = "rooms/$roomId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomPath)
            Result.failure(e)
        }
    }

    override suspend fun leaveRoom(uid: String, roomId: String): Result<Unit> {
        val roomPath = "rooms/$roomId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val roomRef = db.collection("rooms").document(roomId)
            val room = roomRef.get().await().toObject(ChatRoom::class.java)
                ?: return Result.success(Unit)
            if (room.createdBy == uid && room.memberUids.size <= 1) {
                roomRef.delete().await()
            } else {
                roomRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomPath)
            Result.failure(e)
        }
    }

    private suspend fun resolveLatestRoomMembers(
        roomId: String,
        uid: String,
        fallbackMemberUids: List<String>
    ): Pair<List<String>, Map<String, String>> {
        val snap = runCatching { db.collection("rooms").document(roomId).get().await() }.getOrNull()
        val room = snap?.toObject(ChatRoom::class.java)
        val members = ((room?.memberUids ?: fallbackMemberUids) + uid).distinct().take(50)
        val names = room?.participantNames.orEmpty()
        return members to names
    }

    override suspend fun sendMessage(
        roomId: String,
        uid: String,
        senderName: String,
        text: String,
        memberUids: List<String>
    ): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 1000) {
            return Result.failure(IllegalArgumentException("Message must be between 1 and 1000 characters."))
        }
        val msgPath = MESSAGES_COLLECTION
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val (safeMembers, currentNames) = resolveLatestRoomMembers(roomId, uid, memberUids)
            val safeSender = senderName.trim().ifEmpty { "Pulse User" }.take(60)
            val roomRef = db.collection("rooms").document(roomId)
            val msgRef = db.collection(MESSAGES_COLLECTION).document()

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "type" to MessageType.TEXT.name,
                    "text" to trimmed,
                    "memberUids" to safeMembers,
                    "reactions" to emptyMap<String, List<String>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                roomRef,
                mapOf(
                    "lastMessageText" to trimmed.take(200),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "participantNames" to (currentNames + (uid to safeSender)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgPath)
            Result.failure(e)
        }
    }

    override suspend fun sendGift(
        roomId: String,
        uid: String,
        senderName: String,
        gift: PulseGift,
        memberUids: List<String>,
        currentCoins: Long
    ): Result<Unit> {
        if (currentCoins < gift.cost) {
            return Result.failure(IllegalStateException("Insufficient Pulse Coins."))
        }
        val msgPath = MESSAGES_COLLECTION
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val (safeMembers, currentNames) = resolveLatestRoomMembers(roomId, uid, memberUids)
            val safeSender = senderName.trim().ifEmpty { "Pulse User" }.take(60)
            val giftCaption = "${gift.emoji} Sent ${gift.label}"

            val roomRef = db.collection("rooms").document(roomId)
            val msgRef = db.collection(MESSAGES_COLLECTION).document()
            val userRef = db.collection("users").document(uid)

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "type" to MessageType.GIFT.name,
                    "text" to giftCaption,
                    "giftId" to gift.id,
                    "giftCost" to gift.cost,
                    "memberUids" to safeMembers,
                    "reactions" to emptyMap<String, List<String>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                roomRef,
                mapOf(
                    "lastMessageText" to giftCaption.take(200),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "participantNames" to (currentNames + (uid to safeSender)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "coins" to FieldValue.increment(-gift.cost),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteMessage(roomId: String, messageId: String): Result<Unit> {
        val msgPath = "$MESSAGES_COLLECTION/$messageId"
        return try {
            requireUserId()
            db.collection(MESSAGES_COLLECTION)
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, msgPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleReaction(
        roomId: String,
        messageId: String,
        uid: String,
        emoji: String,
        currentReactions: Map<String, List<String>>
    ): Result<Unit> {
        val msgPath = "$MESSAGES_COLLECTION/$messageId"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }
            val updated = currentReactions.toMutableMap()
            val existingUsers = updated[emoji].orEmpty()
            val nextUsers = if (uid in existingUsers) {
                existingUsers - uid
            } else {
                (existingUsers + uid).distinct()
            }
            if (nextUsers.isEmpty()) {
                updated.remove(emoji)
            } else {
                updated[emoji] = nextUsers
            }
            val bounded = updated.entries.take(8).associate { it.key to it.value }
            db.collection(MESSAGES_COLLECTION)
                .document(messageId)
                .update(
                    mapOf(
                        "reactions" to bounded,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgPath)
            Result.failure(e)
        }
    }

    private fun generateJoinCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }

    companion object {
        private const val MESSAGES_COLLECTION = "pulsechat_messages"
        private val ROOM_CODE_REGEX = Regex("^[A-Za-z0-9_\\-]{4,32}$")
    }
}
