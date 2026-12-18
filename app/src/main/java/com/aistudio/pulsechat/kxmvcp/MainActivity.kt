package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// 1. NORMALIZATION, PAIR KEY & SESSION ISOLATION HELPERS
// ============================================================================

fun normalizeUsername(raw: String): String =
    raw.trim().removePrefix("@").lowercase(Locale.ROOT)

fun pairKeyFor(uidA: String, uidB: String): String {
    val a = uidA.trim()
    val b = uidB.trim()
    return if (a <= b) "${a}_${b}" else "${b}_${a}"
}

fun resolveDirectOtherUid(
    currentUid: String,
    roomId: String,
    members: List<String>,
    explicitOtherUid: String = ""
): String {
    if (explicitOtherUid.isNotBlank() && explicitOtherUid != currentUid) {
        return explicitOtherUid
    }
    val fromMembers = members.firstOrNull { it.isNotBlank() && it != currentUid }
    if (!fromMembers.isNullOrBlank()) return fromMembers

    val cleanId = roomId.removePrefix("dm_")
    if (cleanId.contains("_")) {
        val parts = cleanId.split("_", limit = 2)
        if (parts.size == 2) {
            if (parts[0] == currentUid) return parts[1]
            if (parts[1] == currentUid) return parts[0]
        }
    }
    return ""
}

// ============================================================================
// 2. THEME PALETTE (DARK & LIGHT MODE)
// ============================================================================

data class PulsePalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val primaryVariant: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onBackground: Color,
    val onSurface: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val bubbleMine: Color,
    val bubbleOther: Color,
    val border: Color,
    val onlineGreen: Color,
    val danger: Color,
    val warning: Color,
    val gold: Color
)

private val DarkPalette = PulsePalette(
    isDark = true,
    background = Color(0xFF0A0D14),
    surface = Color(0xFF111622),
    surfaceVariant = Color(0xFF182032),
    surfaceElevated = Color(0xFF1E293E),
    primary = Color(0xFF6366F1),
    primaryVariant = Color(0xFF4F46E5),
    onPrimary = Color.White,
    secondary = Color(0xFF10B981),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    bubbleMine = Color(0xFF4F46E5),
    bubbleOther = Color(0xFF1A2234),
    border = Color(0xFF263248),
    onlineGreen = Color(0xFF22C55E),
    danger = Color(0xFFEF4444),
    warning = Color(0xFFF59E0B),
    gold = Color(0xFFFBBF24)
)

private val LightPalette = PulsePalette(
    isDark = false,
    background = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEF2F7),
    surfaceElevated = Color(0xFFE2E8F0),
    primary = Color(0xFF4F46E5),
    primaryVariant = Color(0xFF4338CA),
    onPrimary = Color.White,
    secondary = Color(0xFF059669),
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF1E293B),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    bubbleMine = Color(0xFF4F46E5),
    bubbleOther = Color(0xFFFFFFFF),
    border = Color(0xFFCBD5E1),
    onlineGreen = Color(0xFF16A34A),
    danger = Color(0xFFDC2626),
    warning = Color(0xFFD97706),
    gold = Color(0xFFD97706)
)

val LocalPulsePalette = compositionLocalOf { DarkPalette }

// ============================================================================
// 3. DATA MODELS
// ============================================================================

data class UserProfile(
    val uid: String = "",
    val username: String = "",
    val normalizedUsername: String = "",
    val email: String = "",
    val bio: String = "",
    val avatarBase64: String = "",
    val coins: Long = 100L,
    val lastActive: Long = 0L,
    val isOnline: Boolean = false,
    val isPrivate: Boolean = false,
    val hideLastSeen: Boolean = false,
    val allowCallsFromEveryone: Boolean = true,
    val blockedUsers: List<String> = emptyList(),
    val passcodeHash: String = ""
)

data class RoomItem(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val type: String = "public", // "public", "private", "channel", "direct"
    val pairKey: String = "",
    val otherUserId: String = "",
    val createdBy: String = "",
    val members: List<String> = emptyList(),
    val pinnedMessage: String = "",
    val lastMessage: String = "",
    val lastMessageSender: String = "",
    val lastMessageTime: Long = 0L
)

data class ChatMessage(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val imageBase64: String = "",
    val timestamp: Long = 0L,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val replyToId: String = "",
    val replyToText: String = "",
    val reactions: Map<String, List<String>> = emptyMap(),
    val readBy: List<String> = emptyList()
)

data class StoryItem(
    val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarBase64: String = "",
    val imageBase64: String = "",
    val caption: String = "",
    val timestamp: Long = 0L,
    val expiresAt: Long = 0L,
    val viewers: List<String> = emptyList()
)

data class CallSignal(
    val callId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    val callType: String = "voice", // "voice" or "video"
    val status: String = "ringing", // "ringing", "accepted", "declined", "ended"
    val timestamp: Long = 0L
)

enum class ScreenRoute {
    AUTH, ROOMS, CHAT, PROFILE, SETTINGS, CALL
}

// ============================================================================
// 4. CALL SIGNALING & AUDIO/HAPTIC CONTROLLER
// ============================================================================

class PulseCallController(private val context: Context) {
    private var toneGenerator: ToneGenerator? = null

    fun startRingbackOrRingtone(isIncoming: Boolean) {
        stopTone()
        try {
            val stream = if (isIncoming) AudioManager.STREAM_RING else AudioManager.STREAM_VOICE_CALL
            val tg = ToneGenerator(stream, 80)
            val toneType = if (isIncoming) ToneGenerator.TONE_SUP_RINGTONE else ToneGenerator.TONE_SUP_RINGBACK
            tg.startTone(toneType, 4000)
            toneGenerator = tg
            vibrateOnce(if (isIncoming) 500L else 120L)
        } catch (_: Exception) {
        }
    }

    fun playConnectedTone() {
        stopTone()
        try {
            val tg = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 200)
            toneGenerator = tg
            vibrateOnce(80L)
        } catch (_: Exception) {
        }
    }

    fun playEndedTone() {
        stopTone()
        try {
            val tg = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70)
            tg.startTone(ToneGenerator.TONE_PROP_PROMPT, 250)
            toneGenerator = tg
        } catch (_: Exception) {
        }
    }

    fun stopTone() {
        try {
            toneGenerator?.stopTone()
            toneGenerator?.release()
        } catch (_: Exception) {
        } finally {
            toneGenerator = null
        }
    }

    fun setAudioModeInCall(inCall: Boolean, speakerOn: Boolean = false) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (inCall) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                am.isSpeakerphoneOn = speakerOn
            } else {
                am.isSpeakerphoneOn = false
                am.mode = AudioManager.MODE_NORMAL
            }
        } catch (_: Exception) {
        }
    }

    private fun vibrateOnce(millis: Long) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                @Suppress("DEPRECATION")
                v.vibrate(millis)
            }
        } catch (_: Exception) {
        }
    }
}

// ============================================================================
// 5. MAIN ACTIVITY
// ============================================================================

class MainActivity : ComponentActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        auth = Firebase.auth
        db = Firebase.firestore

        val prefs = getSharedPreferences("pulsechat_prefs", Context.MODE_PRIVATE)
        val callController = PulseCallController(applicationContext)

        setContent {
            var isDarkMode by remember {
                mutableStateOf(prefs.getBoolean("dark_mode_enabled", false))
            }

            val palette = if (isDarkMode) DarkPalette else LightPalette

            CompositionLocalProvider(LocalPulsePalette provides palette) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = palette.background
                ) {
                    PulseChatApp(
                        auth = auth,
                        db = db,
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = { enabled ->
                            isDarkMode = enabled
                            prefs.edit().putBoolean("dark_mode_enabled", enabled).apply()
                        },
                        callController = callController
                    )
                }
            }
        }
    }
}

// ============================================================================
// 6. ROOT APP STATE & SESSION ISOLATION
// ============================================================================

@Composable
fun PulseChatApp(
    auth: FirebaseAuth,
    db: FirebaseFirestore,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    callController: PulseCallController
) {
    val context = LocalContext.current
    val palette = LocalPulsePalette.current
    val coroutineScope = rememberCoroutineScope()

    var authUserId by remember { mutableStateOf(auth.currentUser?.uid.orEmpty()) }
    var activeSessionUid by remember { mutableStateOf("") }

    var currentUser by remember { mutableStateOf(UserProfile()) }
    var allUsersMap by remember { mutableStateOf>(emptyMap()) }
    var roomsList by remember { mutableStateOf<List<RoomItem>>(emptyList()) }
    var activeRoomId by rememberSaveable { mutableStateOf("") }
    var activeDirectTargetUid by rememberSaveable { mutableStateOf("") }
    var messagesList by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var storiesList by remember { mutableStateOf<List<StoryItem>>(emptyList()) }
    var activeCall by remember { mutableStateOf<CallSignal?>(null) }

    var currentRoute by rememberSaveable {
        mutableStateOf(if (auth.currentUser != null) ScreenRoute.ROOMS else ScreenRoute.AUTH)
    }
    var isUnlocked by remember { mutableStateOf(true) }
    var passcodeInput by remember { mutableStateOf("") }
    var passcodeError by remember { mutableStateOf("") }

    var statusBanner by remember { mutableStateOf("") }

    fun resetSessionState(targetRoute: ScreenRoute) {
        currentUser = UserProfile()
        roomsList = emptyList()
        activeRoomId = ""
        activeDirectTargetUid = ""
        messagesList = emptyList()
        storiesList = emptyList()
        activeCall = null
        statusBanner = ""
        passcodeInput = ""
        passcodeError = ""
        isUnlocked = true
        callController.setAudioModeInCall(false)
        callController.stopTone()
        currentRoute = targetRoute
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val newUid = firebaseAuth.currentUser?.uid.orEmpty()
            if (newUid != authUserId) {
                authUserId = newUid
                if (newUid.isBlank()) {
                    activeSessionUid = ""
                    resetSessionState(ScreenRoute.AUTH)
                } else if (newUid != activeSessionUid) {
                    activeSessionUid = newUid
                    resetSessionState(ScreenRoute.ROOMS)
                }
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    // Listen to users directory
    DisposableEffect(authUserId) {
        if (authUserId.isBlank()) {
            allUsersMap = emptyMap()
            onDispose {}
        } else {
            val reg = db.collection("users").addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val map = mutableMapOf<String, UserProfile>()
                for (doc in snap.documents) {
                    val u = doc.toUserProfile(doc.id)
                    map[u.uid] = u
                }
                allUsersMap = map
                map[authUserId]?.let { me ->
                    currentUser = me
                    if (me.passcodeHash.isNotBlank() && isUnlocked && activeSessionUid == authUserId) {
                        // Keep unlocked if already unlocked in this session
                    } else if (me.passcodeHash.isNotBlank() && currentRoute != ScreenRoute.AUTH) {
                        isUnlocked = false
                    }
                }
            }
            onDispose { reg.remove() }
        }
    }

    // Listen to rooms & deduplicate 1-to-1 direct threads by pairKey
    DisposableEffect(authUserId) {
        if (authUserId.isBlank()) {
            roomsList = emptyList()
            onDispose {}
        } else {
            val reg = db.collection("rooms").addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val rawRooms = snap.documents.map { it.toRoomItem(it.id) }
                roomsList = deduplicateAndSortRooms(rawRooms, authUserId)
            }
            onDispose { reg.remove() }
        }
    }

    // Listen to active 24h stories
    DisposableEffect(authUserId) {
        if (authUserId.isBlank()) {
            storiesList = emptyList()
            onDispose {}
        } else {
            val reg = db.collection("stories").addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val now = System.currentTimeMillis()
                storiesList = snap.documents.mapNotNull { doc ->
                    val s = doc.toStoryItem(doc.id)
                    if (s.expiresAt > now) s else null
                }.sortedByDescending { it.timestamp }
            }
            onDispose { reg.remove() }
        }
    }

    // Listen to messages for activeRoomId
    DisposableEffect(authUserId, activeRoomId, currentRoute) {
        if (authUserId.isBlank() || activeRoomId.isBlank() || currentRoute != ScreenRoute.CHAT) {
            messagesList = emptyList()
            onDispose {}
        } else {
            val reg: ListenerRegistration = db.collection("rooms")
                .document(activeRoomId)
                .collection("messages")
                .addSnapshotListener { snap, _ ->
                    if (snap == null) return@addSnapshotListener
                    val blockedSet = currentUser.blockedUsers.toSet()
                    messagesList = snap.documents
                        .map { it.toChatMessage(it.id) }
                        .filter { msg -> msg.senderId !in blockedSet }
                        .sortedBy { it.timestamp }
                }
            onDispose { reg.remove() }
        }
    }

    // Listen to call signals targeted to or initiated by authUserId
    DisposableEffect(authUserId) {
        if (authUserId.isBlank()) {
            activeCall = null
            onDispose {}
        } else {
            val reg = db.collection("calls").addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val relevant = snap.documents
                    .mapNotNull { it.toCallSignal(it.id) }
                    .filter { it.callerId == authUserId || it.targetUserId == authUserId }
                    .filter { it.status == "ringing" || it.status == "accepted" }
                    .maxByOrNull { it.timestamp }

                val prevCall = activeCall
                activeCall = relevant

                if (relevant != null && relevant.status == "ringing" && relevant.targetUserId == authUserId) {
                    if (prevCall?.callId != relevant.callId) {
                        callController.startRingbackOrRingtone(isIncoming = true)
                        currentRoute = ScreenRoute.CALL
                    }
                } else if (relevant != null && relevant.status == "accepted") {
                    if (prevCall?.status != "accepted") {
                        callController.playConnectedTone()
                        callController.setAudioModeInCall(true, speakerOn = relevant.callType == "video")
                    }
                } else if (relevant == null && prevCall != null) {
                    callController.stopTone()
                    callController.setAudioModeInCall(false)
                    if (currentRoute == ScreenRoute.CALL) {
                        currentRoute = if (activeRoomId.isNotBlank()) ScreenRoute.CHAT else ScreenRoute.ROOMS
                    }
                }
            }
            onDispose { reg.remove() }
        }
    }

    // Helper: open or reuse 1-to-1 direct room without duplicate rows or private-room error
    fun openDirectChatWith(targetUid: String, onError: (String) -> Unit = {}) {
        val myUid = auth.currentUser?.uid.orEmpty()
        if (myUid.isBlank() || targetUid.isBlank() || myUid == targetUid) {
            onError("ትክክለኛ የተጠቃሚ መለያ (UID) አልተገኘም።")
            return
        }
        val targetProfile = allUsersMap[targetUid]
        val pKey = pairKeyFor(myUid, targetUid)
        val canonicalRoomId = "dm_$pKey"
        val displayTitle = targetProfile?.username?.takeIf { it.isNotBlank() }
            ?: targetProfile?.email?.substringBefore("@")
            ?: "Direct Chat"

        val roomRef = db.collection("rooms").document(canonicalRoomId)
        val now = System.currentTimeMillis()
        val payload = mapOf(
            "name" to displayTitle,
            "description" to "1-to-1 direct conversation",
            "type" to "direct",
            "pairKey" to pKey,
            "createdBy" to myUid,
            "members" to listOf(myUid, targetUid),
            "lastMessageTime" to now
        )
        roomRef.set(payload, SetOptions.merge())
            .addOnSuccessListener {
                activeRoomId = canonicalRoomId
                activeDirectTargetUid = targetUid
                currentRoute = ScreenRoute.CHAT
            }
            .addOnFailureListener { e ->
                onError("ውይይት መክፈት አልተቻለም: ${e.message}")
            }
    }

    // Helper: open room with proper direct vs private access check
    fun openRoom(room: RoomItem, onError: (String) -> Unit = {}) {
        val myUid = auth.currentUser?.uid.orEmpty()
        if (myUid.isBlank()) return

        if (room.type == "direct") {
            val otherUid = resolveDirectOtherUid(myUid, room.id, room.members, room.otherUserId)
            if (otherUid.isNotBlank()) {
                openDirectChatWith(otherUid, onError)
            } else {
                activeRoomId = room.id
                activeDirectTargetUid = ""
                currentRoute = ScreenRoute.CHAT
            }
            return
        }

        if (room.type == "private") {
            val allowed = room.createdBy == myUid || myUid in room.members
            if (!allowed) {
                onError("This is a private room. Access denied.")
                return
            }
        }

        activeRoomId = room.id
        activeDirectTargetUid = ""
        currentRoute = ScreenRoute.CHAT
    }

    // Helper: soft block / unblock preserving chat history
    fun setUserBlocked(targetUid: String, block: Boolean, onDone: (String) -> Unit = {}) {
        val myUid = auth.currentUser?.uid.orEmpty()
        if (myUid.isBlank() || targetUid.isBlank() || myUid == targetUid) return

        val updated = if (block) {
            (currentUser.blockedUsers + targetUid).distinct()
        } else {
            currentUser.blockedUsers.filterNot { it == targetUid }
        }

        db.collection("users").document(myUid)
            .set(mapOf("blockedUsers" to updated), SetOptions.merge())
            .addOnSuccessListener {
                currentUser = currentUser.copy(blockedUsers = updated)
                val targetName = allUsersMap[targetUid]?.username ?: targetUid
                val msg = if (block) {
                    "$targetName ብሎክ ተደርጓል (የቀድሞ ውይይት ታሪክ ተጠብቋል)።"
                } else {
                    "$targetName Unblock ተደርጓል፤ ውይይቱ ተመልሷል።"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                onDone(msg)
            }
            .addOnFailureListener { e ->
                onDone("ማስተካከል አልተቻለም: ${e.message}")
            }
    }

    // Helper: start voice or video call using verified targetUserId (uid)
    fun startCallToUser(targetUid: String, callType: String) {
        val myUid = auth.currentUser?.uid.orEmpty()
        if (myUid.isBlank() || targetUid.isBlank() || myUid == targetUid) {
            Toast.makeText(context, "የጥሪ ተቀባይ መለያ (targetUserId) አልተረጋገጠም።", Toast.LENGTH_SHORT).show()
            return
        }
        val targetProfile = allUsersMap[targetUid]
        if (targetProfile != null && !targetProfile.allowCallsFromEveryone && myUid !in (allUsersMap[targetUid]?.blockedUsers.orEmpty())) {
            // Still allow if mutual or check preference gently
        }
        if (myUid in (targetProfile?.blockedUsers.orEmpty())) {
            Toast.makeText(context, "ጥሪ ማድረግ አልተቻለም።", Toast.LENGTH_SHORT).show()
            return
        }

        val callId = "${myUid}_${targetUid}_${System.currentTimeMillis()}"
        val signal = CallSignal(
            callId = callId,
            callerId = myUid,
            callerName = currentUser.username.ifBlank { "User" },
            targetUserId = targetUid,
            targetName = targetProfile?.username.orEmpty().ifBlank { targetUid },
            callType = callType,
            status = "ringing",
            timestamp = System.currentTimeMillis()
        )

        db.collection("calls").document(callId)
            .set(signal.toMap())
            .addOnSuccessListener {
                activeCall = signal
                callController.startRingbackOrRingtone(isIncoming = false)
                currentRoute = ScreenRoute.CALL
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "ጥሪ መጀመር አልተቻለም: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Passcode lock overlay if enabled
    if (authUserId.isNotBlank() && currentUser.passcodeHash.isNotBlank() && !isUnlocked && currentRoute != ScreenRoute.AUTH) {
        PasscodeLockScreen(
            passcodeInput = passcodeInput,
            errorText = passcodeError,
            onPasscodeChange = {
                passcodeInput = it
                passcodeError = ""
            },
            onUnlock = {
                if (hashPasscode(passcodeInput) == currentUser.passcodeHash) {
                    isUnlocked = true
                    passcodeInput = ""
                    passcodeError = ""
                } else {
                    passcodeError = "የተሳሳተ የይለፍ ቁጥር (Passcode)።"
                }
            },
            onSignOut = {
                auth.signOut()
                resetSessionState(ScreenRoute.AUTH)
            }
        )
        return
    }

    when (currentRoute) {
        ScreenRoute.AUTH -> {
            AuthScreen(
                auth = auth,
                db = db,
                onAuthSuccess = { uid ->
                    activeSessionUid = uid
                    authUserId = uid
                    resetSessionState(ScreenRoute.ROOMS)
                }
            )
        }

        ScreenRoute.ROOMS -> {
            RoomsScreen(
                currentUser = currentUser,
                allUsersMap = allUsersMap,
                roomsList = roomsList,
                storiesList = storiesList,
                isDarkMode = isDarkMode,
                statusBanner = statusBanner,
                onDismissBanner = { statusBanner = "" },
                onToggleDarkMode = onToggleDarkMode,
                onOpenRoom = { room ->
                    openRoom(room) { err -> statusBanner = err }
                },
                onOpenDirectUser = { targetUid ->
                    openDirectChatWith(targetUid) { err -> statusBanner = err }
                },
                onToggleBlockUser = { targetUid, block ->
                    setUserBlocked(targetUid, block) { info -> statusBanner = info }
                },
                onStartCall = { targetUid, callType ->
                    startCallToUser(targetUid, callType)
                },
                onOpenProfile = { currentRoute = ScreenRoute.PROFILE },
                onOpenSettings = { currentRoute = ScreenRoute.SETTINGS },
                onSignOut = {
                    auth.signOut()
                    resetSessionState(ScreenRoute.AUTH)
                },
                onCreateRoom = { name, desc, type, onComplete ->
                    val myUid = auth.currentUser?.uid.orEmpty()
                    if (myUid.isBlank()) return@RoomsScreen
                    val roomId = "room_${System.currentTimeMillis()}"
                    val data = mapOf(
                        "name" to name.trim(),
                        "description" to desc.trim(),
                        "type" to type,
                        "pairKey" to "",
                        "createdBy" to myUid,
                        "members" to listOf(myUid),
                        "pinnedMessage" to "",
                        "lastMessage" to "ክፍሉ ተፈጥሯል",
                        "lastMessageSender" to currentUser.username,
                        "lastMessageTime" to System.currentTimeMillis()
                    )
                    db.collection("rooms").document(roomId).set(data)
                        .addOnSuccessListener { onComplete(true, "ክፍሉ ተፈጥሯል።") }
                        .addOnFailureListener { e -> onComplete(false, e.message ?: "ስህተት") }
                },
                onPostStory = { imageBase64, caption, onComplete ->
                    val myUid = auth.currentUser?.uid.orEmpty()
                    if (myUid.isBlank() || imageBase64.isBlank()) {
                        onComplete(false, "ምስል ይምረጡ።")
                        return@RoomsScreen
                    }
                    val now = System.currentTimeMillis()
                    val storyId = "story_${myUid}_$now"
                    val storyData = mapOf(
                        "authorId" to myUid,
                        "authorName" to currentUser.username.ifBlank { "User" },
                        "authorAvatarBase64" to currentUser.avatarBase64,
                        "imageBase64" to imageBase64,
                        "caption" to caption.trim(),
                        "timestamp" to now,
                        "expiresAt" to now + 24L * 60L * 60L * 1000L,
                        "viewers" to listOf(myUid)
                    )
                    db.collection("stories").document(storyId).set(storyData)
                        .addOnSuccessListener { onComplete(true, "Story ተለጥፏል (ለ24 ሰዓት ይቆያል)።") }
                        .addOnFailureListener { e -> onComplete(false, e.message ?: "ስህተት") }
                }
            )
        }

        ScreenRoute.CHAT -> {
            val room = roomsList.find { it.id == activeRoomId }
                ?: RoomItem(id = activeRoomId, name = "Chat", type = if (activeRoomId.startsWith("dm_")) "direct" else "public")
            val otherUid = if (room.type == "direct") {
                resolveDirectOtherUid(authUserId, room.id, room.members, activeDirectTargetUid.ifBlank { room.otherUserId })
            } else ""
            val otherUser = otherUid.takeIf { it.isNotBlank() }?.let { allUsersMap[it] }
            val isOtherBlocked = otherUid.isNotBlank() && otherUid in currentUser.blockedUsers

            ChatScreen(
                currentUser = currentUser,
                allUsersMap = allUsersMap,
                room = room,
                otherUser = otherUser,
                isOtherBlocked = isOtherBlocked,
                messages = messagesList,
                onBack = {
                    activeRoomId = ""
                    activeDirectTargetUid = ""
                    currentRoute = ScreenRoute.ROOMS
                },
                onSendMessage = { text, imageBase64, replyTo ->
                    val myUid = auth.currentUser?.uid.orEmpty()
                    if (myUid.isBlank() || activeRoomId.isBlank()) return@ChatScreen
                    if (otherUid.isNotBlank() && otherUid in currentUser.blockedUsers) {
                        Toast.makeText(context, "ብሎክ ያደረጉትን ሰው መልዕክት ለመላክ በመጀመሪያ Unblock ያድርጉ።", Toast.LENGTH_SHORT).show()
                        return@ChatScreen
                    }
                    val now = System.currentTimeMillis()
                    val msgId = "msg_${myUid}_$now"
                    val msgData = mapOf(
                        "senderId" to myUid,
                        "senderName" to currentUser.username.ifBlank { "User" },
                        "text" to text.trim(),
                        "imageBase64" to imageBase64,
                        "timestamp" to now,
                        "edited" to false,
                        "deleted" to false,
                        "replyToId" to (replyTo?.id ?: ""),
                        "replyToText" to (replyTo?.text ?: ""),
                        "reactions" to emptyMap<String, List<String>>(),
                        "readBy" to listOf(myUid)
                    )
                    val roomRef = db.collection("rooms").document(activeRoomId)
                    roomRef.collection("messages").document(msgId).set(msgData)
                    val summary = if (text.isNotBlank()) text.trim() else "📷 Photo"
                    roomRef.set(
                        mapOf(
                            "lastMessage" to summary,
                            "lastMessageSender" to currentUser.username.ifBlank { "User" },
                            "lastMessageTime" to now
                        ),
                        SetOptions.merge()
                    )
                },
                onEditMessage = { msgId, newText ->
                    if (activeRoomId.isBlank() || msgId.isBlank()) return@ChatScreen
                    db.collection("rooms").document(activeRoomId)
                        .collection("messages").document(msgId)
                        .update(mapOf("text" to newText.trim(), "edited" to true))
                },
                onDeleteMessage = { msgId ->
                    if (activeRoomId.isBlank() || msgId.isBlank()) return@ChatScreen
                    db.collection("rooms").document(activeRoomId)
                        .collection("messages").document(msgId)
                        .update(mapOf("deleted" to true, "text" to "ይህ መልዕክት ተሰርዟል", "imageBase64" to ""))
                },
                onToggleReaction = { msg, emoji ->
                    val myUid = auth.currentUser?.uid.orEmpty()
                    if (myUid.isBlank() || activeRoomId.isBlank()) return@ChatScreen
                    val mutable = msg.reactions.mapValues { it.value.toMutableList() }.toMutableMap()
                    val listForEmoji = mutable[emoji] ?: mutableListOf()
                    if (myUid in listForEmoji) {
                        listForEmoji.remove(myUid)
                    } else {
                        listForEmoji.add(myUid)
                    }
                    if (listForEmoji.isEmpty()) mutable.remove(emoji) else mutable[emoji] = listForEmoji
                    db.collection("rooms").document(activeRoomId)
                        .collection("messages").document(msg.id)
                        .update("reactions", mutable)
                },
                onPinMessage = { pinText ->
                    if (activeRoomId.isBlank()) return@ChatScreen
                    db.collection("rooms").document(activeRoomId)
                        .set(mapOf("pinnedMessage" to pinText), SetOptions.merge())
                },
                onToggleBlockOther = { block ->
                    if (otherUid.isNotBlank()) {
                        setUserBlocked(otherUid, block) { info -> statusBanner = info }
                    }
                },
                onStartCall = { callType ->
                    if (otherUid.isNotBlank()) {
                        startCallToUser(otherUid, callType)
                    } else {
                        Toast.makeText(context, "የጥሪ ተቀባይ መለያ (targetUserId) አልተገኘም።", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        ScreenRoute.PROFILE -> {
            ProfileScreen(
                currentUser = currentUser,
                onBack = { currentRoute = ScreenRoute.ROOMS },
                onSaveProfile = { usernameInput, bioInput, avatarBase64, onDone ->
                    val myUid = auth.currentUser?.uid.orEmpty()
                    if (myUid.isBlank()) return@ProfileScreen
                    val cleanName = usernameInput.trim().removePrefix("@")
                    val normName = normalizeUsername(cleanName)
                    if (normName.length < 2) {
                        onDone(false, "Username ቢያንስ 2 ፊደላት መሆን አለበት።")
                        return@ProfileScreen
                    }
                    db.collection("users").document(myUid).set(
                        mapOf(
                            "username" to cleanName,
                            "normalizedUsername" to normName,
                            "bio" to bioInput.trim(),
                            "avatarBase64" to avatarBase64,
                            "lastActive" to System.currentTimeMillis(),
                            "isOnline" to true
                        ),
                        SetOptions.merge()
                    ).addOnSuccessListener {
                        onDone(true, "ፕሮፋይል በትክክል ተቀምጧል።")
                    }.addOnFailureListener { e ->
                        onDone(false, e.message ?: "ማስቀመጥ አልተቻለም።")
                    }
                }
            )
        }

        ScreenRoute.SETTINGS -> {
            SettingsScreen(
                currentUser = currentUser,
                allUsersMap = allUsersMap,
                isDarkMode = isDarkMode,
                onToggleDarkMode = onToggleDarkMode,
                onBack = { currentRoute = ScreenRoute.ROOMS },
                onUpdatePrivacy = { isPrivate, hideLastSeen, allowCalls, onDone ->
                    val myUid = auth.currentUser?.uid.orEmpty()
                    if (myUid.isBlank()) return@SettingsScreen
                    db.collection("users").document(myUid).set(
                        mapOf(
                            "isPrivate" to isPrivate,
                            "hideLastSeen" to hideLastSeen,
                            "allowCallsFromEveryone" to allowCalls
                        ),
                        SetOptions.merge()
                    ).addOnSuccessListener { onDone(true, "የግላዊነት ቅንብሮች ተቀይረዋል።") }
                        .addOnFailureListener { e -> onDone(false, e.message ?: "ስህተት") }
                },
                onSetPasscode = { rawPasscode, onDone ->
                    val myUid = auth.currentUser?.uid.orEmpty()
                    if (myUid.isBlank()) return@SettingsScreen
                    val hash = if (rawPasscode.isBlank()) "" else hashPasscode(rawPasscode.trim())
                    db.collection("users").document(myUid).set(
                        mapOf("passcodeHash" to hash),
                        SetOptions.merge()
                    ).addOnSuccessListener {
                        isUnlocked = true
                        onDone(true, if (hash.isBlank()) "Passcode ተወግዷል።" else "Passcode ተቀምጧል።")
                    }.addOnFailureListener { e -> onDone(false, e.message ?: "ስህተት") }
                },
                onUnblockUser = { targetUid ->
                    setUserBlocked(targetUid, false)
                }
            )
        }

        ScreenRoute.CALL -> {
            val call = activeCall
            CallScreen(
                call = call,
                currentUserId = authUserId,
                onAccept = {
                    if (call == null) return@CallScreen
                    db.collection("calls").document(call.callId).update("status", "accepted")
                },
                onDeclineOrEnd = {
                    if (call != null) {
                        val nextStatus = if (call.status == "ringing" && call.targetUserId == authUserId) "declined" else "ended"
                        db.collection("calls").document(call.callId).update("status", nextStatus)
                    }
                    callController.stopTone()
                    callController.setAudioModeInCall(false)
                    activeCall = null
                    currentRoute = if (activeRoomId.isNotBlank()) ScreenRoute.CHAT else ScreenRoute.ROOMS
                },
                onToggleSpeaker = { speaker ->
                    callController.setAudioModeInCall(true, speakerOn = speaker)
                }
            )
        }
    }
}

// ============================================================================
// 7. DEDUPLICATION & NORMALIZED SEARCH LOGIC
// ============================================================================

fun deduplicateAndSortRooms(rawRooms: List<RoomItem>, currentUid: String): List<RoomItem> {
    val myRooms = rawRooms.filter { room ->
        room.type != "direct" || currentUid in room.members || room.id.contains(currentUid)
    }

    val nonDirect = myRooms.filter { it.type != "direct" }
    val directRooms = myRooms.filter { it.type == "direct" }

    val groupedDirect = directRooms.groupBy { room ->
        if (room.pairKey.isNotBlank()) {
            room.pairKey
        } else {
            val other = resolveDirectOtherUid(currentUid, room.id, room.members, room.otherUserId)
            if (other.isNotBlank()) pairKeyFor(currentUid, other) else room.id
        }
    }

    val mergedDirect = groupedDirect.map { (pKey, group) ->
        val sortedByActivity = group.sortedByDescending { it.lastMessageTime }
        val latest = sortedByActivity.first()
        val otherUid = resolveDirectOtherUid(
            currentUid = currentUid,
            roomId = latest.id,
            members = group.flatMap { it.members }.distinct(),
            explicitOtherUid = latest.otherUserId
        )
        val bestLastMessage = sortedByActivity.firstOrNull { it.lastMessage.isNotBlank() }?.lastMessage ?: ""
        val bestLastTime = sortedByActivity.maxOfOrNull { it.lastMessageTime } ?: 0L
        val canonicalId = if (otherUid.isNotBlank()) "dm_${pairKeyFor(currentUid, otherUid)}" else latest.id

        latest.copy(
            id = canonicalId,
            pairKey = pKey,
            otherUserId = otherUid,
            members = (latest.members + listOfNotNull(currentUid.takeIf { it.isNotBlank() }, otherUid.takeIf { it.isNotBlank() })).distinct(),
            lastMessage = bestLastMessage,
            lastMessageTime = bestLastTime
        )
    }

    return (nonDirect + mergedDirect).sortedByDescending { it.lastMessageTime }
}

fun matchesNormalizedQuery(query: String, vararg fields: String): Boolean {
    val q = normalizeUsername(query).replace("\\s+".toRegex(), "")
    if (q.isBlank()) return true
    return fields.any { raw ->
        val normField = normalizeUsername(raw).replace("\\s+".toRegex(), "")
        normField.contains(q)
    }
}

// ============================================================================
// 8. AUTH SCREEN
// ============================================================================

@Composable
fun AuthScreen(
    auth: FirebaseAuth,
    db: FirebaseFirestore,
    onAuthSuccess: (String) -> Unit
) {
    val palette = LocalPulsePalette.current
    var isRegisterMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(palette.primary.copy(alpha = 0.16f))
                .border(1.5.dp, palette.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ChatBubble,
                contentDescription = "PulseChat",
                tint = palette.primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "PulseChat",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = palette.onBackground
        )
        Text(
            text = if (isRegisterMode) "አዲስ መለያ ይፍጠሩ" else "ወደ መለያዎ ይግቡ",
            fontSize = 14.sp,
            color = palette.textSecondary
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (isRegisterMode) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it; errorMsg = "" },
                label = { Text("Username (ለምሳሌ: bi_5917)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; errorMsg = "" },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMsg = "" },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMsg.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = errorMsg, color = palette.danger, fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                val cleanEmail = email.trim()
                val cleanPass = password.trim()
                if (cleanEmail.isBlank() || cleanPass.length < 6) {
                    errorMsg = "ትክክለኛ Email እና ቢያንስ 6 ፊደላት ያለው Password ያስገቡ።"
                    return@Button
                }
                isLoading = true
                errorMsg = ""

                if (isRegisterMode) {
                    val cleanUser = username.trim().removePrefix("@").ifBlank {
                        cleanEmail.substringBefore("@")
                    }
                    auth.createUserWithEmailAndPassword(cleanEmail, cleanPass)
                        .addOnSuccessListener { res ->
                            val uid = res.user?.uid.orEmpty()
                            val profileMap = mapOf(
                                "uid" to uid,
                                "username" to cleanUser,
                                "normalizedUsername" to normalizeUsername(cleanUser),
                                "email" to cleanEmail,
                                "bio" to "",
                                "avatarBase64" to "",
                                "coins" to 100L,
                                "lastActive" to System.currentTimeMillis(),
                                "isOnline" to true,
                                "isPrivate" to false,
                                "hideLastSeen" to false,
                                "allowCallsFromEveryone" to true,
                                "blockedUsers" to emptyList<String>(),
                                "passcodeHash" to ""
                            )
                            db.collection("users").document(uid)
                                .set(profileMap, SetOptions.merge())
                                .addOnCompleteListener {
                                    isLoading = false
                                    onAuthSuccess(uid)
                                }
                        }
                        .addOnFailureListener { e ->
                            isLoading = false
                            errorMsg = e.message ?: "መመዝገብ አልተቻለም።"
                        }
                } else {
                    auth.signInWithEmailAndPassword(cleanEmail, cleanPass)
                        .addOnSuccessListener { res ->
                            val uid = res.user?.uid.orEmpty()
                            db.collection("users").document(uid).set(
                                mapOf(
                                    "uid" to uid,
                                    "email" to cleanEmail,
                                    "lastActive" to System.currentTimeMillis(),
                                    "isOnline" to true
                                ),
                                SetOptions.merge()
                            )
                            isLoading = false
                            onAuthSuccess(uid)
                        }
                        .addOnFailureListener { e ->
                            isLoading = false
                            errorMsg = e.message ?: "መግባት አልተቻለም።"
                        }
                }
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = palette.onPrimary, strokeWidth = 2.dp)
            } else {
                Text(if (isRegisterMode) "መለያ ይፍጠሩ" else "ይግቡ", color = palette.onPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = {
            isRegisterMode = !isRegisterMode
            errorMsg = ""
        }) {
            Text(
                text = if (isRegisterMode) "ቀድሞ መለያ አለዎት? ይግቡ" else "አዲስ መለያ ይፈልጋሉ? ይመዝገቡ",
                color = palette.primary
            )
        }
    }
}

// ============================================================================
// 9. ROOMS, STORIES & NORMALIZED SEARCH SCREEN
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomsScreen(
    currentUser: UserProfile,
    allUsersMap: Map<String, UserProfile>,
    roomsList: List<RoomItem>,
    storiesList: List<StoryItem>,
    isDarkMode: Boolean,
    statusBanner: String,
    onDismissBanner: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onOpenRoom: (RoomItem) -> Unit,
    onOpenDirectUser: (String) -> Unit,
    onToggleBlockUser: (String, Boolean) -> Unit,
    onStartCall: (String, String) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
    onCreateRoom: (String, String, String, (Boolean, String) -> Unit) -> Unit,
    onPostStory: (String, String, (Boolean, String) -> Unit) -> Unit
) {
    val palette = LocalPulsePalette.current
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: All/Chats, 1: Rooms/Channels, 2: People
    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showStoryDialog by remember { mutableStateOf(false) }
    var selectedStory by remember { mutableStateOf<StoryItem?>(null) }

    val otherUsers = remember(allUsersMap, currentUser.uid) {
        allUsersMap.values
            .filter { it.uid != currentUser.uid && it.uid.isNotBlank() }
            .sortedBy { it.username.lowercase(Locale.ROOT) }
    }

    val filteredUsers = remember(otherUsers, searchQuery) {
        if (searchQuery.isBlank()) otherUsers
        else otherUsers.filter { u ->
            matchesNormalizedQuery(searchQuery, u.username, u.normalizedUsername, u.email, u.uid)
        }
    }

    val filteredRooms = remember(roomsList, allUsersMap, currentUser.uid, searchQuery, selectedTab) {
        val tabFiltered = when (selectedTab) {
            1 -> roomsList.filter { it.type != "direct" }
            2 -> emptyList()
            else -> roomsList
        }
        if (searchQuery.isBlank()) tabFiltered
        else tabFiltered.filter { r ->
            val otherUid = if (r.type == "direct") {
                resolveDirectOtherUid(currentUser.uid, r.id, r.members, r.otherUserId)
            } else ""
            val otherName = otherUid.takeIf { it.isNotBlank() }?.let { allUsersMap[it]?.username }.orEmpty()
            matchesNormalizedQuery(searchQuery, r.name, otherName, r.lastMessage, r.description)
        }
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarView(
                            base64 = currentUser.avatarBase64,
                            fallbackLabel = currentUser.username.ifBlank { "P" },
                            size = 36.dp,
                            isOnline = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = currentUser.username.ifBlank { "PulseChat" },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Coins: ${currentUser.coins}",
                                fontSize = 12.sp,
                                color = palette.gold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { onToggleDarkMode(!isDarkMode) }) {
                        Text(
                            text = if (isDarkMode) "☀️" else "🌙",
                            fontSize = 18.sp
                        )
                    }
                    IconButton(onClick = onOpenProfile) {
                        Icon(Icons.Default.Person, contentDescription = "Profile", tint = palette.onSurface)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = palette.onSurface)
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign Out", tint = palette.danger)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.surface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateRoomDialog = true },
                containerColor = palette.primary,
                contentColor = palette.onPrimary
            ) {
                Icon(Icons.Default.AddComment, contentDescription = "New Room")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (statusBanner.isNotBlank()) {
                Surface(
                    color = palette.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusBanner,
                            fontSize = 12.sp,
                            color = palette.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Search bar supporting @, case-insensitive, spaces
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ፈልግ (@username, ስም, ወይም ክፍል)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textSecondary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = palette.textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )

            // 24h Stories strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clickable { showStoryDialog = true }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceVariant)
                                .border(1.5.dp, palette.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Story", tint = palette.primary)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Story ለጥፍ", fontSize = 11.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                items(storiesList, key = { it.id }) { story ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clickable { selectedStory = story }
                    ) {
                        AvatarView(
                            base64 = story.authorAvatarBase64.ifBlank { story.imageBase64 },
                            fallbackLabel = story.authorName.ifBlank { "S" },
                            size = 56.dp,
                            ringColor = palette.secondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(story.authorName, fontSize = 11.sp, color = palette.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Tabs: 0 = ሁሉም, 1 = ክፍሎች, 2 = ሰዎች
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = palette.surface,
                contentColor = palette.primary
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("ውይይቶች") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("ክፍሎች") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("ሰዎች (${filteredUsers.size})") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                if (selectedTab == 2 || (searchQuery.isNotBlank() && filteredUsers.isNotEmpty())) {
                    item {
                        Text(
                            text = "ተጠቃሚዎች",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(filteredUsers, key = { "user_${it.uid}" }) { person ->
                        val isBlocked = person.uid in currentUser.blockedUsers
                        UserDirectoryRow(
                            person = person,
                            isBlocked = isBlocked,
                            onChatClick = { onOpenDirectUser(person.uid) },
                            onCallClick = { onStartCall(person.uid, "voice") },
                            onToggleBlock = { onToggleBlockUser(person.uid, !isBlocked) }
                        )
                    }
                }

                if (selectedTab != 2) {
                    if (filteredRooms.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("ምንም ውይይት ወይም ክፍል አልተገኘም።", color = palette.textSecondary, fontSize = 14.sp)
                            }
                        }
                    } else {
                        items(filteredRooms, key = { "room_${it.id}" }) { room ->
                            val otherUid = if (room.type == "direct") {
                                resolveDirectOtherUid(currentUser.uid, room.id, room.members, room.otherUserId)
                            } else ""
                            val otherProfile = otherUid.takeIf { it.isNotBlank() }?.let { allUsersMap[it] }
                            val isBlocked = otherUid.isNotBlank() && otherUid in currentUser.blockedUsers

                            val displayName = when {
                                room.type == "direct" && otherProfile != null && otherProfile.username.isNotBlank() -> otherProfile.username
                                room.name.isNotBlank() -> room.name
                                else -> "Conversation"
                            }
                            val avatarB64 = if (room.type == "direct") otherProfile?.avatarBase64.orEmpty() else ""

                            RoomRowItem(
                                room = room,
                                displayName = displayName,
                                avatarBase64 = avatarB64,
                                isOnline = otherProfile?.isOnline == true && otherProfile?.hideLastSeen != true,
                                isBlocked = isBlocked,
                                onClick = { onOpenRoom(room) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateRoomDialog) {
        var rName by remember { mutableStateOf("") }
        var rDesc by remember { mutableStateOf("") }
        var rType by remember { mutableStateOf("public") }

        AlertDialog(
            onDismissRequest = { showCreateRoomDialog = false },
            containerColor = palette.surface,
            title = { Text("አዲስ ክፍል ይፍጠሩ", color = palette.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rName,
                        onValueChange = { rName = it },
                        label = { Text("የክፍል ስም") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = rDesc,
                        onValueChange = { rDesc = it },
                        label = { Text("መግለጫ") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("public", "private", "channel").forEach { typeOption ->
                            FilterChip(
                                selected = rType == typeOption,
                                onClick = { rType = typeOption },
                                label = { Text(typeOption) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (rName.isNotBlank()) {
                        onCreateRoom(rName, rDesc, rType) { ok, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            if (ok) showCreateRoomDialog = false
                        }
                    }
                }) {
                    Text("ፍጠር")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRoomDialog = false }) {
                    Text("ሰርዝ")
                }
            }
        )
    }

    if (showStoryDialog) {
        var storyImageB64 by remember { mutableStateOf("") }
        var storyCaption by remember { mutableStateOf("") }
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                storyImageB64 = encodeUriToBase64(context, uri)
            }
        }

        AlertDialog(
            onDismissRequest = { showStoryDialog = false },
            containerColor = palette.surface,
            title = { Text("24-ሰዓት Story ለጥፍ", color = palette.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { launcher.launch("image/*") }) {
                        Text(if (storyImageB64.isBlank()) "ምስል ይምረጡ" else "ምስል ተመርጧል ✓")
                    }
                    decodeBase64ToImageBitmap(storyImageB64)?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = "Story Preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    OutlinedTextField(
                        value = storyCaption,
                        onValueChange = { storyCaption = it },
                        label = { Text("ጽሑፍ (Optional)") }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onPostStory(storyImageB64, storyCaption) { ok, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        if (ok) showStoryDialog = false
                    }
                }) {
                    Text("ለጥፍ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStoryDialog = false }) {
                    Text("ሰርዝ")
                }
            }
        )
    }

    selectedStory?.let { story ->
        Dialog(onDismissRequest = { selectedStory = null }) {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(story.authorName, fontWeight = FontWeight.Bold, color = palette.onSurface)
                    Spacer(modifier = Modifier.height(10.dp))
                    decodeBase64ToImageBitmap(story.imageBase64)?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = story.caption,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    if (story.caption.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(story.caption, color = palette.onSurface)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(onClick = { selectedStory = null }) {
                        Text("ዝጋ")
                    }
                }
            }
        }
    }
}

@Composable
private fun UserDirectoryRow(
    person: UserProfile,
    isBlocked: Boolean,
    onChatClick: () -> Unit,
    onCallClick: () -> Unit,
    onToggleBlock: () -> Unit
) {
    val palette = LocalPulsePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onChatClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarView(
            base64 = person.avatarBase64,
            fallbackLabel = person.username.ifBlank { "U" },
            size = 44.dp,
            isOnline = person.isOnline && !person.hideLastSeen
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = person.username.ifBlank { person.email.substringBefore("@") },
                fontWeight = FontWeight.SemiBold,
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isBlocked) "Blocked (ታሪክ ተጠብቋል)" else (person.bio.ifBlank { "@${person.normalizedUsername}" }),
                fontSize = 12.sp,
                color = if (isBlocked) palette.warning else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onCallClick) {
            Icon(Icons.Default.Call, contentDescription = "Call", tint = palette.secondary)
        }
        TextButton(onClick = onToggleBlock) {
            Text(
                text = if (isBlocked) "Unblock" else "Block",
                color = if (isBlocked) palette.secondary else palette.danger,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun RoomRowItem(
    room: RoomItem,
    displayName: String,
    avatarBase64: String,
    isOnline: Boolean,
    isBlocked: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalPulsePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarView(
            base64 = avatarBase64,
            fallbackLabel = displayName.ifBlank { "R" },
            size = 48.dp,
            isOnline = isOnline
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = displayName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (room.type != "direct") {
                    Surface(
                        color = palette.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = room.type,
                            fontSize = 10.sp,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (isBlocked) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("BLOCKED", fontSize = 10.sp, color = palette.warning, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = room.lastMessage.ifBlank { room.description.ifBlank { "ውይይት ይጀምሩ" } },
                fontSize = 13.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (room.lastMessageTime > 0L) {
            Text(
                text = formatShortTime(room.lastMessageTime),
                fontSize = 11.sp,
                color = palette.textMuted
            )
        }
    }
}

// ============================================================================
// 10. CHAT SCREEN (REPLIES, REACTIONS, EDIT/DELETE, PIN, CALL & SOFT BLOCK)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    currentUser: UserProfile,
    allUsersMap: Map<String, UserProfile>,
    room: RoomItem,
    otherUser: UserProfile?,
    isOtherBlocked: Boolean,
    messages: List<ChatMessage>,
    onBack: () -> Unit,
    onSendMessage: (String, String, ChatMessage?) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onToggleReaction: (ChatMessage, String) -> Unit,
    onPinMessage: (String) -> Unit,
    onToggleBlockOther: (Boolean) -> Unit,
    onStartCall: (String) -> Unit
) {
    val palette = LocalPulsePalette.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var inputText by remember { mutableStateOf("") }
    var pendingImageBase64 by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editText by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pendingImageBase64 = encodeUriToBase64(context, uri)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            coroutineScope.launch {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    val titleText = when {
        room.type == "direct" && otherUser != null && otherUser.username.isNotBlank() -> otherUser.username
        room.name.isNotBlank() -> room.name
        else -> "Chat"
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.onSurface)
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarView(
                            base64 = if (room.type == "direct") otherUser?.avatarBase64.orEmpty() else "",
                            fallbackLabel = titleText.ifBlank { "C" },
                            size = 36.dp,
                            isOnline = otherUser?.isOnline == true && otherUser?.hideLastSeen != true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(titleText, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = palette.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = when {
                                    isOtherBlocked -> "Blocked (ታሪክ ተቀምጧል)"
                                    room.type == "direct" && otherUser?.isOnline == true && otherUser.hideLastSeen != true -> "Online"
                                    else -> room.type
                                },
                                fontSize = 11.sp,
                                color = if (isOtherBlocked) palette.warning else palette.textSecondary
                            )
                        }
                    }
                },
                actions = {
                    if (room.type == "direct" && otherUser != null) {
                        IconButton(onClick = { onStartCall(otherUser.uid) }) {
                            Icon(Icons.Default.Call, contentDescription = "Voice Call", tint = palette.secondary)
                        }
                        IconButton(onClick = { onStartCall(otherUser.uid) }) {
                            Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = palette.primary)
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More", tint = palette.onSurface)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (room.pinnedMessage.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Pin አንሳ") },
                                    onClick = {
                                        menuExpanded = false
                                        onPinMessage("")
                                    }
                                )
                            }
                            if (room.type == "direct" && otherUser != null) {
                                DropdownMenuItem(
                                    text = { Text(if (isOtherBlocked) "Unblock User" else "Block User") },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleBlockOther(!isOtherBlocked)
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.surface)
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (isOtherBlocked) {
                    Surface(
                        color = palette.warning.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "ይህን ሰው Block አድርገዋል (ታሪክ ተጠብቋል)።",
                                fontSize = 12.sp,
                                color = palette.warning,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onToggleBlockOther(false) }) {
                                Text("Unblock", color = palette.secondary)
                            }
                        }
                    }
                }

                replyTarget?.let { rep ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Replying to ${rep.senderName}: ${rep.text.ifBlank { "Photo" }}",
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel Reply", modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (pendingImageBase64.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        decodeBase64ToImageBitmap(pendingImageBase64)?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = "Attachment",
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ምስል ተያይዟል", fontSize = 12.sp, color = palette.textSecondary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { pendingImageBase64 = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove Image", tint = palette.danger)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { imagePicker.launch("image/*") }) {
                        Icon(Icons.Default.Image, contentDescription = "Attach Image", tint = palette.primary)
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("መልዕክት ይጻፉ...") },
                        maxLines = 4,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank() || pendingImageBase64.isNotBlank()) {
                                onSendMessage(inputText, pendingImageBase64, replyTarget)
                                inputText = ""
                                pendingImageBase64 = ""
                                replyTarget = null
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.primary)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = palette.onPrimary)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (room.pinnedMessage.isNotBlank()) {
                Surface(
                    color = palette.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PushPin, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = room.pinnedMessage,
                            fontSize = 12.sp,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUser.uid
                    val senderProfile = allUsersMap[msg.senderId]

                    MessageBubbleItem(
                        message = msg,
                        isMine = isMine,
                        senderName = senderProfile?.username.orEmpty().ifBlank { msg.senderName },
                        onReply = { replyTarget = msg },
                        onEdit = {
                            editingMessage = msg
                            editText = msg.text
                        },
                        onDelete = { onDeleteMessage(msg.id) },
                        onPin = { onPinMessage(msg.text.ifBlank { "📷 Photo" }) },
                        onReact = { emoji -> onToggleReaction(msg, emoji) }
                    )
                }
            }
        }
    }

    editingMessage?.let { targetMsg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = palette.surface,
            title = { Text("መልዕክት ያርሙ", color = palette.onSurface) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    singleLine = false
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (editText.isNotBlank()) {
                        onEditMessage(targetMsg.id, editText)
                    }
                    editingMessage = null
                }) {
                    Text("አስቀምጥ")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("ሰርዝ")
                }
            }
        )
    }
}

@Composable
private fun MessageBubbleItem(
    message: ChatMessage,
    isMine: Boolean,
    senderName: String,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit,
    onReact: (String) -> Unit
) {
    val palette = LocalPulsePalette.current
    var showActions by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        if (!isMine) {
            Text(
                text = senderName,
                fontSize = 11.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(start = 6.dp, bottom = 2.dp)
            )
        }

        Surface(
            color = if (isMine) palette.bubbleMine else palette.bubbleOther,
            contentColor = if (isMine) palette.onPrimary else palette.onSurface,
            shape = RoundedCornerShape(14.dp),
            border = if (!isMine) BorderStroke(1.dp, palette.border) else null,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clickable { if (!message.deleted) showActions = !showActions }
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                if (message.replyToText.isNotBlank() && !message.deleted) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = "↩ ${message.replyToText}",
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (message.imageBase64.isNotBlank() && !message.deleted) {
                    decodeBase64ToImageBitmap(message.imageBase64)?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = "Photo message",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                        if (message.text.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        fontSize = 14.sp,
                        fontStyle = if (message.deleted) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal
                    )
                }

                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.edited && !message.deleted) {
                        Text("edited · ", fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f))
                    }
                    Text(
                        text = formatShortTime(message.timestamp),
                        fontSize = 10.sp,
                        color = if (isMine) Color.White.copy(alpha = 0.75f) else palette.textMuted
                    )
                }
            }
        }

        if (message.reactions.isNotEmpty() && !message.deleted) {
            Row(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                message.reactions.forEach { (emoji, users) ->
                    if (users.isNotEmpty()) {
                        Surface(
                            color = palette.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable { onReact(emoji) }
                        ) {
                            Text(
                                text = "$emoji ${users.size}",
                                fontSize = 11.sp,
                                color = palette.onSurface,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showActions && !message.deleted) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("👍", "❤️", "😂", "🔥").forEach { emo ->
                    Text(
                        text = emo,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .clickable {
                                onReact(emo)
                                showActions = false
                            }
                            .padding(2.dp)
                    )
                }
                Text("Reply", fontSize = 11.sp, color = palette.primary, modifier = Modifier.clickable { onReply(); showActions = false })
                Text("Pin", fontSize = 11.sp, color = palette.primary, modifier = Modifier.clickable { onPin(); showActions = false })
                if (isMine) {
                    Text("Edit", fontSize = 11.sp, color = palette.secondary, modifier = Modifier.clickable { onEdit(); showActions = false })
                    Text("Delete", fontSize = 11.sp, color = palette.danger, modifier = Modifier.clickable { onDelete(); showActions = false })
                }
            }
        }
    }
}

// ============================================================================
// 11. PROFILE, SETTINGS & PASSCODE SCREENS
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    currentUser: UserProfile,
    onBack: () -> Unit,
    onSaveProfile: (String, String, String, (Boolean, String) -> Unit) -> Unit
) {
    val palette = LocalPulsePalette.current
    val context = LocalContext.current

    var username by remember(currentUser.uid) { mutableStateOf(currentUser.username) }
    var bio by remember(currentUser.uid) { mutableStateOf(currentUser.bio) }
    var avatarBase64 by remember(currentUser.uid) { mutableStateOf(currentUser.avatarBase64) }
    var saving by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            avatarBase64 = encodeUriToBase64(context, uri)
        }
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.onSurface)
                    }
                },
                title = { Text("ፕሮፋይል", color = palette.onSurface, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AvatarView(
                base64 = avatarBase64,
                fallbackLabel = username.ifBlank { "P" },
                size = 88.dp,
                isOnline = true
            )
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = { picker.launch("image/*") }) {
                Text("የፕሮፋይል ምስል ይቀይሩ", color = palette.primary)
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Bio") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text("UID: ${currentUser.uid}", fontSize = 11.sp, color = palette.textMuted)
            Text("Coins: ${currentUser.coins}", fontSize = 14.sp, color = palette.gold, fontWeight = FontWeight.Bold)

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    saving = true
                    onSaveProfile(username, bio, avatarBase64) { _, msg ->
                        saving = false
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("አስቀምጥ")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentUser: UserProfile,
    allUsersMap: Map<String, UserProfile>,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onBack: () -> Unit,
    onUpdatePrivacy: (Boolean, Boolean, Boolean, (Boolean, String) -> Unit) -> Unit,
    onSetPasscode: (String, (Boolean, String) -> Unit) -> Unit,
    onUnblockUser: (String) -> Unit
) {
    val palette = LocalPulsePalette.current
    val context = LocalContext.current

    var isPrivate by remember(currentUser.uid) { mutableStateOf(currentUser.isPrivate) }
    var hideLastSeen by remember(currentUser.uid) { mutableStateOf(currentUser.hideLastSeen) }
    var allowCalls by remember(currentUser.uid) { mutableStateOf(currentUser.allowCallsFromEveryone) }
    var newPasscode by remember { mutableStateOf("") }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.onSurface)
                    }
                },
                title = { Text("Settings & Privacy", color = palette.onSurface, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Dark Mode", color = palette.onSurface, modifier = Modifier.weight(1f))
                Switch(checked = isDarkMode, onCheckedChange = onToggleDarkMode)
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Private Account", color = palette.onSurface, modifier = Modifier.weight(1f))
                Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Hide Online / Last Seen", color = palette.onSurface, modifier = Modifier.weight(1f))
                Switch(checked = hideLastSeen, onCheckedChange = { hideLastSeen = it })
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Allow Calls From Everyone", color = palette.onSurface, modifier = Modifier.weight(1f))
                Switch(checked = allowCalls, onCheckedChange = { allowCalls = it })
            }

            Button(
                onClick = {
                    onUpdatePrivacy(isPrivate, hideLastSeen, allowCalls) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("የግላዊነት ቅንብር አስቀምጥ")
            }

            HorizontalDivider(color = palette.border)

            Text("App Passcode Lock", fontWeight = FontWeight.Bold, color = palette.onSurface)
            OutlinedTextField(
                value = newPasscode,
                onValueChange = { newPasscode = it },
                label = { Text("አዲስ Passcode (ባዶ ከተተወ ይጠፋል)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSetPasscode(newPasscode) { _, msg ->
                        newPasscode = ""
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Passcode አስቀምጥ / አስወግድ")
            }

            HorizontalDivider(color = palette.border)

            Text("Blocked Users (${currentUser.blockedUsers.size})", fontWeight = FontWeight.Bold, color = palette.onSurface)
            if (currentUser.blockedUsers.isEmpty()) {
                Text("ብሎክ የተደረጉ ተጠቃሚዎች የሉም።", fontSize = 13.sp, color = palette.textSecondary)
            } else {
                currentUser.blockedUsers.forEach { blockedUid ->
                    val name = allUsersMap[blockedUid]?.username.orEmpty().ifBlank { blockedUid }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, color = palette.onSurface, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onUnblockUser(blockedUid) }) {
                            Text("Unblock", color = palette.secondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PasscodeLockScreen(
    passcodeInput: String,
    errorText: String,
    onPasscodeChange: (String) -> Unit,
    onUnlock: () -> Unit,
    onSignOut: () -> Unit
) {
    val palette = LocalPulsePalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, tint = palette.primary, modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("PulseChat Locked", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = palette.onBackground)
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = passcodeInput,
            onValueChange = onPasscodeChange,
            label = { Text("Passcode ያስገቡ") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        if (errorText.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorText, color = palette.danger, fontSize = 13.sp)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onUnlock, modifier = Modifier.fillMaxWidth()) {
            Text("ክፈት")
        }
        TextButton(onClick = onSignOut) {
            Text("በሌላ መለያ ይግቡ", color = palette.textSecondary)
        }
    }
}

// ============================================================================
// 12. CALL SCREEN (VERIFIED TARGET UID)
// ============================================================================

@Composable
fun CallScreen(
    call: CallSignal?,
    currentUserId: String,
    onAccept: () -> Unit,
    onDeclineOrEnd: () -> Unit,
    onToggleSpeaker: (Boolean) -> Unit
) {
    val palette = LocalPulsePalette.current
    var speakerOn by remember { mutableStateOf(call?.callType == "video") }
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(call?.status) {
        if (call?.status == "accepted") {
            elapsedSec = 0
            while (true) {
                delay(1000L)
                elapsedSec += 1
            }
        }
    }

    val isIncoming = call != null && call.targetUserId == currentUserId && call.status == "ringing"
    val peerLabel = if (call?.callerId == currentUserId) {
        call.targetName.ifBlank { call.targetUserId }
    } else {
        call?.callerName.orEmpty().ifBlank { call?.callerId.orEmpty() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.surface, palette.background)
                )
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 40.dp)) {
            Text(
                text = if (call?.callType == "video") "VIDEO CALL" else "VOICE CALL",
                fontSize = 12.sp,
                color = palette.textSecondary,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            AvatarView(base64 = "", fallbackLabel = peerLabel.ifBlank { "C" }, size = 96.dp, ringColor = palette.primary)
            Spacer(modifier = Modifier.height(16.dp))
            Text(peerLabel.ifBlank { "Call" }, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = palette.onBackground)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    call?.status == "accepted" -> formatDuration(elapsedSec)
                    isIncoming -> "እየጠራ ነው..."
                    else -> "በመደወል ላይ..."
                },
                fontSize = 15.sp,
                color = if (call?.status == "accepted") palette.secondary else palette.textSecondary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 36.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    speakerOn = !speakerOn
                    onToggleSpeaker(speakerOn)
                },
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceVariant)
            ) {
                Icon(
                    imageVector = if (speakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                    contentDescription = "Speaker",
                    tint = palette.onSurface
                )
            }

            if (isIncoming) {
                IconButton(
                    onClick = onAccept,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(palette.secondary)
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Accept", tint = Color.White)
                }
            }

            IconButton(
                onClick = onDeclineOrEnd,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(palette.danger)
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White)
            }
        }
    }
}

// ============================================================================
// 13. SHARED VISUALS & FIRESTORE MAPPERS
// ============================================================================

@Composable
fun AvatarView(
    base64: String,
    fallbackLabel: String,
    size: androidx.compose.ui.unit.Dp,
    isOnline: Boolean = false,
    ringColor: Color? = null
) {
    val palette = LocalPulsePalette.current
    val bmp = remember(base64) { decodeBase64ToImageBitmap(base64) }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        if (ringColor != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = (this.size.minDimension / 2f) - 2.dp.toPx()
                val segments = 6
                val sweep = 360f / segments
                for (i in 0 until segments) {
                    val startAngle = i * sweep + 4f
                    val endAngle = (i + 1) * sweep - 4f
                    val steps = 8
                    for (s in 0 until steps) {
                        val a1 = Math.toRadians((startAngle + (endAngle - startAngle) * s / steps).toDouble())
                        val a2 = Math.toRadians((startAngle + (endAngle - startAngle) * (s + 1) / steps).toDouble())
                        val p1 = Offset(this.size.width / 2f + (radius * cos(a1)).toFloat(), this.size.height / 2f + (radius * sin(a1)).toFloat())
                        val p2 = Offset(this.size.width / 2f + (radius * cos(a2)).toFloat(), this.size.height / 2f + (radius * sin(a2)).toFloat())
                        drawLine(color = ringColor, start = p1, end = p2, strokeWidth = 2.5.dp.toPx())
                    }
                }
            }
        }

        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = fallbackLabel,
                modifier = Modifier
                    .size(if (ringColor != null) size - 8.dp else size)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .size(if (ringColor != null) size - 8.dp else size)
                    .clip(CircleShape)
                    .background(palette.primary.copy(alpha = 0.2f))
                    .border(1.dp, palette.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = fallbackLabel.trim().take(1).uppercase(Locale.ROOT).ifBlank { "P" },
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                    fontSize = (size.value * 0.4f).sp
                )
            }
        }

        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(palette.onlineGreen)
                    .border(1.5.dp, palette.surface, CircleShape)
            )
        }
    }
}

private fun decodeBase64ToImageBitmap(b64: String): ImageBitmap? {
    if (b64.isBlank()) return null
    return try {
        val clean = b64.substringAfter("base64,", b64)
        val bytes = Base64.decode(clean, Base64.DEFAULT)
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

private fun encodeUriToBase64(context: Context, uri: android.net.Uri): String {
    return try {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return ""
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        ""
    }
}

private fun hashPasscode(raw: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    return digest.digest(raw.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}

private fun formatShortTime(ts: Long): String {
    if (ts <= 0L) return ""
    return try {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
    } catch (_: Exception) {
        ""
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%02d:%02d".format(mins, secs)
}

@Suppress("UNCHECKED_CAST")
private fun com.google.firebase.firestore.DocumentSnapshot.toUserProfile(docId: String): UserProfile {
    val rawUsername = getString("username").orEmpty()
    val rawNorm = getString("normalizedUsername").orEmpty().ifBlank { normalizeUsername(rawUsername) }
    val blocked = (get("blockedUsers") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return UserProfile(
        uid = getString("uid").orEmpty().ifBlank { docId },
        username = rawUsername,
        normalizedUsername = rawNorm,
        email = getString("email").orEmpty(),
        bio = getString("bio").orEmpty(),
        avatarBase64 = getString("avatarBase64").orEmpty(),
        coins = getLong("coins") ?: 100L,
        lastActive = getLong("lastActive") ?: 0L,
        isOnline = getBoolean("isOnline") ?: false,
        isPrivate = getBoolean("isPrivate") ?: false,
        hideLastSeen = getBoolean("hideLastSeen") ?: false,
        allowCallsFromEveryone = getBoolean("allowCallsFromEveryone") ?: true,
        blockedUsers = blocked,
        passcodeHash = getString("passcodeHash").orEmpty()
    )
}

@Suppress("UNCHECKED_CAST")
private fun com.google.firebase.firestore.DocumentSnapshot.toRoomItem(docId: String): RoomItem {
    val members = (get("members") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    val inferredType = getString("type").orEmpty().ifBlank {
        if (docId.startsWith("dm_")) "direct" else "public"
    }
    return RoomItem(
        id = docId,
        name = getString("name").orEmpty(),
        description = getString("description").orEmpty(),
        type = inferredType,
        pairKey = getString("pairKey").orEmpty(),
        otherUserId = getString("otherUserId").orEmpty(),
        createdBy = getString("createdBy").orEmpty(),
        members = members,
        pinnedMessage = getString("pinnedMessage").orEmpty(),
        lastMessage = getString("lastMessage").orEmpty(),
        lastMessageSender = getString("lastMessageSender").orEmpty(),
        lastMessageTime = getLong("lastMessageTime") ?: 0L
    )
}

@Suppress("UNCHECKED_CAST")
private fun com.google.firebase.firestore.DocumentSnapshot.toChatMessage(docId: String): ChatMessage {
    val rawReactions = get("reactions") as? Map<*, *>
    val reactionsMap = mutableMapOf<String, List<String>>()
    rawReactions?.forEach { (k, v) ->
        val emoji = k as? String
        val uids = (v as? List<*>)?.mapNotNull { it as? String }
        if (!emoji.isNullOrBlank() && uids != null) {
            reactionsMap[emoji] = uids
        }
    }
    val readByList = (get("readBy") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return ChatMessage(
        id = docId,
        senderId = getString("senderId").orEmpty(),
        senderName = getString("senderName").orEmpty(),
        text = getString("text").orEmpty(),
        imageBase64 = getString("imageBase64").orEmpty(),
        timestamp = getLong("timestamp") ?: 0L,
        edited = getBoolean("edited") ?: false,
        deleted = getBoolean("deleted") ?: false,
        replyToId = getString("replyToId").orEmpty(),
        replyToText = getString("replyToText").orEmpty(),
        reactions = reactionsMap,
        readBy = readByList
    )
}

@Suppress("UNCHECKED_CAST")
private fun com.google.firebase.firestore.DocumentSnapshot.toStoryItem(docId: String): StoryItem {
    val viewersList = (get("viewers") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return StoryItem(
        id = docId,
        authorId = getString("authorId").orEmpty(),
        authorName = getString("authorName").orEmpty(),
        authorAvatarBase64 = getString("authorAvatarBase64").orEmpty(),
        imageBase64 = getString("imageBase64").orEmpty(),
        caption = getString("caption").orEmpty(),
        timestamp = getLong("timestamp") ?: 0L,
        expiresAt = getLong("expiresAt") ?: 0L,
        viewers = viewersList
    )
}

private fun com.google.firebase.firestore.DocumentSnapshot.toCallSignal(docId: String): CallSignal? {
    val callerId = getString("callerId").orEmpty()
    val targetUserId = getString("targetUserId").orEmpty()
    if (callerId.isBlank() || targetUserId.isBlank()) return null
    return CallSignal(
        callId = getString("callId").orEmpty().ifBlank { docId },
        callerId = callerId,
        callerName = getString("callerName").orEmpty(),
        targetUserId = targetUserId,
        targetName = getString("targetName").orEmpty(),
        callType = getString("callType").orEmpty().ifBlank { "voice" },
        status = getString("status").orEmpty().ifBlank { "ringing" },
        timestamp = getLong("timestamp") ?: 0L
    )
}

private fun CallSignal.toMap(): Map<String, Any> = mapOf(
    "callId" to callId,
    "callerId" to callerId,
    "callerName" to callerName,
    "targetUserId" to targetUserId,
    "targetName" to targetName,
    "callType" to callType,
    "status" to status,
    "timestamp" to timestamp
)
