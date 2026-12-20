package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.net.Uri
import android.widget.Toast
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.util.Locale

internal fun buildTelegramProfileFromDoc(
    uid: String,
    data: Map<String, Any?>,
    isCurrentUser: Boolean,
    fallbackName: String = "",
    fallbackUsername: String = "",
    fallbackPhone: String = "",
    knownContactKeys: Set<String> = emptySet(),
    viewerUid: String = "",
    viewerUsername: String = ""
): TelegramProfileInfo {
    val displayName = (data["displayName"] as? String)?.trim()
        ?: (data["name"] as? String)?.trim()
        ?: fallbackName.trim().ifBlank { "PulseChat User" }

    val rawUname = (data["username"] as? String)?.trim().orEmpty()
        .ifBlank { (data["usernameLower"] as? String)?.trim().orEmpty() }
        .ifBlank { fallbackUsername.trim() }
    val formattedUsername = formatActualUsernameOrEmpty(rawUname)

    val rawPhone = (data["phoneNumber"] as? String)?.trim().orEmpty()
        .ifBlank { (data["phone"] as? String)?.trim().orEmpty() }
        .ifBlank { fallbackPhone.trim() }
    val normalizedPhone = formatPhoneForDisplay(rawPhone)

    val bio = (data["bio"] as? String)?.trim().orEmpty()
    val coins = (data["coins"] as? Number)?.toInt()

    val rawColor = data["avatarColorHex"]
    val avatarColorHex = when (rawColor) {
        is Long -> rawColor
        is Number -> rawColor.toLong()
        else -> AvatarPalette[Math.abs((uid.ifBlank { displayName }).hashCode()) % AvatarPalette.size]
    }
    val avatarBase64 = (data["avatarBase64"] as? String)?.trim().orEmpty()

    val showPhoneLegacy = (data["showPhoneToOthers"] as? Boolean) ?: true
    val showLastSeen = (data["showLastSeenToOthers"] as? Boolean) ?: true

    val phoneVisibility = if (data["phoneVisibility"] != null) {
        PhoneVisibilityMode.fromWire(data["phoneVisibility"] as? String)
    } else if (showPhoneLegacy) {
        PhoneVisibilityMode.EVERYBODY
    } else {
        PhoneVisibilityMode.NOBODY
    }

    val phoneFindability = PhoneFindabilityMode.fromWire(data["phoneFindability"] as? String)
    @Suppress("UNCHECKED_CAST")
    val alwaysAllowPhoneUsers = ((data["alwaysAllowPhoneUsers"] as? List<*>)
        ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
        ?: emptyList()).distinct()

    val canSeePhone = isCurrentUser || canViewerSeePhone(
        visibility = phoneVisibility,
        alwaysAllowList = alwaysAllowPhoneUsers,
        knownContactKeys = knownContactKeys,
        viewerUid = viewerUid,
        viewerUsername = viewerUsername
    )
    val visiblePhone = if (canSeePhone) normalizedPhone else ""

    val lastSeenTs = data["lastSeen"] as? Timestamp
    val lastSeenLabel = when {
        isCurrentUser -> "online"
        !showLastSeen -> "last seen recently"
        lastSeenTs != null -> formatLastSeenText(lastSeenTs)
        else -> "PulseChat member"
    }

    return TelegramProfileInfo(
        uid = uid,
        displayName = displayName,
        username = formattedUsername,
        phoneNumber = visiblePhone,
        bio = bio,
        coins = coins,
        avatarColorHex = avatarColorHex,
        avatarBase64 = avatarBase64,
        isCurrentUser = isCurrentUser,
        lastSeenLabel = lastSeenLabel,
        showPhoneToOthers = phoneVisibility != PhoneVisibilityMode.NOBODY,
        showLastSeenToOthers = showLastSeen,
        phoneVisibility = phoneVisibility,
        phoneFindability = phoneFindability,
        alwaysAllowPhoneUsers = alwaysAllowPhoneUsers
    )
}

internal fun saveUserProfileToFirestore(
    db: FirebaseFirestore,
    uid: String,
    displayName: String,
    username: String,
    phoneNumber: String,
    bio: String,
    avatarColorHex: Long,
    avatarBase64: String? = null,
    showPhoneToOthers: Boolean? = null,
    showLastSeenToOthers: Boolean? = null,
    phoneVisibility: PhoneVisibilityMode? = null,
    phoneFindability: PhoneFindabilityMode? = null,
    alwaysAllowPhoneUsers: List<String>? = null,
    previousUsername: String = "",
    previousPhone: String = "",
    onResult: (Boolean, String) -> Unit
) {
    if (uid.isBlank() || uid == "user_local") {
        onResult(false, "Sign in with a cloud account first to sync profile to Firestore.")
        return
    }
    val cleanName = displayName.trim().ifBlank { "PulseChat User" }
    val cleanHandleKey = normalizeUserKey(username)
    val formattedHandle = if (cleanHandleKey.isNotBlank()) "@$cleanHandleKey" else ""
    val cleanPhone = formatPhoneForDisplay(phoneNumber)
    val cleanBio = bio.trim()
    val prevHandleKey = normalizeUserKey(previousUsername)
    val prevPhoneNorm = formatPhoneForDisplay(previousPhone)

    fun persistProfileDoc() {
        val updates = hashMapOf<String, Any>(
            "uid" to uid,
            "displayName" to cleanName,
            "name" to cleanName,
            "username" to formattedHandle,
            "usernameLower" to cleanHandleKey,
            "phoneNumber" to cleanPhone,
            "bio" to cleanBio,
            "avatarColorHex" to avatarColorHex,
            "lastSeen" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (avatarBase64 != null) {
            updates["avatarBase64"] = avatarBase64
        }
        val resolvedVisibility = phoneVisibility
            ?: if (showPhoneToOthers == false) PhoneVisibilityMode.NOBODY else PhoneVisibilityMode.EVERYBODY
        updates["phoneVisibility"] = resolvedVisibility.wireValue
        updates["showPhoneToOthers"] = resolvedVisibility != PhoneVisibilityMode.NOBODY
        if (phoneFindability != null) {
            updates["phoneFindability"] = phoneFindability.wireValue
        }
        if (alwaysAllowPhoneUsers != null) {
            updates["alwaysAllowPhoneUsers"] = alwaysAllowPhoneUsers
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
        }
        if (showLastSeenToOthers != null) {
            updates["showLastSeenToOthers"] = showLastSeenToOthers
        }

        if (prevHandleKey.isNotBlank() && prevHandleKey != cleanHandleKey) {
            db.collection("usernames").document(prevHandleKey).get()
                .addOnSuccessListener { oldDoc ->
                    if (oldDoc.exists() && oldDoc.getString("uid") == uid) {
                        db.collection("usernames").document(prevHandleKey).delete()
                    }
                }
        }
        if (cleanHandleKey.isNotBlank()) {
            db.collection("usernames").document(cleanHandleKey).set(
                mapOf(
                    "uid" to uid,
                    "username" to formattedHandle,
                    "usernameLower" to cleanHandleKey,
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        }

        val resolvedFindability = phoneFindability ?: PhoneFindabilityMode.EVERYBODY
        if (prevPhoneNorm.isNotBlank() && (prevPhoneNorm != cleanPhone || cleanPhone.isBlank() || resolvedFindability == PhoneFindabilityMode.MY_CONTACTS)) {
            db.collection("phone_index").document(prevPhoneNorm).get()
                .addOnSuccessListener { oldPhoneDoc ->
                    val owner = oldPhoneDoc.getString("ownerUid").orEmpty().ifBlank { oldPhoneDoc.getString("uid").orEmpty() }
                    if (oldPhoneDoc.exists() && owner == uid) {
                        db.collection("phone_index").document(prevPhoneNorm).delete()
                    }
                }
        }
        if (cleanPhone.isNotBlank() && resolvedFindability == PhoneFindabilityMode.EVERYBODY) {
            db.collection("phone_index").document(cleanPhone).set(
                mapOf(
                    "ownerUid" to uid,
                    "uid" to uid,
                    "phoneNumber" to cleanPhone,
                    "displayName" to cleanName,
                    "username" to formattedHandle,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        }

        db.collection("users").document(uid)
            .set(updates, SetOptions.merge())
            .addOnSuccessListener {
                onResult(true, "Profile updated across PulseChat!")
            }
            .addOnFailureListener { e ->
                onResult(false, e.localizedMessage ?: "Failed to update profile.")
            }
    }

    if (cleanHandleKey.isBlank() || cleanHandleKey == prevHandleKey) {
        persistProfileDoc()
        return
    }

    db.collection("usernames").document(cleanHandleKey).get()
        .addOnSuccessListener { doc ->
            val existingOwner = doc.getString("uid").orEmpty()
            if (doc.exists() && existingOwner.isNotBlank() && existingOwner != uid) {
                onResult(false, "$formattedHandle is already taken. Choose another @username.")
            } else {
                persistProfileDoc()
            }
        }
        .addOnFailureListener {
            persistProfileDoc()
        }
}

internal fun parsePhotoStoryDoc(docId: String, data: Map<String, Any?>): PhotoStoryItem? {
    val ownerUid = (data["ownerUid"] as? String)?.trim().orEmpty()
    val imgBase64 = (data["storyImageBase64"] as? String)?.trim().orEmpty()
    if (ownerUid.isBlank() || imgBase64.isBlank()) return null

    val createdAtMillis = when (val raw = data["createdAtMillis"]) {
        is Long -> raw
        is Number -> raw.toLong()
        else -> (data["createdAt"] as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis()
    }
    val expiresAtMillis = when (val raw = data["expiresAtMillis"]) {
        is Long -> raw
        is Number -> raw.toLong()
        else -> createdAtMillis + TWENTY_FOUR_HOURS_MS
    }
    if (expiresAtMillis <= System.currentTimeMillis()) return null

    val ownerName = (data["ownerName"] as? String)?.trim().orEmpty().ifBlank { "PulseChat User" }
    val ownerUsername = formatActualUsernameOrEmpty((data["ownerUsername"] as? String).orEmpty())
    val ownerAvatarBase64 = (data["ownerAvatarBase64"] as? String)?.trim().orEmpty()
    val caption = (data["caption"] as? String)?.trim().orEmpty()

    @Suppress("UNCHECKED_CAST")
    val viewedByUids = ((data["viewedByUids"] as? List<*>)
        ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
        ?: emptyList()).distinct()

    @Suppress("UNCHECKED_CAST")
    val rawViewerNames = data["viewerNamesMap"] as? Map<*, *>
    val viewerNamesMap = mutableMapOf<String, String>()
    rawViewerNames?.forEach { (k, v) ->
        val key = k?.toString()?.trim().orEmpty()
        val valName = v?.toString()?.trim().orEmpty()
        if (key.isNotBlank() && valName.isNotBlank()) {
            viewerNamesMap[key] = valName
        }
    }

    return PhotoStoryItem(
        id = docId,
        ownerUid = ownerUid,
        ownerName = ownerName,
        ownerUsername = ownerUsername,
        ownerAvatarBase64 = ownerAvatarBase64,
        storyImageBase64 = imgBase64,
        caption = caption,
        createdAtMillis = createdAtMillis,
        expiresAtMillis = expiresAtMillis,
        viewedByUids = viewedByUids,
        viewerNamesMap = viewerNamesMap
    )
}

internal fun publishPhotoStoryToFirestore(
    db: FirebaseFirestore,
    context: Context,
    imageUri: Uri,
    caption: String,
    ownerUid: String,
    ownerName: String,
    ownerUsername: String,
    ownerAvatarBase64: String,
    onResult: (Boolean, String) -> Unit
) {
    if (ownerUid.isBlank() || ownerUid == "user_local") {
        onResult(false, "Sign in with your account to share a 24-hour story.")
        return
    }
    val encoded = uriToCompressedBase64(
        context = context,
        uri = imageUri,
        maxDimension = 720,
        quality = 62,
        maxBase64Chars = 340_000
    )
    if (encoded.isNullOrBlank()) {
        onResult(false, "Could not compress story photo (try a smaller image).")
        return
    }
    val nowMs = System.currentTimeMillis()
    val expiresMs = nowMs + TWENTY_FOUR_HOURS_MS
    val docId = "story_${ownerUid}_$nowMs"
    val payload = hashMapOf<String, Any>(
        "id" to docId,
        "ownerUid" to ownerUid,
        "ownerName" to ownerName.trim().ifBlank { "PulseChat User" },
        "ownerUsername" to formatActualUsernameOrEmpty(ownerUsername),
        "ownerAvatarBase64" to ownerAvatarBase64,
        "storyImageBase64" to encoded,
        "caption" to caption.trim().take(180),
        "createdAtMillis" to nowMs,
        "expiresAtMillis" to expiresMs,
        "viewedByUids" to emptyList<String>(),
        "viewerNamesMap" to emptyMap<String, String>(),
        "createdAt" to FieldValue.serverTimestamp()
    )
    db.collection("stories").document(docId)
        .set(payload)
        .addOnSuccessListener {
            onResult(true, "Story posted! Visible for 24 hours.")
        }
        .addOnFailureListener { e ->
            onResult(false, e.localizedMessage ?: "Failed to publish story.")
        }
}

internal fun markStoryViewedInFirestore(
    db: FirebaseFirestore,
    storyId: String,
    viewerUid: String,
    viewerName: String
) {
    if (storyId.isBlank() || viewerUid.isBlank() || viewerUid == "user_local") return
    val cleanViewerName = viewerName.trim().ifBlank { "PulseChat User" }
    db.collection("stories").document(storyId).set(
        mapOf(
            "viewedByUids" to FieldValue.arrayUnion(viewerUid),
            "viewerNamesMap" to mapOf(viewerUid to cleanViewerName)
        ),
        SetOptions.merge()
    )
}

internal fun deleteExpiredOrOwnStoryInFirestore(
    db: FirebaseFirestore,
    storyId: String,
    onResult: (Boolean, String) -> Unit = { _, _ -> }
) {
    if (storyId.isBlank()) return
    db.collection("stories").document(storyId).delete()
        .addOnSuccessListener { onResult(true, "Story removed.") }
        .addOnFailureListener { e -> onResult(false, e.localizedMessage ?: "Failed to remove story.") }
}

internal fun startCallSessionInFirestore(
    db: FirebaseFirestore,
    roomId: String,
    callerUid: String,
    callerName: String,
    calleeUid: String,
    callType: String
) {
    if (roomId.isBlank() || callerUid.isBlank()) return
    val nowMs = System.currentTimeMillis()
    db.collection("rooms").document(roomId).collection("calls").document("active")
        .set(
            mapOf(
                "roomId" to roomId,
                "callerUid" to callerUid,
                "callerName" to callerName.ifBlank { "PulseChat User" },
                "calleeUid" to calleeUid,
                "callType" to callType,
                "status" to "ringing",
                "startedAtMillis" to nowMs,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
}

internal fun updateCallStatusInFirestore(
    db: FirebaseFirestore,
    roomId: String,
    status: String
) {
    if (roomId.isBlank()) return
    db.collection("rooms").document(roomId).collection("calls").document("active")
        .set(
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
}

internal fun ensureGeneralPulseRoomExists(db: FirebaseFirestore, currentUid: String) {
    val safeUid = currentUid.trim().takeIf { it.isNotBlank() && it != "user_local" }
    val memberList = buildList {
        add(GENERAL_PULSE_OWNER_ADMIN_UID)
        if (safeUid != null && safeUid != GENERAL_PULSE_OWNER_ADMIN_UID) {
            add(safeUid)
        }
    }
    val roomRef = db.collection("rooms").document(GENERAL_PULSE_ROOM_ID)
    roomRef.get().addOnSuccessListener { doc ->
        if (!doc.exists()) {
            roomRef.set(
                mapOf(
                    "title" to "General Pulse",
                    "roomKind" to ChatRoomKind.GROUP.wireValue,
                    "description" to "Official PulseChat community hub for announcements, updates, and live chat.",
                    "rulesText" to defaultRulesText(),
                    "joinCode" to GENERAL_PULSE_CODE,
                    "ownerUid" to GENERAL_PULSE_OWNER_ADMIN_UID,
                    "admins" to listOf(GENERAL_PULSE_OWNER_ADMIN_UID),
                    "moderators" to emptyList<String>(),
                    "members" to memberList,
                    "lastMessage" to GENERAL_PULSE_WELCOME,
                    "lastSenderName" to "PulseChat",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            roomRef.collection("messages").limit(1).get().addOnSuccessListener { msgSnap ->
                if (msgSnap.isEmpty) {
                    roomRef.collection("messages").add(
                        mapOf(
                            "senderId" to "system_pulse",
                            "senderName" to "PulseChat",
                            "text" to GENERAL_PULSE_WELCOME,
                            "imageBase64" to "",
                            "seenBy" to listOf("system_pulse"),
                            "reactions" to emptyMap<String, List<String>>(),
                            "edited" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        } else {
            val updates = mutableMapOf<String, Any>(
                "title" to (doc.getString("title")?.takeIf { it.isNotBlank() } ?: "General Pulse"),
                "roomKind" to (doc.getString("roomKind")?.takeIf { it.isNotBlank() } ?: ChatRoomKind.GROUP.wireValue),
                "joinCode" to GENERAL_PULSE_CODE,
                "ownerUid" to GENERAL_PULSE_OWNER_ADMIN_UID,
                "admins" to FieldValue.arrayUnion(GENERAL_PULSE_OWNER_ADMIN_UID)
            )
            if (safeUid != null) {
                updates["members"] = FieldValue.arrayUnion(GENERAL_PULSE_OWNER_ADMIN_UID, safeUid)
            } else {
                updates["members"] = FieldValue.arrayUnion(GENERAL_PULSE_OWNER_ADMIN_UID)
            }
            if (doc.getString("rulesText").isNullOrBlank()) {
                updates["rulesText"] = defaultRulesText()
            }
            roomRef.set(updates, SetOptions.merge())
        }
    }
}

internal fun ensureFileSaverRoomForUser(
    db: FirebaseFirestore,
    uid: String,
    onReady: (String) -> Unit = {}
) {
    val cleanUid = uid.trim()
    if (cleanUid.isBlank() || cleanUid == "user_local") {
        onReady("saved_local")
        return
    }
    val saverId = fileSaverRoomIdForUser(cleanUid)
    val roomRef = db.collection("rooms").document(saverId)
    roomRef.get().addOnSuccessListener { doc ->
        if (!doc.exists()) {
            roomRef.set(
                mapOf(
                    "title" to "File Saver",
                    "roomKind" to ChatRoomKind.GROUP.wireValue,
                    "description" to "Private cloud File Saver for your photos, notes, and files.",
                    "ownerUid" to cleanUid,
                    "members" to listOf(cleanUid),
                    "lastMessage" to "Save photos, notes, and files here anytime.",
                    "lastSenderName" to "File Saver",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        } else {
            roomRef.set(
                mapOf(
                    "title" to "File Saver",
                    "ownerUid" to cleanUid,
                    "members" to FieldValue.arrayUnion(cleanUid)
                ),
                SetOptions.merge()
            )
        }
        if (cleanUid != "user_local") {
            db.collection("users").document(cleanUid).set(
                mapOf("joinedRooms" to FieldValue.arrayUnion(saverId)),
                SetOptions.merge()
            )
        }
        onReady(saverId)
    }.addOnFailureListener {
        onReady(saverId)
    }
}

internal fun createRoomInFirestore(
    db: FirebaseFirestore,
    context: Context,
    titleInput: String,
    kind: ChatRoomKind,
    descriptionInput: String,
    rulesInput: String,
    creatorUid: String,
    onCreated: (String, String) -> Unit
) {
    val cleanTitle = titleInput.trim()
    if (cleanTitle.isEmpty()) {
        Toast.makeText(context, "Please enter a ${kind.label.lowercase()} name", Toast.LENGTH_SHORT).show()
        return
    }
    val slug = cleanTitle.lowercase(Locale.getDefault())
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(24)
        .ifEmpty { kind.wireValue }
    val prefix = if (kind == ChatRoomKind.CHANNEL) "ch" else "room"
    val roomId = "${prefix}_${slug}_${(100..999).random()}"
    val joinCode = (100000..999999).random().toString()
    val cleanDescription = descriptionInput.trim().ifBlank {
        if (kind == ChatRoomKind.CHANNEL) {
            "Official $cleanTitle broadcast channel on PulseChat."
        } else {
            "Community group for $cleanTitle on PulseChat."
        }
    }
    val cleanRules = rulesInput.trim().ifBlank { defaultRulesText() }
    val safeCreatorUid = creatorUid.trim().takeIf { it.isNotBlank() && it != "user_local" }
    val initialMembers = buildList {
        if (safeCreatorUid != null) add(safeCreatorUid)
        if (!contains(GENERAL_PULSE_OWNER_ADMIN_UID)) add(GENERAL_PULSE_OWNER_ADMIN_UID)
    }
    val initialAdmins = buildList {
        if (safeCreatorUid != null) add(safeCreatorUid)
        if (!contains(GENERAL_PULSE_OWNER_ADMIN_UID)) add(GENERAL_PULSE_OWNER_ADMIN_UID)
    }
    val welcomeText = if (kind == ChatRoomKind.CHANNEL) {
        "Channel \"$cleanTitle\" created. Admins can post updates here."
    } else {
        "Group \"$cleanTitle\" created. Join code: $joinCode"
    }

    db.collection("rooms").document(roomId)
        .set(
            mapOf(
                "title" to cleanTitle,
                "roomKind" to kind.wireValue,
                "description" to cleanDescription,
                "rulesText" to cleanRules,
                "joinCode" to joinCode,
                "ownerUid" to (safeCreatorUid ?: GENERAL_PULSE_OWNER_ADMIN_UID),
                "admins" to initialAdmins,
                "moderators" to emptyList<String>(),
                "members" to initialMembers,
                "lastMessage" to welcomeText,
                "lastSenderName" to "PulseChat",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        .addOnSuccessListener {
            if (safeCreatorUid != null) {
                db.collection("users").document(safeCreatorUid)
                    .set(mapOf("joinedRooms" to FieldValue.arrayUnion(roomId)), SetOptions.merge())
            }
            db.collection("rooms").document(roomId).collection("messages")
                .add(
                    mapOf(
                        "senderId" to "system_pulse",
                        "senderName" to "PulseChat",
                        "text" to welcomeText,
                        "imageBase64" to "",
                        "seenBy" to listOf("system_pulse"),
                        "reactions" to emptyMap<String, List<String>>(),
                        "edited" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            Toast.makeText(
                context,
                "${kind.label} \"$cleanTitle\" created (Code: $joinCode)",
                Toast.LENGTH_LONG
            ).show()
            onCreated(roomId, cleanTitle)
        }
        .addOnFailureListener { e ->
            Toast.makeText(context, "Failed to create ${kind.label.lowercase()}: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
}

internal fun joinRoomByCodeInFirestore(
    db: FirebaseFirestore,
    context: Context,
    codeInput: String,
    userUid: String,
    onJoined: (String, String) -> Unit
) {
    val cleanCode = codeInput.trim().uppercase(Locale.getDefault())
    if (cleanCode.isEmpty()) {
        Toast.makeText(context, "Enter a room or channel join code", Toast.LENGTH_SHORT).show()
        return
    }
    db.collection("rooms")
        .whereEqualTo("joinCode", cleanCode)
        .limit(1)
        .get()
        .addOnSuccessListener { snap ->
            val doc = snap.documents.firstOrNull()
            if (doc == null) {
                Toast.makeText(context, "No room found with code \"$cleanCode\"", Toast.LENGTH_SHORT).show()
                return@addOnSuccessListener
            }
            val roomId = doc.id
            val roomTitle = doc.getString("title")?.takeIf { it.isNotBlank() } ?: roomId
            val kind = ChatRoomKind.fromWire(doc.getString("roomKind"))
            val safeUid = userUid.trim().takeIf { it.isNotBlank() && it != "user_local" }
            if (safeUid != null) {
                db.collection("rooms").document(roomId)
                    .set(
                        mapOf(
                            "members" to FieldValue.arrayUnion(safeUid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                db.collection("users").document(safeUid)
                    .set(mapOf("joinedRooms" to FieldValue.arrayUnion(roomId)), SetOptions.merge())
            }
            Toast.makeText(context, "Joined ${kind.label.lowercase()} \"$roomTitle\"", Toast.LENGTH_SHORT).show()
            onJoined(roomId, roomTitle)
        }
        .addOnFailureListener { e ->
            Toast.makeText(context, "Join failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
}
