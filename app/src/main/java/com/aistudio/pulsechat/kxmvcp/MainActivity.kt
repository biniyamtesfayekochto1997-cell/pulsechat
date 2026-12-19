package com.example.pulsechat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Base64
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

// ============================================================================
// Data Models
// ============================================================================

data class UserProfile(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val bio: String = "",
    val avatarBase64: String = "",
    val online: Boolean = false,
    val lastSeenMs: Long = 0L,
    val blockedUsers: List<String> = emptyList(),
    val fcmToken: String = ""
)

data class ChatRoom(
    val id: String = "",
    val type: String = "group", // "direct" | "group" | "channel" | "saved"
    val title: String = "",
    val description: String = "",
    val avatarBase64: String = "",
    val ownerId: String = "",
    val admins: List<String> = emptyList(),
    val moderators: List<String> = emptyList(),
    val members: List<String> = emptyList(),
    val inviteCode: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageSenderName: String = "",
    val lastMessageAtMs: Long = 0L,
    val lastMessageReadBy: List<String> = emptyList(),
    val lastMessageDeliveredTo: List<String> = emptyList(),
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val otherUserId: String = "",
    val otherUsername: String = "",
    val otherAvatarBase64: String = "",
    val otherOnline: Boolean = false
)

data class ChatMessage(
    val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderUsername: String = "",
    val senderAvatarBase64: String = "",
    val text: String = "",
    val type: String = "text", // "text" | "image" | "audio" | "file" | "system"
    val mediaBase64: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val audioDurationSec: Int = 0,
    val replyToMessageId: String = "",
    val replyToSenderName: String = "",
    val replyToPreview: String = "",
    val reactions: Map<String, List<String>> = emptyMap(),
    val deliveredTo: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val createdAtMs: Long = 0L
)

data class StoryItem(
    val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerUsername: String = "",
    val ownerAvatarBase64: String = "",
    val caption: String = "",
    val imageBase64: String = "",
    val bgColorHex: Long = 0xFF1E293B,
    val createdAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    val viewedBy: List<String> = emptyList()
)

data class CallSession(
    val callId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerAvatarBase64: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeAvatarBase64: String = "",
    val roomId: String = "",
    val status: String = "ringing", // "ringing" | "connected" | "ended" | "declined" | "missed"
    val speakerOn: Boolean = false,
    val muted: Boolean = false,
    val startedAtMs: Long = 0L,
    val connectedAtMs: Long = 0L,
    val endedAtMs: Long = 0L
)

// ============================================================================
// Theme & Helpers
// ============================================================================

private val PulseDarkColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF06131E),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF271502),
    background = Color(0xFF090D16),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF101726),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1B263B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    error = Color(0xFFEF4444),
    onError = Color.White
)

private val QuickReactionEmojis = listOf("👍", "❤️", "😂", "🔥", "😮", "🙏")
private val StoryBgPalette = listOf(
    0xFF0F172A,
    0xFF1E1B4B,
    0xFF064E3B,
    0xFF7C2D12,
    0xFF4C1D95,
    0xFF134E4A
)

fun formatTimestampShort(ms: Long): String {
    if (ms <= 0L) return ""
    val diff = System.currentTimeMillis() - ms
    return if (diff < 24 * 60 * 60 * 1000L) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
    } else if (diff < 7 * 24 * 60 * 60 * 1000L) {
        SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(ms))
    } else {
        SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(ms))
    }
}

fun formatCallDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}

fun formatBytesShort(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.getDefault(), "%.1f MB", mb)
}

fun normalizeUsernameInput(raw: String): String =
    raw.trim().lowercase(Locale.getDefault()).removePrefix("@")

fun isValidUsername(username: String): Boolean =
    Regex("^[a-z0-9_]{3,20}$").matches(username)

fun isUserInBlockedSet(userId: String, blockedList: List<String>): Boolean =
    userId.isNotBlank() && blockedList.contains(userId)

fun directRoomIdFor(uidA: String, uidB: String): String {
    val sorted = listOf(uidA.trim(), uidB.trim()).sorted()
    return "dm_${sorted[0]}_${sorted[1]}"
}

fun savedRoomIdFor(uid: String): String = "saved_${uid.trim()}"

fun decodeBase64Bitmap(base64Str: String): Bitmap? {
    if (base64Str.isBlank()) return null
    return try {
        val cleaned = base64Str.substringAfter("base64,", base64Str).trim()
        val bytes = Base64.decode(cleaned, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

fun encodeUriToCompressedBase64(
    context: Context,
    uri: Uri,
    maxDim: Int = 720,
    quality: Int = 72
): Pair<String, Long>? {
    return try {
        val rawBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
        rawBitmap ?: return null

        val width = rawBitmap.width
        val height = rawBitmap.height
        val scale = if (width > height) {
            maxDim.toFloat() / width.coerceAtLeast(1)
        } else {
            maxDim.toFloat() / height.coerceAtLeast(1)
        }
        val targetBitmap = if (scale < 1f) {
            val tw = (width * scale).toInt().coerceAtLeast(1)
            val th = (height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rawBitmap, tw, th, true)
        } else {
            rawBitmap
        }

        val out = ByteArrayOutputStream()
        targetBitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(25, 95), out)
        val byteArray = out.toByteArray()
        if (targetBitmap !== rawBitmap) {
            targetBitmap.recycle()
        }
        if (byteArray.size > 900_000) return null
        val encoded = Base64.encodeToString(byteArray, Base64.NO_WRAP)
        Pair(encoded, byteArray.size.toLong())
    } catch (_: Exception) {
        null
    }
}

fun encodeFileUriToBase64(
    context: Context,
    uri: Uri,
    maxBytes: Long = 700_000L
): Triple<String, String, Long>? {
    return try {
        var displayName = "attachment.bin"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) {
                val found = cursor.getString(nameIdx)
                if (!found.isNullOrBlank()) displayName = found
            }
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.isEmpty() || bytes.size.toLong() > maxBytes) return null
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        Triple(encoded, displayName, bytes.size.toLong())
    } catch (_: Exception) {
        null
    }
}

fun generateInviteCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6).map { chars.random() }.joinToString("")
}

fun parseUserProfile(doc: DocumentSnapshot?): UserProfile {
    if (doc == null || !doc.exists()) return UserProfile()
    val blockedRaw = doc.get("blockedUsers") as? List<*> ?: emptyList<Any>()
    return UserProfile(
        uid = doc.getString("uid") ?: doc.id,
        username = doc.getString("username") ?: "",
        displayName = doc.getString("displayName") ?: "",
        email = doc.getString("email") ?: "",
        bio = doc.getString("bio") ?: "",
        avatarBase64 = doc.getString("avatarBase64") ?: "",
        online = doc.getBoolean("online") ?: false,
        lastSeenMs = doc.getLong("lastSeenMs") ?: 0L,
        blockedUsers = blockedRaw.mapNotNull { it as? String },
        fcmToken = doc.getString("fcmToken") ?: ""
    )
}

fun parseChatRoom(doc: DocumentSnapshot, currentUid: String): ChatRoom {
    val adminsRaw = doc.get("admins") as? List<*> ?: emptyList<Any>()
    val modsRaw = doc.get("moderators") as? List<*> ?: emptyList<Any>()
    val membersRaw = doc.get("members") as? List<*> ?: emptyList<Any>()
    val readRaw = doc.get("lastMessageReadBy") as? List<*> ?: emptyList<Any>()
    val delivRaw = doc.get("lastMessageDeliveredTo") as? List<*> ?: emptyList<Any>()
    val type = doc.getString("type") ?: "group"
    val members = membersRaw.mapNotNull { it as? String }
    val otherUid = if (type == "direct") members.firstOrNull { it != currentUid } ?: "" else ""
    return ChatRoom(
        id = doc.getString("id") ?: doc.id,
        type = type,
        title = doc.getString("title") ?: "",
        description = doc.getString("description") ?: "",
        avatarBase64 = doc.getString("avatarBase64") ?: "",
        ownerId = doc.getString("ownerId") ?: "",
        admins = adminsRaw.mapNotNull { it as? String },
        moderators = modsRaw.mapNotNull { it as? String },
        members = members,
        inviteCode = doc.getString("inviteCode") ?: "",
        lastMessageText = doc.getString("lastMessageText") ?: "",
        lastMessageSenderId = doc.getString("lastMessageSenderId") ?: "",
        lastMessageSenderName = doc.getString("lastMessageSenderName") ?: "",
        lastMessageAtMs = doc.getLong("lastMessageAtMs") ?: 0L,
        lastMessageReadBy = readRaw.mapNotNull { it as? String },
        lastMessageDeliveredTo = delivRaw.mapNotNull { it as? String },
        unreadCount = (doc.getLong("unreadCount") ?: 0L).toInt(),
        isPinned = doc.getBoolean("isPinned") ?: false,
        isMuted = doc.getBoolean("isMuted") ?: false,
        otherUserId = otherUid,
        otherUsername = doc.getString("otherUsername") ?: "",
        otherAvatarBase64 = doc.getString("otherAvatarBase64") ?: "",
        otherOnline = doc.getBoolean("otherOnline") ?: false
    )
}

fun parseChatMessage(doc: DocumentSnapshot): ChatMessage {
    val reactionsRaw = doc.get("reactions") as? Map<*, *> ?: emptyMap<Any, Any>()
    val parsedReactions = mutableMapOf<String, List<String>>()
    for ((k, v) in reactionsRaw) {
        val emoji = k as? String ?: continue
        val users = (v as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        if (users.isNotEmpty()) parsedReactions[emoji] = users
    }
    val deliveredRaw = doc.get("deliveredTo") as? List<*> ?: emptyList<Any>()
    val readRaw = doc.get("readBy") as? List<*> ?: emptyList<Any>()
    return ChatMessage(
        id = doc.getString("id") ?: doc.id,
        roomId = doc.getString("roomId") ?: "",
        senderId = doc.getString("senderId") ?: "",
        senderName = doc.getString("senderName") ?: "",
        senderUsername = doc.getString("senderUsername") ?: "",
        senderAvatarBase64 = doc.getString("senderAvatarBase64") ?: "",
        text = doc.getString("text") ?: "",
        type = doc.getString("type") ?: "text",
        mediaBase64 = doc.getString("mediaBase64") ?: "",
        fileName = doc.getString("fileName") ?: "",
        fileSizeBytes = doc.getLong("fileSizeBytes") ?: 0L,
        audioDurationSec = (doc.getLong("audioDurationSec") ?: 0L).toInt(),
        replyToMessageId = doc.getString("replyToMessageId") ?: "",
        replyToSenderName = doc.getString("replyToSenderName") ?: "",
        replyToPreview = doc.getString("replyToPreview") ?: "",
        reactions = parsedReactions,
        deliveredTo = deliveredRaw.mapNotNull { it as? String },
        readBy = readRaw.mapNotNull { it as? String },
        edited = doc.getBoolean("edited") ?: false,
        deleted = doc.getBoolean("deleted") ?: false,
        createdAtMs = doc.getLong("createdAtMs") ?: 0L
    )
}

fun parseStoryItem(doc: DocumentSnapshot): StoryItem {
    val viewedRaw = doc.get("viewedBy") as? List<*> ?: emptyList<Any>()
    return StoryItem(
        id = doc.getString("id") ?: doc.id,
        ownerId = doc.getString("ownerId") ?: "",
        ownerName = doc.getString("ownerName") ?: "",
        ownerUsername = doc.getString("ownerUsername") ?: "",
        ownerAvatarBase64 = doc.getString("ownerAvatarBase64") ?: "",
        caption = doc.getString("caption") ?: "",
        imageBase64 = doc.getString("imageBase64") ?: "",
        bgColorHex = doc.getLong("bgColorHex") ?: 0xFF1E293B,
        createdAtMs = doc.getLong("createdAtMs") ?: 0L,
        expiresAtMs = doc.getLong("expiresAtMs") ?: 0L,
        viewedBy = viewedRaw.mapNotNull { it as? String }
    )
}

fun parseCallSession(doc: DocumentSnapshot?): CallSession? {
    if (doc == null || !doc.exists()) return null
    return CallSession(
        callId = doc.getString("callId") ?: doc.id,
        callerId = doc.getString("callerId") ?: "",
        callerName = doc.getString("callerName") ?: "",
        callerAvatarBase64 = doc.getString("callerAvatarBase64") ?: "",
        calleeId = doc.getString("calleeId") ?: "",
        calleeName = doc.getString("calleeName") ?: "",
        calleeAvatarBase64 = doc.getString("calleeAvatarBase64") ?: "",
        roomId = doc.getString("roomId") ?: "",
        status = doc.getString("status") ?: "ringing",
        speakerOn = doc.getBoolean("speakerOn") ?: false,
        muted = doc.getBoolean("muted") ?: false,
        startedAtMs = doc.getLong("startedAtMs") ?: 0L,
        connectedAtMs = doc.getLong("connectedAtMs") ?: 0L,
        endedAtMs = doc.getLong("endedAtMs") ?: 0L
    )
}

fun deduplicateRoomList(rooms: List<ChatRoom>, currentUid: String): List<ChatRoom> {
    val savedId = savedRoomIdFor(currentUid)
    val byKey = LinkedHashMap<String, ChatRoom>()
    for (room in rooms) {
        if (room.id.isBlank()) continue
        val key = when {
            room.type == "saved" || room.id == savedId -> "saved_$currentUid"
            room.type == "direct" && room.otherUserId.isNotBlank() ->
                directRoomIdFor(currentUid, room.otherUserId)
            else -> "room_${room.id}"
        }
        val existing = byKey[key]
        if (existing == null || room.lastMessageAtMs >= existing.lastMessageAtMs) {
            byKey[key] = room
        }
    }
    return byKey.values.sortedWith(
        compareByDescending<ChatRoom> { it.type == "saved" || it.id == savedId }
            .thenByDescending { it.isPinned }
            .thenByDescending { it.lastMessageAtMs }
    )
}

// Receipt state helper for outgoing messages (1 check vs 2 checks)
// 0 = sent (1 gray check), 1 = delivered (2 gray checks), 2 = seen/read (2 colored checks)
fun computeReceiptTier(
    senderId: String,
    members: List<String>,
    deliveredTo: List<String>,
    readBy: List<String>
): Int {
    val peers = members.filter { it.isNotBlank() && it != senderId }
    if (peers.isEmpty()) return 2
    val seenByPeer = peers.any { readBy.contains(it) }
    if (seenByPeer) return 2
    val deliveredToPeer = peers.any { deliveredTo.contains(it) }
    if (deliveredToPeer) return 1
    return 0
}

// ============================================================================
// Audio & Call Signaling Manager (Crash-Safe)
// ============================================================================

class PulseRtcCallManager(private val context: Context) {
    private var toneGenerator: ToneGenerator? = null
    private var ringTrack: AudioTrack? = null
    @Volatile
    private var isLoopPlaying = false
    private val mainHandler = Handler(Looper.getMainLooper())

    fun setSpeakerEnabled(enabled: Boolean) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
                if (enabled) {
                    val speaker = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) audioManager.setCommunicationDevice(speaker)
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = enabled
            }
        } catch (_: Exception) {
        }
    }

    fun setMicMuted(muted: Boolean) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            audioManager.isMicrophoneMute = muted
        } catch (_: Exception) {
        }
    }

    fun playCallTone(toneType: Int, durationMs: Long = 350L) {
        try {
            toneGenerator?.release()
            toneGenerator = null
            val tg = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 60)
            toneGenerator = tg
            tg.startTone(toneType, durationMs.toInt())
            mainHandler.postDelayed({
                try {
                    tg.stopTone()
                    tg.release()
                } catch (_: Exception) {
                }
                if (toneGenerator === tg) toneGenerator = null
            }, durationMs + 60L)
        } catch (_: Exception) {
        }
    }

    fun startRingbackLoop() {
        if (isLoopPlaying) return
        isLoopPlaying = true
        Thread {
            try {
                val sampleRate = 8000
                val freq = 440.0
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) {
                    isLoopPlaying = false
                    return@Thread
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()

                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(minBuf.coerceAtLeast(sampleRate))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                ringTrack = track
                track.play()

                val toneSamples = sampleRate
                val silenceSamples = sampleRate * 2
                val tonePcm = ShortArray(toneSamples) { i ->
                    val env = when {
                        i < 160 -> i / 160.0
                        i > toneSamples - 160 -> (toneSamples - i) / 160.0
                        else -> 1.0
                    }
                    (sin(2.0 * PI * freq * i / sampleRate) * env * 7000.0).toInt().toShort()
                }
                val silencePcm = ShortArray(silenceSamples)

                while (isLoopPlaying) {
                    track.write(tonePcm, 0, tonePcm.size)
                    if (!isLoopPlaying) break
                    track.write(silencePcm, 0, silencePcm.size)
                }
            } catch (_: Exception) {
            } finally {
                isLoopPlaying = false
                try {
                    ringTrack?.pause()
                    ringTrack?.flush()
                    ringTrack?.release()
                } catch (_: Exception) {
                }
                ringTrack = null
            }
        }.start()
    }

    fun stopRingbackLoop() {
        isLoopPlaying = false
        try {
            ringTrack?.pause()
            ringTrack?.flush()
            ringTrack?.release()
        } catch (_: Exception) {
        }
        ringTrack = null
    }

    fun releaseAll() {
        stopRingbackLoop()
        mainHandler.removeCallbacksAndMessages(null)
        try {
            toneGenerator?.stopTone()
            toneGenerator?.release()
        } catch (_: Exception) {
        }
        toneGenerator = null
        try {
            setMicMuted(false)
            setSpeakerEnabled(false)
        } catch (_: Exception) {
        }
    }
}

// ============================================================================
// Main Activity
// ============================================================================

class MainActivity : ComponentActivity() {

    private var auth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null
    private var callManager: PulseRtcCallManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            auth = FirebaseAuth.getInstance()
            firestore = FirebaseFirestore.getInstance()
        } catch (_: Exception) {
        }
        callManager = PulseRtcCallManager(applicationContext)

        setContent {
            MaterialTheme(colorScheme = PulseDarkColorScheme) {
                val activeAuth = auth
                val activeDb = firestore
                val activeCallMgr = callManager
                if (activeAuth == null || activeDb == null || activeCallMgr == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Firebase configuration missing. Check google-services.json.",
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                } else {
                    PulseChatRootApp(
                        auth = activeAuth,
                        firestore = activeDb,
                        callManager = activeCallMgr,
                        onSetKeepScreenOn = { keepOn ->
                            runOnUiThread {
                                try {
                                    if (keepOn) {
                                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                    } else {
                                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                    }
                                } catch (_: Exception) {
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        try {
            callManager?.releaseAll()
        } catch (_: Exception) {
        }
        callManager = null
        super.onDestroy()
    }
}

// ============================================================================
// Root App State & Firestore Sync
// ============================================================================

@Composable
fun PulseChatRootApp(
    auth: FirebaseAuth,
    firestore: FirebaseFirestore,
    callManager: PulseRtcCallManager,
    onSetKeepScreenOn: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }
    var userProfile by remember { mutableStateOf(UserProfile()) }
    var isBootstrapping by remember { mutableStateOf(true) }

    var rooms by remember { mutableStateOf<List<ChatRoom>>(emptyList()) }
    var activeRoom by remember { mutableStateOf<ChatRoom?>(null) }
    var stories by remember { mutableStateOf<List<StoryItem>>(emptyList()) }
    var activeStory by remember { mutableStateOf<StoryItem?>(null) }

    var activeCall by remember { mutableStateOf<CallSession?>(null) }
    var incomingCall by remember { mutableStateOf<CallSession?>(null) }
    var callElapsedSec by remember { mutableIntStateOf(0) }

    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }
    var showDirectChatDialog by remember { mutableStateOf(false) }
    var showCreateStoryDialog by remember { mutableStateOf(false) }
    var showProfileSettingsDialog by remember { mutableStateOf(false) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    var roomToManage by remember { mutableStateOf<ChatRoom?>(null) }
    var fullScreenPhotoBase64 by remember { mutableStateOf<String?>(null) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val u = firebaseAuth.currentUser
            currentUser = u
            if (u == null) {
                userProfile = UserProfile()
                rooms = emptyList()
                activeRoom = null
                stories = emptyList()
                activeStory = null
                activeCall = null
                incomingCall = null
                isBootstrapping = false
                callManager.releaseAll()
                onSetKeepScreenOn(false)
            } else {
                isBootstrapping = true
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (uid.isNullOrBlank()) return@LaunchedEffect
        try {
            val userRef = firestore.collection("users").document(uid)
            val snap = userRef.get().await()
            val email = currentUser?.email ?: ""
            val fallbackUsername = email.substringBefore("@")
                .lowercase(Locale.getDefault())
                .replace(Regex("[^a-z0-9_]"), "_")
                .take(18)
                .ifBlank { "user_${uid.take(6)}" }

            if (!snap.exists()) {
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "username" to fallbackUsername,
                        "displayName" to (currentUser?.displayName?.takeIf { it.isNotBlank() } ?: fallbackUsername),
                        "email" to email,
                        "bio" to "",
                        "avatarBase64" to "",
                        "online" to true,
                        "lastSeenMs" to System.currentTimeMillis(),
                        "blockedUsers" to emptyList<String>(),
                        "fcmToken" to ""
                    )
                ).await()
            } else {
                userRef.set(
                    mapOf(
                        "online" to true,
                        "lastSeenMs" to System.currentTimeMillis(),
                        "email" to email
                    ),
                    SetOptions.merge()
                ).await()
            }

            val savedId = savedRoomIdFor(uid)
            val savedRef = firestore.collection("rooms").document(savedId)
            val savedSnap = savedRef.get().await()
            if (!savedSnap.exists()) {
                savedRef.set(
                    mapOf(
                        "id" to savedId,
                        "type" to "saved",
                        "title" to "Saved Messages",
                        "description" to "Personal file & note saver",
                        "avatarBase64" to "",
                        "ownerId" to uid,
                        "admins" to listOf(uid),
                        "moderators" to listOf(uid),
                        "members" to listOf(uid),
                        "inviteCode" to "",
                        "lastMessageText" to "",
                        "lastMessageSenderId" to uid,
                        "lastMessageSenderName" to "",
                        "lastMessageAtMs" to System.currentTimeMillis(),
                        "lastMessageReadBy" to listOf(uid),
                        "lastMessageDeliveredTo" to listOf(uid),
                        "unreadCount" to 0,
                        "isPinned" to true,
                        "isMuted" to false
                    )
                ).await()
            }
        } catch (_: Exception) {
        } finally {
            isBootstrapping = false
        }
    }

    DisposableEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (uid.isNullOrBlank()) {
            onDispose {}
        } else {
            val reg: ListenerRegistration = firestore.collection("users").document(uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null && snap.exists()) {
                        userProfile = parseUserProfile(snap)
                    }
                }
            onDispose { reg.remove() }
        }
    }

    DisposableEffect(currentUser?.uid, userProfile.blockedUsers) {
        val uid = currentUser?.uid
        if (uid.isNullOrBlank()) {
            onDispose {}
        } else {
            val reg: ListenerRegistration = firestore.collection("rooms")
                .whereArrayContains("members", uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        val parsed = snap.documents.mapNotNull { doc ->
                            val r = parseChatRoom(doc, uid)
                            if (r.type == "direct" && isUserInBlockedSet(r.otherUserId, userProfile.blockedUsers)) null else r
                        }
                        val deduped = deduplicateRoomList(parsed, uid)
                        rooms = deduped
                        val currentActiveId = activeRoom?.id
                        if (currentActiveId != null) {
                            activeRoom = deduped.firstOrNull { it.id == currentActiveId }
                        }
                    }
                }
            onDispose { reg.remove() }
        }
    }

    DisposableEffect(currentUser?.uid, userProfile.blockedUsers) {
        val uid = currentUser?.uid
        if (uid.isNullOrBlank()) {
            onDispose {}
        } else {
            val reg: ListenerRegistration = firestore.collection("stories")
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(50)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        val currentTime = System.currentTimeMillis()
                        stories = snap.documents.mapNotNull { doc ->
                            val item = parseStoryItem(doc)
                            if (item.expiresAtMs > 0L && item.expiresAtMs <= currentTime) return@mapNotNull null
                            if (item.ownerId != uid && isUserInBlockedSet(item.ownerId, userProfile.blockedUsers)) {
                                return@mapNotNull null
                            }
                            item
                        }
                    }
                }
            onDispose { reg.remove() }
        }
    }

    DisposableEffect(currentUser?.uid, userProfile.blockedUsers) {
        val uid = currentUser?.uid
        if (uid.isNullOrBlank()) {
            onDispose {}
        } else {
            val calleeReg = firestore.collection("calls")
                .whereEqualTo("calleeId", uid)
                .whereEqualTo("status", "ringing")
                .addSnapshotListener { snap, _ ->
                    val ringingDoc = snap?.documents?.firstOrNull()
                    val session = parseCallSession(ringingDoc)
                    if (session != null && session.callerId != uid && !isUserInBlockedSet(session.callerId, userProfile.blockedUsers)) {
                        incomingCall = session
                    } else {
                        incomingCall = null
                    }
                }
            onDispose { calleeReg.remove() }
        }
    }

    DisposableEffect(activeCall?.callId) {
        val callId = activeCall?.callId
        if (callId.isNullOrBlank()) {
            callManager.stopRingbackLoop()
            onSetKeepScreenOn(false)
            onDispose {}
        } else {
            onSetKeepScreenOn(true)
            val reg = firestore.collection("calls").document(callId)
                .addSnapshotListener { snap, _ ->
                    val updated = parseCallSession(snap)
                    if (updated == null) {
                        callManager.stopRingbackLoop()
                        activeCall = null
                        callElapsedSec = 0
                        return@addSnapshotListener
                    }
                    activeCall = updated
                    callManager.setSpeakerEnabled(updated.speakerOn)
                    callManager.setMicMuted(updated.muted)
                    when (updated.status) {
                        "ringing" -> if (updated.callerId == currentUser?.uid) callManager.startRingbackLoop()
                        "connected" -> callManager.stopRingbackLoop()
                        "ended", "declined", "missed" -> {
                            callManager.stopRingbackLoop()
                            callManager.playCallTone(ToneGenerator.TONE_PROP_BEEP, 250L)
                            Handler(Looper.getMainLooper()).postDelayed({
                                if (activeCall?.callId == callId) {
                                    activeCall = null
                                    callElapsedSec = 0
                                }
                            }, 800L)
                        }
                    }
                }
            onDispose {
                reg.remove()
                callManager.stopRingbackLoop()
                onSetKeepScreenOn(false)
            }
        }
    }

    LaunchedEffect(activeCall?.callId, activeCall?.status) {
        val call = activeCall
        if (call != null && call.status == "connected") {
            while (true) {
                val baseMs = if (call.connectedAtMs > 0L) call.connectedAtMs else System.currentTimeMillis()
                callElapsedSec = ((System.currentTimeMillis() - baseMs) / 1000L).toInt().coerceAtLeast(0)
                delay(1000L)
            }
        } else {
            callElapsedSec = 0
        }
    }

    fun performSignOut() {
        scope.launch {
            val uid = auth.currentUser?.uid
            callManager.releaseAll()
            onSetKeepScreenOn(false)
            if (!uid.isNullOrBlank()) {
                try {
                    firestore.collection("users").document(uid)
                        .set(
                            mapOf("online" to false, "lastSeenMs" to System.currentTimeMillis()),
                            SetOptions.merge()
                        ).await()
                } catch (_: Exception) {
                }
            }
            userProfile = UserProfile()
            rooms = emptyList()
            activeRoom = null
            stories = emptyList()
            activeStory = null
            activeCall = null
            incomingCall = null
            showCreateRoomDialog = false
            showJoinCodeDialog = false
            showDirectChatDialog = false
            showCreateStoryDialog = false
            showProfileSettingsDialog = false
            showBlockedUsersDialog = false
            roomToManage = null
            fullScreenPhotoBase64 = null
            auth.signOut()
        }
    }

    BackHandler(enabled = fullScreenPhotoBase64 != null || activeStory != null || activeRoom != null) {
        when {
            fullScreenPhotoBase64 != null -> fullScreenPhotoBase64 = null
            activeStory != null -> activeStory = null
            activeRoom != null -> activeRoom = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (currentUser == null) {
            AuthScreen(
                auth = auth,
                firestore = firestore,
                onAuthenticated = { isBootstrapping = true }
            )
        } else if (isBootstrapping && userProfile.uid.isBlank()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading workspace...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            val uid = currentUser!!.uid
            val effectiveProfile = if (userProfile.uid.isBlank()) {
                UserProfile(
                    uid = uid,
                    email = currentUser?.email ?: "",
                    displayName = currentUser?.displayName ?: (currentUser?.email?.substringBefore("@") ?: "User")
                )
            } else {
                userProfile
            }

            if (activeRoom != null) {
                ChatRoomScreen(
                    currentProfile = effectiveProfile,
                    room = activeRoom!!,
                    firestore = firestore,
                    onBack = { activeRoom = null },
                    onOpenPhoto = { base64 -> fullScreenPhotoBase64 = base64 },
                    onOpenRoomManagement = { r -> roomToManage = r },
                    onStartVoiceCall = { targetRoom ->
                        scope.launch {
                            val calleeId = targetRoom.otherUserId
                            if (calleeId.isBlank() || calleeId == uid) {
                                Toast.makeText(context, "Voice call is available in direct chats.", Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            if (isUserInBlockedSet(calleeId, effectiveProfile.blockedUsers)) {
                                Toast.makeText(context, "Cannot call a blocked user.", Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            val callId = "call_${System.currentTimeMillis()}_${uid.take(6)}"
                            val session = CallSession(
                                callId = callId,
                                callerId = uid,
                                callerName = effectiveProfile.displayName.ifBlank { effectiveProfile.username },
                                callerAvatarBase64 = effectiveProfile.avatarBase64,
                                calleeId = calleeId,
                                calleeName = targetRoom.title.ifBlank { targetRoom.otherUsername },
                                calleeAvatarBase64 = targetRoom.otherAvatarBase64,
                                roomId = targetRoom.id,
                                status = "ringing",
                                speakerOn = false,
                                muted = false,
                                startedAtMs = System.currentTimeMillis()
                            )
                            try {
                                firestore.collection("calls").document(callId).set(
                                    mapOf(
                                        "callId" to session.callId,
                                        "callerId" to session.callerId,
                                        "callerName" to session.callerName,
                                        "callerAvatarBase64" to session.callerAvatarBase64,
                                        "calleeId" to session.calleeId,
                                        "calleeName" to session.calleeName,
                                        "calleeAvatarBase64" to session.calleeAvatarBase64,
                                        "roomId" to session.roomId,
                                        "status" to session.status,
                                        "speakerOn" to session.speakerOn,
                                        "muted" to session.muted,
                                        "startedAtMs" to session.startedAtMs,
                                        "connectedAtMs" to 0L,
                                        "endedAtMs" to 0L
                                    )
                                ).await()
                                activeCall = session
                            } catch (e: Exception) {
                                Toast.makeText(context, "Call failed: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            } else {
                HomeRoomsScreen(
                    currentProfile = effectiveProfile,
                    rooms = rooms,
                    stories = stories,
                    firestore = firestore,
                    onOpenRoom = { room -> activeRoom = room },
                    onOpenStory = { story ->
                        activeStory = story
                        if (!story.viewedBy.contains(uid)) {
                            firestore.collection("stories").document(story.id)
                                .set(mapOf("viewedBy" to FieldValue.arrayUnion(uid)), SetOptions.merge())
                        }
                    },
                    onShowCreateStory = { showCreateStoryDialog = true },
                    onShowCreateRoom = { showCreateRoomDialog = true },
                    onShowJoinCode = { showJoinCodeDialog = true },
                    onShowDirectChat = { showDirectChatDialog = true },
                    onShowProfileSettings = { showProfileSettingsDialog = true },
                    onShowBlockedUsers = { showBlockedUsersDialog = true },
                    onSignOut = { performSignOut() }
                )
            }
        }

        val inc = incomingCall
        if (inc != null && activeCall == null && currentUser != null) {
            IncomingCallOverlay(
                call = inc,
                onAccept = {
                    scope.launch {
                        try {
                            firestore.collection("calls").document(inc.callId).set(
                                mapOf(
                                    "status" to "connected",
                                    "connectedAtMs" to System.currentTimeMillis()
                                ),
                                SetOptions.merge()
                            ).await()
                            incomingCall = null
                            activeCall = inc.copy(status = "connected", connectedAtMs = System.currentTimeMillis())
                        } catch (_: Exception) {
                        }
                    }
                },
                onDecline = {
                    scope.launch {
                        try {
                            firestore.collection("calls").document(inc.callId).set(
                                mapOf(
                                    "status" to "declined",
                                    "endedAtMs" to System.currentTimeMillis()
                                ),
                                SetOptions.merge()
                            ).await()
                        } catch (_: Exception) {
                        }
                        incomingCall = null
                    }
                }
            )
        }

        val curCall = activeCall
        if (curCall != null && currentUser != null) {
            ActiveCallOverlay(
                call = curCall,
                currentUid = currentUser!!.uid,
                elapsedSec = callElapsedSec,
                onToggleMute = {
                    firestore.collection("calls").document(curCall.callId)
                        .set(mapOf("muted" to !curCall.muted), SetOptions.merge())
                },
                onToggleSpeaker = {
                    firestore.collection("calls").document(curCall.callId)
                        .set(mapOf("speakerOn" to !curCall.speakerOn), SetOptions.merge())
                },
                onEndCall = {
                    scope.launch {
                        try {
                            firestore.collection("calls").document(curCall.callId).set(
                                mapOf(
                                    "status" to "ended",
                                    "endedAtMs" to System.currentTimeMillis()
                                ),
                                SetOptions.merge()
                            ).await()
                        } catch (_: Exception) {
                        }
                        callManager.stopRingbackLoop()
                        activeCall = null
                        callElapsedSec = 0
                    }
                }
            )
        }

        val st = activeStory
        if (st != null) {
            StoryViewerOverlay(story = st, onClose = { activeStory = null })
        }

        val photoB64 = fullScreenPhotoBase64
        if (photoB64 != null) {
            FullScreenPhotoOverlay(base64 = photoB64, onClose = { fullScreenPhotoBase64 = null })
        }

        if (showCreateRoomDialog && currentUser != null) {
            CreateRoomDialog(
                currentUid = currentUser!!.uid,
                firestore = firestore,
                onDismiss = { showCreateRoomDialog = false },
                onCreated = { createdRoom ->
                    showCreateRoomDialog = false
                    activeRoom = createdRoom
                }
            )
        }

        if (showJoinCodeDialog && currentUser != null) {
            JoinByCodeDialog(
                currentUid = currentUser!!.uid,
                firestore = firestore,
                onDismiss = { showJoinCodeDialog = false },
                onJoined = { joinedRoom ->
                    showJoinCodeDialog = false
                    activeRoom = joinedRoom
                }
            )
        }

        if (showDirectChatDialog && currentUser != null) {
            DirectChatSearchDialog(
                currentProfile = userProfile.copy(uid = currentUser!!.uid),
                firestore = firestore,
                onDismiss = { showDirectChatDialog = false },
                onOpenDirectRoom = { room ->
                    showDirectChatDialog = false
                    activeRoom = room
                }
            )
        }

        if (showCreateStoryDialog && currentUser != null) {
            CreateStoryDialog(
                currentProfile = userProfile.copy(uid = currentUser!!.uid),
                firestore = firestore,
                onDismiss = { showCreateStoryDialog = false }
            )
        }

        if (showProfileSettingsDialog && currentUser != null) {
            ProfileAndAccountSettingsDialog(
                currentUser = currentUser!!,
                profile = userProfile.copy(
                    uid = currentUser!!.uid,
                    email = userProfile.email.ifBlank { currentUser?.email ?: "" }
                ),
                firestore = firestore,
                onDismiss = { showProfileSettingsDialog = false },
                onSignOut = {
                    showProfileSettingsDialog = false
                    performSignOut()
                }
            )
        }

        if (showBlockedUsersDialog && currentUser != null) {
            BlockedUsersDialog(
                currentUid = currentUser!!.uid,
                blockedIds = userProfile.blockedUsers,
                firestore = firestore,
                onDismiss = { showBlockedUsersDialog = false }
            )
        }

        val mgmtRoom = roomToManage
        if (mgmtRoom != null && currentUser != null) {
            RoomManagementDialog(
                room = mgmtRoom,
                currentUid = currentUser!!.uid,
                firestore = firestore,
                onDismiss = { roomToManage = null },
                onRoomLeftOrDeleted = {
                    roomToManage = null
                    if (activeRoom?.id == mgmtRoom.id) activeRoom = null
                }
            )
        }
    }
}

// ============================================================================
// Authentication Screen (Sign In & Sign Up)
// ============================================================================

@Composable
fun AuthScreen(
    auth: FirebaseAuth,
    firestore: FirebaseFirestore,
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submitAuth() {
        val cleanEmail = email.trim()
        val cleanPass = password
        if (cleanEmail.isBlank() || cleanPass.length < 6) {
            errorMessage = "Enter a valid email and a password of at least 6 characters."
            return
        }

        isLoading = true
        errorMessage = null

        scope.launch {
            try {
                if (isSignUp) {
                    val cleanUsername = normalizeUsernameInput(username)
                    val cleanDisplay = displayName.trim().ifBlank { cleanUsername.ifBlank { "Member" } }
                    if (!isValidUsername(cleanUsername)) {
                        errorMessage = "Username must be 3-20 lowercase letters, numbers, or underscores."
                        isLoading = false
                        return@launch
                    }

                    val existingUser = firestore.collection("users")
                        .whereEqualTo("username", cleanUsername)
                        .limit(1)
                        .get()
                        .await()
                    if (!existingUser.isEmpty) {
                        errorMessage = "Username @$cleanUsername is already taken."
                        isLoading = false
                        return@launch
                    }

                    val result = auth.createUserWithEmailAndPassword(cleanEmail, cleanPass).await()
                    val uid = result.user?.uid ?: throw IllegalStateException("Missing user ID")

                    firestore.collection("users").document(uid).set(
                        mapOf(
                            "uid" to uid,
                            "username" to cleanUsername,
                            "displayName" to cleanDisplay,
                            "email" to cleanEmail,
                            "bio" to "",
                            "avatarBase64" to "",
                            "online" to true,
                            "lastSeenMs" to System.currentTimeMillis(),
                            "blockedUsers" to emptyList<String>(),
                            "fcmToken" to ""
                        )
                    ).await()
                    Toast.makeText(context, "Account created!", Toast.LENGTH_SHORT).show()
                    onAuthenticated()
                } else {
                    auth.signInWithEmailAndPassword(cleanEmail, cleanPass).await()
                    onAuthenticated()
                }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Authentication failed."
            } finally {
                isLoading = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF090D16), Color(0xFF101B2E), Color(0xFF090D16))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (isSignUp) "Create Account" else "Welcome Back",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isSignUp) "Join direct chats, rooms, channels & stories" else "Sign in to continue to your chats",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (isSignUp) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username (e.g. alex_dev)") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = { submitAuth() },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            text = if (isSignUp) "Sign Up" else "Sign In",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = {
                        isSignUp = !isSignUp
                        errorMessage = null
                    }
                ) {
                    Text(
                        text = if (isSignUp) "Already have an account? Sign In" else "Don't have an account? Sign Up",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

// ============================================================================
// Home Rooms & Stories Screen (Seen / Unseen indicators in chat list)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRoomsScreen(
    currentProfile: UserProfile,
    rooms: List<ChatRoom>,
    stories: List<StoryItem>,
    firestore: FirebaseFirestore,
    onOpenRoom: (ChatRoom) -> Unit,
    onOpenStory: (StoryItem) -> Unit,
    onShowCreateStory: () -> Unit,
    onShowCreateRoom: () -> Unit,
    onShowJoinCode: () -> Unit,
    onShowDirectChat: () -> Unit,
    onShowProfileSettings: () -> Unit,
    onShowBlockedUsers: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filterTab by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var fabMenuExpanded by remember { mutableStateOf(false) }

    val filteredRooms = remember(rooms, filterTab, searchQuery) {
        rooms.filter { room ->
            val matchesTab = when (filterTab) {
                "direct" -> room.type == "direct" || room.type == "saved"
                "group" -> room.type == "group"
                "channel" -> room.type == "channel"
                else -> true
            }
            val q = searchQuery.trim().lowercase(Locale.getDefault())
            val matchesSearch = q.isEmpty() ||
                room.title.lowercase(Locale.getDefault()).contains(q) ||
                room.otherUsername.lowercase(Locale.getDefault()).contains(q) ||
                room.lastMessageText.lowercase(Locale.getDefault()).contains(q)
            matchesTab && matchesSearch
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarBadge(
                            avatarBase64 = currentProfile.avatarBase64,
                            name = currentProfile.displayName.ifBlank { currentProfile.username },
                            sizeDp = 36,
                            online = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = currentProfile.displayName.ifBlank { currentProfile.username.ifBlank { "Chats" } },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (currentProfile.username.isNotBlank()) {
                                Text(
                                    text = "@${currentProfile.username}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSearchBar = !showSearchBar }) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Search rooms"
                        )
                    }
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(imageVector = Icons.Filled.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Account & Profile Settings") },
                            leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShowProfileSettings()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Blocked Users (${currentProfile.blockedUsers.size})") },
                            leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShowBlockedUsers()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Join by Invite Code") },
                            leadingIcon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShowJoinCode()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Sign Out", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onSignOut()
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                AnimatedVisibility(visible = fabMenuExpanded) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        FabSubAction("New Direct Chat", Icons.Filled.Person) {
                            fabMenuExpanded = false
                            onShowDirectChat()
                        }
                        FabSubAction("New Group / Channel", Icons.Filled.Add) {
                            fabMenuExpanded = false
                            onShowCreateRoom()
                        }
                        FabSubAction("Join by Code", Icons.Filled.PersonAdd) {
                            fabMenuExpanded = false
                            onShowJoinCode()
                        }
                        FabSubAction("Post Story", Icons.Filled.Photo) {
                            fabMenuExpanded = false
                            onShowCreateStory()
                        }
                    }
                }
                FloatingActionButton(
                    onClick = { fabMenuExpanded = !fabMenuExpanded },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = if (fabMenuExpanded) Icons.Filled.Close else Icons.Filled.Add,
                        contentDescription = "Quick actions"
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search chats, groups, channels...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            StoriesStrip(
                currentUid = currentProfile.uid,
                stories = stories,
                currentAvatarBase64 = currentProfile.avatarBase64,
                onAddStory = onShowCreateStory,
                onOpenStory = onOpenStory
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipPill("All", filterTab == "all") { filterTab = "all" }
                FilterChipPill("Direct & Saved", filterTab == "direct") { filterTab = "direct" }
                FilterChipPill("Groups", filterTab == "group") { filterTab = "group" }
                FilterChipPill("Channels", filterTab == "channel") { filterTab = "channel" }
            }

            if (filteredRooms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No conversations yet",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Start a direct chat, create a room, or join with an invite code.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onShowDirectChat) { Text("Start Direct Chat") }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(items = filteredRooms, key = { room -> "${room.type}_${room.id}" }) { room ->
                        RoomListItemRow(
                            room = room,
                            currentUid = currentProfile.uid,
                            onClick = { onOpenRoom(room) },
                            onTogglePin = {
                                scope.launch {
                                    try {
                                        firestore.collection("rooms").document(room.id)
                                            .set(mapOf("isPinned" to !room.isPinned), SetOptions.merge()).await()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onToggleMute = {
                                scope.launch {
                                    try {
                                        firestore.collection("rooms").document(room.id)
                                            .set(mapOf("isMuted" to !room.isMuted), SetOptions.merge()).await()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                            modifier = Modifier.padding(start = 74.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FabSubAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        label = "filterChipBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "filterChipText"
    )
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = bgColor) {
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun StoriesStrip(
    currentUid: String,
    stories: List<StoryItem>,
    currentAvatarBase64: String,
    onAddStory: () -> Unit,
    onOpenStory: (StoryItem) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "add_story_btn") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(66.dp)
                    .clickable { onAddStory() }
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = remember(currentAvatarBase64) { decodeBase64Bitmap(currentAvatarBase64) }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Add story",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(imageVector = Icons.Filled.Add, contentDescription = "Add story", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your Story",
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(items = stories, key = { it.id }) { story ->
            val unviewed = !story.viewedBy.contains(currentUid)
            val ringColor = if (unviewed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(66.dp)
                    .clickable { onOpenStory(story) }
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, ringColor, CircleShape)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Color(story.bgColorHex)),
                    contentAlignment = Alignment.Center
                ) {
                    val storyImg = remember(story.imageBase64) { decodeBase64Bitmap(story.imageBase64) }
                    val avatarImg = remember(story.ownerAvatarBase64) { decodeBase64Bitmap(story.ownerAvatarBase64) }
                    when {
                        storyImg != null -> Image(
                            bitmap = storyImg.asImageBitmap(),
                            contentDescription = story.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        avatarImg != null -> Image(
                            bitmap = avatarImg.asImageBitmap(),
                            contentDescription = story.ownerName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> Text(
                            text = story.ownerName.take(1).uppercase(Locale.getDefault()),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (story.ownerId == currentUid) "Me" else story.ownerName.ifBlank { story.ownerUsername },
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomListItemRow(
    room: ChatRoom,
    currentUid: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit
) {
    var contextMenuOpen by remember { mutableStateOf(false) }
    val isSaved = room.type == "saved" || room.id == savedRoomIdFor(currentUid)
    val titleText = if (isSaved) "Saved Messages" else room.title.ifBlank { room.otherUsername.ifBlank { "Chat" } }
    val avatarB64 = if (room.type == "direct") room.otherAvatarBase64 else room.avatarBase64

    val lastMsgFromMe = !isSaved && room.lastMessageText.isNotBlank() && room.lastMessageSenderId == currentUid
    val lastMsgFromPeer = !isSaved && room.lastMessageText.isNotBlank() && room.lastMessageSenderId.isNotBlank() && room.lastMessageSenderId != currentUid
    val isUnseenIncoming = lastMsgFromPeer && (room.unreadCount > 0 || !room.lastMessageReadBy.contains(currentUid))

    val receiptTier = remember(
        room.lastMessageSenderId,
        room.members,
        room.lastMessageDeliveredTo,
        room.lastMessageReadBy
    ) {
        computeReceiptTier(
            senderId = room.lastMessageSenderId,
            members = room.members,
            deliveredTo = room.lastMessageDeliveredTo,
            readBy = room.lastMessageReadBy
        )
    }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = { contextMenuOpen = true })
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarBadge(
                avatarBase64 = avatarB64,
                name = titleText,
                sizeDp = 48,
                online = room.type == "direct" && room.otherOnline,
                isSaved = isSaved
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = titleText,
                        fontWeight = if (isUnseenIncoming) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (room.type != "direct" && !isSaved) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = room.type.uppercase(Locale.getDefault()),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatTimestampShort(room.lastMessageAtMs),
                        fontSize = 11.sp,
                        fontWeight = if (isUnseenIncoming) FontWeight.Bold else FontWeight.Normal,
                        color = if (isUnseenIncoming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    if (lastMsgFromMe) {
                        ReceiptCheckIcon(tier = receiptTier)
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    val subtitle = when {
                        room.lastMessageText.isNotBlank() -> {
                            if (room.type != "direct" && !isSaved && room.lastMessageSenderName.isNotBlank() && !lastMsgFromMe) {
                                "${room.lastMessageSenderName}: ${room.lastMessageText}"
                            } else {
                                room.lastMessageText
                            }
                        }
                        isSaved -> "Save photos, files & quick notes here"
                        room.description.isNotBlank() -> room.description
                        else -> "No messages yet"
                    }
                    Text(
                        text = subtitle,
                        fontSize = 13.sp,
                        fontWeight = if (isUnseenIncoming) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isUnseenIncoming) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (room.isMuted) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.VolumeOff,
                            contentDescription = "Muted",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (isUnseenIncoming) {
                        val badgeText = if (room.unreadCount > 0) room.unreadCount.toString() else "1"
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = badgeText,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        DropdownMenu(expanded = contextMenuOpen, onDismissRequest = { contextMenuOpen = false }) {
            DropdownMenuItem(
                text = { Text(if (room.isPinned) "Unpin Chat" else "Pin Chat") },
                onClick = {
                    contextMenuOpen = false
                    onTogglePin()
                }
            )
            DropdownMenuItem(
                text = { Text(if (room.isMuted) "Unmute Notifications" else "Mute Notifications") },
                onClick = {
                    contextMenuOpen = false
                    onToggleMute()
                }
            )
        }
    }
}

@Composable
fun ReceiptCheckIcon(tier: Int, modifier: Modifier = Modifier) {
    // tier 0: 1 gray check (sent)
    // tier 1: 2 gray checks (delivered)
    // tier 2: 2 cyan/teal checks (seen/read)
    val iconVector = if (tier == 0) Icons.Filled.Check else Icons.Filled.DoneAll
    val tint = when (tier) {
        2 -> Color(0xFF38BDF8)
        1 -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    }
    Icon(
        imageVector = iconVector,
        contentDescription = when (tier) {
            2 -> "Seen"
            1 -> "Delivered"
            else -> "Sent"
        },
        tint = tint,
        modifier = modifier.size(15.dp)
    )
}

@Composable
fun AvatarBadge(
    avatarBase64: String,
    name: String,
    sizeDp: Int,
    online: Boolean = false,
    isSaved: Boolean = false
) {
    val bmp = remember(avatarBase64) { decodeBase64Bitmap(avatarBase64) }
    Box(modifier = Modifier.size(sizeDp.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    if (isSaved) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (isSaved) {
                Icon(
                    imageVector = Icons.Filled.AttachFile,
                    contentDescription = "Saved Messages",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size((sizeDp * 0.45f).dp)
                )
            } else {
                Text(
                    text = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    fontWeight = FontWeight.Bold,
                    fontSize = (sizeDp * 0.4f).sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (online) {
            Box(
                modifier = Modifier
                    .size((sizeDp * 0.25f).dp.coerceAtLeast(10.dp))
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF22C55E))
            )
        }
    }
}

// ============================================================================
// Chat Room Screen (1 check vs 2 checks + automatic read receipts)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    currentProfile: UserProfile,
    room: ChatRoom,
    firestore: FirebaseFirestore,
    onBack: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onOpenRoomManagement: (ChatRoom) -> Unit,
    onStartVoiceCall: (ChatRoom) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var draftText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageForActions by remember { mutableStateOf<ChatMessage?>(null) }
    var isSending by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var recordSec by remember { mutableIntStateOf(0) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var audioOutputFile by remember { mutableStateOf<File?>(null) }

    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val uid = currentProfile.uid
    val isSaved = room.type == "saved" || room.id == savedRoomIdFor(uid)
    val roomTitle = if (isSaved) "Saved Messages" else room.title.ifBlank { room.otherUsername.ifBlank { "Chat" } }
    val isChannel = room.type == "channel"
    val canPostInChannel = !isChannel ||
        room.ownerId == uid ||
        room.admins.contains(uid) ||
        room.moderators.contains(uid)

    DisposableEffect(room.id, currentProfile.blockedUsers) {
        val reg = firestore.collection("rooms").document(room.id)
            .collection("messages")
            .orderBy("createdAtMs", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    messages = snap.documents.mapNotNull { doc ->
                        val msg = parseChatMessage(doc)
                        if (msg.senderId != uid && isUserInBlockedSet(msg.senderId, currentProfile.blockedUsers)) null else msg
                    }
                }
            }
        onDispose { reg.remove() }
    }

    // Mark unread incoming messages as delivered + read when viewing the room
    LaunchedEffect(room.id, messages) {
        if (messages.isEmpty()) return@LaunchedEffect
        val unreadIncoming = messages.filter { msg ->
            msg.senderId != uid && (!msg.readBy.contains(uid) || !msg.deliveredTo.contains(uid))
        }
        if (unreadIncoming.isNotEmpty() || room.unreadCount > 0) {
            scope.launch {
                try {
                    val roomRef = firestore.collection("rooms").document(room.id)
                    for (msg in unreadIncoming.takeLast(30)) {
                        roomRef.collection("messages").document(msg.id).set(
                            mapOf(
                                "deliveredTo" to FieldValue.arrayUnion(uid),
                                "readBy" to FieldValue.arrayUnion(uid)
                            ),
                            SetOptions.merge()
                        )
                    }
                    val lastMsg = messages.lastOrNull()
                    val roomUpdate = mutableMapOf<String, Any>("unreadCount" to 0)
                    if (lastMsg != null && lastMsg.senderId != uid) {
                        roomUpdate["lastMessageReadBy"] = FieldValue.arrayUnion(uid)
                        roomUpdate["lastMessageDeliveredTo"] = FieldValue.arrayUnion(uid)
                    }
                    roomRef.set(roomUpdate, SetOptions.merge())
                } catch (_: Exception) {
                }
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSec = 0
            while (isRecording) {
                delay(1000L)
                recordSec += 1
            }
        } else {
            recordSec = 0
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaRecorder?.stop()
                mediaRecorder?.release()
            } catch (_: Exception) {
            }
            mediaRecorder = null
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
            mediaPlayer = null
        }
    }

    fun startAudioRecording() {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            Toast.makeText(context, "Microphone permission is required for voice notes.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val outFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(64000)
            recorder.setAudioSamplingRate(22050)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
            mediaRecorder = recorder
            audioOutputFile = outFile
            isRecording = true
        } catch (e: Exception) {
            Toast.makeText(context, "Could not start recording: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun stopAndSendAudioRecording() {
        if (!isRecording) return
        isRecording = false
        val duration = recordSec.coerceAtLeast(1)
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null

        val file = audioOutputFile
        audioOutputFile = null
        if (file == null || !file.exists()) return

        scope.launch {
            isSending = true
            try {
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                file.delete()
                if (bytes.size > 750_000) {
                    Toast.makeText(context, "Voice note too long (max ~750 KB).", Toast.LENGTH_SHORT).show()
                    isSending = false
                    return@launch
                }
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                sendStructuredMessage(
                    firestore = firestore,
                    room = room,
                    senderProfile = currentProfile,
                    text = "Voice message (${formatCallDuration(duration)})",
                    type = "audio",
                    mediaBase64 = encoded,
                    fileName = "voice_note.m4a",
                    fileSizeBytes = bytes.size.toLong(),
                    audioDurationSec = duration,
                    replyTo = replyTarget
                )
                replyTarget = null
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to send audio: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                isSending = false
            }
        }
    }

    fun cancelAudioRecording() {
        isRecording = false
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
        audioOutputFile?.delete()
        audioOutputFile = null
    }

    fun togglePlayAudio(message: ChatMessage) {
        if (playingMessageId == message.id) {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
            mediaPlayer = null
            playingMessageId = null
            return
        }
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
            playingMessageId = null

            val bytes = Base64.decode(message.mediaBase64, Base64.DEFAULT)
            val tempFile = File(context.cacheDir, "play_${message.id}.m4a")
            tempFile.writeBytes(bytes)

            val player = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                setOnCompletionListener {
                    playingMessageId = null
                    tempFile.delete()
                }
                prepare()
                start()
            }
            mediaPlayer = player
            playingMessageId = message.id
        } catch (e: Exception) {
            Toast.makeText(context, "Playback failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startAudioRecording()
        else Toast.makeText(context, "Microphone permission denied.", Toast.LENGTH_SHORT).show()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isSending = true
            try {
                val encodedPair = withContext(Dispatchers.IO) {
                    encodeUriToCompressedBase64(context, uri, maxDim = 800, quality = 72)
                }
                if (encodedPair == null) {
                    Toast.makeText(context, "Image could not be loaded or exceeds size limit.", Toast.LENGTH_SHORT).show()
                } else {
                    sendStructuredMessage(
                        firestore = firestore,
                        room = room,
                        senderProfile = currentProfile,
                        text = draftText.trim().ifBlank { "Photo" },
                        type = "image",
                        mediaBase64 = encodedPair.first,
                        fileName = "photo.jpg",
                        fileSizeBytes = encodedPair.second,
                        replyTo = replyTarget
                    )
                    draftText = ""
                    replyTarget = null
                }
            } finally {
                isSending = false
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isSending = true
            try {
                val triple = withContext(Dispatchers.IO) {
                    encodeFileUriToBase64(context, uri)
                }
                if (triple == null) {
                    Toast.makeText(context, "File could not be attached or exceeds 700 KB.", Toast.LENGTH_SHORT).show()
                } else {
                    sendStructuredMessage(
                        firestore = firestore,
                        room = room,
                        senderProfile = currentProfile,
                        text = triple.second,
                        type = "file",
                        mediaBase64 = triple.first,
                        fileName = triple.second,
                        fileSizeBytes = triple.third,
                        replyTo = replyTarget
                    )
                    replyTarget = null
                }
            } finally {
                isSending = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(enabled = !isSaved) { onOpenRoomManagement(room) }
                    ) {
                        AvatarBadge(
                            avatarBase64 = if (room.type == "direct") room.otherAvatarBase64 else room.avatarBase64,
                            name = roomTitle,
                            sizeDp = 36,
                            online = room.type == "direct" && room.otherOnline,
                            isSaved = isSaved
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = roomTitle,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = when {
                                isSaved -> "Personal Cloud / File Saver"
                                room.type == "direct" -> if (room.otherOnline) "Online" else "Direct Chat"
                                else -> "${room.members.size} members • ${room.type}"
                            }
                            Text(
                                text = sub,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (room.type == "direct" && room.otherUserId.isNotBlank()) {
                        IconButton(onClick = { onStartVoiceCall(room) }) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "Voice Call",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (!isSaved) {
                        IconButton(onClick = { onOpenRoomManagement(room) }) {
                            Icon(imageVector = Icons.Filled.MoreVert, contentDescription = "Room Settings")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            if (!canPostInChannel) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    Text(
                        text = "Only channel admins or moderators can post in this channel.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    val rTarget = replyTarget
                    if (rTarget != null && editingMessage == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Reply,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Replying to ${rTarget.senderName.ifBlank { "Member" }}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (rTarget.deleted) "Deleted message" else rTarget.text,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    val edMsg = editingMessage
                    if (edMsg != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Editing message",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    editingMessage = null
                                    draftText = ""
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel edit", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (isRecording) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recording ${formatCallDuration(recordSec)}",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { cancelAudioRecording() }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Discard recording", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { stopAndSendAudioRecording() }) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send voice note", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (editingMessage == null) {
                                IconButton(
                                    onClick = { photoPickerLauncher.launch("image/*") },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Photo,
                                        contentDescription = "Send photo",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { filePickerLauncher.launch("*/*") },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AttachFile,
                                        contentDescription = "Attach file",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = draftText,
                                onValueChange = { draftText = it },
                                placeholder = { Text("Message...") },
                                maxLines = 4,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                )
                            )

                            if (draftText.isNotBlank() || editingMessage != null) {
                                IconButton(
                                    enabled = !isSending,
                                    onClick = {
                                        val txt = draftText.trim()
                                        if (txt.isEmpty()) return@IconButton
                                        val ed = editingMessage
                                        if (ed != null) {
                                            scope.launch {
                                                isSending = true
                                                try {
                                                    firestore.collection("rooms").document(room.id)
                                                        .collection("messages").document(ed.id)
                                                        .set(mapOf("text" to txt, "edited" to true), SetOptions.merge()).await()
                                                    editingMessage = null
                                                    draftText = ""
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, e.message ?: "Edit failed", Toast.LENGTH_SHORT).show()
                                                } finally {
                                                    isSending = false
                                                }
                                            }
                                        } else {
                                            scope.launch {
                                                isSending = true
                                                try {
                                                    sendStructuredMessage(
                                                        firestore = firestore,
                                                        room = room,
                                                        senderProfile = currentProfile,
                                                        text = txt,
                                                        type = "text",
                                                        replyTo = replyTarget
                                                    )
                                                    draftText = ""
                                                    replyTarget = null
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, e.message ?: "Send failed", Toast.LENGTH_SHORT).show()
                                                } finally {
                                                    isSending = false
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) startAudioRecording()
                                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = "Record voice note",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 10.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items = messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == uid
                val receiptTier = if (isMine && !isSaved) {
                    computeReceiptTier(
                        senderId = msg.senderId,
                        members = room.members,
                        deliveredTo = msg.deliveredTo,
                        readBy = msg.readBy
                    )
                } else {
                    -1
                }
                MessageBubbleCard(
                    message = msg,
                    isMine = isMine,
                    showSenderName = !isMine && !isSaved && room.type != "direct",
                    receiptTier = receiptTier,
                    isPlayingAudio = playingMessageId == msg.id,
                    onToggleAudio = { togglePlayAudio(msg) },
                    onOpenPhoto = { b64 -> onOpenPhoto(b64) },
                    onLongPress = { selectedMessageForActions = msg }
                )
            }
        }
    }

    val actionMsg = selectedMessageForActions
    if (actionMsg != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedMessageForActions = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    text = "Reactions",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickReactionEmojis.forEach { emoji ->
                        val reacted = actionMsg.reactions[emoji]?.contains(uid) == true
                        Surface(
                            shape = CircleShape,
                            color = if (reacted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(42.dp)
                                .clickable {
                                    selectedMessageForActions = null
                                    scope.launch {
                                        val field = "reactions.$emoji"
                                        val updateOp = if (reacted) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
                                        try {
                                            firestore.collection("rooms").document(room.id)
                                                .collection("messages").document(actionMsg.id)
                                                .update(field, updateOp).await()
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()

                ListOptionRow(
                    title = "Reply",
                    icon = Icons.Filled.Reply,
                    onClick = {
                        replyTarget = actionMsg
                        selectedMessageForActions = null
                    }
                )

                if (!isSaved && !actionMsg.deleted) {
                    ListOptionRow(
                        title = "Save to Saved Messages",
                        icon = Icons.Filled.AttachFile,
                        onClick = {
                            selectedMessageForActions = null
                            scope.launch {
                                try {
                                    val savedRoom = ChatRoom(
                                        id = savedRoomIdFor(uid),
                                        type = "saved",
                                        title = "Saved Messages",
                                        members = listOf(uid)
                                    )
                                    sendStructuredMessage(
                                        firestore = firestore,
                                        room = savedRoom,
                                        senderProfile = currentProfile,
                                        text = actionMsg.text,
                                        type = actionMsg.type,
                                        mediaBase64 = actionMsg.mediaBase64,
                                        fileName = actionMsg.fileName,
                                        fileSizeBytes = actionMsg.fileSizeBytes,
                                        audioDurationSec = actionMsg.audioDurationSec
                                    )
                                    Toast.makeText(context, "Saved to Saved Messages", Toast.LENGTH_SHORT).show()
                                } catch (_: Exception) {
                                }
                            }
                        }
                    )
                }

                if (actionMsg.senderId == uid && !actionMsg.deleted) {
                    if (actionMsg.type == "text") {
                        ListOptionRow(
                            title = "Edit Message",
                            icon = Icons.Filled.Edit,
                            onClick = {
                                editingMessage = actionMsg
                                draftText = actionMsg.text
                                selectedMessageForActions = null
                            }
                        )
                    }
                    ListOptionRow(
                        title = "Delete Message",
                        icon = Icons.Filled.Delete,
                        tint = MaterialTheme.colorScheme.error,
                        onClick = {
                            selectedMessageForActions = null
                            scope.launch {
                                try {
                                    firestore.collection("rooms").document(room.id)
                                        .collection("messages").document(actionMsg.id)
                                        .set(
                                            mapOf(
                                                "deleted" to true,
                                                "text" to "Message deleted",
                                                "mediaBase64" to ""
                                            ),
                                            SetOptions.merge()
                                        ).await()
                                } catch (_: Exception) {
                                }
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private suspend fun sendStructuredMessage(
    firestore: FirebaseFirestore,
    room: ChatRoom,
    senderProfile: UserProfile,
    text: String,
    type: String,
    mediaBase64: String = "",
    fileName: String = "",
    fileSizeBytes: Long = 0L,
    audioDurationSec: Int = 0,
    replyTo: ChatMessage? = null
) {
    val now = System.currentTimeMillis()
    val roomRef = firestore.collection("rooms").document(room.id)
    val msgRef = roomRef.collection("messages").document()
    val senderDisplay = senderProfile.displayName.ifBlank { senderProfile.username.ifBlank { "Member" } }

    val payload = hashMapOf<String, Any>(
        "id" to msgRef.id,
        "roomId" to room.id,
        "senderId" to senderProfile.uid,
        "senderName" to senderDisplay,
        "senderUsername" to senderProfile.username,
        "senderAvatarBase64" to senderProfile.avatarBase64,
        "text" to text,
        "type" to type,
        "mediaBase64" to mediaBase64,
        "fileName" to fileName,
        "fileSizeBytes" to fileSizeBytes,
        "audioDurationSec" to audioDurationSec,
        "replyToMessageId" to (replyTo?.id ?: ""),
        "replyToSenderName" to (replyTo?.senderName ?: ""),
        "replyToPreview" to (replyTo?.text ?: ""),
        "reactions" to emptyMap<String, List<String>>(),
        "deliveredTo" to listOf(senderProfile.uid),
        "readBy" to listOf(senderProfile.uid),
        "edited" to false,
        "deleted" to false,
        "createdAtMs" to now
    )

    msgRef.set(payload).await()

    val previewText = when (type) {
        "image" -> if (text.isNotBlank() && text != "Photo") "📷 $text" else "📷 Photo"
        "audio" -> "🎤 Voice note (${formatCallDuration(audioDurationSec)})"
        "file" -> "📎 ${fileName.ifBlank { "File" }}"
        else -> text
    }

    roomRef.set(
        mapOf(
            "lastMessageText" to previewText,
            "lastMessageSenderId" to senderProfile.uid,
            "lastMessageSenderName" to senderDisplay,
            "lastMessageAtMs" to now,
            "lastMessageDeliveredTo" to listOf(senderProfile.uid),
            "lastMessageReadBy" to listOf(senderProfile.uid)
        ),
        SetOptions.merge()
    ).await()
}

@Composable
private fun MessageBubbleCard(
    message: ChatMessage,
    isMine: Boolean,
    showSenderName: Boolean,
    receiptTier: Int,
    isPlayingAudio: Boolean,
    onToggleAudio: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onLongPress: () -> Unit
) {
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp
            ),
            color = bubbleColor,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clickable(onClick = onLongPress)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                if (showSenderName) {
                    Text(
                        text = message.senderName.ifBlank { message.senderUsername },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                if (message.replyToMessageId.isNotBlank() && !message.deleted) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.22f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(
                                text = message.replyToSenderName.ifBlank { "Reply" },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = message.replyToPreview,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (message.deleted) {
                    Text(
                        text = "Message deleted",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    when (message.type) {
                        "image" -> {
                            val bmp = remember(message.mediaBase64) { decodeBase64Bitmap(message.mediaBase64) }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = message.text,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 230.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenPhoto(message.mediaBase64) }
                                )
                                if (message.text.isNotBlank() && message.text != "Photo") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(text = message.text, fontSize = 14.sp)
                                }
                            }
                        }
                        "audio" -> {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                IconButton(
                                    onClick = onToggleAudio,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingAudio) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlayingAudio) "Stop" else "Play",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (isPlayingAudio) "Playing voice note..." else "Voice note",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = formatCallDuration(message.audioDurationSec),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        "file" -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.2f))
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.fileName.ifBlank { "Attachment" },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatBytesShort(message.fileSizeBytes),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = message.text,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (message.reactions.isNotEmpty() && !message.deleted) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        message.reactions.forEach { (emoji, users) ->
                            if (users.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.25f)
                                ) {
                                    Text(
                                        text = "$emoji ${users.size}",
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (message.edited && !message.deleted) {
                        Text(
                            text = "edited • ",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatTimestampShort(message.createdAtMs),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMine && receiptTier >= 0) {
                        Spacer(modifier = Modifier.width(4.dp))
                        ReceiptCheckIcon(tier = receiptTier)
                    }
                }
            }
        }
    }
}

// ============================================================================
// Calls, Stories, Photo Viewer & Room Dialogs
// ============================================================================

@Composable
fun IncomingCallOverlay(call: CallSession, onAccept: () -> Unit, onDecline: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AvatarBadge(
                    avatarBase64 = call.callerAvatarBase64,
                    name = call.callerName,
                    sizeDp = 76,
                    online = true
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(text = call.callerName.ifBlank { "Incoming Call" }, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(text = "Incoming voice call...", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(28.dp))
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    FloatingActionButton(
                        onClick = onDecline,
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "Decline")
                    }
                    FloatingActionButton(
                        onClick = onAccept,
                        containerColor = Color(0xFF16A34A),
                        contentColor = Color.White
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = "Accept")
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    call: CallSession,
    currentUid: String,
    elapsedSec: Int,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: () -> Unit
) {
    val isCaller = call.callerId == currentUid
    val peerName = if (isCaller) call.calleeName else call.callerName
    val peerAvatar = if (isCaller) call.calleeAvatarBase64 else call.callerAvatarBase64

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1220), Color(0xFF132238), Color(0xFF090D16))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxHeight()
        ) {
            Spacer(modifier = Modifier.height(36.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AvatarBadge(avatarBase64 = peerAvatar, name = peerName, sizeDp = 96, online = true)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = peerName.ifBlank { "Voice Call" },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                val statusLabel = when (call.status) {
                    "ringing" -> if (isCaller) "Ringing..." else "Connecting..."
                    "connected" -> formatCallDuration(elapsedSec)
                    else -> call.status.replaceFirstChar { it.uppercase() }
                }
                Text(text = statusLabel, fontSize = 15.sp, color = MaterialTheme.colorScheme.secondary)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                FloatingActionButton(
                    onClick = onToggleMute,
                    containerColor = if (call.muted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (call.muted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = if (call.muted) "Unmute" else "Mute"
                    )
                }

                FloatingActionButton(
                    onClick = onEndCall,
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "End Call")
                }

                FloatingActionButton(
                    onClick = onToggleSpeaker,
                    containerColor = if (call.speakerOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (call.speakerOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                ) {
                    Icon(
                        imageVector = if (call.speakerOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                        contentDescription = "Speaker"
                    )
                }
            }
        }
    }
}

@Composable
fun StoryViewerOverlay(story: StoryItem, onClose: () -> Unit) {
    val imgBmp = remember(story.imageBase64) { decodeBase64Bitmap(story.imageBase64) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(story.bgColorHex))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (imgBmp != null) {
            Image(
                bitmap = imgBmp.asImageBitmap(),
                contentDescription = story.caption,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarBadge(avatarBase64 = story.ownerAvatarBase64, name = story.ownerName, sizeDp = 38)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = story.ownerName.ifBlank { story.ownerUsername },
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 15.sp
                )
                Text(
                    text = formatTimestampShort(story.createdAtMs),
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close story", tint = Color.White)
            }
        }

        if (story.caption.isNotBlank()) {
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = story.caption,
                    color = Color.White,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
fun FullScreenPhotoOverlay(base64: String, onClose: () -> Unit) {
    val bmp = remember(base64) { decodeBase64Bitmap(base64) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Full screen photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}

@Composable
fun CreateStoryDialog(
    currentProfile: UserProfile,
    firestore: FirebaseFirestore,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    var imageBase64 by remember { mutableStateOf("") }
    var selectedBgIndex by remember { mutableIntStateOf(0) }
    var isPosting by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                encodeUriToCompressedBase64(context, uri, maxDim = 800, quality = 72)
            }
            if (res != null) imageBase64 = res.first
            else Toast.makeText(context, "Could not load image.", Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Story (24h)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Caption") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StoryBgPalette.forEachIndexed { idx, colorHex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(colorHex))
                                .border(
                                    width = if (selectedBgIndex == idx) 2.5.dp else 1.dp,
                                    color = if (selectedBgIndex == idx) Color.White else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { selectedBgIndex = idx }
                        )
                    }
                }
                OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Photo, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (imageBase64.isNotBlank()) "Photo Selected" else "Choose Photo (Optional)")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isPosting && (caption.isNotBlank() || imageBase64.isNotBlank()),
                onClick = {
                    scope.launch {
                        isPosting = true
                        try {
                            val now = System.currentTimeMillis()
                            val ref = firestore.collection("stories").document()
                            ref.set(
                                mapOf(
                                    "id" to ref.id,
                                    "ownerId" to currentProfile.uid,
                                    "ownerName" to currentProfile.displayName.ifBlank { currentProfile.username },
                                    "ownerUsername" to currentProfile.username,
                                    "ownerAvatarBase64" to currentProfile.avatarBase64,
                                    "caption" to caption.trim(),
                                    "imageBase64" to imageBase64,
                                    "bgColorHex" to StoryBgPalette[selectedBgIndex],
                                    "createdAtMs" to now,
                                    "expiresAtMs" to now + 24L * 60L * 60L * 1000L,
                                    "viewedBy" to listOf(currentProfile.uid)
                                )
                            ).await()
                            onDismiss()
                        } catch (e: Exception) {
                            Toast.makeText(context, e.message ?: "Failed to post story", Toast.LENGTH_SHORT).show()
                        } finally {
                            isPosting = false
                        }
                    }
                }
            ) {
                Text("Post")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreateRoomDialog(
    currentUid: String,
    firestore: FirebaseFirestore,
    onDismiss: () -> Unit,
    onCreated: (ChatRoom) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var roomType by remember { mutableStateOf("group") }
    var isCreating by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill("Group", roomType == "group") { roomType = "group" }
                    FilterChipPill("Channel", roomType == "channel") { roomType = "channel" }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Room Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isCreating && title.trim().isNotEmpty(),
                onClick = {
                    scope.launch {
                        isCreating = true
                        try {
                            val now = System.currentTimeMillis()
                            val docRef = firestore.collection("rooms").document()
                            val code = generateInviteCode()
                            docRef.set(
                                mapOf(
                                    "id" to docRef.id,
                                    "type" to roomType,
                                    "title" to title.trim(),
                                    "description" to description.trim(),
                                    "avatarBase64" to "",
                                    "ownerId" to currentUid,
                                    "admins" to listOf(currentUid),
                                    "moderators" to listOf(currentUid),
                                    "members" to listOf(currentUid),
                                    "inviteCode" to code,
                                    "lastMessageText" to "",
                                    "lastMessageSenderId" to "",
                                    "lastMessageSenderName" to "",
                                    "lastMessageAtMs" to now,
                                    "lastMessageReadBy" to emptyList<String>(),
                                    "lastMessageDeliveredTo" to emptyList<String>(),
                                    "unreadCount" to 0,
                                    "isPinned" to false,
                                    "isMuted" to false
                                )
                            ).await()
                            onCreated(
                                ChatRoom(
                                    id = docRef.id,
                                    type = roomType,
                                    title = title.trim(),
                                    description = description.trim(),
                                    ownerId = currentUid,
                                    admins = listOf(currentUid),
                                    moderators = listOf(currentUid),
                                    members = listOf(currentUid),
                                    inviteCode = code,
                                    lastMessageAtMs = now
                                )
                            )
                        } catch (e: Exception) {
                            Toast.makeText(context, e.message ?: "Could not create room", Toast.LENGTH_SHORT).show()
                        } finally {
                            isCreating = false
                        }
                    }
                }
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun JoinByCodeDialog(
    currentUid: String,
    firestore: FirebaseFirestore,
    onDismiss: () -> Unit,
    onJoined: (ChatRoom) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var isJoining by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join by Invite Code") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase(Locale.getDefault()) },
                label = { Text("6-Character Code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                enabled = !isJoining && code.trim().length >= 4,
                onClick = {
                    scope.launch {
                        isJoining = true
                        try {
                            val snap = firestore.collection("rooms")
                                .whereEqualTo("inviteCode", code.trim())
                                .limit(1)
                                .get()
                                .await()
                            val doc = snap.documents.firstOrNull()
                            if (doc == null) {
                                Toast.makeText(context, "No room found for that code.", Toast.LENGTH_SHORT).show()
                            } else {
                                doc.reference.update("members", FieldValue.arrayUnion(currentUid)).await()
                                val updatedDoc = doc.reference.get().await()
                                onJoined(parseChatRoom(updatedDoc, currentUid))
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, e.message ?: "Join failed", Toast.LENGTH_SHORT).show()
                        } finally {
                            isJoining = false
                        }
                    }
                }
            ) {
                Text("Join")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DirectChatSearchDialog(
    currentProfile: UserProfile,
    firestore: FirebaseFirestore,
    onDismiss: () -> Unit,
    onOpenDirectRoom: (ChatRoom) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val cleaned = normalizeUsernameInput(query)
        if (cleaned.isEmpty()) {
            results = emptyList()
            return@LaunchedEffect
        }
        isSearching = true
        try {
            val snap = firestore.collection("users")
                .orderBy("username")
                .startAt(cleaned)
                .endAt(cleaned + "\uf8ff")
                .limit(20)
                .get()
                .await()
            results = snap.documents.map { parseUserProfile(it) }.filter { user ->
                user.uid.isNotBlank() &&
                    user.uid != currentProfile.uid &&
                    !isUserInBlockedSet(user.uid, currentProfile.blockedUsers)
            }
        } catch (_: Exception) {
            results = emptyList()
        } finally {
            isSearching = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Direct Chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search by @username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isSearching) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                        items(results, key = { it.uid }) { peer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            try {
                                                val dmId = directRoomIdFor(currentProfile.uid, peer.uid)
                                                val ref = firestore.collection("rooms").document(dmId)
                                                val snap = ref.get().await()
                                                val peerLabel = peer.displayName.ifBlank { peer.username }
                                                if (!snap.exists()) {
                                                    ref.set(
                                                        mapOf(
                                                            "id" to dmId,
                                                            "type" to "direct",
                                                            "title" to peerLabel,
                                                            "description" to "",
                                                            "avatarBase64" to "",
                                                            "ownerId" to currentProfile.uid,
                                                            "admins" to listOf(currentProfile.uid, peer.uid),
                                                            "moderators" to emptyList<String>(),
                                                            "members" to listOf(currentProfile.uid, peer.uid),
                                                            "inviteCode" to "",
                                                            "lastMessageText" to "",
                                                            "lastMessageSenderId" to "",
                                                            "lastMessageSenderName" to "",
                                                            "lastMessageAtMs" to System.currentTimeMillis(),
                                                            "lastMessageReadBy" to emptyList<String>(),
                                                            "lastMessageDeliveredTo" to emptyList<String>(),
                                                            "unreadCount" to 0,
                                                            "isPinned" to false,
                                                            "isMuted" to false,
                                                            "otherUsername" to peer.username,
                                                            "otherAvatarBase64" to peer.avatarBase64,
                                                            "otherOnline" to peer.online
                                                        )
                                                    ).await()
                                                }
                                                onOpenDirectRoom(
                                                    ChatRoom(
                                                        id = dmId,
                                                        type = "direct",
                                                        title = peerLabel,
                                                        members = listOf(currentProfile.uid, peer.uid),
                                                        otherUserId = peer.uid,
                                                        otherUsername = peer.username,
                                                        otherAvatarBase64 = peer.avatarBase64,
                                                        otherOnline = peer.online
                                                    )
                                                )
                                            } catch (e: Exception) {
                                                Toast.makeText(context, e.message ?: "Could not open chat", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarBadge(
                                    avatarBase64 = peer.avatarBase64,
                                    name = peer.displayName.ifBlank { peer.username },
                                    sizeDp = 38,
                                    online = peer.online
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = peer.displayName.ifBlank { peer.username },
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "@${peer.username}",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun RoomManagementDialog(
    room: ChatRoom,
    currentUid: String,
    firestore: FirebaseFirestore,
    onDismiss: () -> Unit,
    onRoomLeftOrDeleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOwner = room.ownerId == currentUid
    val ownerLabel = if (room.ownerId == currentUid) "You (${room.ownerId})" else room.ownerId
    val adminsList = room.admins
    val moderatorsList = room.moderators

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(room.title.ifBlank { "Room Details" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Type: ${room.type}", fontSize = 13.sp)
                Text("Members: ${room.members.size}", fontSize = 13.sp)
                if (room.inviteCode.isNotBlank()) {
                    Text(
                        "Invite Code: ${room.inviteCode}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text("Owner: $ownerLabel", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Admins (${adminsList.size}): ${if (adminsList.isEmpty()) "None" else adminsList.joinToString(", ")}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Moderators (${moderatorsList.size}): ${if (moderatorsList.isEmpty()) "None" else moderatorsList.joinToString(", ")}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            if (isOwner) {
                TextButton(
                    onClick = {
                        scope.launch {
                            try {
                                firestore.collection("rooms").document(room.id).delete().await()
                                Toast.makeText(context, "Room deleted", Toast.LENGTH_SHORT).show()
                                onRoomLeftOrDeleted()
                            } catch (e: Exception) {
                                Toast.makeText(context, e.message ?: "Delete failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Delete Room", color = MaterialTheme.colorScheme.error)
                }
            } else {
                TextButton(
                    onClick = {
                        scope.launch {
                            try {
                                firestore.collection("rooms").document(room.id)
                                    .update("members", FieldValue.arrayRemove(currentUid)).await()
                                Toast.makeText(context, "Left room", Toast.LENGTH_SHORT).show()
                                onRoomLeftOrDeleted()
                            } catch (e: Exception) {
                                Toast.makeText(context, e.message ?: "Leave failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Leave Room", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun BlockedUsersDialog(
    currentUid: String,
    blockedIds: List<String>,
    firestore: FirebaseFirestore,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Blocked Users (${blockedIds.size})") },
        text = {
            if (blockedIds.isEmpty()) {
                Text("No blocked users.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                    items(blockedIds, key = { it }) { blockedUid ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = blockedUid,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        try {
                                            firestore.collection("users").document(currentUid)
                                                .update("blockedUsers", FieldValue.arrayRemove(blockedUid)).await()
                                            Toast.makeText(context, "Unblocked", Toast.LENGTH_SHORT).show()
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            ) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

// ============================================================================
// Profile + Email Change + Password Change + Sign Out Dialog
// ============================================================================

@Composable
fun ProfileAndAccountSettingsDialog(
    currentUser: FirebaseUser,
    profile: UserProfile,
    firestore: FirebaseFirestore,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSection by remember { mutableStateOf("profile") }

    var displayName by remember { mutableStateOf(profile.displayName) }
    var bio by remember { mutableStateOf(profile.bio) }
    var avatarBase64 by remember { mutableStateOf(profile.avatarBase64) }
    var isSavingProfile by remember { mutableStateOf(false) }

    var currentPassForEmail by remember { mutableStateOf("") }
    var newEmailInput by remember { mutableStateOf(currentUser.email ?: "") }
    var isUpdatingEmail by remember { mutableStateOf(false) }
    var emailStatusMessage by remember { mutableStateOf<String?>(null) }

    var currentPassForPassword by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmNewPasswordInput by remember { mutableStateOf("") }
    var isUpdatingPassword by remember { mutableStateOf(false) }
    var passwordStatusMessage by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val encoded = withContext(Dispatchers.IO) {
                encodeUriToCompressedBase64(context, uri, maxDim = 360, quality = 75)
            }
            if (encoded != null) avatarBase64 = encoded.first
            else Toast.makeText(context, "Could not load photo.", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun reauthenticateUser(plainPassword: String) {
        val emailStr = currentUser.email
        if (emailStr.isNullOrBlank()) {
            throw IllegalStateException("No email address associated with this account.")
        }
        val credential: AuthCredential = EmailAuthProvider.getCredential(emailStr, plainPassword)
        currentUser.reauthenticate(credential).await()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Account & Profile",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onSignOut) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sign Out", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChipPill("Profile", activeSection == "profile") { activeSection = "profile" }
                    FilterChipPill("Change Email", activeSection == "email") { activeSection = "email" }
                    FilterChipPill("Change Password", activeSection == "password") { activeSection = "password" }
                }

                when (activeSection) {
                    "profile" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AvatarBadge(
                                avatarBase64 = avatarBase64,
                                name = displayName.ifBlank { profile.username },
                                sizeDp = 58,
                                online = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (profile.username.isNotBlank()) {
                                    Text(
                                        text = "@${profile.username}",
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = currentUser.email ?: profile.email,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                OutlinedButton(
                                    onClick = { avatarPicker.launch("image/*") },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text("Change Photo", fontSize = 12.sp)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = { Text("Bio") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            enabled = !isSavingProfile,
                            onClick = {
                                scope.launch {
                                    isSavingProfile = true
                                    try {
                                        firestore.collection("users").document(currentUser.uid)
                                            .set(
                                                mapOf(
                                                    "displayName" to displayName.trim(),
                                                    "bio" to bio.trim(),
                                                    "avatarBase64" to avatarBase64
                                                ),
                                                SetOptions.merge()
                                            ).await()
                                        Toast.makeText(context, "Profile updated", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.message ?: "Update failed", Toast.LENGTH_SHORT).show()
                                    } finally {
                                        isSavingProfile = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isSavingProfile) "Saving..." else "Save Profile")
                        }
                    }

                    "email" -> {
                        Text(
                            text = "Current Email: ${currentUser.email ?: "None"}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = currentPassForEmail,
                            onValueChange = { currentPassForEmail = it },
                            label = { Text("Current Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newEmailInput,
                            onValueChange = { newEmailInput = it },
                            label = { Text("New Email Address") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (emailStatusMessage != null) {
                            Text(
                                text = emailStatusMessage!!,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            enabled = !isUpdatingEmail,
                            onClick = {
                                val targetEmail = newEmailInput.trim()
                                if (currentPassForEmail.isBlank()) {
                                    emailStatusMessage = "Enter your current password first."
                                    return@Button
                                }
                                if (targetEmail.isBlank() || !targetEmail.contains("@")) {
                                    emailStatusMessage = "Enter a valid new email address."
                                    return@Button
                                }
                                scope.launch {
                                    isUpdatingEmail = true
                                    emailStatusMessage = null
                                    try {
                                        reauthenticateUser(currentPassForEmail)
                                        currentUser.verifyBeforeUpdateEmail(targetEmail).await()
                                        firestore.collection("users").document(currentUser.uid)
                                            .set(mapOf("email" to targetEmail), SetOptions.merge()).await()
                                        currentPassForEmail = ""
                                        emailStatusMessage = "Verification sent to $targetEmail. Confirm via your inbox to complete the change."
                                    } catch (e: Exception) {
                                        emailStatusMessage = e.localizedMessage ?: "Failed to update email."
                                    } finally {
                                        isUpdatingEmail = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isUpdatingEmail) "Updating..." else "Update Email")
                        }
                    }

                    "password" -> {
                        OutlinedTextField(
                            value = currentPassForPassword,
                            onValueChange = { currentPassForPassword = it },
                            label = { Text("Current Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPasswordInput,
                            onValueChange = { newPasswordInput = it },
                            label = { Text("New Password (min 6 chars)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirmNewPasswordInput,
                            onValueChange = { confirmNewPasswordInput = it },
                            label = { Text("Confirm New Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (passwordStatusMessage != null) {
                            Text(
                                text = passwordStatusMessage!!,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            enabled = !isUpdatingPassword,
                            onClick = {
                                if (currentPassForPassword.isBlank()) {
                                    passwordStatusMessage = "Enter your current password."
                                    return@Button
                                }
                                if (newPasswordInput.length < 6) {
                                    passwordStatusMessage = "New password must be at least 6 characters."
                                    return@Button
                                }
                                if (newPasswordInput != confirmNewPasswordInput) {
                                    passwordStatusMessage = "New passwords do not match."
                                    return@Button
                                }
                                scope.launch {
                                    isUpdatingPassword = true
                                    passwordStatusMessage = null
                                    try {
                                        reauthenticateUser(currentPassForPassword)
                                        currentUser.updatePassword(newPasswordInput).await()
                                        currentPassForPassword = ""
                                        newPasswordInput = ""
                                        confirmNewPasswordInput = ""
                                        passwordStatusMessage = "Password updated successfully."
                                        Toast.makeText(context, "Password updated", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        passwordStatusMessage = e.localizedMessage ?: "Failed to update password."
                                    } finally {
                                        isUpdatingPassword = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isUpdatingPassword) "Updating..." else "Update Password")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun ListOptionRow(
    title: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = title, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
