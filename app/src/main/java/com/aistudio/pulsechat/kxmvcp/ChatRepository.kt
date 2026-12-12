package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import com.aistudio.pulsechat.kxmvcp.R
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
        val safeName
