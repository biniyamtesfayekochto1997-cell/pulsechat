package com.aistudio.pulsechat.kxmvcp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forward
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val UNDO_WINDOW_MILLIS = 5 * 60 * 1000L
private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

private data class LiveChatBubble(
    val id: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val imageBase64: String,
    val seenBy: List<String>,
    val timeLabel: String,
    val reactions: Map<String, List<String>> = emptyMap(),
    val replyToText: String = "",
    val replyToSender: String = "",
    val replyToImageBase64: String = "",
    val edited: Boolean = false,
    val pinned: Boolean = false
)

private data class RoomReceiptInfo(
    val unreadCount: Int = 0,
    val lastSenderId: String = "",
    val lastSeenBy: List<String> = emptyList()
)

private data class UndoActionRecord(
    val id: Long,
    val kind: String,
    val roomId: String,
    val roomTitle: String,
    val label: String,
    val expiresAtMillis: Long,
    val removedMessages: List<LiveChatBubble> = emptyList(),
    val roomMetaSnapshot: RoomSummaryMeta? = null,
    val wasInRoomIds: Boolean = false,
    val wasPinned: Boolean = false,
    val wasMuted: Boolean = false,
    val sharedWithPeer: Boolean = false
)

private data class RawRoomMessageRecord(
    val senderId: String,
    val senderName: String,
    val text: String,
    val hasMedia: Boolean,
    val createdAtMillis: Long
)

private val QUICK_REACTIONS = listOf("❤️", "😂", "👍", "🔥", "😮", "😢")

internal fun formatMessageTimestamp(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    return try {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMillis))
    } catch (_: Exception) {
        ""
    }
}

internal fun formatFullDateTimeLabel(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    return try {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(timestampMillis))
    } catch (_: Exception) {
        ""
    }
}

internal fun buildDeviceSessionId(context: Context): String {
    val androidId = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }.getOrNull().orEmpty()
    val raw = if (androidId.isNotBlank()) androidId else "${Build.MANUFACTURER}_${Build.MODEL}_${Build.VERSION.SDK_INT}"
    val sanitized = raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
    return if (sanitized.isNotBlank()) "sess_$sanitized" else "sess_default"
}

internal fun buildCurrentDeviceName(): String {
    val manufacturer = Build.MANUFACTURER.orEmpty().trim().replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
    }
    val model = Build.MODEL.orEmpty().trim()
    val combined = listOf(manufacturer, model).filter { it.isNotBlank() }.distinct().joinToString(" ")
    return combined.ifBlank { "Android Device" }
}

internal fun buildCurrentOsLabel(): String {
    val release = Build.VERSION.RELEASE.orEmpty().trim()
    val sdk = Build.VERSION.SDK_INT
    return if (release.isNotBlank()) "Android $release (API $sdk)" else "Android API $sdk"
}

internal fun dmRoomIdForPair(uidA: String, uidB: String): String {
    val sorted = listOf(uidA, uidB).sorted()
    return "dm_${sorted[0]}_${sorted[1]}"
}

internal fun extractPeerUidFromDm(roomId: String, currentUserId: String): String {
    if (!roomId.startsWith("dm_")) return ""
    return roomId.removePrefix("dm_").split("_").firstOrNull { it.isNotBlank() && it != currentUserId }.orEmpty()
}

internal fun isUserBlockedEntry(candidateKey: String, blockedSet: Set<String>): Boolean {
    if (candidateKey.isBlank() || blockedSet.isEmpty()) return false
    val norm = normalizeUserKey(candidateKey)
    return blockedSet.any { entry ->
        entry.equals(candidateKey, ignoreCase = true) ||
            (norm.isNotBlank() && normalizeUserKey(entry) == norm)
    }
}

internal fun isRoomBlockedForUser(
    roomId: String,
    roomTitle: String,
    currentUserId: String,
    blockedSet: Set<String>
): Boolean {
    if (blockedSet.isEmpty()) return false
    if (isUserBlockedEntry(roomId, blockedSet) || isUserBlockedEntry(roomTitle, blockedSet)) {
        return true
    }
    if (roomId.startsWith("dm_")) {
        val peer = extractPeerUidFromDm(roomId, currentUserId)
        if (peer.isNotBlank() && isUserBlockedEntry(peer, blockedSet)) {
            return true
        }
    }
    return false
}

internal fun RoomSummaryMeta.canPostMessages(uid: String): Boolean {
    if (uid.isBlank()) return false
    return when (roomKind) {
        ChatRoomKind.CHANNEL -> ownerUid == uid || admins.contains(uid)
        else -> true
    }
}

private fun buildDashboardMetricsFromRecords(
    records: List<RawRoomMessageRecord>,
    windowDays: Int,
    nowMillis: Long = System.currentTimeMillis()
): PulseGroupDashboardMetrics {
    val windowMs = windowDays * DAY_MILLIS
    val currentStart = nowMillis - windowMs
    val previousStart = nowMillis - (2L * windowMs)

    val currentMsgs = records.filter { it.createdAtMillis >= currentStart }
    val previousMsgs = records.filter { it.createdAtMillis in previousStart until currentStart }

    val totalTexts = currentMsgs.size
    val previousTexts = previousMsgs.size

    val activeParticipants = currentMsgs.mapNotNull { it.senderId.trim().takeIf { id -> id.isNotEmpty() } }.distinct().size
    val previousActive = previousMsgs.mapNotNull { it.senderId.trim().takeIf { id -> id.isNotEmpty() } }.distinct().size

    val mediaCount = currentMsgs.count { it.hasMedia || it.text.contains("http", ignoreCase = true) }
    val previousMediaCount = previousMsgs.count { it.hasMedia || it.text.contains("http", ignoreCase = true) }

    val bucketCount = if (windowDays <= 7) 7 else 6
    val bucketSpanMs = (windowMs / bucketCount).coerceAtLeast(1L)
    val buckets = (0 until bucketCount).map { idx ->
        val bStart = currentStart + (idx * bucketSpanMs)
        val bEnd = if (idx == bucketCount - 1) nowMillis + 1L else bStart + bucketSpanMs
        currentMsgs.count { it.createdAtMillis in bStart until bEnd }
    }

    return PulseGroupDashboardMetrics(
        totalTexts = totalTexts,
        previousPeriodTexts = previousTexts,
        activeParticipants = activeParticipants,
        previousActiveParticipants = previousActive,
        mediaAndLinksCount = mediaCount,
        previousMediaAndLinksCount = previousMediaCount,
        dailyTextBuckets = buckets
    )
}

internal object CallAudioController {
    fun configureCallAudioSession(context: Context, isVideo: Boolean, speakerOn: Boolean) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = isVideo || speakerOn
            audioManager.isMicrophoneMute = false
        } catch (_: Exception) {
        }
    }

    fun releaseCallAudioSession(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            audioManager.isSpeakerphoneOn = false
            audioManager.isMicrophoneMute = false
            audioManager.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }

    fun playCallTone(toneType: Int) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70)
            tg.startTone(toneType, 180)
        } catch (_: Exception) {
        }
    }
}

private data class TwoFactorLockChallenge(
    val uid: String,
    val email: String,
    val code: String,
    val resetPending: Boolean,
    val resetCode: String,
    val resetExpiresAtMillis: Long
)

@Composable
private fun FullScreenPasscodeLockOverlay(
    expectedPasscode: String,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Pulse Passcode Lock",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Enter your passcode to unlock Pulse.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(
                value = entered,
                onValueChange = {
                    entered = it.take(8)
                    errorText = null
                },
                label = { Text("Passcode") },
                singleLine = true,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (visible) "Hide passcode" else "Show passcode"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            errorText?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Sign Out", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        if (entered.trim() == expectedPasscode.trim()) {
                            entered = ""
                            errorText = null
                            onUnlocked()
                        } else {
                            errorText = "Incorrect passcode."
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Unlock", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun EditGroupStudioDialog(
    group: PulseGroupInfoState,
    onSave: (
        newTitle: String,
        newDescription: String,
        newJoinCode: String,
        newVisibility: PulseGroupVisibility,
        newHistoryMode: PulseHistoryMode
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var titleInput by remember(group.groupId) { mutableStateOf(group.title) }
    var descInput by remember(group.groupId) { mutableStateOf(group.description) }
    var joinCodeInput by remember(group.groupId) { mutableStateOf(group.joinCode) }
    var visibilityInput by remember(group.groupId) { mutableStateOf(group.visibility) }
    var historyInput by remember(group.groupId) { mutableStateOf(group.historyMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Circle & Studio Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Group Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = joinCodeInput,
                    onValueChange = { joinCodeInput = it.uppercase().take(16) },
                    label = { Text("Join Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PulseGroupVisibility.entries.forEach { vis ->
                        if (visibilityInput == vis) {
                            Button(onClick = { visibilityInput = vis }, modifier = Modifier.weight(1f)) {
                                Text(vis.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            OutlinedButton(onClick = { visibilityInput = vis }, modifier = Modifier.weight(1f)) {
                                Text(vis.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PulseHistoryMode.entries.forEach { mode ->
                        if (historyInput == mode) {
                            Button(onClick = { historyInput = mode }, modifier = Modifier.weight(1f)) {
                                Text(mode.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            OutlinedButton(onClick = { historyInput = mode }, modifier = Modifier.weight(1f)) {
                                Text(mode.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = titleInput.trim().ifBlank { group.title }
                    onSave(cleanTitle, descInput.trim(), joinCodeInput.trim(), visibilityInput, historyInput)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()

        setContent {
            var isDarkTheme by remember { mutableStateOf(false) }
            val colorScheme = if (isDarkTheme) {
                darkColorScheme(primary = Color(0xFF22C55E))
            } else {
                lightColorScheme(primary = Color(0xFF16A34A))
            }
            MaterialTheme(colorScheme = colorScheme) {
                PulseChatRootHost(
                    db = db,
                    auth = auth,
                    isDarkTheme = isDarkTheme,
                    onToggleDarkTheme = { isDarkTheme = !isDarkTheme }
                )
            }
        }
    }
}

@Composable
private fun PulseChatRootHost(
    db: FirebaseFirestore,
    auth: FirebaseAuth,
    isDarkTheme: Boolean,
    onToggleDarkTheme: () -> Unit
) {
    val authManager = remember(auth) { EmailAuthManager(auth) }
    var authenticatedUid by remember { mutableStateOf("") }
    var activeTwoFactorChallenge by remember { mutableStateOf<TwoFactorLockChallenge?>(null) }
    var authCheckDone by remember { mutableStateOf(false) }

    fun clearAccountPasscodeOnSignOut(userUid: String) {
        if (userUid.isBlank()) return
        db.collection("users").document(userUid).set(
            mapOf(
                "passcodeEnabled" to false,
                "passcodeValue" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
    }

    fun evaluateUserTwoFactorAndSession(userUid: String, userEmail: String) {
        db.collection("users").document(userUid).get()
            .addOnSuccessListener { snap ->
                val data = snap?.data.orEmpty()
                val tfaEnabled = (data["twoFactorEnabled"] as? Boolean) ?: false
                val tfaCode = (data["twoFactorCode"] as? String).orEmpty().trim()
                val resetPending = (data["twoFactorResetPending"] as? Boolean) ?: false
                val savedResetCode = (data["twoFactorResetCode"] as? String).orEmpty().trim()
                val savedResetExp = (data["twoFactorResetExpiresAtMillis"] as? Number)?.toLong() ?: 0L

                if (tfaEnabled && tfaCode.isNotEmpty()) {
                    authenticatedUid = ""
                    activeTwoFactorChallenge = TwoFactorLockChallenge(
                        uid = userUid,
                        email = userEmail,
                        code = tfaCode,
                        resetPending = resetPending,
                        resetCode = savedResetCode,
                        resetExpiresAtMillis = savedResetExp
                    )
                } else {
                    if (resetPending) {
                        db.collection("users").document(userUid).set(
                            mapOf(
                                "twoFactorResetPending" to false,
                                "twoFactorResetCode" to ""
                            ),
                            SetOptions.merge()
                        )
                    }
                    activeTwoFactorChallenge = null
                    authenticatedUid = userUid
                }
                authCheckDone = true
            }
            .addOnFailureListener {
                authenticatedUid = ""
                activeTwoFactorChallenge = null
                authCheckDone = true
            }
    }

    LaunchedEffect(auth) {
        val current = auth.currentUser
        if (current != null) {
            current.reload().addOnCompleteListener {
                val refreshedUser = auth.currentUser
                if (refreshedUser != null && refreshedUser.isEmailVerified) {
                    evaluateUserTwoFactorAndSession(
                        userUid = refreshedUser.uid,
                        userEmail = refreshedUser.email.orEmpty().trim()
                    )
                } else {
                    auth.signOut()
                    authenticatedUid = ""
                    activeTwoFactorChallenge = null
                    authCheckDone = true
                }
            }
        } else {
            authenticatedUid = ""
            activeTwoFactorChallenge = null
            authCheckDone = true
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (!authCheckDone) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Checking account security...", style = MaterialTheme.typography.bodyMedium)
            }
        } else if (authenticatedUid.isBlank()) {
            EmailAuthGateScreen(
                db = db,
                authManager = authManager,
                restoredChallenge = activeTwoFactorChallenge,
                onClearRestoredChallenge = { activeTwoFactorChallenge = null },
                onAuthenticated = { uid ->
                    activeTwoFactorChallenge = null
                    authenticatedUid = uid
                }
            )
        } else {
            key(authenticatedUid) {
                PulseChatModularHost(
                    db = db,
                    auth = auth,
                    authenticatedUid = authenticatedUid,
                    isDarkTheme = isDarkTheme,
                    onToggleDarkTheme = onToggleDarkTheme,
                    onSignOut = {
                        val uidToClear = authenticatedUid
                        clearAccountPasscodeOnSignOut(uidToClear)
                        authManager.signOut()
                        authenticatedUid = ""
                        activeTwoFactorChallenge = null
                    }
                )
            }
        }
    }
}

@Composable
private fun EmailAuthGateScreen(
    db: FirebaseFirestore,
    authManager: EmailAuthManager,
    restoredChallenge: TwoFactorLockChallenge? = null,
    onClearRestoredChallenge: () -> Unit = {},
    onAuthenticated: (String) -> Unit
) {
    var isSignUpMode by remember { mutableStateOf(false) }
    var firstNameInput by remember { mutableStateOf("") }
    var lastNameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var pendingTwoFactorUid by remember { mutableStateOf<String?>(null) }
    var pendingTwoFactorEmail by remember { mutableStateOf("") }
    var expectedTwoFactorCode by remember { mutableStateOf("") }
    var twoFactorEntryInput by remember { mutableStateOf("") }
    var twoFactorCodeVisible by remember { mutableStateOf(false) }

    var resetCodeMode by remember { mutableStateOf(false) }
    var generatedResetCode by remember { mutableStateOf("") }
    var resetCodeExpiresAtMillis by remember { mutableStateOf(0L) }
    var resetCodeInput by remember { mutableStateOf("") }
    var twoFactorResetSent by remember { mutableStateOf(false) }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorMessage by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(restoredChallenge) {
        if (restoredChallenge != null) {
            pendingTwoFactorUid = restoredChallenge.uid
            pendingTwoFactorEmail = restoredChallenge.email
            expectedTwoFactorCode = restoredChallenge.code
            twoFactorEntryInput = ""
            twoFactorCodeVisible = false
            resetCodeMode = restoredChallenge.resetPending
            generatedResetCode = if (restoredChallenge.resetPending) restoredChallenge.resetCode else ""
            resetCodeExpiresAtMillis = if (restoredChallenge.resetPending) restoredChallenge.resetExpiresAtMillis else 0L
            resetCodeInput = ""
            twoFactorResetSent = restoredChallenge.resetPending
            isErrorMessage = false
            statusMessage = if (restoredChallenge.resetPending) {
                "2FA reset is still pending. Enter the 6-digit code sent to ${restoredChallenge.email}."
            } else {
                "Two-Factor Authentication is active. Verify before continuing."
            }
        }
    }

    fun resetTwoFactorLocalState() {
        pendingTwoFactorUid = null
        pendingTwoFactorEmail = ""
        expectedTwoFactorCode = ""
        twoFactorEntryInput = ""
        twoFactorCodeVisible = false
        resetCodeMode = false
        generatedResetCode = ""
        resetCodeExpiresAtMillis = 0L
        resetCodeInput = ""
        twoFactorResetSent = false
        onClearRestoredChallenge()
    }

    fun triggerTwoFactorResetFlow() {
        val uidToReset = pendingTwoFactorUid ?: return
        val targetEmail = pendingTwoFactorEmail.ifBlank { authManager.currentUser()?.email.orEmpty() }.trim()
        if (targetEmail.isBlank()) {
            isErrorMessage = true
            statusMessage = "No email found for this account."
            return
        }
        isLoading = true
        statusMessage = null
        val code6 = (100000..999999).random().toString()
        val expiresAt = System.currentTimeMillis() + 10 * 60 * 1000L
        generatedResetCode = code6
        resetCodeExpiresAtMillis = expiresAt
        resetCodeInput = ""
        resetCodeMode = true
        twoFactorResetSent = true

        db.collection("users").document(uidToReset).set(
            mapOf(
                "twoFactorResetPending" to true,
                "twoFactorResetCode" to code6,
                "twoFactorResetEmail" to targetEmail,
                "twoFactorResetExpiresAtMillis" to expiresAt,
                "twoFactorResetRequestedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).addOnSuccessListener {
            isLoading = false
            isErrorMessage = false
            statusMessage = "6-digit reset verification code sent to $targetEmail (valid 10m). Check your email and enter the code below to reset 2FA without changing your password."
        }.addOnFailureListener { err ->
            isLoading = false
            isErrorMessage = true
            statusMessage = err.localizedMessage ?: "Failed to request 6-digit reset code."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Pulse", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when {
                pendingTwoFactorUid != null && resetCodeMode -> "Enter your 6-digit 2FA reset verification code"
                pendingTwoFactorUid != null -> "Enter your Two-Factor Authentication code"
                isSignUpMode -> "Create a secure account with email verification"
                else -> "Sign in with your verified email account"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        if (pendingTwoFactorUid != null) {
            if (!resetCodeMode) {
                OutlinedTextField(
                    value = twoFactorEntryInput,
                    onValueChange = { twoFactorEntryInput = it.take(8) },
                    label = { Text("2FA Security Code") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = if (twoFactorCodeVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { twoFactorCodeVisible = !twoFactorCodeVisible }) {
                            Icon(
                                imageVector = if (twoFactorCodeVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (twoFactorCodeVisible) "Hide 2FA code" else "Show 2FA code"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = resetCodeInput,
                    onValueChange = { resetCodeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("6-Digit Reset Code") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isErrorMessage) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(18.dp))

            if (!resetCodeMode) {
                Button(
                    onClick = {
                        val uidToFinish = pendingTwoFactorUid ?: return@Button
                        val enteredCode = twoFactorEntryInput.trim()
                        if (enteredCode.isEmpty() || enteredCode != expectedTwoFactorCode.trim()) {
                            isErrorMessage = true
                            statusMessage = "Invalid 2FA code. Please try again or use Forgot 2FA Code."
                            return@Button
                        }
                        resetTwoFactorLocalState()
                        onAuthenticated(uidToFinish)
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Verify & Continue")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { triggerTwoFactorResetFlow() },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Forgot 2FA Code? Send 6-Digit Reset Code")
                }
            } else {
                Button(
                    onClick = {
                        val uidToClear = pendingTwoFactorUid ?: return@Button
                        val enteredCode = resetCodeInput.trim()
                        val nowMs = System.currentTimeMillis()
                        if (enteredCode.length != 6) {
                            isErrorMessage = true
                            statusMessage = "Enter the 6-digit reset code."
                            return@Button
                        }
                        if (resetCodeExpiresAtMillis > 0L && nowMs > resetCodeExpiresAtMillis) {
                            isErrorMessage = true
                            statusMessage = "Reset code expired. Tap Resend 6-Digit Code."
                            return@Button
                        }
                        if (generatedResetCode.isBlank() || enteredCode != generatedResetCode) {
                            isErrorMessage = true
                            statusMessage = "Invalid 6-digit reset code. Please try again."
                            return@Button
                        }
                        isLoading = true
                        statusMessage = null
                        db.collection("users").document(uidToClear).set(
                            mapOf(
                                "twoFactorEnabled" to false,
                                "twoFactorCode" to "",
                                "twoFactorResetPending" to false,
                                "twoFactorResetCode" to "",
                                "twoFactorResetEmail" to "",
                                "twoFactorResetCompletedAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        ).addOnCompleteListener {
                            isLoading = false
                            resetTwoFactorLocalState()
                            onAuthenticated(uidToClear)
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Confirm Reset Code")
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        resetCodeMode = false
                        resetCodeInput = ""
                        isErrorMessage = false
                        statusMessage = "Enter your 2FA Security Code."
                    },
                    enabled = !isLoading
                ) {
                    Text("Back to 2FA Code")
                }
                TextButton(
                    onClick = { triggerTwoFactorResetFlow() },
                    enabled = !isLoading
                ) {
                    Text(if (twoFactorResetSent) "Resend 6-Digit Code" else "Send 6-Digit Reset Code")
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = {
                    val uidToClear = pendingTwoFactorUid.orEmpty()
                    if (uidToClear.isNotBlank()) {
                        db.collection("users").document(uidToClear).set(
                            mapOf("passcodeEnabled" to false, "passcodeValue" to ""),
                            SetOptions.merge()
                        )
                    }
                    resetTwoFactorLocalState()
                    statusMessage = null
                    isErrorMessage = false
                    authManager.signOut()
                },
                enabled = !isLoading
            ) {
                Text("Cancel & Sign Out")
            }
        } else {
            if (isSignUpMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = firstNameInput,
                        onValueChange = { firstNameInput = it },
                        label = { Text("First Name") },
                        singleLine = true,
                        enabled = !isLoading,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lastNameInput,
                        onValueChange = { lastNameInput = it },
                        label = { Text("Last Name") },
                        singleLine = true,
                        enabled = !isLoading,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            OutlinedTextField(
                value = emailInput,
                onValueChange = { emailInput = it },
                label = { Text("Email") },
                singleLine = true,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = passwordInput,
                onValueChange = { passwordInput = it },
                label = { Text("Password") },
                singleLine = true,
                enabled = !isLoading,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (isSignUpMode) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Required: 8+ chars with uppercase (A-Z), lowercase (a-z), number (0-9), and symbol (@, #, !, $).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isErrorMessage) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = {
                    if (isSignUpMode) {
                        val candidateName = "${firstNameInput.trim()} ${lastNameInput.trim()}".trim()
                        val pwError = AuthPasswordValidator.validate(
                            password = passwordInput,
                            email = emailInput,
                            displayName = candidateName
                        )
                        if (pwError != null) {
                            isLoading = false
                            isErrorMessage = true
                            statusMessage = pwError
                            return@Button
                        }
                    }
                    isLoading = true
                    statusMessage = null
                    if (isSignUpMode) {
                        authManager.signUpWithEmail(
                            email = emailInput,
                            password = passwordInput,
                            firstName = firstNameInput,
                            lastName = lastNameInput
                        ) { ok, message ->
                            isLoading = false
                            isErrorMessage = !ok
                            statusMessage = message
                            if (ok) {
                                isSignUpMode = false
                                passwordInput = ""
                            }
                        }
                    } else {
                        authManager.signInWithEmail(emailInput, passwordInput) { ok, message ->
                            if (!ok) {
                                isLoading = false
                                isErrorMessage = true
                                statusMessage = message
                                return@signInWithEmail
                            }
                            val signedInUser = authManager.currentUser()
                            if (signedInUser != null && signedInUser.isEmailVerified) {
                                db.collection("users").document(signedInUser.uid).get()
                                    .addOnSuccessListener { snap ->
                                        isLoading = false
                                        val data = snap?.data.orEmpty()
                                        val tfaEnabled = (data["twoFactorEnabled"] as? Boolean) ?: false
                                        val tfaCode = (data["twoFactorCode"] as? String).orEmpty().trim()
                                        val resetPending = (data["twoFactorResetPending"] as? Boolean) ?: false
                                        val savedResetCode = (data["twoFactorResetCode"] as? String).orEmpty().trim()
                                        val savedResetExp = (data["twoFactorResetExpiresAtMillis"] as? Number)?.toLong() ?: 0L
                                        if (tfaEnabled && tfaCode.isNotEmpty()) {
                                            pendingTwoFactorUid = signedInUser.uid
                                            pendingTwoFactorEmail = (signedInUser.email ?: emailInput).trim()
                                            expectedTwoFactorCode = tfaCode
                                            twoFactorEntryInput = ""
                                            twoFactorCodeVisible = false
                                            twoFactorResetSent = false
                                            resetCodeMode = false
                                            generatedResetCode = if (resetPending) savedResetCode else ""
                                            resetCodeExpiresAtMillis = if (resetPending) savedResetExp else 0L
                                            resetCodeInput = ""
                                            isErrorMessage = false
                                            statusMessage = "Two-Factor Authentication is enabled. Enter your code or tap Forgot 2FA Code."
                                        } else {
                                            if (resetPending) {
                                                db.collection("users").document(signedInUser.uid).set(
                                                    mapOf(
                                                        "twoFactorResetPending" to false,
                                                        "twoFactorResetCode" to ""
                                                    ),
                                                    SetOptions.merge()
                                                )
                                            }
                                            onAuthenticated(signedInUser.uid)
                                        }
                                    }
                                    .addOnFailureListener {
                                        isLoading = false
                                        authManager.signOut()
                                        isErrorMessage = true
                                        statusMessage = "Could not verify account security status. Please try again."
                                    }
                            } else if (signedInUser != null) {
                                isLoading = false
                                authManager.resendVerificationEmail { _, _ -> }
                                authManager.signOut()
                                isErrorMessage = true
                                statusMessage = "Please verify your email address before signing in."
                            } else {
                                isLoading = false
                            }
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (isLoading) "Please wait..."
                    else if (isSignUpMode) "Sign Up & Send Link"
                    else "Sign In"
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    onClick = {
                        isSignUpMode = !isSignUpMode
                        statusMessage = null
                        isErrorMessage = false
                    },
                    enabled = !isLoading
                ) {
                    Text(if (isSignUpMode) "Already have an account? Sign In" else "Need an account? Sign Up")
                }
                TextButton(
                    onClick = {
                        isLoading = true
                        statusMessage = null
                        authManager.sendPasswordReset(emailInput) { ok, message ->
                            isLoading = false
                            isErrorMessage = !ok
                            statusMessage = message
                        }
                    },
                    enabled = !isLoading
                ) { Text("Reset Password") }
            }
        }
    }
}

@Composable
private fun UndoBannerCard(
    undoRecord: UndoActionRecord,
    remainingSeconds: Int,
    onUndoClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = undoRecord.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Undo available for ${remainingSeconds}s (up to 5m)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onUndoClick) {
                Text(
                    text = "UNDO",
                    color = Color(0xFF4ADE80),
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onDismissClick, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss undo",
                    tint = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }
    }
}

@Composable
private fun MessageActionSheetDialog(
    bubble: LiveChatBubble,
    isMine: Boolean,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onPin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QUICK_REACTIONS.forEach { emoji ->
                        val reactedByMe = bubble.reactions[emoji]?.isNotEmpty() == true
                        Surface(
                            shape = CircleShape,
                            color = if (reactedByMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(38.dp)
                                .clickable {
                                    onReact(emoji)
                                    onDismiss()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onReply(); onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Reply", style = MaterialTheme.typography.bodyLarge)
                }

                if (bubble.text.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCopy(); onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Copy", style = MaterialTheme.typography.bodyLarge)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onForward(); onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Forward, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Forward", style = MaterialTheme.typography.bodyLarge)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPin(); onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(if (bubble.pinned) "Unpin" else "Pin", style = MaterialTheme.typography.bodyLarge)
                }

                if (isMine && bubble.text.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEdit(); onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Edit", style = MaterialTheme.typography.bodyLarge)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDelete(); onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Delete", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ForwardRoomPickerDialog(
    rooms: List<Pair<String, String>>,
    onSelectTargetRoom: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Forward to...") },
        text = {
            LazyColumn(modifier = Modifier.height(260.dp)) {
                items(rooms, key = { it.first }) { (rId, title) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectTargetRoom(rId)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun InternalChatRoomView(
    roomId: String,
    roomTitle: String,
    peerSubtitle: String,
    peerAvatarBase64: String,
    currentUserId: String,
    bubbles: List<LiveChatBubble>,
    composerText: String,
    replyingTo: LiveChatBubble?,
    editingBubble: LiveChatBubble?,
    isBlocked: Boolean,
    isBlockedByPeer: Boolean,
    isMuted: Boolean,
    isPinned: Boolean,
    onCancelReplyOrEdit: () -> Unit,
    onBackClick: () -> Unit,
    onOpenStudioClick: () -> Unit,
    onAudioCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onToggleBlockUser: () -> Unit,
    onClearHistory: (alsoForPeer: Boolean) -> Unit,
    onDeleteChat: (alsoForPeer: Boolean) -> Unit,
    onOpenProfileView: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePinChat: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onPhotoClick: (String, String) -> Unit,
    onComposerTextChanged: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onToggleReaction: (LiveChatBubble, String) -> Unit,
    onSelectReply: (LiveChatBubble) -> Unit,
    onCopyText: (String) -> Unit,
    onSelectForward: (LiveChatBubble) -> Unit,
    onTogglePin: (LiveChatBubble) -> Unit,
    onSelectEdit: (LiveChatBubble) -> Unit,
    onDeleteMessage: (LiveChatBubble, alsoForPeer: Boolean) -> Unit
) {
    val peerBitmap = remember(peerAvatarBase64, isBlockedByPeer) {
        if (isBlockedByPeer || peerAvatarBase64.isBlank()) null
        else runCatching {
            val cleanB64 = peerAvatarBase64.substringAfter("base64,", peerAvatarBase64)
            val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    val listState = rememberLazyListState()
    var actionTarget by remember { mutableStateOf<LiveChatBubble?>(null) }
    var pendingDeleteBubble by remember { mutableStateOf<LiveChatBubble?>(null) }
    var alsoDeleteMessageForPeer by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var inChatSearchActive by remember { mutableStateOf(false) }
    var chatSearchQuery by remember { mutableStateOf("") }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var alsoClearForPeer by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var alsoDeleteChatForPeer by remember { mutableStateOf(false) }
    val pinnedBubble = remember(bubbles) { bubbles.lastOrNull { it.pinned } }
    val peerUid = remember(roomId, currentUserId) { extractPeerUidFromDm(roomId, currentUserId) }

    val displayedBubbles = remember(bubbles, chatSearchQuery) {
        val q = chatSearchQuery.trim().lowercase()
        if (q.isBlank()) bubbles
        else bubbles.filter {
            it.text.lowercase().contains(q) || it.senderName.lowercase().contains(q)
        }
    }

    LaunchedEffect(displayedBubbles.size) {
        if (displayedBubbles.isNotEmpty()) {
            listState.animateScrollToItem(displayedBubbles.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (peerBitmap != null) {
                        Image(
                            bitmap = peerBitmap,
                            contentDescription = roomTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = roomTitle.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenProfileView() }
                ) {
                    Text(
                        text = roomTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleDisplay = when {
                        isBlocked -> "Blocked user"
                        isBlockedByPeer -> "Blocked by $roomTitle"
                        isMuted -> "$peerSubtitle • Muted"
                        else -> peerSubtitle
                    }
                    Text(
                        text = subtitleDisplay,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isBlocked || isBlockedByPeer) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onOpenStudioClick,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Analytics,
                        contentDescription = "Group Studio",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = { if (!isBlocked && !isBlockedByPeer) onAudioCallClick() },
                    enabled = !isBlocked && !isBlockedByPeer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "Voice Call",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
                IconButton(
                    onClick = { if (!isBlocked && !isBlockedByPeer) onVideoCallClick() },
                    enabled = !isBlocked && !isBlockedByPeer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = "Video Call",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Group Studio & Dashboard") },
                            onClick = {
                                menuExpanded = false
                                onOpenStudioClick()
                            }
                        )
                        if (peerUid.isNotBlank()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isBlocked) "Unblock user" else "block user",
                                        color = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleBlockUser()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Clear history") },
                            onClick = {
                                menuExpanded = false
                                alsoClearForPeer = false
                                confirmClearHistory = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete chat", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                alsoDeleteChatForPeer = false
                                confirmDeleteChat = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Search") },
                            onClick = {
                                menuExpanded = false
                                inChatSearchActive = !inChatSearchActive
                                if (!inChatSearchActive) chatSearchQuery = ""
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Profile view") },
                            onClick = {
                                menuExpanded = false
                                onOpenProfileView()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isMuted) "Unmute" else "mute") },
                            onClick = {
                                menuExpanded = false
                                onToggleMute()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isPinned) "Unpin chat" else "Pin chat") },
                            onClick = {
                                menuExpanded = false
                                onTogglePinChat()
                            }
                        )
                    }
                }
            }
        }

        if (isBlocked || isBlockedByPeer) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBlocked) "You blocked $roomTitle. History is kept."
                        else "Blocked by $roomTitle • You cannot send messages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    if (isBlocked) {
                        TextButton(onClick = onToggleBlockUser) {
                            Text("Unblock", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (inChatSearchActive) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = chatSearchQuery,
                        onValueChange = { chatSearchQuery = it },
                        placeholder = { Text("Search messages...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = {
                        chatSearchQuery = ""
                        inChatSearchActive = false
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close search")
                    }
                }
            }
        }

        pinnedBubble?.let { pMsg ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTogglePin(pMsg) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pinned message",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = pMsg.text.ifBlank { "Photo" },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(displayedBubbles, key = { it.id }) { msg ->
                val isMine = msg.senderId == currentUserId
                val isSeenByOther = msg.seenBy.any { it.isNotBlank() && it != currentUserId }
                val photoBitmap = remember(msg.imageBase64) {
                    if (msg.imageBase64.isBlank()) null
                    else runCatching {
                        val cleanB64 = msg.imageBase64.substringAfter("base64,", msg.imageBase64)
                        val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }.getOrNull()
                }
                val replyThumbBitmap = remember(msg.replyToImageBase64) {
                    if (msg.replyToImageBase64.isBlank()) null
                    else runCatching {
                        val cleanB64 = msg.replyToImageBase64.substringAfter("base64,", msg.replyToImageBase64)
                        val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }.getOrNull()
                }
                val activeReactions = msg.reactions.filterValues { it.isNotEmpty() }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isMine) 16.dp else 4.dp,
                            bottomEnd = if (isMine) 4.dp else 16.dp
                        ),
                        color = if (isMine) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .widthIn(max = 290.dp)
                            .clickable { actionTarget = msg }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            if (!isMine && msg.senderName.isNotBlank()) {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                            if (msg.replyToText.isNotBlank() || msg.replyToImageBase64.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (replyThumbBitmap != null) {
                                            Image(
                                                bitmap = replyThumbBitmap,
                                                contentDescription = "Reply photo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            if (msg.replyToSender.isNotBlank()) {
                                                Text(
                                                    text = msg.replyToSender,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = msg.replyToText.ifBlank { "Photo attachment" },
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                            }
                            if (photoBitmap != null) {
                                Image(
                                    bitmap = photoBitmap,
                                    contentDescription = "Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onPhotoClick(msg.imageBase64, msg.senderName) }
                                )
                                if (msg.text.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                            if (msg.text.isNotBlank()) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isMine) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.align(Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (msg.pinned) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = "Pinned",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                if (msg.edited) {
                                    Text(
                                        text = "edited",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (msg.timeLabel.isNotBlank()) {
                                    Text(
                                        text = msg.timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isMine) {
                                    Icon(
                                        imageVector = if (isSeenByOther) Icons.Rounded.DoneAll else Icons.Rounded.Check,
                                        contentDescription = if (isSeenByOther) "Seen" else "Sent",
                                        tint = if (isSeenByOther) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (activeReactions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            activeReactions.forEach { (emoji, users) ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable { onToggleReaction(msg, emoji) }
                                ) {
                                    Text(
                                        text = if (users.size > 1) "$emoji ${users.size}" else emoji,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (replyingTo != null || editingBubble != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val targetSender = replyingTo?.senderName.orEmpty().ifBlank { roomTitle }
                        val previewSummary = when {
                            editingBubble != null -> editingBubble.text
                            replyingTo?.text.orEmpty().isNotBlank() && replyingTo?.imageBase64.orEmpty().isNotBlank() ->
                                "${replyingTo?.text} [Photo]"
                            replyingTo?.imageBase64.orEmpty().isNotBlank() -> "Photo attachment"
                            else -> replyingTo?.text.orEmpty()
                        }
                        Text(
                            text = if (editingBubble != null) "Editing message" else "Replying to $targetSender",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = previewSummary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onCancelReplyOrEdit, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                    }
                }
            }
        }

        val canSendInRoom = !isBlocked && !isBlockedByPeer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (canSendInRoom) onPickPhotoClick() },
                    enabled = canSendInRoom
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = "Send Photo",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = composerText,
                    onValueChange = onComposerTextChanged,
                    enabled = canSendInRoom,
                    placeholder = {
                        Text(
                            text = when {
                                isBlocked -> "Unblock to send messages..."
                                isBlockedByPeer -> "Blocked by $roomTitle"
                                else -> "Message..."
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { if (canSendInRoom) onSendMessage(composerText) },
                    enabled = canSendInRoom,
                    shape = CircleShape,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.size(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = Color.White
                    )
                }
            }
        }
    }

    pendingDeleteBubble?.let { msgToDel ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBubble = null },
            title = { Text("Drop message from view?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Remove this message from $roomTitle?")
                    if (peerUid.isNotBlank()) {
                        PeerOptionCheckboxRow(
                            checked = alsoDeleteMessageForPeer,
                            onCheckedChange = { alsoDeleteMessageForPeer = it },
                            label = "Purge for $roomTitle too"
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val peerFlag = alsoDeleteMessageForPeer
                        pendingDeleteBubble = null
                        onDeleteMessage(msgToDel, peerFlag)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Drop") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBubble = null }) { Text("Cancel") }
            }
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Wipe conversation logs?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Messages in this thread with $roomTitle will be cleared.")
                    if (peerUid.isNotBlank()) {
                        PeerOptionCheckboxRow(
                            checked = alsoClearForPeer,
                            onCheckedChange = { alsoClearForPeer = it },
                            label = "Purge for $roomTitle too"
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val peerFlag = alsoClearForPeer
                        confirmClearHistory = false
                        onClearHistory(peerFlag)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Wipe") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmDeleteChat) {
        AlertDialog(
            onDismissRequest = { confirmDeleteChat = false },
            title = { Text("Drop this conversation?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This chat thread with $roomTitle will be removed from your active list.")
                    if (peerUid.isNotBlank()) {
                        PeerOptionCheckboxRow(
                            checked = alsoDeleteChatForPeer,
                            onCheckedChange = { alsoDeleteChatForPeer = it },
                            label = "Purge for $roomTitle too"
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val peerFlag = alsoDeleteChatForPeer
                        confirmDeleteChat = false
                        onDeleteChat(peerFlag)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteChat = false }) { Text("Cancel") }
            }
        )
    }

    actionTarget?.let { targetMsg ->
        MessageActionSheetDialog(
            bubble = targetMsg,
            isMine = targetMsg.senderId == currentUserId,
            onReact = { emoji -> onToggleReaction(targetMsg, emoji) },
            onReply = { onSelectReply(targetMsg) },
            onCopy = { onCopyText(targetMsg.text) },
            onForward = { onSelectForward(targetMsg) },
            onPin = { onTogglePin(targetMsg) },
            onEdit = { onSelectEdit(targetMsg) },
            onDelete = {
                alsoDeleteMessageForPeer = false
                pendingDeleteBubble = targetMsg
            },
            onDismiss = { actionTarget = null }
        )
    }
}

@Composable
private fun PulseFrontChatList(
    roomIds: List<String>,
    roomMetaMap: Map<String, RoomSummaryMeta>,
    roomReceiptMap: Map<String, RoomReceiptInfo>,
    currentUserId: String,
    blockedUsers: Set<String>,
    pinnedRooms: Set<String>,
    mutedRooms: Set<String>,
    searchQuery: String,
    onOpenRoom: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val q = searchQuery.trim().lowercase()
    val filteredIds = remember(roomIds.toList(), roomMetaMap, blockedUsers, pinnedRooms, q) {
        roomIds.distinct().filter { rId ->
            val meta = roomMetaMap[rId]
            val title = meta?.roomTitle.orEmpty().ifBlank { rId }
            if (isRoomBlockedForUser(rId, title, currentUserId, blockedUsers)) return@filter false
            val preview = meta?.lastText.orEmpty()
            if (q.isBlank()) true
            else title.lowercase().contains(q) || preview.lowercase().contains(q)
        }.sortedWith(
            compareByDescending<String> { pinnedRooms.contains(it) }
                .thenByDescending { roomMetaMap[it]?.lastActivityMillis ?: 0L }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(filteredIds, key = { it }) { rId ->
            val meta = roomMetaMap[rId] ?: RoomSummaryMeta()
            val receipt = roomReceiptMap[rId] ?: RoomReceiptInfo()
            val title = meta.roomTitle.orEmpty().ifBlank { rId }
            val preview = meta.lastText.orEmpty()
            val timeStr = meta.lastTime.orEmpty()
            val isMineLast = receipt.lastSenderId.isNotBlank() && receipt.lastSenderId == currentUserId
            val isSeenByOther = receipt.lastSeenBy.any { it.isNotBlank() && it != currentUserId }
            val unreadCount = receipt.unreadCount
            val isRoomPinned = pinnedRooms.contains(rId)
            val isRoomMuted = mutedRooms.contains(rId)

            val avatarBitmap = remember(meta.peerAvatarBase64) {
                val b64 = meta.peerAvatarBase64.orEmpty()
                if (b64.isBlank()) null
                else runCatching {
                    val cleanB64 = b64.substringAfter("base64,", b64)
                    val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenRoom(rId) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = title.firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isRoomPinned) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (timeStr.isNotBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = timeStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unreadCount > 0 && !isRoomMuted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isMineLast) {
                            Icon(
                                imageVector = if (isSeenByOther) Icons.Rounded.DoneAll else Icons.Rounded.Check,
                                contentDescription = if (isSeenByOther) "Seen" else "Sent",
                                tint = if (isSeenByOther) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (isRoomMuted) "Muted • $preview" else preview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (unreadCount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = if (isRoomMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PulseChatModularHost(
    db: FirebaseFirestore,
    auth: FirebaseAuth,
    authenticatedUid: String,
    isDarkTheme: Boolean,
    onToggleDarkTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentUserId: String = authenticatedUid
    val currentUserEmail: String = auth.currentUser?.email.orEmpty()
    var currentUserName by remember(currentUserId) { mutableStateOf("PulseChat User") }
    var currentUserUsername by remember(currentUserId) { mutableStateOf("") }
    var currentUserAvatarBase64 by remember(currentUserId) { mutableStateOf("") }
    var currentUserAvatarPhotos by remember(currentUserId) { mutableStateOf(emptyList<String>()) }
    var currentUserAvatarColor by remember(currentUserId) { mutableStateOf(0xFF22C55E) }

    var twoFactorEnabled by remember(currentUserId) { mutableStateOf(false) }
    var twoFactorCode by remember(currentUserId) { mutableStateOf("") }
    var privacySettingsState by remember(currentUserId) { mutableStateOf(PulsePrivacySettingsState()) }
    var passcodeLocked by remember(currentUserId) { mutableStateOf(false) }
    var backgroundedAtMillis by remember(currentUserId) { mutableStateOf(0L) }

    val activeSessions = remember(currentUserId) { mutableStateListOf<ActiveSessionInfo>() }
    val securityAlerts = remember(currentUserId) { mutableStateListOf<SecurityLoginAlert>() }
    var showSecuritySheetDialog by remember(currentUserId) { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember(currentUserId) { mutableStateOf(false) }

    val localSessionId = remember(context) { buildDeviceSessionId(context) }
    val localDeviceName = remember { buildCurrentDeviceName() }
    val localOsLabel = remember { buildCurrentOsLabel() }

    val roomIds = remember(currentUserId) { mutableStateListOf<String>() }
    val roomMetaMap = remember(currentUserId) { mutableStateOf(emptyMap<String, RoomSummaryMeta>()) }
    val roomReceiptMap = remember(currentUserId) { mutableStateOf(emptyMap<String, RoomReceiptInfo>()) }
    val stories = remember(currentUserId) { mutableStateListOf<PhotoStoryItem>() }
    val blockedUsers = remember(currentUserId) { mutableStateOf(emptySet<String>()) }
    val blockedByPeers = remember(currentUserId) { mutableStateOf(emptySet<String>()) }
    val mutedRooms = remember(currentUserId) { mutableStateOf(emptySet<String>()) }
    val pinnedRooms = remember(currentUserId) { mutableStateOf(emptySet<String>()) }

    var activeRoomId by remember(currentUserId) { mutableStateOf<String?>(null) }
    var studioRoomId by remember(currentUserId) { mutableStateOf<String?>(null) }
    var showEditStudioDialog by remember(currentUserId) { mutableStateOf(false) }
    val rawStudioRecords = remember(currentUserId, studioRoomId) { mutableStateListOf<RawRoomMessageRecord>() }

    val liveBubbles = remember(currentUserId, activeRoomId) { mutableStateListOf<LiveChatBubble>() }
    var draftText by remember(currentUserId) { mutableStateOf("") }
    var pendingPhotoBase64 by remember(currentUserId) { mutableStateOf("") }
    var editingBubble by remember(currentUserId) { mutableStateOf<LiveChatBubble?>(null) }
    var replyingToBubble by remember(currentUserId) { mutableStateOf<LiveChatBubble?>(null) }
    var forwardingBubble by remember(currentUserId) { mutableStateOf<LiveChatBubble?>(null) }

    var undoRecord by remember(currentUserId) { mutableStateOf<UndoActionRecord?>(null) }
    var undoRemainingSeconds by remember(currentUserId) { mutableStateOf(0) }

    DisposableEffect(
        lifecycleOwner,
        privacySettingsState.passcodeEnabled,
        privacySettingsState.passcodeValue,
        privacySettingsState.passcodeLockTiming
    ) {
        val observer = LifecycleEventObserver { _, event ->
            if (!privacySettingsState.passcodeEnabled || privacySettingsState.passcodeValue.isBlank()) {
                passcodeLocked = false
                return@LifecycleEventObserver
            }
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    backgroundedAtMillis = System.currentTimeMillis()
                }
                Lifecycle.Event.ON_START -> {
                    if (backgroundedAtMillis > 0L) {
                        val elapsed = System.currentTimeMillis() - backgroundedAtMillis
                        val shouldLock = when (privacySettingsState.passcodeLockTiming) {
                            PasscodeLockTiming.IMMEDIATELY -> true
                            PasscodeLockTiming.MIN_1 -> elapsed >= 60_000L
                            PasscodeLockTiming.MIN_5 -> elapsed >= 300_000L
                        }
                        if (shouldLock) {
                            passcodeLocked = true
                        }
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(undoRecord?.id, undoRecord?.expiresAtMillis) {
        val currentUndo = undoRecord ?: run {
            undoRemainingSeconds = 0
            return@LaunchedEffect
        }
        while (true) {
            val leftMillis = currentUndo.expiresAtMillis - System.currentTimeMillis()
            if (leftMillis <= 0L) {
                undoRecord = null
                undoRemainingSeconds = 0
                break
            }
            undoRemainingSeconds = ((leftMillis + 999L) / 1000L).toInt()
            delay(1000L)
        }
    }

    LaunchedEffect(studioRoomId) {
        val targetId = studioRoomId ?: return@LaunchedEffect
        val reg = db.collection("rooms").document(targetId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val parsed = snap.documents.map { d ->
                        val data = d.data.orEmpty()
                        val ts = (data["createdAt"] as? Timestamp)?.toDate()?.time
                            ?: (data["timestampMillis"] as? Number)?.toLong()
                            ?: System.currentTimeMillis()
                        val imgB64 = (data["imageBase64"] as? String).orEmpty()
                        RawRoomMessageRecord(
                            senderId = (data["senderId"] as? String).orEmpty(),
                            senderName = (data["senderName"] as? String).orEmpty().ifBlank { "Member" },
                            text = (data["text"] as? String).orEmpty(),
                            hasMedia = imgB64.isNotBlank(),
                            createdAtMillis = ts
                        )
                    }
                    rawStudioRecords.clear()
                    rawStudioRecords.addAll(parsed)
                }
            }
        while (studioRoomId == targetId) delay(500L)
        reg.remove()
    }

    fun applyUndoAction(record: UndoActionRecord) {
        undoRecord = null
        undoRemainingSeconds = 0
        when (record.kind) {
            "message" -> {
                val restoredMsgs = record.removedMessages
                if (restoredMsgs.isEmpty()) return
                if (activeRoomId == record.roomId) {
                    liveBubbles.clear()
                    liveBubbles.addAll(restoredMsgs)
                }
                restoredMsgs.forEach { msg ->
                    val msgDocRef = if (msg.id.startsWith("local_")) {
                        db.collection("rooms").document(record.roomId).collection("messages").document()
                    } else {
                        db.collection("rooms").document(record.roomId).collection("messages").document(msg.id)
                    }
                    msgDocRef.set(
                        mapOf(
                            "senderId" to msg.senderId,
                            "senderName" to msg.senderName,
                            "text" to msg.text,
                            "imageBase64" to msg.imageBase64,
                            "seenBy" to msg.seenBy,
                            "reactions" to msg.reactions,
                            "replyToText" to msg.replyToText,
                            "replyToSenderName" to msg.replyToSender,
                            "replyToImageBase64" to msg.replyToImageBase64,
                            "edited" to msg.edited,
                            "pinned" to msg.pinned,
                            "createdAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
                val lastM = restoredMsgs.lastOrNull()
                if (lastM != null) {
                    val prevLabel = lastM.text.ifBlank { if (lastM.imageBase64.isNotBlank()) "Photo" else "" }
                    db.collection("rooms").document(record.roomId).set(
                        mapOf(
                            "lastMessage" to prevLabel,
                            "lastSenderName" to lastM.senderName,
                            "lastSenderId" to lastM.senderId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
            }

            "history" -> {
                val restoredMsgs = record.removedMessages
                if (activeRoomId == record.roomId) {
                    liveBubbles.clear()
                    liveBubbles.addAll(restoredMsgs)
                }
                restoredMsgs.forEach { msg ->
                    val docRef = if (msg.id.startsWith("local_")) {
                        db.collection("rooms").document(record.roomId).collection("messages").document()
                    } else {
                        db.collection("rooms").document(record.roomId).collection("messages").document(msg.id)
                    }
                    docRef.set(
                        mapOf(
                            "senderId" to msg.senderId,
                            "senderName" to msg.senderName,
                            "text" to msg.text,
                            "imageBase64" to msg.imageBase64,
                            "seenBy" to msg.seenBy,
                            "reactions" to msg.reactions,
                            "replyToText" to msg.replyToText,
                            "replyToSenderName" to msg.replyToSender,
                            "replyToImageBase64" to msg.replyToImageBase64,
                            "edited" to msg.edited,
                            "pinned" to msg.pinned,
                            "createdAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
                val snapMeta = record.roomMetaSnapshot
                if (snapMeta != null) {
                    val mMap = roomMetaMap.value.toMutableMap()
                    mMap[record.roomId] = snapMeta
                    roomMetaMap.value = mMap
                    db.collection("rooms").document(record.roomId).set(
                        mapOf(
                            "title" to snapMeta.roomTitle,
                            "lastMessage" to snapMeta.lastText,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
            }

            "chat" -> {
                if (!roomIds.contains(record.roomId)) {
                    roomIds.add(record.roomId)
                }
                val snapMeta = record.roomMetaSnapshot
                if (snapMeta != null) {
                    val mMap = roomMetaMap.value.toMutableMap()
                    mMap[record.roomId] = snapMeta
                    roomMetaMap.value = mMap
                    db.collection("rooms").document(record.roomId).set(
                        mapOf(
                            "title" to snapMeta.roomTitle,
                            "roomKind" to snapMeta.roomKind.wireValue,
                            "description" to snapMeta.description,
                            "rulesText" to snapMeta.rulesText,
                            "lastMessage" to snapMeta.lastText,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
                record.removedMessages.forEach { msg ->
                    val docRef = if (msg.id.startsWith("local_")) {
                        db.collection("rooms").document(record.roomId).collection("messages").document()
                    } else {
                        db.collection("rooms").document(record.roomId).collection("messages").document(msg.id)
                    }
                    docRef.set(
                        mapOf(
                            "senderId" to msg.senderId,
                            "senderName" to msg.senderName,
                            "text" to msg.text,
                            "imageBase64" to msg.imageBase64,
                            "seenBy" to msg.seenBy,
                            "reactions" to msg.reactions,
                            "replyToText" to msg.replyToText,
                            "replyToSenderName" to msg.replyToSender,
                            "replyToImageBase64" to msg.replyToImageBase64,
                            "edited" to msg.edited,
                            "pinned" to msg.pinned,
                            "createdAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
                if (currentUserId.isNotBlank()) {
                    val uUpdates = mutableMapOf<String, Any>(
                        "joinedRooms" to FieldValue.arrayUnion(record.roomId)
                    )
                    if (record.wasPinned) {
                        uUpdates["pinnedRooms"] = FieldValue.arrayUnion(record.roomId)
                        pinnedRooms.value = pinnedRooms.value + record.roomId
                    }
                    if (record.wasMuted) {
                        uUpdates["mutedRooms"] = FieldValue.arrayUnion(record.roomId)
                        mutedRooms.value = mutedRooms.value + record.roomId
                    }
                    db.collection("users").document(currentUserId).set(uUpdates, SetOptions.merge())
                }
                activeRoomId = record.roomId
            }
        }
    }

    var searchQuery by remember(currentUserId) { mutableStateOf("") }

    var drawerOpen by remember(currentUserId) { mutableStateOf(false) }
    var showCreateRoomDialog by remember(currentUserId) { mutableStateOf(false) }
    var showJoinCodeDialog by remember(currentUserId) { mutableStateOf(false) }
    var showDirectChatDialog by remember(currentUserId) { mutableStateOf(false) }
    var showSearchUsersDialog by remember(currentUserId) { mutableStateOf(false) }
    var userSearchQuery by remember(currentUserId) { mutableStateOf("") }
    var allUsersList by remember(currentUserId) { mutableStateOf(emptyList<TelegramProfileInfo>()) }

    var viewingStory by remember(currentUserId) { mutableStateOf<PhotoStoryItem?>(null) }
    var pendingStoryUri by remember(currentUserId) { mutableStateOf<Uri?>(null) }
    var storyCaptionInput by remember(currentUserId) { mutableStateOf("") }
    var showAddStoryDialog by remember(currentUserId) { mutableStateOf(false) }

    var activeCall by remember(currentUserId) { mutableStateOf<ActiveCallSession?>(null) }
    var fullscreenPhoto by remember(currentUserId) { mutableStateOf<Pair<String, String>?>(null) }
    var viewingProfile by remember(currentUserId) { mutableStateOf<TelegramProfileInfo?>(null) }
    var showEditProfileDialog by remember(currentUserId) { mutableStateOf(false) }
    var showBlockedDialog by remember(currentUserId) { mutableStateOf(false) }
    var infoRoomId by remember(currentUserId) { mutableStateOf<String?>(null) }

    fun syncCurrentUserPhotos(updatedPhotos: List<String>) {
        val capped = updatedPhotos.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_PROFILE_PHOTOS)
        val mainPhoto = capped.firstOrNull().orEmpty()
        currentUserAvatarPhotos = capped
        currentUserAvatarBase64 = mainPhoto
        if (currentUserId.isNotBlank()) {
            db.collection("users").document(currentUserId).set(
                mapOf(
                    "avatarBase64" to mainPhoto,
                    "avatarPhotos" to capped,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        }
    }

    fun setBlockStateForTarget(targetUid: String, targetLabel: String, blockNow: Boolean) {
        val keysToToggle = buildList {
            if (targetUid.isNotBlank()) add(targetUid)
            if (targetLabel.isNotBlank()) add(targetLabel)
            val matchedUser = allUsersList.firstOrNull { it.uid == targetUid }
            if (matchedUser != null && matchedUser.username.isNotBlank()) {
                add(matchedUser.username)
            }
        }.distinct()
        if (keysToToggle.isEmpty()) return

        val updated = blockedUsers.value.toMutableSet()
        if (!blockNow) {
            updated.removeAll { entry ->
                keysToToggle.any { k ->
                    entry.equals(k, ignoreCase = true) ||
                        (normalizeUserKey(k).isNotBlank() && normalizeUserKey(entry) == normalizeUserKey(k))
                }
            }
        } else {
            updated.addAll(keysToToggle)
        }
        blockedUsers.value = updated

        val dmId = if (targetUid.isNotBlank()) dmRoomIdForPair(currentUserId, targetUid) else ""
        if (currentUserId.isNotBlank()) {
            val userUpdates = mutableMapOf<String, Any>(
                "blockedUsers" to updated.toList()
            )
            if (dmId.isNotBlank()) {
                userUpdates["joinedRooms"] = if (blockNow) FieldValue.arrayRemove(dmId) else FieldValue.arrayUnion(dmId)
            }
            db.collection("users").document(currentUserId).set(userUpdates, SetOptions.merge())
        }
        if (targetUid.isNotBlank()) {
            syncDmBlockStateInFirestore(db, currentUserId, targetUid, currentUserName, blockNow)
        }
        if (!blockNow && dmId.isNotBlank() && !roomIds.contains(dmId)) {
            roomIds.add(dmId)
        }
    }

    fun openDirectChatWithUser(target: TelegramProfileInfo) {
        if (target.uid.isBlank() || target.uid == currentUserId) return
        val dmId = dmRoomIdForPair(currentUserId, target.uid)
        if (!roomIds.contains(dmId)) roomIds.add(dmId)
        val map = roomMetaMap.value.toMutableMap()
        val fallbackPeer: String = target.displayName.ifBlank { target.username }
        map[dmId] = (map[dmId] ?: RoomSummaryMeta()).copy(
            roomTitle = fallbackPeer,
            peerLabel = fallbackPeer,
            peerAvatarBase64 = target.avatarBase64
        )
        roomMetaMap.value = map
        activeRoomId = dmId
    }

    fun startCallInRoom(rId: String, callType: String) {
        if (rId.isBlank() || currentUserId.isBlank()) return
        val calleeUid = extractPeerUidFromDm(rId, currentUserId)
        val session = ActiveCallSession(
            roomId = rId,
            callerUid = currentUserId,
            callerName = currentUserName,
            calleeUid = calleeUid,
            callType = callType,
            status = "ringing"
        )
        activeCall = session
        db.collection("rooms").document(rId).collection("calls").document("active").set(
            mapOf(
                "roomId" to rId,
                "callerUid" to currentUserId,
                "callerName" to currentUserName,
                "calleeUid" to calleeUid,
                "callType" to callType,
                "status" to "ringing",
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
    }

    fun sendOrSaveMessage(textInput: String = draftText, overridePhotoBase64: String? = null) {
        val rId: String = activeRoomId ?: return
        if (currentUserId.isBlank()) return
        val peerUid = extractPeerUidFromDm(rId, currentUserId)
        val metaTitle = roomMetaMap.value[rId]?.roomTitle.orEmpty()
        if (isRoomBlockedForUser(rId, metaTitle, currentUserId, blockedUsers.value)) return
        if (peerUid.isNotBlank() && isUserBlockedEntry(peerUid, blockedByPeers.value)) return

        val text: String = textInput.trim()
        val img: String = (overridePhotoBase64 ?: pendingPhotoBase64).trim()
        if (text.isEmpty() && img.isEmpty()) return

        val editing = editingBubble
        if (editing != null) {
            if (!editing.id.startsWith("local_")) {
                db.collection("rooms").document(rId).collection("messages").document(editing.id)
                    .set(mapOf("text" to text, "edited" to true), SetOptions.merge())
            }
            val idx = liveBubbles.indexOfFirst { it.id == editing.id }
            if (idx >= 0) {
                liveBubbles[idx] = liveBubbles[idx].copy(text = text, edited = true)
            }
            editingBubble = null
            draftText = ""
            return
        }

        val replyRef = replyingToBubble
        val nowMillis = System.currentTimeMillis()
        liveBubbles.add(
            LiveChatBubble(
                id = "local_$nowMillis",
                senderId = currentUserId,
                senderName = currentUserName,
                text = text,
                imageBase64 = img,
                seenBy = listOf(currentUserId),
                timeLabel = formatMessageTimestamp(nowMillis),
                replyToText = replyRef?.text.orEmpty(),
                replyToSender = replyRef?.senderName.orEmpty(),
                replyToImageBase64 = replyRef?.imageBase64.orEmpty()
            )
        )
        val previewLabel: String = when {
            text.isNotBlank() && img.isNotBlank() -> "$text [Photo]"
            img.isNotBlank() -> "Photo"
            else -> text
        }
        draftText = ""
        pendingPhotoBase64 = ""
        replyingToBubble = null

        val payload = hashMapOf<String, Any>(
            "senderId" to currentUserId,
            "senderName" to currentUserName,
            "text" to text,
            "imageBase64" to img,
            "seenBy" to listOf(currentUserId),
            "reactions" to emptyMap<String, List<String>>(),
            "edited" to false,
            "pinned" to false,
            "replyToMessageId" to (replyRef?.id ?: ""),
            "replyToSenderName" to (replyRef?.senderName ?: ""),
            "replyToText" to (replyRef?.text ?: ""),
            "replyToImageBase64" to (replyRef?.imageBase64 ?: ""),
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("rooms").document(rId).collection("messages").add(payload)
        db.collection("rooms").document(rId).set(
            mapOf(
                "lastMessage" to previewLabel,
                "lastSenderName" to currentUserName,
                "lastSenderId" to currentUserId,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
    }

    fun toggleMessageReaction(bubble: LiveChatBubble, emoji: String) {
        val rId = activeRoomId ?: return
        val currentMap = bubble.reactions.mapValues { it.value.toMutableList() }.toMutableMap()
        val listForEmoji = currentMap[emoji] ?: mutableListOf()
        if (listForEmoji.contains(currentUserId)) {
            listForEmoji.remove(currentUserId)
        } else {
            listForEmoji.add(currentUserId)
        }
        if (listForEmoji.isEmpty()) currentMap.remove(emoji) else currentMap[emoji] = listForEmoji

        val idx = liveBubbles.indexOfFirst { it.id == bubble.id }
        if (idx >= 0) {
            liveBubbles[idx] = liveBubbles[idx].copy(reactions = currentMap)
        }
        if (!bubble.id.startsWith("local_")) {
            db.collection("rooms").document(rId).collection("messages").document(bubble.id)
                .set(mapOf("reactions" to currentMap), SetOptions.merge())
        }
    }

    fun toggleMessagePin(bubble: LiveChatBubble) {
        val rId = activeRoomId ?: return
        val nextPin = !bubble.pinned
        for (i in liveBubbles.indices) {
            val item = liveBubbles[i]
            liveBubbles[i] = item.copy(pinned = if (item.id == bubble.id) nextPin else false)
        }
        if (!bubble.id.startsWith("local_")) {
            db.collection("rooms").document(rId).collection("messages").document(bubble.id)
                .set(mapOf("pinned" to nextPin), SetOptions.merge())
        }
    }

    fun deleteSingleMessage(bubble: LiveChatBubble, alsoForPeer: Boolean) {
        val rId = activeRoomId ?: return
        val rTitle = roomMetaMap.value[rId]?.roomTitle.orEmpty().ifBlank { rId }
        val snapshotList = liveBubbles.toList()
        liveBubbles.removeAll { it.id == bubble.id }
        if (!bubble.id.startsWith("local_")) {
            db.collection("rooms").document(rId).collection("messages").document(bubble.id).delete()
        }
        val now = System.currentTimeMillis()
        undoRecord = UndoActionRecord(
            id = now,
            kind = "message",
            roomId = rId,
            roomTitle = rTitle,
            label = if (alsoForPeer) "Message purged for $rTitle" else "Message dropped",
            expiresAtMillis = now + UNDO_WINDOW_MILLIS,
            removedMessages = snapshotList,
            sharedWithPeer = alsoForPeer
        )
    }

    fun forwardMessageToRoom(bubble: LiveChatBubble, targetRoomId: String) {
        if (targetRoomId.isBlank() || currentUserId.isBlank()) return
        val previewLabel = when {
            bubble.text.isNotBlank() && bubble.imageBase64.isNotBlank() -> "${bubble.text} [Photo]"
            bubble.imageBase64.isNotBlank() -> "Photo"
            else -> bubble.text
        }
        val payload = hashMapOf<String, Any>(
            "senderId" to currentUserId,
            "senderName" to currentUserName,
            "text" to bubble.text,
            "imageBase64" to bubble.imageBase64,
            "seenBy" to listOf(currentUserId),
            "reactions" to emptyMap<String, List<String>>(),
            "edited" to false,
            "pinned" to false,
            "forwardedFrom" to bubble.senderName,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("rooms").document(targetRoomId).collection("messages").add(payload)
        db.collection("rooms").document(targetRoomId).set(
            mapOf(
                "lastMessage" to previewLabel,
                "lastSenderName" to currentUserName,
                "lastSenderId" to currentUserId,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val encoded: String? = uriToCompressedBase64(context, uri, maxDimension = 760, quality = 62, maxBase64Chars = 240_000)
            if (encoded != null) {
                pendingPhotoBase64 = encoded
                if (activeRoomId != null) sendOrSaveMessage(textInput = draftText, overridePhotoBase64 = encoded)
            }
        }
    }

    val storyPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            pendingStoryUri = uri
            storyCaptionInput = ""
            showAddStoryDialog = true
        }
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isBlank()) return@LaunchedEffect
        val emailVal: String = auth.currentUser?.email.orEmpty()
        val display: String = auth.currentUser?.displayName.orEmpty().trim()
        val resolvedName: String = if (display.isNotBlank()) display else "PulseChat User"
        val nameParts = resolvedName.split(" ", limit = 2)
        val firstPart = nameParts.getOrNull(0).orEmpty()
        val lastPart = nameParts.getOrNull(1).orEmpty()
        currentUserName = resolvedName

        val userDocRef = db.collection("users").document(currentUserId)
        userDocRef.get().addOnSuccessListener { snap ->
            if (snap == null || !snap.exists()) {
                userDocRef.set(
                    mapOf(
                        "uid" to currentUserId,
                        "email" to emailVal,
                        "displayName" to resolvedName,
                        "firstName" to firstPart,
                        "lastName" to lastPart,
                        "joinedRooms" to listOf(GENERAL_PULSE_ROOM_ID),
                        "blockedUsers" to emptyList<String>(),
                        "mutedRooms" to emptyList<String>(),
                        "pinnedRooms" to emptyList<String>(),
                        "twoFactorEnabled" to false,
                        "twoFactorCode" to "",
                        "passcodeEnabled" to false,
                        "passcodeValue" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
            }
        }

        val sessionDocRef = userDocRef.collection("sessions").document(localSessionId)
        val nowMillis = System.currentTimeMillis()
        sessionDocRef.get().addOnSuccessListener { existingSess ->
            val alreadyKnown = existingSess != null && existingSess.exists()
            sessionDocRef.set(
                mapOf(
                    "sessionId" to localSessionId,
                    "deviceName" to localDeviceName,
                    "osVersion" to localOsLabel,
                    "lastActiveMillis" to nowMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            if (!alreadyKnown) {
                userDocRef.collection("securityAlerts").add(
                    mapOf(
                        "title" to "New Device Login Detected",
                        "detail" to "Signed in on $localDeviceName ($localOsLabel).",
                        "timestampMillis" to nowMillis,
                        "suspicious" to true
                    )
                )
            }
        }

        ensureGeneralPulseRoomExists(db, currentUserId)
        ensureFileSaverRoomForUser(db, currentUserId) { saverId ->
            if (!roomIds.contains(saverId)) roomIds.add(0, saverId)
        }
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isBlank()) return@LaunchedEffect
        db.collection("users").document(currentUserId).addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) {
                val data = doc.data.orEmpty()
                twoFactorEnabled = (data["twoFactorEnabled"] as? Boolean) ?: false
                twoFactorCode = (data["twoFactorCode"] as? String).orEmpty()

                val parsedLastSeen = LastSeenAudience.entries.firstOrNull {
                    it.wireValue == (data["lastSeenAudience"] as? String).orEmpty()
                } ?: LastSeenAudience.EVERYBODY

                @Suppress("UNCHECKED_CAST")
                val alwaysAllowList = (data["lastSeenAlwaysAllowUids"] as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim() }?.filter { it.isNotEmpty() }.orEmpty()

                @Suppress("UNCHECKED_CAST")
                val neverAllowList = (data["lastSeenNeverAllowUids"] as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim() }?.filter { it.isNotEmpty() }.orEmpty()

                val parsedForwarded = ForwardedMessagesAudience.entries.firstOrNull {
                    it.wireValue == (data["forwardedMessagesAudience"] as? String).orEmpty()
                } ?: ForwardedMessagesAudience.EVERYBODY

                val parsedProfileMedia = ProfileMediaAudience.entries.firstOrNull {
                    it.wireValue == (data["profilePhotoBioAudience"] as? String).orEmpty()
                } ?: ProfileMediaAudience.EVERYBODY

                val autoDeleteSec = (data["autoDeleteSeconds"] as? Number)?.toLong() ?: 0L
                val parsedAutoDelete = AutoDeleteOption.entries.firstOrNull { it.seconds == autoDeleteSec }
                    ?: AutoDeleteOption.OFF

                val passEnabled = (data["passcodeEnabled"] as? Boolean) ?: false
                val passCode = (data["passcodeValue"] as? String).orEmpty()
                val passTiming = PasscodeLockTiming.entries.firstOrNull {
                    it.wireValue == (data["passcodeLockTiming"] as? String).orEmpty()
                } ?: PasscodeLockTiming.IMMEDIATELY

                val readRec = (data["readReceiptsEnabled"] as? Boolean) ?: true
                val allowInvites = (data["allowGroupChannelInvites"] as? Boolean) ?: true

                privacySettingsState = PulsePrivacySettingsState(
                    lastSeenAudience = parsedLastSeen,
                    lastSeenAlwaysAllowUids = alwaysAllowList,
                    lastSeenNeverAllowUids = neverAllowList,
                    forwardedMessagesAudience = parsedForwarded,
                    profilePhotoBioAudience = parsedProfileMedia,
                    autoDeleteOption = parsedAutoDelete,
                    passcodeEnabled = passEnabled,
                    passcodeValue = passCode,
                    passcodeLockTiming = passTiming,
                    twoFactorEnabled = twoFactorEnabled,
                    twoFactorCode = twoFactorCode,
                    readReceiptsEnabled = readRec,
                    allowGroupChannelInvites = allowInvites
                )
                if (!passEnabled || passCode.isBlank()) {
                    passcodeLocked = false
                }

                val profile = buildTelegramProfileFromDoc(
                    uid = currentUserId,
                    data = data,
                    isCurrentUser = true,
                    fallbackName = currentUserName,
                    fallbackUsername = currentUserUsername
                )
                currentUserName = profile.displayName
                currentUserUsername = profile.username
                currentUserAvatarBase64 = profile.avatarBase64
                currentUserAvatarColor = profile.avatarColorHex

                @Suppress("UNCHECKED_CAST")
                val rawPhotos: List<String> = (data["avatarPhotos"] as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                currentUserAvatarPhotos = buildList {
                    if (profile.avatarBase64.isNotBlank()) add(profile.avatarBase64.trim())
                    rawPhotos.forEach { p -> if (!contains(p)) add(p) }
                }.take(MAX_PROFILE_PHOTOS)

                @Suppress("UNCHECKED_CAST")
                val blocked: Set<String> = (data["blockedUsers"] as? List<*>)?.mapNotNull { it?.toString() }?.toSet() ?: emptySet()
                blockedUsers.value = blocked

                @Suppress("UNCHECKED_CAST")
                val joined: List<String> = (data["joinedRooms"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                (listOf(GENERAL_PULSE_ROOM_ID) + joined).distinct().forEach { rId ->
                    val titleCandidate = roomMetaMap.value[rId]?.roomTitle.orEmpty()
                    if (!isRoomBlockedForUser(rId, titleCandidate, currentUserId, blocked) && !roomIds.contains(rId)) {
                        roomIds.add(rId)
                    }
                }

                @Suppress("UNCHECKED_CAST")
                val muted: Set<String> = (data["mutedRooms"] as? List<*>)?.mapNotNull { it?.toString() }?.toSet() ?: emptySet()
                mutedRooms.value = muted

                @Suppress("UNCHECKED_CAST")
                val pinned: Set<String> = (data["pinnedRooms"] as? List<*>)?.mapNotNull { it?.toString() }?.toSet() ?: emptySet()
                pinnedRooms.value = pinned
            }
        }

        db.collection("users").document(currentUserId).collection("sessions")
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val parsed = snap.documents.map { d ->
                        val dMap = d.data.orEmpty()
                        val sId = (dMap["sessionId"] as? String).orEmpty().ifBlank { d.id }
                        val lastMs = (dMap["lastActiveMillis"] as? Number)?.toLong() ?: 0L
                        ActiveSessionInfo(
                            sessionId = sId,
                            deviceName = (dMap["deviceName"] as? String).orEmpty().ifBlank { "Android Device" },
                            osVersion = (dMap["osVersion"] as? String).orEmpty().ifBlank { "Android" },
                            lastActiveLabel = formatFullDateTimeLabel(lastMs).ifBlank { "Active" },
                            isCurrentSession = sId == localSessionId
                        )
                    }.sortedByDescending { it.isCurrentSession }
                    activeSessions.clear()
                    activeSessions.addAll(parsed)
                }
            }

        db.collection("users").document(currentUserId).collection("securityAlerts")
            .orderBy("timestampMillis", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val parsed = snap.documents.map { d ->
                        val dMap = d.data.orEmpty()
                        val tsMs = (dMap["timestampMillis"] as? Number)?.toLong() ?: 0L
                        SecurityLoginAlert(
                            id = d.id,
                            title = (dMap["title"] as? String).orEmpty().ifBlank { "Security Notice" },
                            detail = (dMap["detail"] as? String).orEmpty(),
                            timestampLabel = formatFullDateTimeLabel(tsMs),
                            suspicious = (dMap["suspicious"] as? Boolean) ?: false
                        )
                    }
                    securityAlerts.clear()
                    securityAlerts.addAll(parsed)
                }
            }
    }

    LaunchedEffect(currentUserId, blockedUsers.value, blockedByPeers.value) {
        if (currentUserId.isBlank()) return@LaunchedEffect
        db.collection("stories").orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val visibleStories = snap.documents.mapNotNull { parsePhotoStoryDoc(it.id, it.data.orEmpty()) }
                        .filter { st ->
                            st.ownerUid == currentUserId ||
                                (!isUserBlockedEntry(st.ownerUid, blockedUsers.value) &&
                                    !isUserBlockedEntry(st.ownerUsername, blockedUsers.value) &&
                                    !isUserBlockedEntry(st.ownerUid, blockedByPeers.value))
                        }
                    stories.clear()
                    stories.addAll(visibleStories)
                }
            }
        db.collection("users").limit(100).addSnapshotListener { snap, _ ->
            if (snap != null) {
                val users = snap.documents.mapNotNull { d ->
                    if (d.id == currentUserId) null
                    else buildTelegramProfileFromDoc(uid = d.id, data = d.data.orEmpty(), isCurrentUser = false)
                }
                allUsersList = users
                val currentMap = roomMetaMap.value.toMutableMap()
                users.forEach { u ->
                    if (u.uid.isNotBlank() && u.uid != currentUserId) {
                        val dmId = dmRoomIdForPair(currentUserId, u.uid)
                        val isBlockedPeer = isUserBlockedEntry(u.uid, blockedUsers.value) ||
                            isUserBlockedEntry(u.username, blockedUsers.value) ||
                            isUserBlockedEntry(u.displayName, blockedUsers.value)
                        if (!isBlockedPeer && !roomIds.contains(dmId)) {
                            roomIds.add(dmId)
                        }
                        val prev = currentMap[dmId] ?: RoomSummaryMeta()
                        val prevAvatar = prev.peerAvatarBase64.orEmpty()
                        val prevLastText = prev.lastText.orEmpty()
                        val displayNameOrFallback: String = u.displayName.ifBlank { u.username }
                        val peerBlockedMe = isUserBlockedEntry(u.uid, blockedByPeers.value)

                        val nextAvatar: String = if (peerBlockedMe) "" else if (prevAvatar.isNotBlank()) prevAvatar else u.avatarBase64
                        val nextLastText: String = if (peerBlockedMe) "Blocked by $displayNameOrFallback" else if (prevLastText.isNotBlank()) prevLastText else u.lastSeenLabel
                        currentMap[dmId] = prev.copy(
                            roomTitle = displayNameOrFallback,
                            peerLabel = displayNameOrFallback,
                            peerAvatarBase64 = nextAvatar,
                            lastText = nextLastText
                        )
                    }
                }
                roomMetaMap.value = currentMap
            }
        }
    }

    LaunchedEffect(currentUserId, roomIds.toList()) {
        if (currentUserId.isBlank()) return@LaunchedEffect
        roomIds.forEach { rId ->
            db.collection("rooms").document(rId).addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val data = doc.data.orEmpty()
                    val currentMap = roomMetaMap.value.toMutableMap()
                    val prev = currentMap[rId] ?: RoomSummaryMeta()
                    val kind = ChatRoomKind.fromWire(data["roomKind"] as? String)
                    @Suppress("UNCHECKED_CAST")
                    val admins: List<String> = (data["admins"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    @Suppress("UNCHECKED_CAST")
                    val moderators: List<String> = (data["moderators"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    val lastTs: Long = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: prev.lastActivityMillis
                    val rawTitle: String = (data["title"] as? String).orEmpty()
                    val rawLastMsg: String = (data["lastMessage"] as? String).orEmpty()
                    val blockedByUid: String = (data["blockedByUid"] as? String).orEmpty()
                    val peerUid = extractPeerUidFromDm(rId, currentUserId)

                    val nextBlockedBy = blockedByPeers.value.toMutableSet()
                    if (blockedByUid.isNotBlank() && blockedByUid != currentUserId) {
                        nextBlockedBy.add(blockedByUid)
                    } else if (peerUid.isNotBlank() && blockedByUid.isBlank()) {
                        nextBlockedBy.remove(peerUid)
                    }
                    blockedByPeers.value = nextBlockedBy

                    val resolvedTitle = when {
                        rId.startsWith("dm_") && prev.roomTitle.orEmpty().isNotBlank() -> prev.roomTitle.orEmpty()
                        rawTitle.isNotBlank() -> rawTitle
                        else -> prev.roomTitle.orEmpty()
                    }
                    val isBlockedMeHere = peerUid.isNotBlank() && nextBlockedBy.contains(peerUid)
                    currentMap[rId] = prev.copy(
                        roomTitle = resolvedTitle,
                        roomKind = kind,
                        description = (data["description"] as? String).orEmpty(),
                        rulesText = (data["rulesText"] as? String).orEmpty(),
                        ownerUid = (data["ownerUid"] as? String).orEmpty(),
                        admins = admins,
                        moderators = moderators,
                        lastText = if (isBlockedMeHere) "Blocked by $resolvedTitle" else if (rawLastMsg.isNotBlank()) rawLastMsg else prev.lastText,
                        lastTime = formatMessageTimestamp(lastTs),
                        lastActivityMillis = lastTs
                    )
                    roomMetaMap.value = currentMap
                }
            }

            db.collection("rooms").document(rId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        val incomingCount = if (activeRoomId == rId) 0 else {
                            snap.documents.count { doc ->
                                val d = doc.data.orEmpty()
                                val sender = (d["senderId"] as? String).orEmpty()
                                @Suppress("UNCHECKED_CAST")
                                val seenList = (d["seenBy"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                                sender.isNotBlank() && sender != currentUserId && !seenList.contains(currentUserId)
                            }
                        }
                        val lastDocData = snap.documents.lastOrNull()?.data.orEmpty()
                        val lastSender = (lastDocData["senderId"] as? String).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val lastSeen = (lastDocData["seenBy"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()

                        val nextReceipts = roomReceiptMap.value.toMutableMap()
                        nextReceipts[rId] = RoomReceiptInfo(
                            unreadCount = incomingCount,
                            lastSenderId = lastSender,
                            lastSeenBy = lastSeen
                        )
                        roomReceiptMap.value = nextReceipts
                    }
                }
        }
    }

    LaunchedEffect(currentUserId, activeRoomId) {
        val rId: String = activeRoomId ?: return@LaunchedEffect
        if (currentUserId.isBlank()) return@LaunchedEffect
        val clearedReceipts = roomReceiptMap.value.toMutableMap()
        val existingRec = clearedReceipts[rId] ?: RoomReceiptInfo()
        clearedReceipts[rId] = existingRec.copy(unreadCount = 0)
        roomReceiptMap.value = clearedReceipts

        var msgReg: ListenerRegistration? = null
        var callReg: ListenerRegistration? = null

        msgReg = db.collection("rooms").document(rId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val items = snap.documents.map { d ->
                        val data = d.data.orEmpty()
                        val senderId = (data["senderId"] as? String).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val seenList = (data["seenBy"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        if (privacySettingsState.readReceiptsEnabled &&
                            senderId.isNotBlank() &&
                            senderId != currentUserId &&
                            !seenList.contains(currentUserId)
                        ) {
                            d.reference.set(mapOf("seenBy" to FieldValue.arrayUnion(currentUserId)), SetOptions.merge())
                        }
                        @Suppress("UNCHECKED_CAST")
                        val rawReactions = (data["reactions"] as? Map<*, *>)?.entries?.associate { entry ->
                            val k = entry.key?.toString().orEmpty()
                            val v = (entry.value as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                            k to v
                        }?.filterKeys { it.isNotBlank() } ?: emptyMap()
                        val tsMillis = (data["createdAt"] as? Timestamp)?.toDate()?.time ?: 0L
                        LiveChatBubble(
                            id = d.id,
                            senderId = senderId,
                            senderName = (data["senderName"] as? String).orEmpty(),
                            text = (data["text"] as? String).orEmpty(),
                            imageBase64 = (data["imageBase64"] as? String).orEmpty(),
                            seenBy = seenList,
                            timeLabel = formatMessageTimestamp(tsMillis),
                            reactions = rawReactions,
                            replyToText = (data["replyToText"] as? String).orEmpty(),
                            replyToSender = (data["replyToSenderName"] as? String).orEmpty(),
                            replyToImageBase64 = (data["replyToImageBase64"] as? String).orEmpty(),
                            edited = (data["edited"] as? Boolean) ?: false,
                            pinned = (data["pinned"] as? Boolean) ?: false
                        )
                    }
                    liveBubbles.clear()
                    liveBubbles.addAll(items)
                }
            }

        callReg = db.collection("rooms").document(rId).collection("calls").document("active")
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val d = doc.data.orEmpty()
                    val status: String = (d["status"] as? String).orEmpty()
                    val rawCallType: String = (d["callType"] as? String).orEmpty()
                    activeCall = if (status == "ringing" || status == "accepted") {
                        ActiveCallSession(
                            roomId = rId,
                            callerUid = (d["callerUid"] as? String).orEmpty(),
                            callerName = (d["callerName"] as? String).orEmpty(),
                            calleeUid = (d["calleeUid"] as? String).orEmpty(),
                            callType = if (rawCallType.isNotBlank()) rawCallType else "audio",
                            status = status
                        )
                    } else null
                }
            }

        while (activeRoomId == rId) delay(500L)
        msgReg.remove()
        callReg.remove()
    }

    val decodedAvatarBitmap = remember(currentUserAvatarBase64) {
        if (currentUserAvatarBase64.isBlank()) null
        else runCatching {
            val cleanB64 = currentUserAvatarBase64.substringAfter("base64,", currentUserAvatarBase64)
            val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    val currentProfileInfo = TelegramProfileInfo(
        uid = currentUserId,
        displayName = currentUserName,
        username = currentUserUsername,
        phoneNumber = "",
        bio = "",
        avatarBase64 = currentUserAvatarBase64,
        avatarColorHex = currentUserAvatarColor,
        isCurrentUser = true,
        lastSeenLabel = "online"
    )

    val totalIncomingCount = remember(roomReceiptMap.value) {
        roomReceiptMap.value.values.sumOf { it.unreadCount }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val activeStudioId: String? = studioRoomId
        val currentRoomId: String? = activeRoomId

        if (activeStudioId != null) {
            val meta = roomMetaMap.value[activeStudioId] ?: RoomSummaryMeta()
            val resolvedTitle = meta.roomTitle.orEmpty().ifBlank { activeStudioId }
            val memberItems = remember(rawStudioRecords.toList(), currentUserId, currentUserName) {
                val grouped = rawStudioRecords.groupBy { it.senderId.ifBlank { currentUserId } }
                val list = grouped.map { (uid, msgs) ->
                    val latestName = msgs.lastOrNull()?.senderName.orEmpty().ifBlank {
                        if (uid == currentUserId) currentUserName else "Participant"
                    }
                    PulseGroupMemberItem(
                        uid = uid,
                        displayName = latestName,
                        handleOrStatus = if (uid == meta.ownerUid) "founder" else "member",
                        role = if (uid == meta.ownerUid || meta.admins.contains(uid)) PulseGroupRole.FOUNDER else PulseGroupRole.MEMBER,
                        isOnline = uid == currentUserId,
                        messagesSent = msgs.size,
                        joinedVia = if (uid == meta.ownerUid) "created" else "circle"
                    )
                }
                if (list.isEmpty()) {
                    listOf(
                        PulseGroupMemberItem(
                            uid = currentUserId,
                            displayName = currentUserName,
                            handleOrStatus = "online",
                            role = PulseGroupRole.FOUNDER,
                            isOnline = true,
                            messagesSent = 0,
                            joinedVia = "owner"
                        )
                    )
                } else list
            }
            val nowTs = System.currentTimeMillis()
            val metrics7 = remember(rawStudioRecords.toList(), nowTs) {
                buildDashboardMetricsFromRecords(rawStudioRecords.toList(), windowDays = 7, nowMillis = nowTs)
            }
            val metrics30 = remember(rawStudioRecords.toList(), nowTs) {
                buildDashboardMetricsFromRecords(rawStudioRecords.toList(), windowDays = 30, nowMillis = nowTs)
            }
            val studioState = PulseGroupInfoState(
                groupId = activeStudioId,
                title = resolvedTitle,
                description = meta.description.orEmpty(),
                photoUrl = meta.peerAvatarBase64.orEmpty(),
                joinCode = "",
                visibility = PulseGroupVisibility.PRIVATE_CIRCLE,
                historyMode = PulseHistoryMode.HIDDEN,
                threadsEnabled = false,
                reactionsModeLabel = "All",
                welcomeMessageEnabled = false,
                allowedPermissionsCount = 14,
                totalPermissionsCount = 15,
                activeInviteLinksCount = 1,
                adminsCount = meta.admins.size.coerceAtLeast(1),
                membersCount = memberItems.size.coerceAtLeast(1),
                linkedHubName = null,
                isMuted = mutedRooms.value.contains(activeStudioId),
                autoDeleteOption = privacySettingsState.autoDeleteOption,
                members = memberItems,
                metrics7d = metrics7,
                metrics30d = metrics30
            )

            PulseGroupStudioScreen(
                group = studioState,
                onBack = { studioRoomId = null },
                onOpenChat = {
                    studioRoomId = null
                    activeRoomId = activeStudioId
                },
                onToggleMute = { mutedNow ->
                    val updated = mutedRooms.value.toMutableSet().apply {
                        if (mutedNow) add(activeStudioId) else remove(activeStudioId)
                    }
                    mutedRooms.value = updated
                    if (currentUserId.isNotBlank()) {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("mutedRooms" to updated.toList()), SetOptions.merge())
                    }
                },
                onAddMembers = { showJoinCodeDialog = true },
                onEditGroup = { showEditStudioDialog = true },
                onCycleAutoDelete = { nextOpt ->
                    privacySettingsState = privacySettingsState.copy(autoDeleteOption = nextOpt)
                    if (currentUserId.isNotBlank()) {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("autoDeleteSeconds" to nextOpt.seconds), SetOptions.merge())
                    }
                },
                onToggleThreads = { enabled ->
                    db.collection("rooms").document(activeStudioId)
                        .set(mapOf("threadsEnabled" to enabled), SetOptions.merge())
                },
                onLeaveGroup = {
                    roomIds.remove(activeStudioId)
                    studioRoomId = null
                    if (activeRoomId == activeStudioId) activeRoomId = null
                    if (currentUserId.isNotBlank()) {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("joinedRooms" to FieldValue.arrayRemove(activeStudioId)), SetOptions.merge())
                    }
                }
            )

            if (showEditStudioDialog) {
                EditGroupStudioDialog(
                    group = studioState,
                    onSave = { newTitle, newDesc, newCode, newVis, newHist ->
                        val updatedMap = roomMetaMap.value.toMutableMap()
                        updatedMap[activeStudioId] = (updatedMap[activeStudioId] ?: RoomSummaryMeta()).copy(
                            roomTitle = newTitle,
                            description = newDesc
                        )
                        roomMetaMap.value = updatedMap
                        db.collection("rooms").document(activeStudioId).set(
                            mapOf(
                                "title" to newTitle,
                                "description" to newDesc,
                                "joinCode" to newCode,
                                "visibility" to newVis.wireValue,
                                "historyMode" to newHist.wireValue,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        )
                        showEditStudioDialog = false
                    },
                    onDismiss = { showEditStudioDialog = false }
                )
            }
        } else if (currentRoomId != null) {
            val meta = roomMetaMap.value[currentRoomId] ?: RoomSummaryMeta()
            val resolvedTitle = if (meta.roomTitle.isNotBlank()) meta.roomTitle else currentRoomId
            val resolvedSubtitle = meta.lastText.orEmpty().ifBlank { "online" }
            val peerUid = extractPeerUidFromDm(currentRoomId, currentUserId)
            val isPeerBlocked = isRoomBlockedForUser(currentRoomId, resolvedTitle, currentUserId, blockedUsers.value)
            val isBlockedByPeer = peerUid.isNotBlank() && isUserBlockedEntry(peerUid, blockedByPeers.value)
            val isRoomMuted = mutedRooms.value.contains(currentRoomId)
            val isRoomPinned = pinnedRooms.value.contains(currentRoomId)

            InternalChatRoomView(
                roomId = currentRoomId,
                roomTitle = resolvedTitle,
                peerSubtitle = resolvedSubtitle,
                peerAvatarBase64 = meta.peerAvatarBase64.orEmpty(),
                currentUserId = currentUserId,
                bubbles = liveBubbles.toList(),
                composerText = draftText,
                replyingTo = replyingToBubble,
                editingBubble = editingBubble,
                isBlocked = isPeerBlocked,
                isBlockedByPeer = isBlockedByPeer,
                isMuted = isRoomMuted,
                isPinned = isRoomPinned,
                onCancelReplyOrEdit = {
                    replyingToBubble = null
                    editingBubble = null
                    draftText = ""
                },
                onBackClick = {
                    replyingToBubble = null
                    editingBubble = null
                    activeRoomId = null
                },
                onOpenStudioClick = { studioRoomId = currentRoomId },
                onAudioCallClick = { startCallInRoom(currentRoomId, "audio") },
                onVideoCallClick = { startCallInRoom(currentRoomId, "video") },
                onToggleBlockUser = {
                    val nextBlock = !isPeerBlocked
                    setBlockStateForTarget(peerUid, resolvedTitle, nextBlock)
                    if (nextBlock) {
                        activeRoomId = null
                    }
                },
                onClearHistory = { alsoForPeer ->
                    val historySnapshot = liveBubbles.toList()
                    val metaSnapshot = meta
                    db.collection("rooms").document(currentRoomId).collection("messages").get()
                        .addOnSuccessListener { snap ->
                            val batch = db.batch()
                            snap.documents.forEach { doc ->
                                batch.delete(doc.reference)
                            }
                            batch.set(
                                db.collection("rooms").document(currentRoomId),
                                mapOf(
                                    "lastMessage" to "",
                                    "lastSenderName" to "",
                                    "lastSenderId" to "",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                            batch.commit().addOnCompleteListener {
                                liveBubbles.clear()
                                val now = System.currentTimeMillis()
                                undoRecord = UndoActionRecord(
                                    id = now,
                                    kind = "history",
                                    roomId = currentRoomId,
                                    roomTitle = resolvedTitle,
                                    label = if (alsoForPeer) "History wiped for $resolvedTitle too" else "History wiped",
                                    expiresAtMillis = now + UNDO_WINDOW_MILLIS,
                                    removedMessages = historySnapshot,
                                    roomMetaSnapshot = metaSnapshot,
                                    sharedWithPeer = alsoForPeer
                                )
                            }
                        }
                },
                onDeleteChat = { alsoForPeer ->
                    val chatMessagesSnapshot = liveBubbles.toList()
                    val chatMetaSnapshot = meta
                    val wasPinnedFlag = isRoomPinned
                    val wasMutedFlag = isRoomMuted
                    if (currentUserId.isNotBlank()) {
                        db.collection("users").document(currentUserId).set(
                            mapOf(
                                "joinedRooms" to FieldValue.arrayRemove(currentRoomId),
                                "pinnedRooms" to FieldValue.arrayRemove(currentRoomId),
                                "mutedRooms" to FieldValue.arrayRemove(currentRoomId)
                            ),
                            SetOptions.merge()
                        )
                    }
                    if (alsoForPeer) {
                        db.collection("rooms").document(currentRoomId).delete()
                    }
                    roomIds.remove(currentRoomId)
                    activeRoomId = null
                    val now = System.currentTimeMillis()
                    undoRecord = UndoActionRecord(
                        id = now,
                        kind = "chat",
                        roomId = currentRoomId,
                        roomTitle = resolvedTitle,
                        label = if (alsoForPeer) "Chat dropped for $resolvedTitle too" else "Chat dropped",
                        expiresAtMillis = now + UNDO_WINDOW_MILLIS,
                        removedMessages = chatMessagesSnapshot,
                        roomMetaSnapshot = chatMetaSnapshot,
                        wasInRoomIds = true,
                        wasPinned = wasPinnedFlag,
                        wasMuted = wasMutedFlag,
                        sharedWithPeer = alsoForPeer
                    )
                },
                onOpenProfileView = {
                    val matched = allUsersList.firstOrNull { it.uid == peerUid }
                    viewingProfile = matched ?: TelegramProfileInfo(
                        uid = peerUid,
                        displayName = resolvedTitle,
                        username = "",
                        phoneNumber = "",
                        bio = "",
                        avatarBase64 = meta.peerAvatarBase64.orEmpty(),
                        avatarColorHex = 0xFF22C55E,
                        isCurrentUser = false,
                        lastSeenLabel = resolvedSubtitle
                    )
                },
                onToggleMute = {
                    val updated = mutedRooms.value.toMutableSet().apply {
                        if (isRoomMuted) remove(currentRoomId) else add(currentRoomId)
                    }
                    mutedRooms.value = updated
                    if (currentUserId.isNotBlank()) {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("mutedRooms" to updated.toList()), SetOptions.merge())
                    }
                },
                onTogglePinChat = {
                    val updated = pinnedRooms.value.toMutableSet().apply {
                        if (isRoomPinned) remove(currentRoomId) else add(currentRoomId)
                    }
                    pinnedRooms.value = updated
                    if (currentUserId.isNotBlank()) {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("pinnedRooms" to updated.toList()), SetOptions.merge())
                    }
                },
                onPickPhotoClick = { photoPickerLauncher.launch("image/*") },
                onPhotoClick = { b64, sender -> fullscreenPhoto = b64 to sender },
                onComposerTextChanged = { draftText = it },
                onSendMessage = { sendOrSaveMessage(it) },
                onToggleReaction = { bubble, emoji -> toggleMessageReaction(bubble, emoji) },
                onSelectReply = { bubble ->
                    editingBubble = null
                    replyingToBubble = bubble
                },
                onCopyText = { txt ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("PulseMessage", txt))
                },
                onSelectForward = { bubble -> forwardingBubble = bubble },
                onTogglePin = { bubble -> toggleMessagePin(bubble) },
                onSelectEdit = { bubble ->
                    replyingToBubble = null
                    editingBubble = bubble
                    draftText = bubble.text
                },
                onDeleteMessage = { bubble, alsoForPeer -> deleteSingleMessage(bubble, alsoForPeer) }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { drawerOpen = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Menu",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = "Pulse",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pulse",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (totalIncomingCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = totalIncomingCount.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        IconButton(onClick = onToggleDarkTheme, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (isDarkTheme) "Light Mode" else "Dark Mode",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "• Online",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(currentUserAvatarColor))
                                .clickable { viewingProfile = currentProfileInfo },
                            contentAlignment = Alignment.Center
                        ) {
                            if (decodedAvatarBitmap != null) {
                                Image(
                                    bitmap = decodedAvatarBitmap,
                                    contentDescription = "Profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = currentUserName.firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search chats, groups, or channels...",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                )

                PhotoStoryBarSection(
                    stories = stories,
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserUsername = currentUserUsername,
                    currentUserAvatarBase64 = currentUserAvatarBase64,
                    onAddStoryClick = { storyPickerLauncher.launch("image/*") },
                    onOpenStory = { story ->
                        viewingStory = story
                        if (story.ownerUid != currentUserId) {
                            markStoryViewedInFirestore(db, story.id, currentUserId, currentUserName)
                        }
                    }
                )

                PulseFrontChatList(
                    roomIds = roomIds,
                    roomMetaMap = roomMetaMap.value,
                    roomReceiptMap = roomReceiptMap.value,
                    currentUserId = currentUserId,
                    blockedUsers = blockedUsers.value,
                    pinnedRooms = pinnedRooms.value,
                    mutedRooms = mutedRooms.value,
                    searchQuery = searchQuery,
                    onOpenRoom = { activeRoomId = it },
                    modifier = Modifier.weight(1f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = {}, modifier = Modifier.weight(1f)) {
                        Text("Chat", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = { showCreateRoomDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("+ Room", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = { showJoinCodeDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("Join Code", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        undoRecord?.let { activeUndo ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 64.dp)
            ) {
                UndoBannerCard(
                    undoRecord = activeUndo,
                    remainingSeconds = undoRemainingSeconds,
                    onUndoClick = { applyUndoAction(activeUndo) },
                    onDismissClick = { undoRecord = null }
                )
            }
        }

        if (drawerOpen && activeRoomId == null && studioRoomId == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { drawerOpen = false }
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .fillMaxHeight()
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(Color(currentUserAvatarColor))
                                    .clickable {
                                        drawerOpen = false
                                        viewingProfile = currentProfileInfo
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (decodedAvatarBitmap != null) {
                                    Image(
                                        bitmap = decodedAvatarBitmap,
                                        contentDescription = "Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = currentUserName.firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (currentUserEmail.isNotBlank()) {
                                Text(
                                    text = currentUserEmail,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val handleLabel = if (currentUserUsername.isNotBlank()) {
                                "$currentUserName • $currentUserUsername"
                            } else {
                                currentUserName
                            }
                            Text(
                                text = handleLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Email Verified • Coins: 100",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 12.dp)
                                .clickable {
                                    drawerOpen = false
                                    showCreateRoomDialog = true
                                }
                        ) {
                            Text(
                                text = "Channels & Groups",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    drawerOpen = false
                                    val targetStudio = roomIds.firstOrNull { !it.startsWith("dm_") }
                                        ?: GENERAL_PULSE_ROOM_ID
                                    if (!roomIds.contains(targetStudio)) roomIds.add(targetStudio)
                                    studioRoomId = targetStudio
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Analytics,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Group Studio Dashboard", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    drawerOpen = false
                                    val saverId = if (currentUserId.isNotBlank()) {
                                        fileSaverRoomIdForUser(currentUserId)
                                    } else {
                                        "saved_local"
                                    }
                                    if (!roomIds.contains(saverId)) roomIds.add(0, saverId)
                                    activeRoomId = saverId
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("File Saver", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    drawerOpen = false
                                    viewingProfile = currentProfileInfo
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Profile", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    drawerOpen = false
                                    showSearchUsersDialog = true
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Search & Contacts", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    drawerOpen = false
                                    showSecuritySheetDialog = true
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("2FA, Sessions & Privacy", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    drawerOpen = false
                                    showBlockedDialog = true
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Blocked Users", style = MaterialTheme.typography.titleMedium)
                        }

                        Spacer(modifier = Modifier.weight(1f))
                        HorizontalDivider()
                        TextButton(
                            onClick = { showSignOutConfirmDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Text(
                                    text = "Sign Out",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showSignOutConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showSignOutConfirmDialog = false },
                title = { Text("Sign out of Pulse?") },
                text = {
                    val accountSummary = currentUserEmail.ifBlank { currentUserName }
                    Text("Are you sure you want to sign out of $accountSummary?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showSignOutConfirmDialog = false
                            drawerOpen = false
                            activeRoomId = null
                            studioRoomId = null
                            liveBubbles.clear()
                            undoRecord = null
                            passcodeLocked = false
                            onSignOut()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Sign Out")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSignOutConfirmDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showSecuritySheetDialog) {
            PulseSettingsPrivacyDialog(
                db = db,
                auth = auth,
                currentUid = currentUserId,
                initialSettings = privacySettingsState.copy(
                    twoFactorEnabled = twoFactorEnabled,
                    twoFactorCode = twoFactorCode
                ),
                onSettingsUpdated = { updated ->
                    privacySettingsState = updated
                    twoFactorEnabled = updated.twoFactorEnabled
                    twoFactorCode = updated.twoFactorCode
                    if (!updated.passcodeEnabled) {
                        passcodeLocked = false
                        backgroundedAtMillis = 0L
                    }
                },
                onOpenBlockedUsers = {
                    showSecuritySheetDialog = false
                    showBlockedDialog = true
                },
                onAccountDeleted = {
                    showSecuritySheetDialog = false
                    activeRoomId = null
                    studioRoomId = null
                    liveBubbles.clear()
                    undoRecord = null
                    passcodeLocked = false
                    onSignOut()
                },
                onDismiss = { showSecuritySheetDialog = false }
            )
        }

        if (showCreateRoomDialog) {
            CreateRoomOrChannelDialog(
                onCreate = { title, kind, desc, rules ->
                    createRoomInFirestore(db, context, title, kind, desc, rules, currentUserId) { createdId, _ ->
                        if (!roomIds.contains(createdId)) roomIds.add(createdId)
                        activeRoomId = createdId
                    }
                },
                onDismiss = { showCreateRoomDialog = false }
            )
        }
        if (showJoinCodeDialog) {
            JoinRoomByCodeDialog(
                onJoinCode = { code ->
                    joinRoomByCodeInFirestore(db, context, code, currentUserId) { joinedId, _ ->
                        if (!roomIds.contains(joinedId)) roomIds.add(joinedId)
                        activeRoomId = joinedId
                    }
                },
                onDismiss = { showJoinCodeDialog = false }
            )
        }
        if (showDirectChatDialog) {
            DirectMessageByUsernameDialog(
                onStartChat = { rawHandle ->
                    val cleanKey: String = normalizeUserKey(rawHandle)
                    val target = allUsersList.firstOrNull { normalizeUserKey(it.username) == cleanKey }
                    if (target != null) openDirectChatWithUser(target)
                },
                onDismiss = { showDirectChatDialog = false }
            )
        }
        if (showSearchUsersDialog) {
            val filteredUsers = remember(allUsersList, userSearchQuery, blockedUsers.value, blockedByPeers.value) {
                val q: String = userSearchQuery.trim().lowercase()
                val base = allUsersList.filter { u ->
                    !isUserBlockedEntry(u.uid, blockedByPeers.value)
                }.map { u ->
                    if (isUserBlockedEntry(u.uid, blockedByPeers.value)) {
                        u.copy(avatarBase64 = "", bio = "Unavailable", lastSeenLabel = "Blocked by ${u.displayName}")
                    } else u
                }
                if (q.isBlank()) base
                else base.filter { it.displayName.lowercase().contains(q) || it.username.lowercase().contains(q) }
            }
            SearchUsersDialog(
                query = userSearchQuery,
                onQueryChange = { userSearchQuery = it },
                candidates = filteredUsers,
                onSelectUser = { user -> showSearchUsersDialog = false; viewingProfile = user },
                onDismiss = { showSearchUsersDialog = false }
            )
        }
        if (showAddStoryDialog && pendingStoryUri != null) {
            AlertDialog(
                onDismissRequest = { showAddStoryDialog = false; pendingStoryUri = null },
                title = { Text("New 24h Story") },
                text = {
                    OutlinedTextField(
                        value = storyCaptionInput,
                        onValueChange = { storyCaptionInput = it.take(180) },
                        label = { Text("Caption (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        val uri: Uri = pendingStoryUri ?: return@Button
                        publishPhotoStoryToFirestore(db, context, uri, storyCaptionInput, currentUserId, currentUserName, currentUserUsername, currentUserAvatarBase64) { _, _ -> }
                        showAddStoryDialog = false; pendingStoryUri = null
                    }) { Text("Post") }
                },
                dismissButton = { TextButton(onClick = { showAddStoryDialog = false; pendingStoryUri = null }) { Text("Cancel") } }
            )
        }
        viewingStory?.let { story ->
            StoryViewerDialog(
                story = story,
                isMine = story.ownerUid == currentUserId,
                onEditStory = { viewingStory = null },
                onDeleteStory = { id -> deleteExpiredOrOwnStoryInFirestore(db, id); viewingStory = null },
                onDismiss = { viewingStory = null }
            )
        }
        activeCall?.let { call ->
            ActiveCallOverlayDialog(
                call = call,
                currentUserId = currentUserId,
                peerAvatarBase64 = "",
                onAcceptCall = { updateCallStatusInFirestore(db, call.roomId, "accepted") },
                onRejectOrEndCall = { updateCallStatusInFirestore(db, call.roomId, "ended"); activeCall = null }
            )
        }
        fullscreenPhoto?.let { (b64, sender) ->
            ChatPhotoFullscreenDialog(photoBase64 = b64, senderName = sender, onDismiss = { fullscreenPhoto = null })
        }
        viewingProfile?.let { prof ->
            val resolvedIsCurrentUser = prof.isCurrentUser || (prof.uid.isNotBlank() && prof.uid == currentUserId)
            val normalizedProfile = prof.copy(isCurrentUser = resolvedIsCurrentUser)
            val isBl: Boolean = isUserBlockedEntry(prof.uid, blockedUsers.value) || isUserBlockedEntry(prof.username, blockedUsers.value)
            val peerBlockedMe = isUserBlockedEntry(prof.uid, blockedByPeers.value)

            var peerLoadedPhotos by remember(prof.uid, resolvedIsCurrentUser) {
                mutableStateOf(
                    if (resolvedIsCurrentUser) {
                        currentUserAvatarPhotos
                    } else {
                        listOfNotNull(prof.avatarBase64.trim().takeIf { it.isNotEmpty() })
                    }
                )
            }

            LaunchedEffect(prof.uid, resolvedIsCurrentUser) {
                if (!resolvedIsCurrentUser && prof.uid.isNotBlank()) {
                    db.collection("users").document(prof.uid).get().addOnSuccessListener { snap ->
                        if (snap != null && snap.exists()) {
                            val d = snap.data.orEmpty()
                            val primaryB64 = (d["avatarBase64"] as? String).orEmpty().ifBlank { prof.avatarBase64 }
                            peerLoadedPhotos = buildUserProfilePhotosList(d, primaryB64)
                        }
                    }
                }
            }

            val profileGallery = if (resolvedIsCurrentUser) {
                currentUserAvatarPhotos.ifEmpty {
                    listOfNotNull(prof.avatarBase64.trim().takeIf { it.isNotEmpty() })
                }
            } else {
                peerLoadedPhotos
            }
            val userStoriesForProfile = stories.filter { it.ownerUid == prof.uid }

            TelegramUserProfileDialog(
                profile = normalizedProfile,
                profilePhotos = profileGallery,
                userStories = userStoriesForProfile,
                isBlocked = isBl,
                isBlockedByPeer = peerBlockedMe,
                onToggleBlock = {
                    setBlockStateForTarget(prof.uid, prof.displayName.ifBlank { prof.username }, !isBl)
                },
                onSendMessageClick = { openDirectChatWithUser(prof) },
                onEditClick = {
                    viewingProfile = null
                    showEditProfileDialog = true
                },
                onAddProfilePhotoBase64 = { newB64 ->
                    if (resolvedIsCurrentUser) {
                        syncCurrentUserPhotos(currentUserAvatarPhotos + newB64)
                    }
                },
                onSelectMainPhotoIndex = { idx ->
                    if (resolvedIsCurrentUser && idx in currentUserAvatarPhotos.indices) {
                        val chosen = currentUserAvatarPhotos[idx]
                        val reordered = buildList {
                            add(chosen)
                            currentUserAvatarPhotos.forEachIndexed { i, item ->
                                if (i != idx) add(item)
                            }
                        }
                        syncCurrentUserPhotos(reordered)
                    }
                },
                onDeletePhotoIndex = { idx ->
                    if (resolvedIsCurrentUser && idx in currentUserAvatarPhotos.indices) {
                        syncCurrentUserPhotos(currentUserAvatarPhotos.filterIndexed { i, _ -> i != idx })
                    }
                },
                onOpenStory = { story ->
                    viewingProfile = null
                    viewingStory = story
                    if (story.ownerUid != currentUserId) {
                        markStoryViewedInFirestore(db, story.id, currentUserId, currentUserName)
                    }
                },
                onDismiss = { viewingProfile = null }
            )
        }
        if (showEditProfileDialog) {
            EditTelegramProfileDialog(
                initialProfile = TelegramProfileInfo(
                    uid = currentUserId,
                    displayName = currentUserName,
                    username = currentUserUsername,
                    phoneNumber = "",
                    bio = "",
                    avatarBase64 = currentUserAvatarBase64,
                    avatarColorHex = currentUserAvatarColor,
                    isCurrentUser = true
                ),
                initialPhotos = currentUserAvatarPhotos,
                currentUid = currentUserId,
                onSave = { name, uname, phone, bio, color, avatarB64, photosList ->
                    val capped = photosList.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_PROFILE_PHOTOS)
                    val mainPhoto = capped.firstOrNull().orEmpty().ifBlank { avatarB64.orEmpty() }
                    currentUserAvatarPhotos = capped
                    currentUserAvatarBase64 = mainPhoto
                    saveUserProfileToFirestore(
                        db = db,
                        uid = currentUserId,
                        displayName = name,
                        username = uname,
                        phoneNumber = phone,
                        bio = bio,
                        avatarColorHex = color,
                        avatarBase64 = mainPhoto,
                        previousUsername = currentUserUsername,
                        onResult = { _, _ -> }
                    )
                    if (currentUserId.isNotBlank()) {
                        db.collection("users").document(currentUserId).set(
                            mapOf(
                                "avatarBase64" to mainPhoto,
                                "avatarPhotos" to capped,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        )
                    }
                    showEditProfileDialog = false
                },
                onDismiss = { showEditProfileDialog = false }
            )
        }
        if (showBlockedDialog) {
            PulseBlockedUsersDialog(
                blockedEntries = blockedUsers.value.toList(),
                knownUsers = allUsersList,
                onUnblockEntries = { entriesToRemove, resolvedUid ->
                    val updated = blockedUsers.value.toMutableSet().apply {
                        removeAll(entriesToRemove.toSet())
                    }
                    blockedUsers.value = updated
                    val uidToRestore = resolvedUid.ifBlank {
                        allUsersList.firstOrNull { u ->
                            entriesToRemove.any { e ->
                                u.uid.equals(e, ignoreCase = true) ||
                                    u.username.equals(e, ignoreCase = true) ||
                                    u.displayName.equals(e, ignoreCase = true)
                            }
                        }?.uid.orEmpty()
                    }
                    if (uidToRestore.isNotBlank()) {
                        setBlockStateForTarget(uidToRestore, "", false)
                    } else if (currentUserId.isNotBlank()) {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("blockedUsers" to updated.toList()), SetOptions.merge())
                    }
                },
                onDismiss = { showBlockedDialog = false }
            )
        }
        infoRoomId?.let { rId ->
            val meta = roomMetaMap.value[rId] ?: RoomSummaryMeta()
            RoomGroupInfoDialog(
                roomId = rId,
                meta = meta,
                currentUid = currentUserId,
                onSaveRoomInfo = { newTitle, newDesc, newRules ->
                    db.collection("rooms").document(rId).set(
                        mapOf("title" to newTitle, "description" to newDesc, "rulesText" to newRules, "updatedAt" to FieldValue.serverTimestamp()),
                        SetOptions.merge()
                    )
                },
                onLeaveOrDeleteRoom = {
                    roomIds.remove(rId)
                    if (currentUserId.isNotBlank()) db.collection("users").document(currentUserId).set(mapOf("joinedRooms" to FieldValue.arrayRemove(rId)), SetOptions.merge())
                    infoRoomId = null
                    if (activeRoomId == rId) activeRoomId = null
                },
                onDismiss = { infoRoomId = null }
            )
        }
        forwardingBubble?.let { msgToForward ->
            val selectableRooms = roomIds.distinct().map { id ->
                val title = roomMetaMap.value[id]?.roomTitle.orEmpty().ifBlank { id }
                id to title
            }
            ForwardRoomPickerDialog(
                rooms = selectableRooms,
                onSelectTargetRoom = { targetId ->
                    forwardMessageToRoom(msgToForward, targetId)
                    forwardingBubble = null
                },
                onDismiss = { forwardingBubble = null }
            )
        }

        if (passcodeLocked && privacySettingsState.passcodeEnabled && privacySettingsState.passcodeValue.isNotBlank()) {
            FullScreenPasscodeLockOverlay(
                expectedPasscode = privacySettingsState.passcodeValue,
                onUnlocked = {
                    passcodeLocked = false
                    backgroundedAtMillis = 0L
                },
                onSignOut = {
                    passcodeLocked = false
                    backgroundedAtMillis = 0L
                    activeRoomId = null
                    studioRoomId = null
                    liveBubbles.clear()
                    undoRecord = null
                    onSignOut()
                }
            )
        }
    }
}
