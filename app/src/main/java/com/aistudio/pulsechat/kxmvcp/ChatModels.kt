package com.aistudio.pulsechat.kxmvcp

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

enum class MessageType {
    TEXT,
    SYSTEM,
    GIFT;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class RoomType {
    CHANNEL,
    DIRECT;

    companion object {
        fun fromRaw(raw: String?): RoomType =
            entries.firstOrNull { it.name == raw } ?: CHANNEL
    }
}

enum class NetworkState {
    ONLINE_LOW_DATA,
    ONLINE_STANDARD,
    OFFLINE_PREVIEW
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val phoneNumber: String = "",
    val statusBio: String = "",
    val avatarBadge: String = AvatarBadges.INITIAL_KEY,
    val coins: Long = 100L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object AvatarBadges {
    const val INITIAL_KEY = "INITIAL"
    val OPTIONS = listOf(
        INITIAL_KEY,
        "⚡",
        "🌊",
        "🔥",
        "🚀",
        "💎",
        "🌿",
        "🛡️",
        "🎧"
    )

    fun initialsFor(displayName: String): String {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "P"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val name: String = "",
    val joinCode: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val roomType: String = RoomType.CHANNEL.name,
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessageText: String? = null,
    val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedRoomType(): RoomType = RoomType.fromRaw(roomType)

    fun displayTitleFor(currentUid: String): String {
        if (resolvedRoomType() == RoomType.DIRECT) {
            val peerName = participantNames.entries
                .firstOrNull { (uid, title) -> uid != currentUid && title.isNotBlank() }
                ?.value
            if (!peerName.isNullOrBlank()) return peerName
        }
        return name
    }
}

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val type: String = MessageType.TEXT.name,
    val text: String = "",
    val memberUids: List<String> = emptyList(),
    val reactions: Map<String, List<String>> = emptyMap(),
    val giftId: String? = null,
    val giftCost: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun messageType(): MessageType = MessageType.fromRaw(type)
}

data class PulseGift(
    val id: String,
    val emoji: String,
    val label: String,
    val cost: Long
)

object PulseGifts {
    val CATALOG = listOf(
        PulseGift(id = "spark", emoji = "⚡", label = "Spark", cost = 10L),
        PulseGift(id = "pulse", emoji = "🔥", label = "Pulse Fire", cost = 15L),
        PulseGift(id = "boost", emoji = "🚀", label = "Boost Rocket", cost = 25L),
        PulseGift(id = "gem", emoji = "💎", label = "Emerald Gem", cost = 50L)
    )

    fun findById(id: String?): PulseGift? = CATALOG.firstOrNull { it.id == id }
}

enum class OnlinePrivacy {
    EVERYONE,
    CONTACTS,
    NOBODY
}

enum class AutoLockTimeout(val seconds: Long) {
    IMMEDIATE(0L),
    ONE_MINUTE(60L),
    FIVE_MINUTES(300L),
    NEVER(-1L)
}

data class DeviceContact(
    val id: String,
    val name: String,
    val phoneNumber: String
)

data class AppSettings(
    val isLowDataMode: Boolean = true,
    val isDarkTheme: Boolean = true,
    val contactsSyncEnabled: Boolean = false,
    val onlinePrivacy: OnlinePrivacy = OnlinePrivacy.EVERYONE,
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATE,
    val notificationsEnabled: Boolean = true,
    val messagePreviewNotifications: Boolean = false
) {
    val hasAppLockPin: Boolean
        get() = appLockPinHash.isNotEmpty()
}

object PinHashHelper {
    fun isValidPinFormat(pin: String): Boolean =
        pin.length == 4 && pin.all { it.isDigit() }

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("pulse_pin_v1:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { "%02x".format(it) }
    }

    fun matchesPin(pin: String, storedHash: String): Boolean {
        if (!isValidPinFormat(pin) || storedHash.isEmpty()) return false
        return hashPin(pin) == storedHash
    }
}

object UsernameHelper {
    private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")

    fun normalize(raw: String): String =
        raw.trim().removePrefix("@").lowercase()

    fun isValidOrBlank(raw: String): Boolean {
        val normalized = normalize(raw)
        return normalized.isEmpty() || USERNAME_REGEX.matches(normalized)
    }

    fun isValidNonBlank(raw: String): Boolean {
        val normalized = normalize(raw)
        return USERNAME_REGEX.matches(normalized)
    }

    fun formatDisplay(username: String): String {
        val normalized = normalize(username)
        return if (normalized.isEmpty()) "" else "@$normalized"
    }
}

@Keep
@IgnoreExtraProperties
data class SavedContact(
    @DocumentId val id: String = "",
    val name: String = "",
    val phoneNumber: String = "",
    val username: String = "",
    val resolvedUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarBadge: String = AvatarBadges.INITIAL_KEY,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object DirectoryHelper {
    fun usernameKey(rawUsername: String): String? {
        val normalized = UsernameHelper.normalize(rawUsername)
        return if (UsernameHelper.isValidNonBlank(normalized)) "u_$normalized" else null
    }

    fun normalizePhoneDigits(rawPhone: String): String =
        rawPhone.filter { it.isDigit() }

    fun phoneHashKey(rawPhone: String): String? {
        val digits = normalizePhoneDigits(rawPhone)
        if (digits.length < 6) return null
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("pulse_phone_v1:$digits".toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString(separator = "") { "%02x".format(it) }
        return "p_$hex"
    }

    fun lookupKeysForQuery(rawQuery: String): List<String> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()
        val keys = mutableListOf<String>()
        if (trimmed.startsWith("@") || trimmed.any { it.isLetter() || it == '_' }) {
            usernameKey(trimmed)?.let { keys.add(it) }
        }
        phoneHashKey(trimmed)?.let { keys.add(it) }
        return keys.distinct()
    }

    fun directRoomId(uidA: String, uidB: String): String {
        val pair = listOf(uidA.trim(), uidB.trim()).sorted()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${pair[0]}:${pair[1]}".toByteArray(Charsets.UTF_8))
        val shortHex = digest.joinToString(separator = "") { "%02x".format(it) }.take(16).uppercase()
        return "DM_$shortHex"
    }
}
