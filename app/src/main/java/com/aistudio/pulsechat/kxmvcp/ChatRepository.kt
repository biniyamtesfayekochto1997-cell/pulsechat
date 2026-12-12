package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.util.Log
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

private enum class OperationType {
    GET,
    LIST,
    CREATE,
    UPDATE,
    WRITE,
    DELETE
}

private fun handleFirestoreError(error: Throwable, operation: OperationType, path: String) {
    Log.e("FirestoreChatRepo", "Firestore $operation failed at$path", error)
}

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
                resolvedName = if (existingName
