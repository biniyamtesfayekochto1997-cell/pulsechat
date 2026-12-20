package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.util.Base64
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

internal val AvatarPalette = listOf(
    0xFF22C55E,
    0xFF3B82F6,
    0xFFF59E0B,
    0xFFEC4899,
    0xFF8B5CF6
)

internal const val GENERAL_PULSE_ROOM_ID = "general_pulse"
internal const val GENERAL_PULSE_CODE = "PULSE1"
internal const val GENERAL_PULSE_OWNER_ADMIN_UID = "7sJM2eMy3TN8MJPUsGNVjihix9n2"
internal const val GENERAL_PULSE_WELCOME =
    "Welcome to PulseChat! Real-time cloud sync, Pulse Gifts, and low-data messaging are ready."
internal const val PULSE_NOTIFICATION_CHANNEL_ID = "pulsechat_messages_channel"
internal const val TWENTY_FOUR_HOURS_MS = 24L * 3600L * 1000L

internal val DEFAULT_GROUP_RULES = listOf(
    "1. Respect every member.",
    "2. No harassment, bullying, threats, or hate speech.",
    "3. No spam or repeated unwanted messages.",
    "4. No scams, impersonation, or fraudulent links.",
    "5. Do not share another person's private information without permission.",
    "6. Do not share illegal or harmful content.",
    "7. Avoid unrelated advertisements and unwanted promotions.",
    "8. Respect copyright and other people's content.",
    "9. Follow administrator and moderator instructions.",
    "10. Repeated violations may result in warnings, temporary restrictions, or removal."
)

internal fun defaultRulesText(): String = DEFAULT_GROUP_RULES.joinToString("\n")

internal fun fileSaverRoomIdForUser(uid: String): String {
    val clean = uid.trim()
    return if (clean.isNotBlank() && clean != "user_local") "saved_$clean" else "saved_local"
}

internal fun isFileSaverRoomId(roomId: String): Boolean {
    return roomId.trim().startsWith("saved_")
}

internal data class PhotoStoryItem(
    val id: String,
    val ownerUid: String,
    val ownerName: String,
    val ownerUsername: String,
    val ownerAvatarBase64: String,
    val storyImageBase64: String,
    val caption: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val viewedByUids: List<String> = emptyList(),
    val viewerNamesMap: Map<String, String> = emptyMap()
)

internal data class ActiveCallSession(
    val roomId: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val calleeUid: String = "",
    val callType: String = "audio",
    val status: String = "idle",
    val startedAtMillis: Long = 0L
)

internal enum class GroupRole(val label: String, val rank: Int) {
    OWNER("Owner", 4),
    ADMIN("Admin", 3),
    MODERATOR("Moderator", 2),
    MEMBER("Member", 1)
}

internal enum class ChatRoomKind(val wireValue: String, val label: String, val badgeSymbol: String) {
    GROUP("group", "Group", "👥"),
    CHANNEL("channel", "Channel", "📢");

    companion object {
        fun fromWire(raw: String?): ChatRoomKind {
            return if (raw?.trim()?.lowercase() == "channel") CHANNEL else GROUP
        }
    }
}

internal enum class PhoneVisibilityMode(val wireValue: String, val label: String) {
    EVERYBODY("everybody", "Everybody"),
    MY_CONTACTS("my_contacts", "My Contacts"),
    NOBODY("nobody", "Nobody");

    companion object {
        fun fromWire(raw: String?): PhoneVisibilityMode {
            return entries.firstOrNull { it.wireValue == raw?.trim()?.lowercase() } ?: EVERYBODY
        }
    }
}

internal enum class PhoneFindabilityMode(val wireValue: String, val label: String) {
    EVERYBODY("everybody", "Everybody"),
    MY_CONTACTS("my_contacts", "My Contacts");

    companion object {
        fun fromWire(raw: String?): PhoneFindabilityMode {
            return entries.firstOrNull { it.wireValue == raw?.trim()?.lowercase() } ?: EVERYBODY
        }
    }
}

internal data class TelegramProfileInfo(
    val uid: String = "",
    val displayName: String,
    val username: String,
    val phoneNumber: String,
    val bio: String,
    val coins: Int? = null,
    val avatarColorHex: Long = 0xFF22C55E,
    val avatarBase64: String = "",
    val isCurrentUser: Boolean = false,
    val lastSeenLabel: String = "PulseChat member",
    val showPhoneToOthers: Boolean = true,
    val showLastSeenToOthers: Boolean = true,
    val phoneVisibility: PhoneVisibilityMode = PhoneVisibilityMode.EVERYBODY,
    val phoneFindability: PhoneFindabilityMode = PhoneFindabilityMode.EVERYBODY,
    val alwaysAllowPhoneUsers: List<String> = emptyList()
)

internal data class RoomSummaryMeta(
    val roomTitle: String = "",
    val description: String = "",
    val rulesText: String = "",
    val createdDateLabel: String = "",
    val onlineCount: Int = 1,
    val lastText: String = "",
    val lastTime: String = "",
    val lastSenderId: String = "",
    val lastMessageSeenBy: List<String> = emptyList(),
    val lastActivityMillis: Long = 0L,
    val unreadCount: Int = 0,
    val peerLabel: String? = null,
    val peerAvatarBase64: String = "",
    val roomKind: ChatRoomKind = ChatRoomKind.GROUP,
    val ownerUid: String = "",
    val admins: List<String> = emptyList(),
    val moderators: List<String> = emptyList(),
    val members: List<String> = emptyList(),
    val pinnedText: String = "",
    val pinnedSender: String = ""
) {
    val memberCount: Int
        get() = maxOf(members.size, 1)

    fun roleFor(uid: String): GroupRole {
        if (uid.isBlank()) return GroupRole.MEMBER
        return when {
            uid == GENERAL_PULSE_OWNER_ADMIN_UID -> GroupRole.OWNER
            ownerUid.isNotBlank() && ownerUid == uid -> GroupRole.OWNER
            admins.contains(uid) -> GroupRole.ADMIN
            moderators.contains(uid) -> GroupRole.MODERATOR
            else -> GroupRole.MEMBER
        }
    }

    fun canEditRulesAndSettings(uid: String): Boolean {
        val role = roleFor(uid)
        return uid == GENERAL_PULSE_OWNER_ADMIN_UID || ownerUid.isBlank() || role == GroupRole.OWNER || role == GroupRole.ADMIN
    }

    fun canManageRoom(uid: String): Boolean {
        val role = roleFor(uid)
        return uid == GENERAL_PULSE_OWNER_ADMIN_UID || ownerUid.isBlank() || role == GroupRole.OWNER || role == GroupRole.ADMIN || role == GroupRole.MODERATOR
    }

    fun canPostInRoom(uid: String, isDm: Boolean): Boolean {
        if (isDm || roomKind == ChatRoomKind.GROUP) return true
        val role = roleFor(uid)
        return uid == GENERAL_PULSE_OWNER_ADMIN_UID || ownerUid.isBlank() || role == GroupRole.OWNER || role == GroupRole.ADMIN || role == GroupRole.MODERATOR
    }
}

internal data class InAppNotificationBanner(
    val id: String,
    val roomId: String,
    val title: String,
    val body: String
)

internal object PulseRtcCallManager {
    fun configureCallAudioSession(context: Context, isVideo: Boolean, speakerOn: Boolean) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = isVideo || speakerOn
        } catch (_: Exception) {
        }
    }

    fun playCallTone(toneType: Int) {
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 75)
            toneGen.startTone(toneType, 220)
        } catch (_: Exception) {
        }
    }

    fun releaseCallAudioSession(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            audioManager.isSpeakerphoneOn = false
            audioManager.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }
}

internal fun uriToCompressedBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int,
    quality: Int,
    maxBase64Chars: Int
): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val original = BitmapFactory.decodeStream(inputStream) ?: return null
        inputStream.close()

        val ratio = minOf(
            maxDimension.toFloat() / original.width,
            maxDimension.toFloat() / original.height,
            1f
        )
        val width = (original.width * ratio).toInt().coerceAtLeast(1)
        val height = (original.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(original, width, height, true)

        var currentQuality = quality.coerceIn(20, 85)
        var encoded = ""
        while (currentQuality >= 20) {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, currentQuality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Chars) {
                return encoded
            }
            currentQuality -= 12
        }
        encoded.takeIf { it.length <= maxBase64Chars }
    } catch (_: Exception) {
        null
    }
}

internal fun base64ToBitmap(raw: String?): Bitmap? {
    if (raw.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(raw, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

internal fun normalizeUserKey(raw: String): String {
    return raw.trim()
        .removePrefix("@")
        .lowercase()
        .replace(Regex("[^a-z0-9_+]+"), "_")
        .trim('_')
}

internal fun isUserInBlockedSet(rawIdOrUsername: String?, blockedSet: Collection<String>): Boolean {
    val norm = normalizeUserKey(rawIdOrUsername.orEmpty())
    if (norm.isBlank() || blockedSet.isEmpty()) return false
    return blockedSet.contains(norm) ||
        blockedSet.contains("251$norm") ||
        blockedSet.contains(norm.removePrefix("251"))
}

internal fun canonicalDirectRoomId(uidA: String, uidB: String): String {
    val pair = listOf(uidA.trim(), uidB.trim())
        .filter { it.isNotBlank() }
        .sorted()
    return if (pair.size == 2) "dm_${pair[0]}_${pair[1]}" else ""
}

internal fun isSelfDirectRoom(
    roomId: String,
    myUid: String,
    myUsername: String = ""
): Boolean {
    val raw = roomId.trim()
    if (!raw.startsWith("dm_") && !raw.startsWith("secret_")) return false
    val stripped = when {
        raw.startsWith("secret_") -> raw.removePrefix("secret_")
        raw.startsWith("dm_") -> raw.removePrefix("dm_")
        else -> return false
    }
    val parts = stripped.split("_").filter { it.isNotBlank() }
    if (parts.isEmpty()) return false
    val myUidClean = myUid.trim()
    val myUserClean = normalizeUserKey(myUsername)
    val others = parts.filter { part ->
        val pClean = part.trim()
        val pNorm = normalizeUserKey(pClean)
        val matchesUid = myUidClean.isNotBlank() && pClean == myUidClean
        val matchesUser = myUserClean.isNotBlank() && pNorm == myUserClean
        !matchesUid && !matchesUser
    }
    return others.isEmpty()
}

internal fun deduplicateRoomList(
    rawRooms: List<String>,
    myUid: String,
    myUsername: String = ""
): List<String> {
    val seenPartnerKeys = mutableSetOf<String>()
    val result = mutableListOf<String>()
    val saverId = fileSaverRoomIdForUser(myUid)

    rawRooms.map { it.trim() }.filter { it.isNotBlank() }.forEach { rId ->
        if (isFileSaverRoomId(rId)) {
            if (rId == saverId && !result.contains(rId)) {
                result.add(rId)
            }
            return@forEach
        }
        val isDirect = rId.startsWith("dm_") || rId.startsWith("secret_")
        if (!isDirect) {
            if (!result.contains(rId)) result.add(rId)
        } else {
            if (isSelfDirectRoom(rId, myUid, myUsername)) {
                return@forEach
            }
            val partner = extractDmPartnerUid(rId, myUid)
            val partnerKey = normalizeUserKey(partner.orEmpty())
            val canonical = if (!partner.isNullOrBlank()) {
                canonicalDirectRoomId(myUid, partner).ifBlank { rId }
            } else {
                rId
            }
            if (partnerKey.isNotBlank()) {
                if (!seenPartnerKeys.contains(partnerKey)) {
                    seenPartnerKeys.add(partnerKey)
                    if (!result.contains(canonical)) result.add(canonical)
                }
            } else if (!result.contains(rId)) {
                result.add(rId)
            }
        }
    }
    return result
}

internal fun isAppOwner(uid: String?): Boolean {
    val cleanUid = uid?.trim().orEmpty()
    return cleanUid.isNotBlank() && cleanUid == GENERAL_PULSE_OWNER_ADMIN_UID
}

internal fun normalizeUsernameForLookup(raw: String): String {
    return raw.trim()
        .removePrefix("@")
        .lowercase()
        .replace(Regex("[^a-z0-9_.]"), "")
}

internal fun formatActualUsernameOrEmpty(rawUsername: String?): String {
    val clean = normalizeUsernameForLookup(rawUsername.orEmpty())
    if (clean.isBlank()) return ""
    if (clean.length > 24 && !clean.contains("_")) return ""
    return "@$clean"
}

internal fun formatTimestampTime(ts: Timestamp?): String {
    if (ts == null) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(ts.toDate())
}

internal fun formatCreatedDate(ts: Timestamp?): String {
    val date = ts?.toDate() ?: Date()
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
}

internal fun estimateOnlineCount(totalMembers: Int, lastSeenTs: Timestamp?): Int {
    val safeTotal = maxOf(totalMembers, 1)
    val recentBoost = if (lastSeenTs != null && (System.currentTimeMillis() - lastSeenTs.toDate().time) < 120_000L) 1 else 0
    return minOf(safeTotal, maxOf(1, recentBoost + (safeTotal / 3)))
}

internal fun formatLastSeenText(ts: Timestamp?): String {
    if (ts == null) return "recently active"
    val nowMs = System.currentTimeMillis()
    val diffSec = ((nowMs - ts.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 90L -> "online"
        diffSec < 3600L -> "last seen ${diffSec / 60L}m ago"
        diffSec < 86400L -> "last seen ${diffSec / 3600L}h ago"
        else -> "last seen ${SimpleDateFormat("MMM d", Locale.getDefault()).format(ts.toDate())}"
    }
}

internal fun autoDeleteWindowMs(mode: String): Long? {
    return when (mode.uppercase()) {
        "24H" -> 24L * 3600L * 1000L
        "7D" -> 7L * 24L * 3600L * 1000L
        "30D" -> 30L * 24L * 3600L * 1000L
        else -> null
    }
}

internal fun extractDmPartnerUid(roomId: String, myUid: String): String? {
    val raw = roomId.trim()
    val stripped = when {
        raw.startsWith("secret_") -> raw.removePrefix("secret_")
        raw.startsWith("dm_") -> raw.removePrefix("dm_")
        else -> return null
    }
    val parts = stripped.split("_")
    return parts.firstOrNull { it.isNotBlank() && it != myUid }
}

internal fun formatRoomDisplayLabel(
    roomId: String,
    myUid: String,
    resolvedPeerLabel: String? = null,
    customTitle: String = ""
): String {
    if (isFileSaverRoomId(roomId)) {
        return "File Saver"
    }
    val isDirect = roomId.startsWith("dm_") || roomId.startsWith("secret_")
    if (!isDirect) {
        return customTitle.trim().ifBlank { roomId }
    }
    if (!resolvedPeerLabel.isNullOrBlank()) {
        return resolvedPeerLabel.substringBefore(" (@").trim().ifBlank { resolvedPeerLabel }
    }
    val otherId = extractDmPartnerUid(roomId, myUid)
    return if (!otherId.isNullOrBlank()) "Chat" else "1-to-1 Chat"
}

internal fun normalizeE164Phone(rawInput: String): String {
    val digits = rawInput.trim().filter { it.isDigit() }
    if (digits.isBlank()) return ""
    return when {
        digits.startsWith("251") && digits.length >= 12 -> "+${digits.take(12)}"
        digits.startsWith("0") && digits.length >= 10 -> "+251${digits.drop(1).take(9)}"
        digits.length == 9 -> "+251$digits"
        rawInput.trim().startsWith("+") -> "+$digits"
        else -> "+251$digits"
    }
}

internal fun generateSuggestedUsername(rawName: String, fallbackUid: String = "", randomTag: String? = null): String {
    val base = rawName.trim()
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(12)
    val cleanBase = if (base.length >= 2) base else "pulse"
    val tag = randomTag?.filter { it.isLetterOrDigit() }?.take(5).orEmpty().ifBlank {
        val uidPart = normalizeUserKey(fallbackUid).takeLast(2)
        val randNum = Random.nextInt(100, 9999)
        "$uidPart$randNum".take(5)
    }
    return "@${cleanBase}_$tag".take(20)
}

internal fun formatPhoneForDisplay(rawPhone: String): String {
    val trimmed = rawPhone.trim()
    if (trimmed.isBlank()) return ""
    return normalizeE164Phone(trimmed).ifBlank { trimmed }
}

internal fun canViewerSeePhone(
    visibility: PhoneVisibilityMode,
    alwaysAllowList: List<String>,
    knownContactKeys: Set<String>,
    viewerUid: String = "",
    viewerUsername: String = ""
): Boolean {
    val viewerKeys = setOfNotNull(
        normalizeUserKey(viewerUid).takeIf { it.isNotBlank() },
        normalizeUserKey(viewerUsername).takeIf { it.isNotBlank() }
    )
    val allowedKeys = alwaysAllowList.mapNotNull { normalizeUserKey(it).takeIf { k -> k.isNotBlank() } }.toSet()
    if (viewerKeys.any { allowedKeys.contains(it) }) return true

    return when (visibility) {
        PhoneVisibilityMode.EVERYBODY -> true
        PhoneVisibilityMode.MY_CONTACTS -> viewerKeys.any { knownContactKeys.contains(it) }
        PhoneVisibilityMode.NOBODY -> false
    }
}

internal fun ensureUniqueUsernameSuggestion(
    db: FirebaseFirestore,
    rawName: String,
    currentUid: String,
    currentUsername: String,
    onSuggested: (String) -> Unit
) {
    val cleanCurrentKey = normalizeUserKey(currentUsername)
    val base = rawName.trim()
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(11)
        .ifBlank { "pulse" }

    fun checkCandidate(attempt: Int) {
        val suffix = if (attempt == 0 && cleanCurrentKey.isBlank()) {
            Random.nextInt(1000, 9999).toString()
        } else {
            Random.nextInt(10000, 99999).toString()
        }
        val candidateKey = "${base}_$suffix".take(19)
        if (cleanCurrentKey.isNotBlank() && candidateKey == cleanCurrentKey) {
            onSuggested("@$cleanCurrentKey")
            return
        }
        db.collection("usernames").document(candidateKey).get()
            .addOnSuccessListener { doc ->
                val owner = doc.getString("uid").orEmpty()
                if (!doc.exists() || owner == currentUid) {
                    onSuggested("@$candidateKey")
                } else if (attempt < 5) {
                    checkCandidate(attempt + 1)
                } else {
                    onSuggested("@${candidateKey}_${Random.nextInt(10, 99)}")
                }
            }
            .addOnFailureListener {
                onSuggested("@$candidateKey")
            }
    }

    checkCandidate(0)
}

internal fun resolveUserUidByQuery(
    db: FirebaseFirestore,
    rawQuery: String,
    onResolved: (String) -> Unit
) {
    val cleanKey = normalizeUserKey(rawQuery)
    if (cleanKey.isBlank()) {
        onResolved("")
        return
    }
    db.collection("usernames").document(cleanKey).get()
        .addOnSuccessListener { doc ->
            if (doc.exists()) {
                val mapped = doc.getString("uid")?.trim().orEmpty()
                onResolved(mapped.ifBlank { cleanKey })
            } else {
                db.collection("users")
                    .whereEqualTo("usernameLower", cleanKey)
                    .limit(1)
                    .get()
                    .addOnSuccessListener { snap ->
                        val uDoc = snap.documents.firstOrNull()
                        if (uDoc != null) {
                            val uid = uDoc.getString("uid")?.trim().orEmpty().ifBlank { uDoc.id }
                            onResolved(uid)
                        } else {
                            val e164 = normalizeE164Phone(rawQuery)
                            if (e164.isNotBlank()) {
                                db.collection("phone_index").document(e164).get()
                                    .addOnSuccessListener { pDoc ->
                                        val owner = pDoc.getString("ownerUid")?.trim().orEmpty()
                                            .ifBlank { pDoc.getString("uid")?.trim().orEmpty() }
                                        onResolved(owner.ifBlank { cleanKey })
                                    }
                                    .addOnFailureListener { onResolved(cleanKey) }
                            } else {
                                onResolved(cleanKey)
                            }
                        }
                    }
                    .addOnFailureListener { onResolved(cleanKey) }
            }
        }
        .addOnFailureListener {
            onResolved(cleanKey)
        }
}

internal fun resolveUserByUsernameOnly(
    db: FirebaseFirestore,
    rawUsername: String,
    fallbackUid: String? = null,
    fallbackDisplayName: String? = null,
    onFound: (targetUid: String, displayName: String, cleanUsername: String) -> Unit,
    onNotFound: (String) -> Unit
) {
    val clean = normalizeUsernameForLookup(rawUsername)
    if (clean.isBlank()) {
        val safeUid = fallbackUid?.trim().orEmpty()
        if (safeUid.isNotBlank() && safeUid != "user_local") {
            db.collection("users").document(safeUid).get()
                .addOnSuccessListener { doc ->
                    val uName = normalizeUsernameForLookup(doc.getString("username").orEmpty())
                    val dName = doc.getString("displayName")?.trim().orEmpty()
                        .ifBlank { fallbackDisplayName?.trim().orEmpty() }
                        .ifBlank { uName.ifBlank { "PulseChat User" } }
                    onFound(safeUid, dName, uName)
                }
                .addOnFailureListener {
                    val safeName = fallbackDisplayName?.trim().orEmpty().ifBlank { "PulseChat User" }
                    onFound(safeUid, safeName, "")
                }
            return
        }
        onNotFound("Please enter a valid @username.")
        return
    }

    fun finishWithUid(mappedUid: String, resolvedHandle: String) {
        db.collection("users").document(mappedUid).get()
            .addOnSuccessListener { profileDoc ->
                val name = profileDoc.getString("displayName")?.trim().orEmpty()
                    .ifBlank { profileDoc.getString("name")?.trim().orEmpty() }
                    .ifBlank { fallbackDisplayName?.trim().orEmpty() }
                    .ifBlank { resolvedHandle }
                val actualUname = normalizeUsernameForLookup(profileDoc.getString("username").orEmpty())
                    .ifBlank { resolvedHandle }
                onFound(mappedUid, name, actualUname)
            }
            .addOnFailureListener {
                val name = fallbackDisplayName?.trim().orEmpty().ifBlank { resolvedHandle }
                onFound(mappedUid, name, resolvedHandle)
            }
    }

    fun queryUsersCollectionFallback() {
        db.collection("users")
            .whereEqualTo("usernameLower", clean)
            .limit(1)
            .get()
            .addOnSuccessListener { snap ->
                val doc = snap.documents.firstOrNull()
                if (doc != null) {
                    val uid = doc.getString("uid")?.trim().orEmpty().ifBlank { doc.id }
                    finishWithUid(uid, clean)
                } else {
                    db.collection("users")
                        .whereEqualTo("username", "@$clean")
                        .limit(1)
                        .get()
                        .addOnSuccessListener { snap2 ->
                            val doc2 = snap2.documents.firstOrNull()
                            if (doc2 != null) {
                                val uid = doc2.getString("uid")?.trim().orEmpty().ifBlank { doc2.id }
                                finishWithUid(uid, clean)
                            } else {
                                val safeUid = fallbackUid?.trim().orEmpty()
                                if (safeUid.isNotBlank() && safeUid != "user_local") {
                                    val safeName = fallbackDisplayName?.trim().orEmpty().ifBlank { clean }
                                    onFound(safeUid, safeName, clean)
                                } else {
                                    onNotFound("No PulseChat user found with @$clean.")
                                }
                            }
                        }
                        .addOnFailureListener { e2 ->
                            onNotFound(e2.localizedMessage ?: "Failed to look up @$clean.")
                        }
                }
            }
            .addOnFailureListener { e1 ->
                onNotFound(e1.localizedMessage ?: "Failed to look up @$clean.")
            }
    }

    db.collection("usernames").document(clean).get()
        .addOnSuccessListener { userDoc ->
            val mappedUid = userDoc.getString("uid")?.trim().orEmpty()
                .ifBlank { userDoc.getString("ownerUid")?.trim().orEmpty() }
            if (mappedUid.isNotBlank() && mappedUid != "user_local") {
                finishWithUid(mappedUid, clean)
            } else {
                queryUsersCollectionFallback()
            }
        }
        .addOnFailureListener {
            queryUsersCollectionFallback()
        }
}

internal fun sendPulseMessage(
    db: FirebaseFirestore,
    roomId: String,
    senderId: String,
    senderName: String,
    text: String,
    imageBase64: String? = null,
    replyToMessageId: String? = null,
    replyToSender: String? = null,
    replyToText: String? = null
) {
    val cleanImg = imageBase64?.trim().orEmpty()
    if (roomId.isBlank() || (text.isBlank() && cleanImg.isBlank())) return
    val previewText = if (cleanImg.isNotBlank() && text.isBlank()) "📷 Photo" else text
    val initialSeen = listOf(senderId).filter { it.isNotBlank() }
    val payload = hashMapOf<String, Any?>(
        "senderId" to senderId,
        "senderName" to senderName,
        "text" to text,
        "imageBase64" to cleanImg,
        "seenBy" to initialSeen,
        "reactions" to emptyMap<String, List<String>>(),
        "edited" to false,
        "createdAt" to FieldValue.serverTimestamp()
    )
    if (!replyToMessageId.isNullOrBlank()) {
        payload["replyToMessageId"] = replyToMessageId
        payload["replyToSender"] = replyToSender.orEmpty()
        payload["replyToText"] = replyToText.orEmpty()
    }
    db.collection("rooms")
        .document(roomId)
        .collection("messages")
        .add(payload)
    db.collection("rooms")
        .document(roomId)
        .set(
            mapOf(
                "lastMessage" to previewText,
                "lastSenderId" to senderId,
                "lastSenderName" to senderName,
                "lastMessageSeenBy" to initialSeen,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
}
