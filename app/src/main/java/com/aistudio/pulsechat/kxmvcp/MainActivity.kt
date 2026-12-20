package com.aistudio.pulsechat.kxmvcp

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.util.Patterns
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object AuthPasswordValidator {
    fun validate(password: String): String? {
        if (password.length < 8) {
            return "Password must be at least 8 characters."
        }
        if (!password.any { it.isUpperCase() }) {
            return "Password must include at least one uppercase letter (A-Z)."
        }
        if (!password.any { it.isLowerCase() }) {
            return "Password must include at least one lowercase letter (a-z)."
        }
        if (!password.any { it.isDigit() }) {
            return "Password must include at least one number (0-9)."
        }
        if (!password.any { !it.isLetterOrDigit() }) {
            return "Password must include at least one special character (e.g. @, #, !, $)."
        }
        return null
    }
}

class EmailAuthManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    fun currentUser(): FirebaseUser? = auth.currentUser

    fun isCurrentUserVerified(): Boolean = auth.currentUser?.isEmailVerified == true

    fun signUpWithEmail(
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "Please enter a valid email address.")
            return
        }
        val passwordError = AuthPasswordValidator.validate(password)
        if (passwordError != null) {
            onResult(false, passwordError)
            return
        }

        auth.createUserWithEmailAndPassword(cleanEmail, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = task.result?.user
                    user?.sendEmailVerification()?.addOnCompleteListener { verifyTask ->
                        auth.signOut()
                        if (verifyTask.isSuccessful) {
                            onResult(
                                true,
                                "Account created! Verification link sent to $cleanEmail. Please verify your email, then Sign In."
                            )
                        } else {
                            onResult(
                                true,
                                "Account created! Please check $cleanEmail and verify before signing in."
                            )
                        }
                    } ?: run {
                        auth.signOut()
                        onResult(true, "Account created! Please verify your email before signing in.")
                    }
                } else {
                    onResult(false, task.exception?.localizedMessage ?: "Sign up failed.")
                }
            }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        onResult: (Boolean, String, Boolean) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "Please enter a valid email address.", false)
            return
        }
        if (password.isBlank()) {
            onResult(false, "Please enter your password.", false)
            return
        }

        auth.signInWithEmailAndPassword(cleanEmail, password)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    onResult(false, task.exception?.localizedMessage ?: "Invalid email or password.", false)
                    return@addOnCompleteListener
                }
                val user = auth.currentUser
                if (user == null) {
                    onResult(false, "Authentication session error.", false)
                    return@addOnCompleteListener
                }
                user.reload().addOnCompleteListener { reloadTask ->
                    if (!reloadTask.isSuccessful) {
                        onResult(
                            false,
                            reloadTask.exception?.localizedMessage ?: "Could not check email verification status.",
                            false
                        )
                        return@addOnCompleteListener
                    }
                    if (user.isEmailVerified) {
                        onResult(true, "Email verified. Signed in successfully.", false)
                    } else {
                        auth.signOut()
                        onResult(
                            false,
                            "Email not verified yet. Open your inbox/spam for $cleanEmail, tap the verification link, then Sign In again.",
                            true
                        )
                    }
                }
            }
    }

    fun resendVerificationEmail(
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val activeUser = auth.currentUser
        if (activeUser != null) {
            activeUser.reload().addOnCompleteListener {
                if (activeUser.isEmailVerified) {
                    onResult(true, "Your email is already verified! Tap Sign In now.")
                } else {
                    activeUser.sendEmailVerification().addOnCompleteListener { sendTask ->
                        if (sendTask.isSuccessful) {
                            onResult(true, "Verification email resent to ${activeUser.email ?: email.trim()}.")
                        } else {
                            onResult(false, sendTask.exception?.localizedMessage ?: "Failed to resend verification email.")
                        }
                    }
                }
            }
            return
        }

        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() || password.isBlank()) {
            onResult(false, "Enter your email and password first to resend verification.")
            return
        }
        auth.signInWithEmailAndPassword(cleanEmail, password).addOnCompleteListener { signTask ->
            if (!signTask.isSuccessful || auth.currentUser == null) {
                onResult(false, signTask.exception?.localizedMessage ?: "Could not verify credentials.")
                return@addOnCompleteListener
            }
            val u = auth.currentUser!!
            u.reload().addOnCompleteListener {
                if (u.isEmailVerified) {
                    onResult(true, "Your email is already verified! Tap Sign In now.")
                } else {
                    u.sendEmailVerification().addOnCompleteListener { sendTask ->
                        auth.signOut()
                        if (sendTask.isSuccessful) {
                            onResult(true, "Verification email resent to $cleanEmail.")
                        } else {
                            onResult(false, sendTask.exception?.localizedMessage ?: "Failed to resend verification email.")
                        }
                    }
                }
            }
        }
    }

    fun sendPasswordReset(
        email: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(false, "Please enter a valid email address.")
            return
        }
        auth.sendPasswordResetEmail(cleanEmail)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, "Password reset link sent to your email.")
                } else {
                    onResult(false, task.exception?.localizedMessage ?: "Failed to send reset link.")
                }
            }
    }

    fun reauthenticateCurrentUser(
        currentPassword: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val user = auth.currentUser
        val currentEmail = user?.email?.trim().orEmpty()
        if (user == null || currentEmail.isBlank()) {
            onResult(false, "No signed-in account found.")
            return
        }
        if (currentPassword.isBlank()) {
            onResult(false, "Please enter your current password to verify account security.")
            return
        }
        val credential = EmailAuthProvider.getCredential(currentEmail, currentPassword)
        user.reauthenticate(credential).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                onResult(true, "Current password verified.")
            } else {
                onResult(false, task.exception?.localizedMessage ?: "Current password is incorrect.")
            }
        }
    }

    fun updateUserPasswordSecurely(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val passError = AuthPasswordValidator.validate(newPassword)
        if (passError != null) {
            onResult(false, passError)
            return
        }
        if (newPassword != confirmPassword) {
            onResult(false, "New password and confirmation do not match.")
            return
        }
        if (newPassword == currentPassword) {
            onResult(false, "New password must be different from your current password.")
            return
        }
        reauthenticateCurrentUser(currentPassword) { ok, authMsg ->
            if (!ok) {
                onResult(false, authMsg)
                return@reauthenticateCurrentUser
            }
            val user = auth.currentUser ?: run {
                onResult(false, "Session expired. Please sign in again.")
                return@reauthenticateCurrentUser
            }
            user.updatePassword(newPassword).addOnCompleteListener { updateTask ->
                if (updateTask.isSuccessful) {
                    onResult(true, "Password updated securely!")
                } else {
                    onResult(false, updateTask.exception?.localizedMessage ?: "Failed to update password.")
                }
            }
        }
    }

    fun updateUserEmailSecurely(
        db: FirebaseFirestore,
        currentPassword: String,
        newEmailRaw: String,
        onResult: (Boolean, String, String) -> Unit
    ) {
        val cleanNewEmail = newEmailRaw.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanNewEmail).matches()) {
            onResult(false, "Please enter a valid new email address.", "")
            return
        }
        val user = auth.currentUser
        if (user == null) {
            onResult(false, "No signed-in account found.", "")
            return
        }
        if (cleanNewEmail.equals(user.email?.trim(), ignoreCase = true)) {
            onResult(false, "This is already your current email address.", "")
            return
        }
        reauthenticateCurrentUser(currentPassword) { ok, authMsg ->
            if (!ok) {
                onResult(false, authMsg, "")
                return@reauthenticateCurrentUser
            }
            val activeUser = auth.currentUser ?: run {
                onResult(false, "Session expired. Please sign in again.", "")
                return@reauthenticateCurrentUser
            }
            activeUser.verifyBeforeUpdateEmail(cleanNewEmail).addOnCompleteListener { verifyUpdateTask ->
                if (verifyUpdateTask.isSuccessful) {
                    db.collection("users").document(activeUser.uid)
                        .set(
                            mapOf(
                                "pendingEmail" to cleanNewEmail,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        )
                    onResult(
                        true,
                        "Verification link sent to $cleanNewEmail. Tap the link in your new inbox to complete the email change; your account data remains safe.",
                        cleanNewEmail
                    )
                } else {
                    onResult(
                        false,
                        verifyUpdateTask.exception?.localizedMessage ?: "Failed to send email update verification.",
                        ""
                    )
                }
            }
        }
    }
}

private val PulseChatDarkColors = darkColorScheme(
    primary = Color(0xFF22C55E),
    onPrimary = Color(0xFF052E16),
    background = Color(0xFF071015),
    onBackground = Color(0xFFE5EEF5),
    surface = Color(0xFF0E1A21),
    onSurface = Color(0xFFE5EEF5),
    surfaceVariant = Color(0xFF16252F),
    onSurfaceVariant = Color(0xFF9FB2C0),
    outline = Color(0xFF2A3E4C)
)

private val PulseChatLightColors = lightColorScheme(
    primary = Color(0xFF16A34A),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F7F9),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

private val AvatarPalette = listOf(
    0xFF22C55E,
    0xFF3B82F6,
    0xFFF59E0B,
    0xFFEC4899,
    0xFF8B5CF6
)

private const val GENERAL_PULSE_ROOM_ID = "general_pulse"
private const val GENERAL_PULSE_CODE = "PULSE1"
private const val GENERAL_PULSE_OWNER_ADMIN_UID = "7sJM2eMy3TN8MJPUsGNVjihix9n2"
private const val GENERAL_PULSE_WELCOME =
    "Welcome to PulseChat! Real-time cloud sync, Pulse Gifts, and low-data messaging are ready."
private const val PULSE_NOTIFICATION_CHANNEL_ID = "pulsechat_messages_channel"
private const val TWENTY_FOUR_HOURS_MS = 24L * 3600L * 1000L

private fun fileSaverRoomIdForUser(uid: String): String {
    val clean = uid.trim()
    return if (clean.isNotBlank() && clean != "user_local") "saved_$clean" else "saved_local"
}

private fun isFileSaverRoomId(roomId: String): Boolean {
    return roomId.trim().startsWith("saved_")
}

private data class PhotoStoryItem(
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

private data class ActiveCallSession(
    val roomId: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val calleeUid: String = "",
    val callType: String = "audio",
    val status: String = "idle",
    val startedAtMillis: Long = 0L
)

private object PulseRtcCallManager {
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

private fun uriToCompressedBase64(
    context: Context,
    uri: android.net.Uri,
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

private fun base64ToBitmap(raw: String?): Bitmap? {
    if (raw.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(raw, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

private fun normalizeUserKey(raw: String): String {
    return raw.trim()
        .removePrefix("@")
        .lowercase()
        .replace(Regex("[^a-z0-9_+]+"), "_")
        .trim('_')
}

private fun isUserInBlockedSet(rawIdOrUsername: String?, blockedSet: Collection<String>): Boolean {
    val norm = normalizeUserKey(rawIdOrUsername.orEmpty())
    if (norm.isBlank() || blockedSet.isEmpty()) return false
    return blockedSet.contains(norm) ||
        blockedSet.contains("251$norm") ||
        blockedSet.contains(norm.removePrefix("251"))
}

private fun canonicalDirectRoomId(uidA: String, uidB: String): String {
    val pair = listOf(uidA.trim(), uidB.trim())
        .filter { it.isNotBlank() }
        .sorted()
    return if (pair.size == 2) "dm_${pair[0]}_${pair[1]}" else ""
}

private fun isSelfDirectRoom(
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

private fun deduplicateRoomList(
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

@Composable
private fun UserAvatarCircle(
    displayName: String,
    avatarBase64: String,
    colorHex: Long,
    sizeDp: Int,
    modifier: Modifier = Modifier,
    hasActiveStory: Boolean = false
) {
    val bmp = remember(avatarBase64) { base64ToBitmap(avatarBase64) }
    val activeColor = Color(colorHex)
    val initial = displayName
        .trim()
        .removePrefix("@")
        .firstOrNull()
        ?.uppercaseChar()
        ?.toString()
        ?: "U"

    val ringModifier = if (hasActiveStory) {
        modifier.border(2.5.dp, Color(0xFF22C55E), CircleShape)
    } else {
        modifier
    }

    Box(
        modifier = ringModifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(activeColor.copy(alpha = 0.20f)),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                style = if (sizeDp >= 64) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = activeColor
            )
        }
    }
}

@Composable
private fun StoryViewerDialog(
    story: PhotoStoryItem,
    isMine: Boolean,
    onEditStory: (PhotoStoryItem) -> Unit,
    onDeleteStory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val storyBmp = remember(story.storyImageBase64) { base64ToBitmap(story.storyImageBase64) }
    val remainingHours = ((story.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)) / 3_600_000L
    var showViewersSheet by remember { mutableStateOf(false) }

    val otherViewers = remember(story.viewedByUids, story.viewerNamesMap, story.ownerUid) {
        story.viewedByUids
            .filter { it.isNotBlank() && it != story.ownerUid }
            .distinct()
            .map { uid -> story.viewerNamesMap[uid]?.takeIf { it.isNotBlank() } ?: uid }
    }

    if (showViewersSheet) {
        AlertDialog(
            onDismissRequest = { showViewersSheet = false },
            title = { Text("👁 Story Views (${otherViewers.size})") },
            text = {
                if (otherViewers.isEmpty()) {
                    Text(
                        text = "No one else has viewed this 24h story yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        otherViewers.forEach { viewerLabel ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "• $viewerLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showViewersSheet = false }) {
                    Text("Close")
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    UserAvatarCircle(
                        displayName = story.ownerName,
                        avatarBase64 = story.ownerAvatarBase64,
                        colorHex = 0xFF22C55E,
                        sizeDp = 40
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = story.ownerName.ifBlank { "Story" },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "24h Photo Story • ${remainingHours}h left",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                if (isMine) {
                    TextButton(onClick = { onEditStory(story) }) {
                        Text("Edit", color = Color(0xFF4ADE80), fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { onDeleteStory(story.id) }) {
                        Text("Delete", color = Color(0xFFF87171), fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("✕", color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
            }

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (storyBmp != null) {
                    Image(
                        bitmap = storyBmp.asImageBitmap(),
                        contentDescription = story.caption.ifBlank { "24h Story" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 260.dp, max = 520.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
                if (story.caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = story.caption,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (isMine) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .clickable { showViewersSheet = true }
                ) {
                    Text(
                        text = "👁 Seen by ${otherViewers.size} ${if (otherViewers.size == 1) "person" else "people"} • Tap to view list",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveCallOverlayDialog(
    call: ActiveCallSession,
    currentUserId: String,
    peerAvatarBase64: String,
    onAcceptCall: () -> Unit,
    onRejectOrEndCall: () -> Unit
) {
    val context = LocalContext.current
    val isOutgoing = call.callerUid == currentUserId
    val isVideo = call.callType == "video"
    var elapsedSec by remember { mutableIntStateOf(0) }
    var micMuted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }

    LaunchedEffect(call.status, isVideo, speakerOn) {
        if (call.status == "accepted") {
            PulseRtcCallManager.configureCallAudioSession(context, isVideo, speakerOn)
            while (true) {
                delay(1000L)
                elapsedSec += 1
            }
        } else if (call.status == "ringing") {
            PulseRtcCallManager.playCallTone(ToneGenerator.TONE_PROP_BEEP)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            PulseRtcCallManager.releaseCallAudioSession(context)
        }
    }

    val durationFormatted = remember(elapsedSec) {
        val mins = elapsedSec / 60
        val secs = elapsedSec % 60
        String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF071015))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (isVideo) "📹 Video Call" else "📞 Voice Call",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                UserAvatarCircle(
                    displayName = call.callerName.ifBlank { "Caller" },
                    avatarBase64 = peerAvatarBase64,
                    colorHex = 0xFF22C55E,
                    sizeDp = 112
                )
                Text(
                    text = call.callerName.ifBlank { "PulseChat User" },
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when {
                        call.status == "accepted" -> "Connected • $durationFormatted"
                        isOutgoing -> "Calling (Ringing)..."
                        else -> "Incoming ${if (isVideo) "Video" else "Voice"} Call..."
                    },
                    color = Color.White.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodyMedium
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { micMuted = !micMuted }) {
                        Text(
                            text = if (micMuted) "🔇 Unmute" else "🎤 Mic On",
                            color = Color.White
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            speakerOn = !speakerOn
                            PulseRtcCallManager.configureCallAudioSession(context, isVideo, speakerOn)
                        }
                    ) {
                        Text(
                            text = if (speakerOn) "🔊 Speaker" else "🔈 Earpiece",
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (isOutgoing && call.status == "ringing") {
                        Button(
                            onClick = onAcceptCall,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Text("Answer", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    } else if (call.status == "ringing" && !isOutgoing) {
                        Button(
                            onClick = onAcceptCall,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                        ) {
                            Text("Accept", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = {
                            PulseRtcCallManager.releaseCallAudioSession(context)
                            onRejectOrEndCall()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = if (call.status == "ringing" && !isOutgoing) "Decline" else "End Call",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatPhotoFullscreenDialog(
    photoBase64: String,
    senderName: String,
    onDismiss: () -> Unit
) {
    val bmp = remember(photoBase64) { base64ToBitmap(photoBase64) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.97f))
                .clickable { onDismiss() }
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = senderName.ifBlank { "Photo" },
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) {
                    Text("✕ Close", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Full screen photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 640.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = false) {}
                )
            }
        }
    }
}

@Composable
private fun ProfilePhotoFullscreenDialog(
    displayName: String,
    username: String,
    avatarBase64: String,
    colorHex: Long,
    onDismiss: () -> Unit
) {
    val bmp = remember(avatarBase64) { base64ToBitmap(avatarBase64) }
    val activeColor = Color(colorHex)
    val initial = displayName
        .trim()
        .removePrefix("@")
        .firstOrNull()
        ?.uppercaseChar()
        ?.toString()
        ?: "U"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .clickable { onDismiss() }
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "Profile Photo" },
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (username.isNotBlank()) {
                        Text(
                            text = if (username.startsWith("@")) username else "@$username",
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("✕ Close", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }

            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 520.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = false) {}
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(CircleShape)
                        .background(activeColor.copy(alpha = 0.25f))
                        .border(2.dp, activeColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        color = activeColor,
                        fontSize = 84.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun isAppOwner(uid: String?): Boolean {
    val cleanUid = uid?.trim().orEmpty()
    return cleanUid.isNotBlank() && cleanUid == GENERAL_PULSE_OWNER_ADMIN_UID
}

private fun normalizeUsernameForLookup(raw: String): String {
    return raw.trim()
        .removePrefix("@")
        .lowercase()
        .replace(Regex("[^a-z0-9_.]"), "")
}

private fun formatActualUsernameOrEmpty(rawUsername: String?): String {
    val clean = normalizeUsernameForLookup(rawUsername.orEmpty())
    if (clean.isBlank()) return ""
    if (clean.length > 24 && !clean.contains("_")) return ""
    return "@$clean"
}

private fun resolveUserByUsernameOnly(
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

private fun openDirectOrSecretChatByUsername(
    db: FirebaseFirestore,
    currentUserId: String,
    rawUsername: String,
    isSecret: Boolean,
    fallbackUid: String? = null,
    fallbackDisplayName: String? = null,
    onRoomReady: (roomId: String, title: String, isSecretRoom: Boolean) -> Unit,
    onError: (String) -> Unit
) {
    if (currentUserId.isBlank() || currentUserId == "user_local") {
        onError("Please sign in first.")
        return
    }
    resolveUserByUsernameOnly(
        db = db,
        rawUsername = rawUsername,
        fallbackUid = fallbackUid,
        fallbackDisplayName = fallbackDisplayName,
        onFound = { targetUid, displayName, cleanUsername ->
            if (targetUid == currentUserId) {
                onError("Your own account is shown in your profile and File Saver.")
                return@resolveUserByUsernameOnly
            }
            val roomId = canonicalDirectRoomId(currentUserId, targetUid)
            if (roomId.isBlank()) {
                onError("Invalid user ID for 1-to-1 chat.")
                return@resolveUserByUsernameOnly
            }
            val pair = listOf(currentUserId.trim(), targetUid.trim()).sorted()
            val roomTitle = displayName.ifBlank { if (cleanUsername.isNotBlank()) cleanUsername else "Chat" }
            val roomRef = db.collection("rooms").document(roomId)

            roomRef.get().addOnSuccessListener { existing ->
                val exactPairMembers = listOf(pair[0], pair[1])
                if (existing.exists()) {
                    roomRef.set(
                        mapOf(
                            "type" to "direct",
                            "isDirectOneToOne" to true,
                            "isPrivate" to true,
                            "isSecret" to false,
                            "members" to exactPairMembers,
                            "participants" to exactPairMembers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                    onRoomReady(roomId, roomTitle, false)
                } else {
                    val data = mapOf<String, Any>(
                        "roomId" to roomId,
                        "name" to roomTitle,
                        "type" to "direct",
                        "isDirectOneToOne" to true,
                        "isPrivate" to true,
                        "isSecret" to false,
                        "members" to exactPairMembers,
                        "participants" to exactPairMembers,
                        "createdBy" to currentUserId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    roomRef.set(data, SetOptions.merge())
                        .addOnSuccessListener {
                            onRoomReady(roomId, roomTitle, false)
                        }
                        .addOnFailureListener { e ->
                            onError(e.localizedMessage ?: "Failed to create 1-to-1 chat.")
                        }
                }
            }.addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Unable to open 1-to-1 chat.")
            }
        },
        onNotFound = onError
    )
}

private val DEFAULT_GROUP_RULES = listOf(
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

private fun defaultRulesText(): String = DEFAULT_GROUP_RULES.joinToString("\n")

private enum class GroupRole(val label: String, val rank: Int) {
    OWNER("Owner", 4),
    ADMIN("Admin", 3),
    MODERATOR("Moderator", 2),
    MEMBER("Member", 1)
}

private enum class ChatRoomKind(val wireValue: String, val label: String, val badgeSymbol: String) {
    GROUP("group", "Group", "👥"),
    CHANNEL("channel", "Channel", "📢");

    companion object {
        fun fromWire(raw: String?): ChatRoomKind {
            return if (raw?.trim()?.lowercase() == "channel") CHANNEL else GROUP
        }
    }
}

private enum class PhoneVisibilityMode(val wireValue: String, val label: String) {
    EVERYBODY("everybody", "Everybody"),
    MY_CONTACTS("my_contacts", "My Contacts"),
    NOBODY("nobody", "Nobody");

    companion object {
        fun fromWire(raw: String?): PhoneVisibilityMode {
            return entries.firstOrNull { it.wireValue == raw?.trim()?.lowercase() } ?: EVERYBODY
        }
    }
}

private enum class PhoneFindabilityMode(val wireValue: String, val label: String) {
    EVERYBODY("everybody", "Everybody"),
    MY_CONTACTS("my_contacts", "My Contacts");

    companion object {
        fun fromWire(raw: String?): PhoneFindabilityMode {
            return entries.firstOrNull { it.wireValue == raw?.trim()?.lowercase() } ?: EVERYBODY
        }
    }
}

private data class TelegramProfileInfo(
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

private data class RoomSummaryMeta(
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

private data class InAppNotificationBanner(
    val id: String,
    val roomId: String,
    val title: String,
    val body: String
)

private fun ensurePulseNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(PULSE_NOTIFICATION_CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                PULSE_NOTIFICATION_CHANNEL_ID,
                "PulseChat Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for new chats, groups, and channels"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }
}

private fun postSystemMessageNotification(
    context: Context,
    roomId: String,
    senderOrTitle: String,
    messageText: String,
    notifIdSeed: Int
) {
    ensurePulseNotificationChannel(context)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
    }
    val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("target_room_id", roomId)
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        notifIdSeed,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val builder = NotificationCompat.Builder(context, PULSE_NOTIFICATION_CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_dialog_email)
        .setContentTitle(senderOrTitle.ifBlank { "PulseChat" })
        .setContentText(messageText.ifBlank { "New message" })
        .setStyle(NotificationCompat.BigTextStyle().bigText(messageText))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)

    try {
        NotificationManagerCompat.from(context).notify(notifIdSeed, builder.build())
    } catch (_: SecurityException) {
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        ensurePulseNotificationChannel(this)
        val initialIntentRoom = intent?.getStringExtra("target_room_id").orEmpty()
        val appPrefs = getSharedPreferences("pulsechat_prefs", Context.MODE_PRIVATE)
        setContent {
            var isDarkMode by remember {
                mutableStateOf(appPrefs.getBoolean("dark_mode_enabled", true))
            }
            MaterialTheme(
                colorScheme = if (isDarkMode) PulseChatDarkColors else PulseChatLightColors
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PulseChatMainHost(
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = { enabled ->
                            isDarkMode = enabled
                            appPrefs.edit().putBoolean("dark_mode_enabled", enabled).apply()
                        },
                        initialRoomFromIntent = initialIntentRoom
                    )
                }
            }
        }
    }
}

@Composable
fun EmailAuthGate(
    onAuthenticated: () -> Unit
) {
    val authManager = remember { EmailAuthManager() }

    LaunchedEffect(Unit) {
        val u = authManager.currentUser()
        if (u != null) {
            u.reload().addOnCompleteListener {
                if (u.isEmailVerified) {
                    onAuthenticated()
                }
            }
        }
    }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUpMode by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var showResendButton by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorMessage by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isSignUpMode) "PulseChat - Create Account" else "PulseChat - Sign In",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (isSignUpMode) {
                "We will send a verification link to confirm you own this email."
            } else {
                "Sign in with a verified email address."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                showResendButton = false
            },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password (8+, A-Z, a-z, 0-9, symbol)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                isLoading = true
                statusMessage = null
                isErrorMessage = false
                if (isSignUpMode) {
                    authManager.signUpWithEmail(email, password) { success, msg ->
                        isLoading = false
                        statusMessage = msg
                        isErrorMessage = !success
                        if (success) {
                            isSignUpMode = false
                            showResendButton = true
                        }
                    }
                } else {
                    authManager.signInWithEmail(email, password) { success, msg, needsVerification ->
                        isLoading = false
                        statusMessage = msg
                        isErrorMessage = !success
                        showResendButton = needsVerification
                        if (success) {
                            email = ""
                            password = ""
                            onAuthenticated()
                        }
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (isLoading) "Please wait..."
                else if (isSignUpMode) "Sign Up & Verify Email"
                else "Sign In"
            )
        }

        if (showResendButton) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    isLoading = true
                    statusMessage = null
                    authManager.resendVerificationEmail(email, password) { ok, msg ->
                        isLoading = false
                        statusMessage = msg
                        isErrorMessage = !ok
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Resend Verification Email")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = {
                isSignUpMode = !isSignUpMode
                statusMessage = null
                isErrorMessage = false
                showResendButton = false
            }
        ) {
            Text(
                if (isSignUpMode) "Already have an account? Sign In"
                else "Create a new account"
            )
        }

        TextButton(
            onClick = {
                isLoading = true
                statusMessage = null
                isErrorMessage = false
                authManager.sendPasswordReset(email) { ok, msg ->
                    isLoading = false
                    statusMessage = msg
                    isErrorMessage = !ok
                }
            },
            enabled = !isLoading
        ) {
            Text("Forgot password? (Reset Link)")
        }

        statusMessage?.let { msg ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = msg,
                color = if (isErrorMessage) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun isSecretRoomId(roomId: String): Boolean = false

private fun setSecretScreenCaptureProtection(activity: ComponentActivity?, enabled: Boolean) {
    val window = activity?.window ?: return
    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
}

private fun formatTimestampTime(ts: Timestamp?): String {
    if (ts == null) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(ts.toDate())
}

private fun formatCreatedDate(ts: Timestamp?): String {
    val date = ts?.toDate() ?: Date()
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
}

private fun estimateOnlineCount(totalMembers: Int, lastSeenTs: Timestamp?): Int {
    val safeTotal = maxOf(totalMembers, 1)
    val recentBoost = if (lastSeenTs != null && (System.currentTimeMillis() - lastSeenTs.toDate().time) < 120_000L) 1 else 0
    return minOf(safeTotal, maxOf(1, recentBoost + (safeTotal / 3)))
}

private fun formatLastSeenText(ts: Timestamp?): String {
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

private fun autoDeleteWindowMs(mode: String): Long? {
    return when (mode.uppercase()) {
        "24H" -> 24L * 3600L * 1000L
        "7D" -> 7L * 24L * 3600L * 1000L
        "30D" -> 30L * 24L * 3600L * 1000L
        else -> null
    }
}

private fun extractDmPartnerUid(roomId: String, myUid: String): String? {
    val raw = roomId.trim()
    val stripped = when {
        raw.startsWith("secret_") -> raw.removePrefix("secret_")
        raw.startsWith("dm_") -> raw.removePrefix("dm_")
        else -> return null
    }
    val parts = stripped.split("_")
    return parts.firstOrNull { it.isNotBlank() && it != myUid }
}

private fun formatRoomDisplayLabel(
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

private fun normalizeE164Phone(rawInput: String): String {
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

private fun generateSuggestedUsername(rawName: String, fallbackUid: String = "", randomTag: String? = null): String {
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

private fun ensureUniqueUsernameSuggestion(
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

private fun formatPhoneForDisplay(rawPhone: String): String {
    val trimmed = rawPhone.trim()
    if (trimmed.isBlank()) return ""
    return normalizeE164Phone(trimmed).ifBlank { trimmed }
}

private fun canViewerSeePhone(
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

private fun resolveUserUidByQuery(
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

private fun sendPulseMessage(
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

private fun publishPhotoStory(
    db: FirebaseFirestore,
    ownerUid: String,
    ownerName: String,
    ownerUsername: String,
    ownerAvatarBase64: String,
    storyImageBase64: String,
    caption: String,
    onComplete: (Boolean, String) -> Unit
) {
    if (ownerUid.isBlank() || ownerUid == "user_local") {
        onComplete(false, "Please sign in first.")
        return
    }
    if (storyImageBase64.isBlank()) {
        onComplete(false, "Please select a photo for your 24h story.")
        return
    }
    val nowMs = System.currentTimeMillis()
    val expiresMs = nowMs + TWENTY_FOUR_HOURS_MS
    val payload = mapOf(
        "ownerUid" to ownerUid,
        "ownerName" to ownerName.ifBlank { "PulseChat User" },
        "ownerUsername" to ownerUsername,
        "ownerAvatarBase64" to ownerAvatarBase64,
        "storyImageBase64" to storyImageBase64,
        "caption" to caption.trim(),
        "createdAtMillis" to nowMs,
        "expiresAtMillis" to expiresMs,
        "viewedBy" to listOf(ownerUid),
        "viewerNames" to mapOf(ownerUid to ownerName.ifBlank { "You" }),
        "createdAt" to FieldValue.serverTimestamp()
    )
    db.collection("stories")
        .add(payload)
        .addOnSuccessListener { onComplete(true, "24h Photo Story posted!") }
        .addOnFailureListener { e ->
            onComplete(false, e.localizedMessage ?: "Failed to post story.")
        }
}

private fun updatePhotoStory(
    db: FirebaseFirestore,
    storyId: String,
    storyImageBase64: String,
    caption: String,
    onComplete: (Boolean, String) -> Unit
) {
    if (storyId.isBlank() || storyImageBase64.isBlank()) {
        onComplete(false, "Story photo or ID missing.")
        return
    }
    db.collection("stories").document(storyId)
        .set(
            mapOf(
                "storyImageBase64" to storyImageBase64,
                "caption" to caption.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        .addOnSuccessListener { onComplete(true, "24h Photo Story updated!") }
        .addOnFailureListener { e ->
            onComplete(false, e.localizedMessage ?: "Failed to update story.")
        }
}

private fun recordStoryView(
    db: FirebaseFirestore,
    story: PhotoStoryItem,
    viewerUid: String,
    viewerName: String
) {
    if (story.id.isBlank() || viewerUid.isBlank() || viewerUid == "user_local") return
    val safeName = viewerName.ifBlank { "PulseChat User" }
    db.collection("stories").document(story.id)
        .set(
            mapOf(
                "viewedBy" to FieldValue.arrayUnion(viewerUid),
                "viewerNames" to mapOf(viewerUid to safeName)
            ),
            SetOptions.merge()
        )
}

private fun startRoomCall(
    db: FirebaseFirestore,
    roomId: String,
    callerUid: String,
    callerName: String,
    calleeUid: String,
    callType: String,
    onStarted: (ActiveCallSession) -> Unit = {}
) {
    if (roomId.isBlank() || callerUid.isBlank()) return
    val nowMs = System.currentTimeMillis()
    val session = ActiveCallSession(
        roomId = roomId,
        callerUid = callerUid,
        callerName = callerName.ifBlank { "PulseChat User" },
        calleeUid = calleeUid,
        callType = callType,
        status = "ringing",
        startedAtMillis = nowMs
    )
    onStarted(session)
    db.collection("rooms")
        .document(roomId)
        .collection("calls")
        .document("active_call")
        .set(
            mapOf(
                "roomId" to roomId,
                "callerUid" to callerUid,
                "callerName" to session.callerName,
                "calleeUid" to calleeUid,
                "callType" to callType,
                "status" to "ringing",
                "startedAtMillis" to nowMs,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
}

private fun updateRoomCallStatus(
    db: FirebaseFirestore,
    roomId: String,
    status: String
) {
    if (roomId.isBlank()) return
    db.collection("rooms")
        .document(roomId)
        .collection("calls")
        .document("active_call")
        .set(
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
}

private fun ensureFileSaverRoom(
    db: FirebaseFirestore,
    currentUid: String
) {
    if (currentUid.isBlank() || currentUid == "user_local") return
    val saverId = fileSaverRoomIdForUser(currentUid)
    db.collection("rooms").document(saverId).set(
        mapOf(
            "roomId" to saverId,
            "name" to "File Saver",
            "description" to "Personal storage for saving photos, notes, and messages.",
            "type" to "direct",
            "isFileSaver" to true,
            "isPrivate" to true,
            "ownerUid" to currentUid,
            "members" to listOf(currentUid),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        SetOptions.merge()
    )
}

private fun ensureGeneralPulseRoom(
    db: FirebaseFirestore,
    currentUid: String,
    onReady: () -> Unit = {}
) {
    if (currentUid.isBlank() || currentUid == "user_local") {
        onReady()
        return
    }
    val membersToAdd = listOfNotNull(
        GENERAL_PULSE_OWNER_ADMIN_UID.takeIf { it.isNotBlank() },
        currentUid
    ).distinct()
    val adminsToAdd = listOfNotNull(
        GENERAL_PULSE_OWNER_ADMIN_UID.takeIf { it.isNotBlank() },
        currentUid.takeIf { it == GENERAL_PULSE_OWNER_ADMIN_UID }
    ).distinct()

    val roomRef = db.collection("rooms").document(GENERAL_PULSE_ROOM_ID)
    roomRef.set(
        mapOf(
            "roomId" to GENERAL_PULSE_ROOM_ID,
            "name" to "General Pulse",
            "description" to "Official PulseChat community hub for announcements, updates, and discussions.",
            "rules" to defaultRulesText(),
            "inviteCode" to GENERAL_PULSE_CODE,
            "type" to ChatRoomKind.GROUP.wireValue,
            "ownerUid" to GENERAL_PULSE_OWNER_ADMIN_UID,
            "admins" to FieldValue.arrayUnion(*adminsToAdd.toTypedArray()),
            "isPrivate" to false,
            "members" to FieldValue.arrayUnion(*membersToAdd.toTypedArray()),
            "lastMessage" to GENERAL_PULSE_WELCOME,
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        SetOptions.merge()
    ).addOnSuccessListener {
        val msgCol = roomRef.collection("messages")
        msgCol.limit(1).get().addOnSuccessListener { snap ->
            if (snap.isEmpty) {
                msgCol.add(
                    mapOf(
                        "senderId" to "pulsechat_core",
                        "senderName" to "PulseChat Core",
                        "text" to GENERAL_PULSE_WELCOME,
                        "imageBase64" to "",
                        "seenBy" to emptyList<String>(),
                        "reactions" to emptyMap<String, List<String>>(),
                        "edited" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            onReady()
        }
    }
}

private fun saveUniqueUsername(
    db: FirebaseFirestore,
    uid: String,
    phone: String,
    rawUsername: String,
    displayName: String,
    bio: String,
    avatarColorHex: Long,
    avatarBase64: String,
    phoneVisibility: PhoneVisibilityMode,
    phoneFindability: PhoneFindabilityMode,
    alwaysAllowPhoneUsers: List<String>,
    showLastSeenToOthers: Boolean,
    onResult: (Boolean, String) -> Unit
) {
    if (uid.isBlank() || uid == "user_local") {
        onResult(false, "Authenticated account ID missing. Please sign in again.")
        return
    }
    val cleanName = displayName.trim()
    if (cleanName.length < 2) {
        onResult(false, "Please enter your name (at least 2 characters)")
        return
    }

    val cleanUsername = rawUsername.trim()
        .removePrefix("@")
        .lowercase()
        .replace(Regex("[^a-z0-9_]"), "")

    if (cleanUsername.length < 3) {
        onResult(false, "Username must be at least 3 characters")
        return
    }

    val usernameRef = db.collection("usernames").document(cleanUsername)
    val userRef = db.collection("users").document(uid)
    val cleanAllowList = alwaysAllowPhoneUsers.mapNotNull { normalizeUserKey(it).takeIf { k -> k.isNotBlank() } }.distinct()

    fun writeUserAndUsername(allowUsernameWrite: Boolean) {
        if (allowUsernameWrite) {
            usernameRef.set(
                mapOf(
                    "uid" to uid,
                    "username" to "@$cleanUsername"
                ),
                SetOptions.merge()
            )
        }
        userRef.set(
            mapOf(
                "uid" to uid,
                "phoneNumber" to phone,
                "displayName" to cleanName,
                "username" to "@$cleanUsername",
                "usernameLower" to cleanUsername,
                "bio" to bio.trim(),
                "avatarColorHex" to avatarColorHex,
                "avatarBase64" to avatarBase64,
                "phoneVisibility" to phoneVisibility.wireValue,
                "phoneFindability" to phoneFindability.wireValue,
                "alwaysAllowPhoneUsers" to cleanAllowList,
                "showPhoneToOthers" to (phoneVisibility != PhoneVisibilityMode.NOBODY),
                "showLastSeenToOthers" to showLastSeenToOthers,
                "lastSeen" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).addOnSuccessListener {
            onResult(true, "Saved @$cleanUsername")
        }.addOnFailureListener { e ->
            onResult(false, e.localizedMessage ?: "Failed to save profile")
        }
    }

    usernameRef.get()
        .addOnSuccessListener { existing ->
            val ownerUid = existing.getString("uid")?.trim().orEmpty()
            if (existing.exists() && ownerUid.isNotBlank() && ownerUid != uid) {
                onResult(false, "Username @$cleanUsername is already taken by another account.")
            } else {
                writeUserAndUsername(allowUsernameWrite = true)
            }
        }
        .addOnFailureListener {
            writeUserAndUsername(allowUsernameWrite = false)
        }
}

private fun loadPeerProfileFromFirestore(
    db: FirebaseFirestore,
    rawQuery: String,
    knownContactKeys: Set<String>,
    onLoaded: (TelegramProfileInfo) -> Unit
) {
    val trimmed = rawQuery.trim()
    val cleanKey = normalizeUserKey(trimmed)

    val fallbackProfile = TelegramProfileInfo(
        uid = trimmed.ifBlank { cleanKey },
        displayName = trimmed.ifBlank { "PulseChat User" },
        username = "",
        phoneNumber = "",
        bio = "PulseChat Member",
        coins = null,
        avatarColorHex = 0xFF3B82F6,
        avatarBase64 = "",
        isCurrentUser = false,
        lastSeenLabel = "recently active"
    )

    fun readUserDoc(targetUid: String, defaultUsername: String, defaultName: String) {
        db.collection("users").document(targetUid).get()
            .addOnSuccessListener { userDoc ->
                if (userDoc.exists()) {
                    val savedUname = formatActualUsernameOrEmpty(userDoc.getString("username"))
                    val uname = savedUname.ifBlank { formatActualUsernameOrEmpty(defaultUsername) }
                    val name = userDoc.getString("displayName").orEmpty().trim()
                        .ifBlank { userDoc.getString("name").orEmpty().trim() }
                        .ifBlank { uname.removePrefix("@").ifBlank { defaultName } }
                    val visibility = PhoneVisibilityMode.fromWire(
                        userDoc.getString("phoneVisibility")
                            ?: if (userDoc.getBoolean("showPhoneToOthers") == false) "nobody" else "everybody"
                    )
                    val findability = PhoneFindabilityMode.fromWire(userDoc.getString("phoneFindability"))
                    @Suppress("UNCHECKED_CAST")
                    val allowList = (userDoc.get("alwaysAllowPhoneUsers") as? List<String>).orEmpty()
                    val showLastSeen = userDoc.getBoolean("showLastSeenToOthers") ?: true
                    val phoneRaw = userDoc.getString("phoneNumber").orEmpty()
                    val allowedToSee = canViewerSeePhone(
                        visibility = visibility,
                        alwaysAllowList = allowList,
                        knownContactKeys = knownContactKeys
                    )
                    val formattedPhone = if (!allowedToSee) {
                        "Hidden by privacy"
                    } else {
                        formatPhoneForDisplay(phoneRaw)
                    }
                    val lastSeenText = if (!showLastSeen) {
                        "last seen hidden"
                    } else {
                        formatLastSeenText(userDoc.getTimestamp("lastSeen"))
                    }
                    val userBio = userDoc.getString("bio").orEmpty().ifBlank { "PulseChat Member" }
                    val colorHex = userDoc.getLong("avatarColorHex") ?: 0xFF3B82F6
                    val pAvatar64 = userDoc.getString("avatarBase64").orEmpty()
                    onLoaded(
                        TelegramProfileInfo(
                            uid = targetUid,
                            displayName = name,
                            username = uname,
                            phoneNumber = formattedPhone,
                            bio = userBio,
                            coins = null,
                            avatarColorHex = colorHex,
                            avatarBase64 = pAvatar64,
                            isCurrentUser = false,
                            lastSeenLabel = lastSeenText,
                            showPhoneToOthers = allowedToSee,
                            showLastSeenToOthers = showLastSeen,
                            phoneVisibility = visibility,
                            phoneFindability = findability,
                            alwaysAllowPhoneUsers = allowList
                        )
                    )
                } else {
                    onLoaded(fallbackProfile.copy(uid = targetUid, username = formatActualUsernameOrEmpty(defaultUsername), displayName = defaultName))
                }
            }
            .addOnFailureListener {
                onLoaded(fallbackProfile)
            }
    }

    db.collection("users").document(trimmed).get()
        .addOnSuccessListener { directUserDoc ->
            if (directUserDoc.exists()) {
                val formattedUname = formatActualUsernameOrEmpty(directUserDoc.getString("username"))
                val dName = directUserDoc.getString("displayName").orEmpty().trim()
                    .ifBlank { formattedUname.removePrefix("@").ifBlank { "PulseChat User" } }
                readUserDoc(trimmed, formattedUname, dName)
            } else if (cleanKey.isNotBlank()) {
                db.collection("usernames").document(cleanKey).get()
                    .addOnSuccessListener { unameDoc ->
                        if (unameDoc.exists()) {
                            val mappedUid = unameDoc.getString("uid").orEmpty().ifBlank { trimmed }
                            val mappedUsername = formatActualUsernameOrEmpty(unameDoc.getString("username")).ifBlank { "@$cleanKey" }
                            readUserDoc(mappedUid, mappedUsername, mappedUsername.removePrefix("@"))
                        } else {
                            val e164 = normalizeE164Phone(trimmed)
                            if (e164.isNotBlank()) {
                                db.collection("phone_index").document(e164).get()
                                    .addOnSuccessListener { pDoc ->
                                        val owner = pDoc.getString("ownerUid")?.trim().orEmpty()
                                            .ifBlank { pDoc.getString("uid")?.trim().orEmpty() }
                                            .ifBlank { trimmed }
                                        readUserDoc(owner, "", trimmed.ifBlank { "PulseChat User" })
                                    }
                                    .addOnFailureListener { readUserDoc(trimmed, "", trimmed.ifBlank { "PulseChat User" }) }
                            } else {
                                readUserDoc(trimmed, "", trimmed.ifBlank { "PulseChat User" })
                            }
                        }
                    }
                    .addOnFailureListener {
                        onLoaded(fallbackProfile)
                    }
            } else {
                onLoaded(fallbackProfile)
            }
        }
        .addOnFailureListener {
            onLoaded(fallbackProfile)
        }
}

private fun createUniqueTypedRoom(
    db: FirebaseFirestore,
    uid: String,
    senderName: String,
    rawRoomName: String,
    kind: ChatRoomKind,
    descriptionText: String,
    rulesText: String,
    welcomeMessage: String,
    onResult: (Boolean, String, String) -> Unit
) {
    val cleanRoomId = rawRoomName.trim()
        .lowercase()
        .replace(Regex("[^a-z0-9_]+"), "_")
        .trim('_')

    if (cleanRoomId.length < 3) {
        onResult(false, "", "${kind.label} name must be at least 3 characters")
        return
    }

    val cleanDescription = descriptionText.trim().ifBlank {
        if (kind == ChatRoomKind.CHANNEL) {
            "Official announcements and updates channel."
        } else {
            "Community group for respectful and helpful discussions."
        }
    }
    val cleanRules = rulesText.trim().ifBlank { defaultRulesText() }
    val roomRef = db.collection("rooms").document(cleanRoomId)
    val registryRef = db.collection("room_names").document(cleanRoomId)

    roomRef.get().addOnSuccessListener { existingRoom ->
        val existingOwner = existingRoom.getString("ownerUid")?.trim().orEmpty()
        if (existingRoom.exists() && existingOwner.isNotBlank() && existingOwner != uid) {
            onResult(false, "", "'$cleanRoomId' is already taken")
            return@addOnSuccessListener
        }

        roomRef.set(
            mapOf(
                "roomId" to cleanRoomId,
                "name" to rawRoomName.trim(),
                "description" to cleanDescription,
                "type" to kind.wireValue,
                "ownerUid" to uid,
                "admins" to listOf(uid),
                "moderators" to emptyList<String>(),
                "members" to listOf(uid),
                "subscribers" to listOf(uid),
                "rules" to cleanRules,
                "isPrivate" to false,
                "lastMessage" to welcomeMessage,
                "updatedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).addOnSuccessListener {
            registryRef.set(
                mapOf(
                    "roomId" to cleanRoomId,
                    "type" to kind.wireValue,
                    "uid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            if (welcomeMessage.isNotBlank()) {
                sendPulseMessage(
                    db = db,
                    roomId = cleanRoomId,
                    senderId = uid,
                    senderName = senderName,
                    text = welcomeMessage
                )
            }
            onResult(true, cleanRoomId, "Created ${kind.label} '$cleanRoomId'")
        }.addOnFailureListener { e ->
            onResult(false, "", e.localizedMessage ?: "Failed to create ${kind.label}")
        }
    }.addOnFailureListener { e ->
        onResult(false, "", e.localizedMessage ?: "Failed to create ${kind.label}")
    }
}

private fun openPrivateRoomSafely(
    db: FirebaseFirestore,
    roomId: String,
    currentUid: String,
    partnerUid: String,
    onAllowed: (String) -> Unit,
    onDenied: (String) -> Unit
) {
    val cleanRoomId = roomId.trim()
    if (cleanRoomId.isBlank()) {
        onDenied("Invalid room ID")
        return
    }

    if (isFileSaverRoomId(cleanRoomId)) {
        ensureFileSaverRoom(db, currentUid)
        onAllowed(cleanRoomId)
        return
    }

    val isDirectDm = cleanRoomId.startsWith("dm_") || cleanRoomId.startsWith("secret_")
    val roomRef = db.collection("rooms").document(cleanRoomId)
    val allowedMembers = listOf(currentUid, partnerUid)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()

    roomRef.get()
        .addOnSuccessListener { doc ->
            if (!doc.exists()) {
                roomRef.set(
                    mapOf(
                        "roomId" to cleanRoomId,
                        "type" to if (isDirectDm) "direct" else "group",
                        "isDirectOneToOne" to isDirectDm,
                        "isPrivate" to isDirectDm,
                        "isSecret" to false,
                        "members" to allowedMembers,
                        "participants" to allowedMembers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).addOnSuccessListener {
                    onAllowed(cleanRoomId)
                }.addOnFailureListener { e ->
                    onDenied(e.message ?: "Failed to create room")
                }
            } else {
                val isPrivate = doc.getBoolean("isPrivate") ?: false
                @Suppress("UNCHECKED_CAST")
                val members = (doc.get("members") as? List<String>).orEmpty()
                val memberAllowed = isDirectDm ||
                    !isPrivate ||
                    members.isEmpty() ||
                    members.contains(currentUid) ||
                    currentUid == GENERAL_PULSE_OWNER_ADMIN_UID
                if (!memberAllowed) {
                    onDenied("This is a private room. Access denied.")
                } else {
                    if (isDirectDm && allowedMembers.isNotEmpty()) {
                        roomRef.set(
                            mapOf(
                                "type" to "direct",
                                "isDirectOneToOne" to true,
                                "isPrivate" to true,
                                "members" to FieldValue.arrayUnion(*allowedMembers.toTypedArray()),
                                "participants" to FieldValue.arrayUnion(*allowedMembers.toTypedArray())
                            ),
                            SetOptions.merge()
                        )
                    }
                    onAllowed(cleanRoomId)
                }
            }
        }
        .addOnFailureListener { e ->
            onDenied(e.message ?: "Unable to verify room access")
        }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageReactionsRow(
    messageId: String,
    reactions: Map<String, List<String>>,
    currentUserId: String,
    onToggleReaction: (String, String) -> Unit
) {
    val quickEmojis = listOf("👍", "❤️", "😂", "🔥")
    val entries = reactions.filterValues { it.isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    ) {
        if (entries.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                entries.forEach { (emoji, users) ->
                    val reactedByMe = users.contains(currentUserId)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (reactedByMe) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.clickable {
                            onToggleReaction(messageId, emoji)
                        }
                    ) {
                        Text(
                            text = "$emoji ${users.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (reactedByMe) FontWeight.Bold else FontWeight.Normal,
                            color = if (reactedByMe) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickEmojis.forEach { emoji ->
                val isSelected = reactions[emoji]?.contains(currentUserId) == true
                Text(
                    text = emoji,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable { onToggleReaction(messageId, emoji) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun GroupRulesDialog(
    roomDisplayTitle: String,
    rulesText: String,
    onDismiss: () -> Unit
) {
    val lines = remember(rulesText) {
        val raw = rulesText.trim().ifBlank { defaultRulesText() }
        raw.lines().map { it.trim() }.filter { it.isNotBlank() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📜 Group Rules • $roomDisplayTitle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                lines.forEach { ruleLine ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ruleLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("I Understand")
            }
        }
    )
}

@Composable
private fun RoomManagementDialog(
    roomId: String,
    roomDisplayTitle: String,
    meta: RoomSummaryMeta?,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSaveInfoAndRules: (String, String, String) -> Unit,
    onAddMemberQuery: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onToggleAdmin: (String) -> Unit,
    onToggleModerator: (String) -> Unit,
    onLeaveRoom: () -> Unit
) {
    val kind = meta?.roomKind ?: ChatRoomKind.GROUP
    val myRole = meta?.roleFor(currentUserId) ?: GroupRole.MEMBER
    val canEditRules = meta?.canEditRulesAndSettings(currentUserId) ?: false
    val canManageMembers = meta?.canManageRoom(currentUserId) ?: false
    val ownerLabel = if (roomId == GENERAL_PULSE_ROOM_ID) {
        GENERAL_PULSE_OWNER_ADMIN_UID
    } else {
        meta?.ownerUid.orEmpty().ifBlank { currentUserId }
    }
    val adminsList = remember(meta?.admins, ownerLabel) {
        (meta?.admins.orEmpty() + ownerLabel).filter { it.isNotBlank() }.distinct()
    }
    val moderatorsList = remember(meta?.moderators, adminsList) {
        meta?.moderators.orEmpty().filter { it.isNotBlank() && !adminsList.contains(it) }.distinct()
    }
    val membersList = remember(meta?.members, ownerLabel) {
        (meta?.members.orEmpty() + ownerLabel + currentUserId).filter { it.isNotBlank() }.distinct()
    }
    val createdLabel = meta?.createdDateLabel.orEmpty().ifBlank { "Recent" }
    val onlineCount = meta?.onlineCount ?: 1

    var editedTitle by remember(roomId, roomDisplayTitle) {
        mutableStateOf(roomDisplayTitle)
    }
    var editedDescription by remember(roomId, meta?.description) {
        mutableStateOf(
            meta?.description.orEmpty().ifBlank {
                if (kind == ChatRoomKind.CHANNEL) {
                    "Official announcements and updates channel."
                } else {
                    "Community group for respectful and helpful discussions."
                }
            }
        )
    }
    var editedRules by remember(roomId, meta?.rulesText) {
        mutableStateOf(meta?.rulesText.orEmpty().ifBlank { defaultRulesText() })
    }
    var memberQuery by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("${kind.badgeSymbol} ${kind.label} Info, Roles & Rules")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Your Role: ${myRole.label}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Owner: $ownerLabel",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Admins (${adminsList.size}): ${adminsList.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Moderators (${moderatorsList.size}): ${if (moderatorsList.isEmpty()) "None" else moderatorsList.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = if (kind == ChatRoomKind.CHANNEL) {
                                "Subscribers: ${membersList.size} • $onlineCount online • Created: $createdLabel"
                            } else {
                                "Members: ${membersList.size} • $onlineCount online • Created: $createdLabel"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    label = { Text("${kind.label} Name") },
                    enabled = canEditRules,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editedDescription,
                    onValueChange = { editedDescription = it },
                    label = { Text("${kind.label} Description") },
                    enabled = canEditRules,
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editedRules,
                    onValueChange = { editedRules = it },
                    label = { Text("Community Rules (Owner / Admin can edit)") },
                    enabled = canEditRules,
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )

                if (canEditRules) {
                    Button(
                        onClick = {
                            onSaveInfoAndRules(
                                editedTitle.trim(),
                                editedDescription.trim(),
                                editedRules.trim().ifBlank { defaultRulesText() }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Info & Rules")
                    }
                } else {
                    Text(
                        text = "Only Owner or Admin can edit group name, description, and rules.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                Text(
                    text = if (kind == ChatRoomKind.CHANNEL) "Subscribers & Roles" else "Members & Roles",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                if (canManageMembers) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = memberQuery,
                            onValueChange = { memberQuery = it },
                            placeholder = { Text("@username") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (memberQuery.isNotBlank()) {
                                    onAddMemberQuery(memberQuery.trim())
                                    memberQuery = ""
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Text("Add")
                        }
                    }
                }

                membersList.forEach { memberUid ->
                    val isOwner = memberUid == ownerLabel
                    val isAdmin = adminsList.contains(memberUid)
                    val isMod = moderatorsList.contains(memberUid)
                    val roleTag = when {
                        isOwner -> "Owner"
                        isAdmin -> "Admin"
                        isMod -> "Moderator"
                        kind == ChatRoomKind.CHANNEL -> "Subscriber"
                        else -> "Member"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (memberUid == currentUserId) "$memberUid (You)" else memberUid,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = roleTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOwner || isAdmin || isMod) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (canEditRules && !isOwner && memberUid != currentUserId) {
                            Row {
                                TextButton(
                                    onClick = { onToggleAdmin(memberUid) },
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = if (isAdmin) "Unadmin" else "Admin",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TextButton(
                                    onClick = { onToggleModerator(memberUid) },
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = if (isMod) "Unmod" else "Mod",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TextButton(
                                    onClick = { onRemoveMember(memberUid) },
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = "Remove",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        } else if (canManageMembers && !isOwner && !isAdmin && memberUid != currentUserId) {
                            TextButton(
                                onClick = { onRemoveMember(memberUid) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                OutlinedButton(
                    onClick = onLeaveRoom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (kind == ChatRoomKind.CHANNEL) "Leave Channel" else "Leave Group",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnhancedRoomMessagesView(
    roomId: String,
    roomDisplayTitle: String,
    peerAvatarBase64: String = "",
    peerUid: String = "",
    roomKind: ChatRoomKind,
    myRole: GroupRole,
    isSecretChat: Boolean,
    memberCount: Int,
    onlineCount: Int,
    createdDateLabel: String,
    descriptionText: String,
    rulesText: String,
    pinnedText: String,
    pinnedSender: String,
    isMuted: Boolean,
    isPinned: Boolean,
    canSendInRoom: Boolean,
    currentUserId: String,
    availableTargetRooms: List<String>,
    roomMetaMap: Map<String, RoomSummaryMeta>,
    messages: List<RoomMessage>,
    imageMap: Map<String, String>,
    typingUsers: List<String>,
    seenByMap: Map<String, List<String>>,
    reactionsMap: Map<String, Map<String, List<String>>>,
    editedIds: Set<String>,
    replyMap: Map<String, Pair<String, String>>,
    composerText: String,
    onBackClick: () -> Unit,
    onOpenPeerProfile: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onOpenManageDialog: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onClearChatHistory: () -> Unit,
    onDeleteChatRoom: () -> Unit,
    onBlockPeerUser: () -> Unit,
    onPinMessage: (RoomMessage?) -> Unit,
    onComposerTextChanged: (String) -> Unit,
    onSendMessage: (String, RoomMessage?) -> Unit,
    onSendPhoto: (String, String, RoomMessage?) -> Unit,
    onForwardMessage: (String, RoomMessage) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isSaverRoom = isFileSaverRoomId(roomId)
    val isOneToOneDirect = !isSaverRoom && (roomId.startsWith("dm_") || roomId.startsWith("secret_"))
    val messagesListState = rememberLazyListState()
    var replyingTo by remember { mutableStateOf<RoomMessage?>(null) }
    var editingMessage by remember { mutableStateOf<RoomMessage?>(null) }
    var forwardingMessage by remember { mutableStateOf<RoomMessage?>(null) }
    var selectedMessageId by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }
    var chatSearchQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var fullscreenPhotoData by remember { mutableStateOf<Pair<String, String>?>(null) }

    val chatPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            val compressedBase64 = uriToCompressedBase64(
                context = context,
                uri = uri,
                maxDimension = 800,
                quality = 68,
                maxBase64Chars = 480_000
            )
            if (compressedBase64 != null) {
                val activeReply = replyingTo
                onSendPhoto(compressedBase64, composerText.trim(), activeReply)
                replyingTo = null
                onComposerTextChanged("")
                copiedNotice = if (isSaverRoom) {
                    "Saved photo to File Saver"
                } else {
                    "Photo sent (${(compressedBase64.length * 3 / 4) / 1024} KB)"
                }
            } else {
                copiedNotice = "Photo could not be processed or is too large"
            }
        }
    }

    val filteredMessages = remember(messages, chatSearchQuery) {
        val q = chatSearchQuery.trim().lowercase()
        if (q.isBlank()) {
            messages
        } else {
            messages.filter {
                it.text.lowercase().contains(q) || it.senderName.lowercase().contains(q)
            }
        }
    }

    LaunchedEffect(roomId, filteredMessages.size, chatSearchQuery) {
        if (filteredMessages.isNotEmpty() && chatSearchQuery.isBlank()) {
            messagesListState.scrollToItem(filteredMessages.lastIndex)
        }
    }

    if (fullscreenPhotoData != null) {
        val activePhotoPair = fullscreenPhotoData!!
        ChatPhotoFullscreenDialog(
            photoBase64 = activePhotoPair.first,
            senderName = activePhotoPair.second,
            onDismiss = { fullscreenPhotoData = null }
        )
    }

    if (showRulesDialog && !isOneToOneDirect && !isSaverRoom) {
        GroupRulesDialog(
            roomDisplayTitle = roomDisplayTitle,
            rulesText = rulesText,
            onDismiss = { showRulesDialog = false }
        )
    }

    if (forwardingMessage != null) {
        val targetMsg = forwardingMessage!!
        val saverId = fileSaverRoomIdForUser(currentUserId)
        val destinations = (listOf(saverId) + availableTargetRooms.filter { it != roomId }).distinct()
        AlertDialog(
            onDismissRequest = { forwardingMessage = null },
            title = { Text("Forward / Save Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "\"${targetMsg.text.ifBlank { "📷 Photo" }}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    destinations.forEach { destRoom ->
                        val isDestSaver = isFileSaverRoomId(destRoom)
                        val destMeta = roomMetaMap[destRoom]
                        val destLabel = if (isDestSaver) {
                            "💾 File Saver (Saved Messages)"
                        } else {
                            formatRoomDisplayLabel(
                                roomId = destRoom,
                                myUid = currentUserId,
                                resolvedPeerLabel = destMeta?.peerLabel,
                                customTitle = destMeta?.roomTitle.orEmpty()
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onForwardMessage(destRoom, targetMsg)
                                forwardingMessage = null
                                copiedNotice = if (isDestSaver) "Saved to File Saver" else "Forwarded to $destLabel"
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(destLabel)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardingMessage = null }) {
                    Text("Close")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBackClick,
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                Text(
                    text = "←",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (isSaverRoom) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = "💾 File Saver",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = "Personal saved files, photos & notes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            } else if (isOneToOneDirect) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenPeerProfile() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    UserAvatarCircle(
                        displayName = roomDisplayTitle,
                        avatarBase64 = peerAvatarBase64,
                        colorHex = 0xFF3B82F6,
                        sizeDp = 34
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = roomDisplayTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        val activeTypers = typingUsers.filter { it != currentUserId }
                        Text(
                            text = if (activeTypers.isNotEmpty()) "typing..." else "Tap for profile",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
                TextButton(
                    onClick = onStartVoiceCall,
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("📞", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(
                    onClick = onStartVideoCall,
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("📹", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenManageDialog() }
                ) {
                    Text(
                        text = roomDisplayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    val activeTypers = typingUsers.filter { it != currentUserId }
                    val countSuffix = if (roomKind == ChatRoomKind.CHANNEL) {
                        "$memberCount subs • $onlineCount online"
                    } else {
                        "$memberCount members • $onlineCount online"
                    }
                    if (activeTypers.isNotEmpty() && roomKind == ChatRoomKind.GROUP) {
                        Text(
                            text = "typing...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (roomKind == ChatRoomKind.CHANNEL) {
                        Text(
                            text = "📢 Channel • $countSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = "👥 Group • $countSuffix • ${myRole.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = { showRulesDialog = true },
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text("Rules", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                TextButton(
                    onClick = onOpenManageDialog,
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text("Info", style = MaterialTheme.typography.labelMedium)
                }
            }
            TextButton(
                onClick = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) chatSearchQuery = ""
                },
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                Text(if (showSearchBar) "Close" else "Search", style = MaterialTheme.typography.labelMedium)
            }
            Box {
                TextButton(
                    onClick = { showOverflowMenu = true },
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text(
                        text = "⋮",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isPinned) "📌 Unpin Chat" else "📌 Pin Chat") },
                        onClick = {
                            showOverflowMenu = false
                            onTogglePin()
                            copiedNotice = if (isPinned) "Chat unpinned" else "Chat pinned"
                        }
                    )
                    if (!isSaverRoom) {
                        DropdownMenuItem(
                            text = { Text(if (isMuted) "🔔 Unmute" else "🔇 Mute") },
                            onClick = {
                                showOverflowMenu = false
                                onToggleMute()
                                copiedNotice = if (isMuted) "Chat unmuted" else "Chat muted"
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("🧹 Clear History") },
                        onClick = {
                            showOverflowMenu = false
                            onClearChatHistory()
                            copiedNotice = "History cleared"
                        }
                    )
                    if (isOneToOneDirect && peerUid.isNotBlank()) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "🚫 Block User (Keep History)",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onBlockPeerUser()
                            }
                        )
                    }
                    if (!isSaverRoom) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "🗑 Delete Chat",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onDeleteChatRoom()
                            }
                        )
                    }
                }
            }
        }

        if (!isOneToOneDirect && !isSaverRoom) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clickable { showRulesDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (descriptionText.isNotBlank()) {
                            Text(
                                text = descriptionText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "📜 Rules & Guidelines • Created $createdDateLabel • Tap to view all 10 rules",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (pinnedText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "📌 Pinned${if (pinnedSender.isNotBlank()) " by $pinnedSender" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = pinnedText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1
                        )
                    }
                    if (canSendInRoom) {
                        TextButton(
                            onClick = { onPinMessage(null) },
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("Unpin", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (showSearchBar) {
            OutlinedTextField(
                value = chatSearchQuery,
                onValueChange = { chatSearchQuery = it },
                placeholder = { Text("Search messages in chat...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }

        if (!copiedNotice.isNullOrBlank()) {
            Text(
                text = copiedNotice.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        LazyColumn(
            state = messagesListState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            if (isOneToOneDirect) {
                item(key = "whatsapp_top_profile_card_$roomId") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            UserAvatarCircle(
                                displayName = roomDisplayTitle,
                                avatarBase64 = peerAvatarBase64,
                                colorHex = 0xFF3B82F6,
                                sizeDp = 76,
                                modifier = Modifier
                                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                                    .clickable { onOpenPeerProfile() }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = roomDisplayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "1-to-1 Direct Chat",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onOpenPeerProfile,
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text("Profile", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = onStartVoiceCall,
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text("📞 Call")
                                }
                                OutlinedButton(
                                    onClick = onStartVideoCall,
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text("📹 Video")
                                }
                            }
                        }
                    }
                }
            }

            if (filteredMessages.isEmpty()) {
                item(key = "empty_chat_placeholder_$roomId") {
                    Text(
                        text = if (chatSearchQuery.isNotBlank()) {
                            "No matching messages found."
                        } else if (isSaverRoom) {
                            "Save photos, notes, or important messages here anytime."
                        } else if (roomKind == ChatRoomKind.CHANNEL) {
                            "No broadcasts posted in this channel yet."
                        } else {
                            "No messages yet. Say hello!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            } else {
                items(filteredMessages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    val msgSeenBy = seenByMap[msg.id].orEmpty()
                    val isSeenByOther = msgSeenBy.any { it != currentUserId }
                    val msgReactions = reactionsMap[msg.id].orEmpty()
                    val isEdited = editedIds.contains(msg.id)
                    val replyPair = replyMap[msg.id]
                    val isExpandedActions = selectedMessageId == msg.id
                    val timeStr = formatTimestampTime(msg.createdAt)
                    val imgBase64 = imageMap[msg.id].orEmpty()
                    val msgBitmap = remember(imgBase64) { base64ToBitmap(imgBase64) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine || isSaverRoom) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            modifier = Modifier
                                .widthIn(min = 96.dp, max = 296.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedMessageId = if (isExpandedActions) null else msg.id
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isMine || isSaverRoom) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                if (!isMine && !isOneToOneDirect && !isSaverRoom) {
                                    Text(
                                        text = msg.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                }

                                if (replyPair != null && replyPair.second.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 4.dp)
                                    ) {
                                        Text(
                                            text = "${replyPair.first}: ${replyPair.second}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (msgBitmap != null) {
                                    Image(
                                        bitmap = msgBitmap.asImageBitmap(),
                                        contentDescription = "Photo message",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 130.dp, max = 220.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                fullscreenPhotoData = imgBase64 to msg.senderName
                                            }
                                    )
                                    Text(
                                        text = "Tap photo for full screen",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 3.dp)
                                            .clickable {
                                                fullscreenPhotoData = imgBase64 to msg.senderName
                                            }
                                    )
                                    if (msg.text.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                }

                                if (msg.text.isNotBlank()) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                MessageReactionsRow(
                                    messageId = msg.id,
                                    reactions = msgReactions,
                                    currentUserId = currentUserId,
                                    onToggleReaction = onToggleReaction
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isEdited) {
                                        Text(
                                            text = "edited ",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (timeStr.isNotBlank()) {
                                        Text(
                                            text = timeStr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isMine && !isSaverRoom) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isSeenByOther) "✓✓" else "✓",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSeenByOther) {
                                                Color(0xFF38BDF8)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }

                                if (isExpandedActions) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (imgBase64.isNotBlank()) {
                                            TextButton(
                                                onClick = {
                                                    fullscreenPhotoData = imgBase64 to msg.senderName
                                                    selectedMessageId = null
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text("Full Screen", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        if (!isSaverRoom) {
                                            TextButton(
                                                onClick = {
                                                    onForwardMessage(fileSaverRoomIdForUser(currentUserId), msg)
                                                    copiedNotice = "Saved to File Saver"
                                                    selectedMessageId = null
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text("Save", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        if (canSendInRoom) {
                                            TextButton(
                                                onClick = {
                                                    onPinMessage(msg)
                                                    selectedMessageId = null
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text("Pin", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        if (msg.text.isNotBlank()) {
                                            TextButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(msg.text))
                                                    copiedNotice = "Copied to clipboard"
                                                    selectedMessageId = null
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text("Copy", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                forwardingMessage = msg
                                                selectedMessageId = null
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Text("Forward", style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (canSendInRoom && !isSaverRoom) {
                                            TextButton(
                                                onClick = {
                                                    editingMessage = null
                                                    replyingTo = msg
                                                    selectedMessageId = null
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text("Reply", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        if ((isMine || isSaverRoom) && canSendInRoom) {
                                            if (msg.text.isNotBlank()) {
                                                TextButton(
                                                    onClick = {
                                                        replyingTo = null
                                                        editingMessage = msg
                                                        onComposerTextChanged(msg.text)
                                                        selectedMessageId = null
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                ) {
                                                    Text("Edit", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            TextButton(
                                                onClick = {
                                                    onDeleteMessage(msg.id)
                                                    selectedMessageId = null
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Text(
                                                    "Delete",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!canSendInRoom) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Text(
                    text = "📢 Only channel owner/admins/moderators can post in this channel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
            return
        }

        if (replyingTo != null || editingMessage != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (editingMessage != null) {
                            "Editing: ${editingMessage?.text}"
                        } else {
                            "Replying to ${replyingTo?.senderName}: ${replyingTo?.text.orEmpty().ifBlank { "📷 Photo" }}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            replyingTo = null
                            editingMessage = null
                            onComposerTextChanged("")
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { chatPhotoPickerLauncher.launch("image/*") },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("📷", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedTextField(
                value = composerText,
                onValueChange = onComposerTextChanged,
                placeholder = {
                    Text(
                        if (isSaverRoom) "Save note or file..."
                        else if (roomKind == ChatRoomKind.CHANNEL) "Post broadcast..."
                        else "Message..."
                    )
                },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val trimmed = composerText.trim()
                    if (trimmed.isNotEmpty()) {
                        val activeEdit = editingMessage
                        if (activeEdit != null) {
                            onEditMessage(activeEdit.id, trimmed)
                            editingMessage = null
                            onComposerTextChanged("")
                        } else {
                            val activeReply = replyingTo
                            onSendMessage(trimmed, activeReply)
                            replyingTo = null
                        }
                    }
                }
            ) {
                Text(if (editingMessage != null) "Save" else if (isSaverRoom) "Save" else "Send")
            }
        }
    }
}

@Composable
private fun TelegramProfileRow(
    label: String,
    value: String,
    subtitle: String? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle?.let { "$label • $it" } ?: label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TelegramStyleProfileScreen(
    profile: TelegramProfileInfo,
    editableDisplayName: String,
    editableUsername: String,
    editableBio: String,
    editableAvatarColorHex: Long,
    editableAvatarBase64: String,
    statusMessage: String?,
    onDisplayNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onGenerateNewUsername: () -> Unit,
    onBioChange: (String) -> Unit,
    onAvatarColorChange: (Long) -> Unit,
    onPickProfilePhoto: () -> Unit,
    onRemoveProfilePhoto: () -> Unit,
    onSaveSelfProfile: () -> Unit,
    onBackToRooms: () -> Unit,
    onStartChatWithUser: (String, String?, String?) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val activeAvatar64 = if (profile.isCurrentUser) editableAvatarBase64 else profile.avatarBase64
    val activeColorHex = if (profile.isCurrentUser) editableAvatarColorHex else profile.avatarColorHex
    var showFullPhotoPreview by remember { mutableStateOf(false) }

    val normalizedUsername = if (profile.isCurrentUser) {
        formatActualUsernameOrEmpty(profile.username).ifBlank { "@not_set" }
    } else {
        formatActualUsernameOrEmpty(profile.username).ifBlank { "Not set" }
    }

    if (showFullPhotoPreview) {
        ProfilePhotoFullscreenDialog(
            displayName = profile.displayName.ifBlank { "User" },
            username = normalizedUsername,
            avatarBase64 = activeAvatar64,
            colorHex = activeColorHex,
            onDismiss = { showFullPhotoPreview = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(top = 20.dp, bottom = 20.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UserAvatarCircle(
                displayName = profile.displayName.ifBlank { "U" },
                avatarBase64 = activeAvatar64,
                colorHex = activeColorHex,
                sizeDp = 96,
                modifier = Modifier
                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                    .clickable { showFullPhotoPreview = true }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tap photo to view full size",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = profile.displayName.ifBlank { "Set your name below" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (profile.isCurrentUser) {
                    if (profile.showLastSeenToOthers) "online • Verified account" else "last seen hidden"
                } else {
                    profile.lastSeenLabel
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (profile.phoneNumber.isNotBlank()) {
                    TelegramProfileRow(
                        label = "Phone",
                        value = profile.phoneNumber,
                        subtitle = if (profile.phoneNumber == "Hidden by privacy") {
                            "Privacy: ${profile.phoneVisibility.label}"
                        } else {
                            "Verified • ${profile.phoneVisibility.label}"
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        TelegramProfileRow(
                            label = "Username",
                            value = normalizedUsername,
                            subtitle = if (normalizedUsername.startsWith("@")) "Tap Copy to share" else "User @username"
                        )
                    }
                    if (normalizedUsername.startsWith("@")) {
                        TextButton(
                            onClick = { clipboardManager.setText(AnnotatedString(normalizedUsername)) },
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Text("Copy")
                        }
                    }
                }
                if (profile.bio.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    TelegramProfileRow(
                        label = "Bio",
                        value = profile.bio
                    )
                }
                if (profile.coins != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    TelegramProfileRow(
                        label = "Wallet Balance",
                        value = "${profile.coins} Coins"
                    )
                }
            }
        }

        if (profile.isCurrentUser) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Edit Your Profile",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickProfilePhoto,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("📷 Choose Photo")
                        }
                        if (editableAvatarBase64.isNotBlank()) {
                            OutlinedButton(
                                onClick = onRemoveProfilePhoto,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Remove Photo", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Text(
                        text = "Avatar Badge Color",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AvatarPalette.forEach { hex ->
                            val selected = editableAvatarColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .clickable { onAvatarColorChange(hex) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Text(
                                        text = "✓",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = editableDisplayName,
                        onValueChange = onDisplayNameChange,
                        label = { Text("Your name") },
                        placeholder = { Text("Enter your name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = editableUsername,
                            onValueChange = onUsernameChange,
                            label = { Text("Auto @username (available)") },
                            placeholder = { Text("e.g. @yourname_4821") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onGenerateNewUsername,
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Text("New @", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedTextField(
                        value = editableBio,
                        onValueChange = onBioChange,
                        label = { Text("Bio (optional)") },
                        placeholder = { Text("Write something about yourself") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (statusMessage.startsWith("Saved")) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                    Button(
                        onClick = onSaveSelfProfile,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Profile")
                    }
                    OutlinedButton(
                        onClick = onBackToRooms,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Back to Rooms")
                    }
                }
            }
        } else {
            val peerUsername = profile.username.removePrefix("@").trim()
            val peerLookupKey = peerUsername.ifBlank { profile.uid }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onStartChatWithUser(peerLookupKey, profile.uid, profile.displayName) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send Chat Message")
                }
                OutlinedButton(
                    onClick = onBackToRooms,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Back to Rooms")
                }
            }
        }
    }
}

@Composable
private fun PulseChatMainHost(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    initialRoomFromIntent: String = ""
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val prefs = remember {
        context.getSharedPreferences("pulsechat_prefs", Context.MODE_PRIVATE)
    }
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val authManager = remember { EmailAuthManager(auth) }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var sessionGeneration by remember { mutableIntStateOf(1) }
    var hasLoadedRemoteProfile by remember { mutableStateOf(false) }

    var isSignedIn by remember {
        mutableStateOf(auth.currentUser != null && auth.currentUser?.isEmailVerified == true)
    }
    var phoneNumber by remember { mutableStateOf("") }
    var accountUid by remember { mutableStateOf("") }
    val currentUserId = remember(accountUid, auth.currentUser?.uid, isSignedIn) {
        val liveAuth = auth.currentUser?.uid?.trim().orEmpty()
        val bound = accountUid.trim()
        when {
            !isSignedIn -> "user_local"
            liveAuth.isNotBlank() -> liveAuth
            bound.isNotBlank() -> bound
            else -> "user_local"
        }
    }
    val myFileSaverRoomId = remember(currentUserId) { fileSaverRoomIdForUser(currentUserId) }

    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var avatarColorHex by remember { mutableStateOf(0xFF22C55E) }
    var avatarBase64 by remember { mutableStateOf("") }
    var profileStatusMessage by remember { mutableStateOf<String?>(null) }
    var roomStatusMessage by remember { mutableStateOf<String?>(null) }
    var roomStatusIsError by remember { mutableStateOf(false) }
    var dmStatusMessage by remember { mutableStateOf<String?>(null) }
    var discoverQuery by remember { mutableStateOf("") }
    var homeSearchQuery by remember { mutableStateOf("") }
    var selectedRoomKind by remember { mutableStateOf(ChatRoomKind.GROUP) }
    var newRoomDescriptionInput by remember { mutableStateOf("") }
    var newRoomRulesInput by remember { mutableStateOf(defaultRulesText()) }
    var showManageRoomDialog by remember { mutableStateOf(false) }
    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }
    var showDirectChatDialog by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var userCoins by remember { mutableIntStateOf(100) }
    var activeScreen by remember { mutableStateOf("rooms") }
    var inspectedPeerProfile by remember { mutableStateOf<TelegramProfileInfo?>(null) }
    var targetRoomId by remember { mutableStateOf("") }
    var activeRoomId by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var recipientQuery by remember { mutableStateOf("") }
    var createSecretChatFlag by remember { mutableStateOf(false) }
    var composerText by remember { mutableStateOf("") }
    var isLowDataMode by remember { mutableStateOf(false) }
    var notificationsEnabled by remember {
        mutableStateOf(prefs.getBoolean("notifications_enabled", true))
    }
    var inAppBanner by remember { mutableStateOf<InAppNotificationBanner?>(null) }
    val seenNotifiedSignatures = remember { mutableStateListOf<String>() }

    val allFetchedStories = remember { mutableStateListOf<PhotoStoryItem>() }
    var viewingStory by remember { mutableStateOf<PhotoStoryItem?>(null) }
    var showCreateStoryDialog by remember { mutableStateOf(false) }
    var editingStoryItem by remember { mutableStateOf<PhotoStoryItem?>(null) }
    var pendingStoryPhotoBase64 by remember { mutableStateOf("") }
    var storyCaptionInput by remember { mutableStateOf("") }

    var activeCallSession by remember { mutableStateOf<ActiveCallSession?>(null) }

    val mutedRooms = remember { mutableStateListOf<String>() }
    val pinnedRooms = remember { mutableStateListOf<String>() }
    val rooms = remember { mutableStateListOf<String>() }
    val publicDiscoverRooms = remember { mutableStateListOf<Pair<String, RoomSummaryMeta>>() }
    val blockedUsers = remember { mutableStateListOf<String>() }
    var phoneVisibility by remember { mutableStateOf(PhoneVisibilityMode.EVERYBODY) }
    var phoneFindability by remember { mutableStateOf(PhoneFindabilityMode.EVERYBODY) }
    val alwaysAllowPhoneUsers = remember { mutableStateListOf<String>() }
    var allowExceptionInput by remember { mutableStateOf("") }

    var securityCurrentPassword by remember { mutableStateOf("") }
    var newEmailInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmNewPasswordInput by remember { mutableStateOf("") }
    var accountSecurityStatus by remember { mutableStateOf<String?>(null) }
    var accountSecurityIsError by remember { mutableStateOf(false) }
    var isUpdatingSecurity by remember { mutableStateOf(false) }

    val roomMetaMap = remember { mutableStateMapOf<String, RoomSummaryMeta>() }
    val directoryProfiles = remember { mutableStateListOf<TelegramProfileInfo>() }
    val messagesByRoom = remember { mutableStateMapOf<String, MutableList<RoomMessage>>() }
    val imageByMessageId = remember { mutableStateMapOf<String, String>() }

    fun resetSessionStateForUid(newUid: String) {
        sessionGeneration += 1
        hasLoadedRemoteProfile = false
        accountUid = newUid
        phoneNumber = ""
        displayName = ""
        username = ""
        bio = ""
        avatarColorHex = 0xFF22C55E
        avatarBase64 = ""
        userCoins = 100
        profileStatusMessage = null
        roomStatusMessage = null
        roomStatusIsError = false
        dmStatusMessage = null
        discoverQuery = ""
        homeSearchQuery = ""
        newRoomDescriptionInput = ""
        newRoomRulesInput = defaultRulesText()
        searchQuery = ""
        recipientQuery = ""
        createSecretChatFlag = false
        composerText = ""
        inspectedPeerProfile = null
        targetRoomId = ""
        activeRoomId = ""
        activeScreen = "rooms"
        showManageRoomDialog = false
        showCreateRoomDialog = false
        showJoinCodeDialog = false
        showDirectChatDialog = false
        showSignOutConfirmDialog = false
        securityCurrentPassword = ""
        newEmailInput = ""
        newPasswordInput = ""
        confirmNewPasswordInput = ""
        accountSecurityStatus = null
        accountSecurityIsError = false
        isUpdatingSecurity = false
        viewingStory = null
        showCreateStoryDialog = false
        editingStoryItem = null
        pendingStoryPhotoBase64 = ""
        storyCaptionInput = ""
        activeCallSession = null
        inAppBanner = null
        seenNotifiedSignatures.clear()
        mutedRooms.clear()
        pinnedRooms.clear()
        rooms.clear()
        publicDiscoverRooms.clear()
        blockedUsers.clear()
        alwaysAllowPhoneUsers.clear()
        phoneVisibility = PhoneVisibilityMode.EVERYBODY
        phoneFindability = PhoneFindabilityMode.EVERYBODY
        roomMetaMap.clear()
        directoryProfiles.clear()
        messagesByRoom.clear()
        imageByMessageId.clear()
    }

    LaunchedEffect(isSignedIn, auth.currentUser?.uid) {
        val liveUser = auth.currentUser
        val uid = liveUser?.uid?.trim().orEmpty()
        if (isSignedIn && liveUser != null && liveUser.isEmailVerified && uid.isNotBlank()) {
            if (accountUid != uid || !hasLoadedRemoteProfile) {
                resetSessionStateForUid(uid)
            }
            prefs.edit()
                .putBoolean("signed_in", true)
                .putString("bound_account_uid", uid)
                .apply()
        } else if (!isSignedIn || liveUser == null) {
            if (accountUid.isNotBlank() || hasLoadedRemoteProfile || rooms.isNotEmpty() || displayName.isNotBlank()) {
                resetSessionStateForUid("")
            }
        }
    }

    val profilePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        if (uri != null && snapGen == sessionGeneration && snapUid.isNotBlank() && snapUid != "user_local") {
            val compressed = uriToCompressedBase64(
                context = context,
                uri = uri,
                maxDimension = 320,
                quality = 68,
                maxBase64Chars = 80_000
            )
            if (compressed != null) {
                avatarBase64 = compressed
                profileStatusMessage = "Profile photo updated (${(compressed.length * 3 / 4) / 1024} KB)"
                if (auth.currentUser?.uid == snapUid) {
                    db.collection("users").document(snapUid)
                        .set(mapOf("uid" to snapUid, "avatarBase64" to compressed), SetOptions.merge())
                }
            } else {
                profileStatusMessage = "Could not load selected photo"
            }
        }
    }

    val storyPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        val snapGen = sessionGeneration
        if (uri != null && snapGen == sessionGeneration) {
            val compressed = uriToCompressedBase64(
                context = context,
                uri = uri,
                maxDimension = 768,
                quality = 66,
                maxBase64Chars = 420_000
            )
            if (compressed != null) {
                pendingStoryPhotoBase64 = compressed
                if (editingStoryItem == null) {
                    storyCaptionInput = ""
                }
                showCreateStoryDialog = true
            } else {
                roomStatusIsError = true
                roomStatusMessage = "Story photo could not be processed or is too large"
            }
        }
    }

    LaunchedEffect(inAppBanner?.id) {
        if (inAppBanner != null) {
            delay(4000L)
            inAppBanner = null
        }
    }

    fun persistPhonePrivacySettings() {
        val snapUid = currentUserId
        val snapGen = sessionGeneration
        if (snapGen != sessionGeneration || snapUid.isBlank() || snapUid == "user_local" || !hasLoadedRemoteProfile) return
        val cleanAllow = alwaysAllowPhoneUsers.mapNotNull { normalizeUserKey(it).takeIf { k -> k.isNotBlank() } }.distinct()
        alwaysAllowPhoneUsers.clear()
        alwaysAllowPhoneUsers.addAll(cleanAllow)
        if (auth.currentUser?.uid == snapUid) {
            db.collection("users").document(snapUid)
                .set(
                    mapOf(
                        "uid" to snapUid,
                        "phoneVisibility" to phoneVisibility.wireValue,
                        "phoneFindability" to phoneFindability.wireValue,
                        "alwaysAllowPhoneUsers" to cleanAllow,
                        "showPhoneToOthers" to (phoneVisibility != PhoneVisibilityMode.NOBODY)
                    ),
                    SetOptions.merge()
                )
        }
    }

    fun syncAccountBackupToCloud() {
        val snapUid = currentUserId
        val snapGen = sessionGeneration
        val liveAuthUser = auth.currentUser
        if (
            snapGen != sessionGeneration ||
            !hasLoadedRemoteProfile ||
            !isSignedIn ||
            snapUid.isBlank() ||
            snapUid == "user_local" ||
            liveAuthUser == null ||
            liveAuthUser.uid != snapUid ||
            !liveAuthUser.isEmailVerified
        ) return

        val cleanRooms = deduplicateRoomList(rooms.toList(), snapUid, username)
        val cleanPinned = pinnedRooms.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanMuted = mutedRooms.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanBlocked = blockedUsers.map { normalizeUserKey(it) }.filter { it.isNotBlank() }.distinct()
        val cleanAllow = alwaysAllowPhoneUsers.mapNotNull { normalizeUserKey(it).takeIf { k -> k.isNotBlank() } }.distinct()
        val e164Phone = normalizeE164Phone(phoneNumber)
        val cleanUnameLower = normalizeUsernameForLookup(username)
        val formattedUname = if (cleanUnameLower.isNotBlank()) "@$cleanUnameLower" else ""
        val effectiveName = displayName.trim().ifBlank {
            liveAuthUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() } ?: "PulseChat User"
        }

        db.collection("users").document(snapUid)
            .set(
                mapOf(
                    "uid" to snapUid,
                    "authUid" to liveAuthUser.uid,
                    "email" to (liveAuthUser.email ?: ""),
                    "emailVerified" to true,
                    "phoneNumber" to e164Phone,
                    "displayName" to effectiveName,
                    "username" to formattedUname,
                    "usernameLower" to cleanUnameLower,
                    "bio" to bio.trim(),
                    "coins" to userCoins,
                    "avatarColorHex" to avatarColorHex,
                    "avatarBase64" to avatarBase64,
                    "savedRooms" to cleanRooms,
                    "pinnedRooms" to cleanPinned,
                    "mutedRooms" to cleanMuted,
                    "blockedUsers" to cleanBlocked,
                    "phoneVisibility" to phoneVisibility.wireValue,
                    "phoneFindability" to phoneFindability.wireValue,
                    "alwaysAllowPhoneUsers" to cleanAllow,
                    "lastSeen" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        if (cleanUnameLower.isNotBlank()) {
            db.collection("usernames").document(cleanUnameLower).get()
                .addOnSuccessListener { uDoc ->
                    if (snapGen != sessionGeneration || auth.currentUser?.uid != snapUid) return@addOnSuccessListener
                    val existingOwner = uDoc.getString("uid")?.trim().orEmpty()
                    if (!uDoc.exists() || existingOwner.isBlank() || existingOwner == snapUid) {
                        db.collection("usernames").document(cleanUnameLower)
                            .set(
                                mapOf(
                                    "uid" to snapUid,
                                    "username" to formattedUname
                                ),
                                SetOptions.merge()
                            )
                    }
                }
        }
    }

    fun performConfirmedSignOut() {
        syncAccountBackupToCloud()
        auth.signOut()
        scope.launch { drawerState.close() }
        prefs.edit()
            .putBoolean("signed_in", false)
            .remove("bound_account_uid")
            .apply()
        resetSessionStateForUid("")
        isSignedIn = false
    }

    fun toggleMuteRoom(rId: String) {
        if (rId.isBlank()) return
        if (mutedRooms.contains(rId)) {
            mutedRooms.remove(rId)
        } else {
            mutedRooms.add(rId)
        }
        syncAccountBackupToCloud()
    }

    fun togglePinRoom(rId: String) {
        if (rId.isBlank()) return
        if (pinnedRooms.contains(rId)) {
            pinnedRooms.remove(rId)
        } else {
            pinnedRooms.add(0, rId)
        }
        syncAccountBackupToCloud()
    }

    var passcodeEnabled by remember {
        mutableStateOf(prefs.getBoolean("passcode_enabled", false))
    }
    var savedPasscode by remember {
        mutableStateOf(prefs.getString("passcode_value", "") ?: "")
    }
    var isPasscodeLocked by remember {
        mutableStateOf(prefs.getBoolean("passcode_enabled", false) && !(prefs.getString("passcode_value", "").isNullOrBlank()))
    }
    var passcodeInput by remember { mutableStateOf("") }
    var passcodeError by remember { mutableStateOf<String?>(null) }

    var blockInput by remember { mutableStateOf("") }
    var privacyNotice by remember { mutableStateOf<String?>(null) }

    var autoDeleteMode by remember {
        mutableStateOf(prefs.getString("auto_delete_mode", "OFF") ?: "OFF")
    }

    var showLastSeenToOthers by remember {
        mutableStateOf(prefs.getBoolean("show_last_seen_to_others", true))
    }

    val activeSenderName = displayName.trim().ifBlank {
        auth.currentUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() } ?: "User"
    }

    DisposableEffect(isSignedIn, currentUserId, sessionGeneration) {
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        if (!isSignedIn || auth.currentUser == null || snapUid == "user_local") {
            onDispose {}
        } else {
            val reg = db.collection("stories")
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null || snapGen != sessionGeneration) return@addSnapshotListener
                    val nowMs = System.currentTimeMillis()
                    val activeStories = snap.documents.mapNotNull { doc ->
                        val img64 = doc.getString("storyImageBase64").orEmpty()
                        val ownerId = doc.getString("ownerUid").orEmpty()
                        val createdMs = doc.getLong("createdAtMillis")
                            ?: doc.getTimestamp("createdAt")?.toDate()?.time
                            ?: nowMs
                        val expiresMs = doc.getLong("expiresAtMillis") ?: (createdMs + TWENTY_FOUR_HOURS_MS)
                        if (img64.isBlank() || ownerId.isBlank()) return@mapNotNull null
                        if (nowMs > expiresMs) {
                            try { doc.reference.delete() } catch (_: Exception) {}
                            return@mapNotNull null
                        }
                        if (isUserInBlockedSet(ownerId, blockedUsers)) return@mapNotNull null
                        @Suppress("UNCHECKED_CAST")
                        val viewedBy = (doc.get("viewedBy") as? List<String>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val rawViewerNames = doc.get("viewerNames") as? Map<*, *>
                        val viewerNamesMap: Map<String, String> = rawViewerNames
                            ?.mapNotNull { (k, v) ->
                                val keyStr = k?.toString().orEmpty()
                                val valStr = v?.toString().orEmpty()
                                if (keyStr.isNotBlank() && valStr.isNotBlank()) keyStr to valStr else null
                            }
                            ?.toMap()
                            .orEmpty()
                        PhotoStoryItem(
                            id = doc.id,
                            ownerUid = ownerId,
                            ownerName = doc.getString("ownerName").orEmpty().ifBlank { "User" },
                            ownerUsername = doc.getString("ownerUsername").orEmpty(),
                            ownerAvatarBase64 = doc.getString("ownerAvatarBase64").orEmpty(),
                            storyImageBase64 = img64,
                            caption = doc.getString("caption").orEmpty(),
                            createdAtMillis = createdMs,
                            expiresAtMillis = expiresMs,
                            viewedByUids = viewedBy,
                            viewerNamesMap = viewerNamesMap
                        )
                    }.sortedByDescending { it.createdAtMillis }
                    allFetchedStories.clear()
                    allFetchedStories.addAll(activeStories)
                }
            onDispose { reg.remove() }
        }
    }

    val knownContactKeys = remember(rooms.toList(), directoryProfiles.toList(), currentUserId) {
        val keys = mutableSetOf<String>()
        rooms.forEach { r ->
            val partner = extractDmPartnerUid(r, currentUserId)
            if (!partner.isNullOrBlank() && partner != currentUserId) {
                val norm = normalizeUserKey(partner)
                if (norm.isNotBlank()) {
                    keys.add(norm)
                    keys.add(norm.removePrefix("251"))
                }
            }
        }
        directoryProfiles.forEach { p ->
            if (p.uid != currentUserId) {
                val uKey = normalizeUserKey(p.uid)
                val nKey = normalizeUserKey(p.username)
                if (uKey.isNotBlank()) keys.add(uKey)
                if (nKey.isNotBlank()) keys.add(nKey)
            }
        }
        keys
    }

    val visibleStories = remember(allFetchedStories.toList(), knownContactKeys, currentUserId) {
        allFetchedStories.filter { story ->
            if (story.ownerUid == currentUserId) {
                true
            } else {
                val ownerKey = normalizeUserKey(story.ownerUid)
                val unameKey = normalizeUserKey(story.ownerUsername)
                (ownerKey.isNotBlank() && knownContactKeys.contains(ownerKey)) ||
                    (unameKey.isNotBlank() && knownContactKeys.contains(unameKey))
            }
        }
    }

    fun persistRoomsList() {
        if (!hasLoadedRemoteProfile) return
        val cleanUnique = deduplicateRoomList(rooms.toList(), currentUserId, username)
        rooms.clear()
        rooms.addAll(cleanUnique)
        syncAccountBackupToCloud()
    }

    fun removeRoomFromList(roomIdToRemove: String) {
        if (isFileSaverRoomId(roomIdToRemove)) return
        rooms.removeAll { it == roomIdToRemove }
        pinnedRooms.removeAll { it == roomIdToRemove }
        persistRoomsList()
        if (targetRoomId == roomIdToRemove) targetRoomId = ""
        if (activeRoomId == roomIdToRemove) activeRoomId = ""
    }

    fun clearRoomHistory(rId: String) {
        if (rId.isBlank()) return
        db.collection("rooms").document(rId)
            .collection("messages").get()
            .addOnSuccessListener { snap ->
                snap.documents.forEach { it.reference.delete() }
            }
        db.collection("rooms").document(rId)
            .set(
                mapOf(
                    "lastMessage" to "",
                    "lastSenderId" to "",
                    "lastMessageSeenBy" to emptyList<String>(),
                    "pinnedText" to "",
                    "pinnedSender" to ""
                ),
                SetOptions.merge()
            )
        messagesByRoom[rId]?.clear()
        val prev = roomMetaMap[rId] ?: RoomSummaryMeta()
        roomMetaMap[rId] = prev.copy(
            lastText = "",
            lastTime = "",
            lastSenderId = "",
            lastMessageSeenBy = emptyList(),
            unreadCount = 0,
            pinnedText = "",
            pinnedSender = ""
        )
    }

    fun deleteChatCompletely(rId: String) {
        if (rId.isBlank() || isFileSaverRoomId(rId)) return
        clearRoomHistory(rId)
        db.collection("rooms").document(rId)
            .update("members", FieldValue.arrayRemove(currentUserId))
        removeRoomFromList(rId)
    }

    fun persistBlockedUsers() {
        val clean = blockedUsers.map { normalizeUserKey(it) }.filter { it.isNotBlank() }.distinct()
        blockedUsers.clear()
        blockedUsers.addAll(clean)
        syncAccountBackupToCloud()
    }

    fun navigateBackToRooms() {
        showManageRoomDialog = false
        targetRoomId = ""
        inspectedPeerProfile = null
        profileStatusMessage = null
        roomStatusMessage = null
        roomStatusIsError = false
        dmStatusMessage = null
        activeScreen = "rooms"
    }

    BackHandler(enabled = isSignedIn && !isPasscodeLocked && (drawerState.isOpen || showManageRoomDialog || targetRoomId.isNotBlank() || activeScreen != "rooms")) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else if (showManageRoomDialog) {
            showManageRoomDialog = false
        } else {
            navigateBackToRooms()
        }
    }

    val currentRoomKey = activeRoomId.ifBlank { targetRoomId }
    val isActivelyViewingRoom = targetRoomId.isNotBlank() && targetRoomId == currentRoomKey
    val isCurrentSecretRoom = isSecretRoomId(currentRoomKey)

    LaunchedEffect(isCurrentSecretRoom, isActivelyViewingRoom) {
        setSecretScreenCaptureProtection(activity, false)
    }

    DisposableEffect(Unit) {
        onDispose {
            setSecretScreenCaptureProtection(activity, false)
        }
    }

    LaunchedEffect(isSignedIn, currentUserId, sessionGeneration) {
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        val liveAuthUser = auth.currentUser
        if (isSignedIn && snapUid != "user_local" && liveAuthUser != null && liveAuthUser.uid == snapUid && liveAuthUser.isEmailVerified) {
            ensureFileSaverRoom(db, snapUid)
            if (!rooms.contains(myFileSaverRoomId)) {
                rooms.add(0, myFileSaverRoomId)
            }
            val saverPrev = roomMetaMap[myFileSaverRoomId] ?: RoomSummaryMeta()
            roomMetaMap[myFileSaverRoomId] = saverPrev.copy(
                roomTitle = "File Saver",
                description = "Personal storage for saving photos, notes, and messages.",
                lastText = saverPrev.lastText.ifBlank { "Save photos, notes & files" },
                lastActivityMillis = maxOf(saverPrev.lastActivityMillis, System.currentTimeMillis() - 30_000L)
            )

            db.collection("users").document(snapUid).get()
                .addOnSuccessListener { doc ->
                    if (snapGen != sessionGeneration || auth.currentUser?.uid != snapUid) return@addOnSuccessListener
                    val docOwnerUid = doc.getString("uid")?.trim().orEmpty()
                    val docAuthUid = doc.getString("authUid")?.trim().orEmpty()
                    val isStrictlyOwned = doc.exists() &&
                        (docOwnerUid == snapUid || (docOwnerUid.isBlank() && (docAuthUid.isBlank() || docAuthUid == snapUid)))

                    if (isStrictlyOwned) {
                        val remoteName = doc.getString("displayName").orEmpty().trim()
                        val remoteUser = formatActualUsernameOrEmpty(doc.getString("username"))
                        val remoteBio = doc.getString("bio").orEmpty()
                        val remoteColor = doc.getLong("avatarColorHex")
                        val remotePhone = doc.getString("phoneNumber").orEmpty()
                        val remoteAvatar64 = doc.getString("avatarBase64").orEmpty()
                        val remoteCoins = doc.getLong("coins")?.toInt()

                        userCoins = remoteCoins ?: 100
                        phoneNumber = remotePhone
                        displayName = remoteName.ifBlank {
                            liveAuthUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() } ?: "PulseChat User"
                        }
                        bio = remoteBio
                        avatarColorHex = remoteColor ?: 0xFF22C55E
                        avatarBase64 = remoteAvatar64

                        if (remoteUser.isNotBlank()) {
                            val cleanUKey = normalizeUsernameForLookup(remoteUser)
                            db.collection("usernames").document(cleanUKey).get()
                                .addOnSuccessListener { uMapping ->
                                    if (snapGen != sessionGeneration || auth.currentUser?.uid != snapUid) return@addOnSuccessListener
                                    val uOwner = uMapping.getString("uid")?.trim().orEmpty()
                                    if (!uMapping.exists() || uOwner.isBlank() || uOwner == snapUid) {
                                        username = remoteUser
                                    } else {
                                        ensureUniqueUsernameSuggestion(db, displayName, snapUid, "") { fresh ->
                                            if (snapGen == sessionGeneration && auth.currentUser?.uid == snapUid) {
                                                username = fresh
                                            }
                                        }
                                    }
                                }
                        } else {
                            ensureUniqueUsernameSuggestion(db, displayName, snapUid, "") { suggested ->
                                if (snapGen == sessionGeneration && auth.currentUser?.uid == snapUid && username.isBlank()) {
                                    username = suggested
                                }
                            }
                        }

                        val remoteVisibility = doc.getString("phoneVisibility")
                        phoneVisibility = if (!remoteVisibility.isNullOrBlank()) {
                            PhoneVisibilityMode.fromWire(remoteVisibility)
                        } else {
                            PhoneVisibilityMode.EVERYBODY
                        }

                        val remoteFindability = doc.getString("phoneFindability")
                        phoneFindability = if (!remoteFindability.isNullOrBlank()) {
                            PhoneFindabilityMode.fromWire(remoteFindability)
                        } else {
                            PhoneFindabilityMode.EVERYBODY
                        }

                        @Suppress("UNCHECKED_CAST")
                        val cloudAllow = (doc.get("alwaysAllowPhoneUsers") as? List<String>).orEmpty()
                        alwaysAllowPhoneUsers.clear()
                        alwaysAllowPhoneUsers.addAll(cloudAllow.mapNotNull { normalizeUserKey(it).takeIf { k -> k.isNotBlank() } }.distinct())

                        @Suppress("UNCHECKED_CAST")
                        val cloudRooms = (doc.get("savedRooms") as? List<String>).orEmpty()
                        rooms.clear()
                        rooms.addAll(deduplicateRoomList(cloudRooms + myFileSaverRoomId, snapUid, username))

                        @Suppress("UNCHECKED_CAST")
                        val cloudPinned = (doc.get("pinnedRooms") as? List<String>).orEmpty()
                        pinnedRooms.clear()
                        pinnedRooms.addAll(cloudPinned.map { it.trim() }.filter { it.isNotBlank() }.distinct())

                        @Suppress("UNCHECKED_CAST")
                        val cloudMuted = (doc.get("mutedRooms") as? List<String>).orEmpty()
                        mutedRooms.clear()
                        mutedRooms.addAll(cloudMuted.map { it.trim() }.filter { it.isNotBlank() }.distinct())

                        @Suppress("UNCHECKED_CAST")
                        val cloudBlocked = (doc.get("blockedUsers") as? List<String>).orEmpty()
                        blockedUsers.clear()
                        blockedUsers.addAll(cloudBlocked.map { normalizeUserKey(it) }.filter { it.isNotBlank() }.distinct())
                    } else {
                        displayName = liveAuthUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() } ?: "PulseChat User"
                        ensureUniqueUsernameSuggestion(db, displayName, snapUid, "") { suggested ->
                            if (snapGen == sessionGeneration && auth.currentUser?.uid == snapUid && username.isBlank()) {
                                username = suggested
                            }
                        }
                    }

                    if (!rooms.contains(myFileSaverRoomId)) {
                        rooms.add(0, myFileSaverRoomId)
                    }
                    if (!rooms.contains(GENERAL_PULSE_ROOM_ID)) {
                        rooms.add(1.coerceAtMost(rooms.size), GENERAL_PULSE_ROOM_ID)
                    }

                    hasLoadedRemoteProfile = true

                    ensureGeneralPulseRoom(db, snapUid) {
                        if (snapGen != sessionGeneration) return@ensureGeneralPulseRoom
                        val prev = roomMetaMap[GENERAL_PULSE_ROOM_ID] ?: RoomSummaryMeta()
                        roomMetaMap[GENERAL_PULSE_ROOM_ID] = prev.copy(
                            roomTitle = "General Pulse",
                            description = "Official PulseChat community hub for announcements, updates, and discussions.",
                            rulesText = prev.rulesText.ifBlank { defaultRulesText() },
                            roomKind = ChatRoomKind.GROUP,
                            ownerUid = GENERAL_PULSE_OWNER_ADMIN_UID,
                            admins = (prev.admins + GENERAL_PULSE_OWNER_ADMIN_UID).distinct(),
                            lastText = prev.lastText.ifBlank { GENERAL_PULSE_WELCOME },
                            lastActivityMillis = maxOf(prev.lastActivityMillis, System.currentTimeMillis() - 60_000L)
                        )
                    }

                    syncAccountBackupToCloud()
                }
        }
    }

    DisposableEffect(isSignedIn, currentUserId, sessionGeneration, hasLoadedRemoteProfile) {
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        if (!isSignedIn || !hasLoadedRemoteProfile || snapUid == "user_local" || auth.currentUser == null) {
            onDispose {}
        } else {
            if (!rooms.contains(GENERAL_PULSE_ROOM_ID)) {
                rooms.add(GENERAL_PULSE_ROOM_ID)
            }
            val reg = db.collection("rooms").document(GENERAL_PULSE_ROOM_ID)
                .addSnapshotListener { doc, err ->
                    if (err != null || doc == null || !doc.exists() || snapGen != sessionGeneration) return@addSnapshotListener
                    if (!rooms.contains(GENERAL_PULSE_ROOM_ID)) {
                        rooms.add(GENERAL_PULSE_ROOM_ID)
                    }
                    val title = doc.getString("name").orEmpty().ifBlank { "General Pulse" }
                    val desc = doc.getString("description").orEmpty()
                    val rules = doc.getString("rules").orEmpty()
                    val createdTs = doc.getTimestamp("createdAt")
                    val updatedTs = doc.getTimestamp("updatedAt") ?: createdTs
                    val owner = doc.getString("ownerUid").orEmpty().ifBlank { GENERAL_PULSE_OWNER_ADMIN_UID }
                    @Suppress("UNCHECKED_CAST")
                    val adminsRaw = (doc.get("admins") as? List<String>).orEmpty()
                    val admins = (adminsRaw + GENERAL_PULSE_OWNER_ADMIN_UID).filter { it.isNotBlank() }.distinct()
                    @Suppress("UNCHECKED_CAST")
                    val moderators = (doc.get("moderators") as? List<String>).orEmpty()
                    @Suppress("UNCHECKED_CAST")
                    val membersRaw = (doc.get("members") as? List<String>).orEmpty()
                    val members = (membersRaw + snapUid + GENERAL_PULSE_OWNER_ADMIN_UID).filter { it.isNotBlank() }.distinct()
                    val pText = doc.getString("pinnedText").orEmpty()
                    val pSender = doc.getString("pinnedSender").orEmpty()
                    val lastDocText = doc.getString("lastMessage").orEmpty()
                    val lastSender = doc.getString("lastSenderId").orEmpty()
                    @Suppress("UNCHECKED_CAST")
                    val lastSeenList = (doc.get("lastMessageSeenBy") as? List<String>).orEmpty()
                    val prev = roomMetaMap[GENERAL_PULSE_ROOM_ID] ?: RoomSummaryMeta()
                    roomMetaMap[GENERAL_PULSE_ROOM_ID] = prev.copy(
                        roomTitle = title,
                        description = desc,
                        rulesText = rules,
                        createdDateLabel = formatCreatedDate(createdTs),
                        onlineCount = estimateOnlineCount(members.size, updatedTs),
                        lastText = lastDocText.ifBlank { prev.lastText },
                        lastTime = if (updatedTs != null) formatTimestampTime(updatedTs) else prev.lastTime,
                        lastSenderId = lastSender.ifBlank { prev.lastSenderId },
                        lastMessageSeenBy = if (lastSeenList.isNotEmpty()) lastSeenList else prev.lastMessageSeenBy,
                        lastActivityMillis = maxOf(prev.lastActivityMillis, updatedTs?.toDate()?.time ?: System.currentTimeMillis()),
                        roomKind = ChatRoomKind.GROUP,
                        ownerUid = owner,
                        admins = admins,
                        moderators = moderators,
                        members = members,
                        pinnedText = pText,
                        pinnedSender = pSender
                    )
                }
            onDispose { reg.remove() }
        }
    }

    // Search/Discovery listener for non-direct groups & channels so users can find and join them easily
    DisposableEffect(isSignedIn, currentUserId, sessionGeneration) {
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        if (!isSignedIn || auth.currentUser == null || snapUid == "user_local") {
            onDispose {}
        } else {
            val reg = db.collection("rooms")
                .limit(60)
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null || snapGen != sessionGeneration) return@addSnapshotListener
                    val discoverList = snap.documents.mapNotNull { doc ->
                        val rId = (doc.getString("roomId") ?: doc.id).trim()
                        if (rId.isBlank() || isFileSaverRoomId(rId)) return@mapNotNull null
                        val isPrivate = doc.getBoolean("isPrivate") ?: false
                        val isDirect = doc.getBoolean("isDirectOneToOne") ?: (rId.startsWith("dm_") || rId.startsWith("secret_"))
                        if (isPrivate || isDirect) return@mapNotNull null
                        val title = doc.getString("name").orEmpty().ifBlank { rId }
                        val desc = doc.getString("description").orEmpty()
                        val kind = ChatRoomKind.fromWire(doc.getString("type"))
                        val owner = doc.getString("ownerUid").orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val members = (doc.get("members") as? List<String>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val subs = (doc.get("subscribers") as? List<String>).orEmpty()
                        val combinedMembers = (members + subs + owner).filter { it.isNotBlank() }.distinct()
                        val meta = RoomSummaryMeta(
                            roomTitle = title,
                            description = desc,
                            roomKind = kind,
                            ownerUid = owner,
                            members = combinedMembers,
                            lastText = doc.getString("lastMessage").orEmpty()
                        )
                        if (!roomMetaMap.containsKey(rId)) {
                            roomMetaMap[rId] = meta
                        }
                        rId to meta
                    }
                    publicDiscoverRooms.clear()
                    publicDiscoverRooms.addAll(discoverList)
                }
            onDispose { reg.remove() }
        }
    }

    DisposableEffect(isSignedIn, currentUserId, sessionGeneration) {
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        if (!isSignedIn || auth.currentUser == null || snapUid == "user_local") {
            onDispose {}
        } else {
            val reg = db.collection("users")
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null || snapGen != sessionGeneration) return@addSnapshotListener
                    val list = snap.documents.mapNotNull { doc ->
                        val uid = (doc.getString("uid") ?: doc.id).trim()
                        if (uid.isBlank() || uid == snapUid) return@mapNotNull null
                        val formattedUname = formatActualUsernameOrEmpty(doc.getString("username"))
                        val dName = doc.getString("displayName").orEmpty().trim()
                            .ifBlank { formattedUname.removePrefix("@").ifBlank { "PulseChat User" } }
                        val visibility = PhoneVisibilityMode.fromWire(
                            doc.getString("phoneVisibility")
                                ?: if (doc.getBoolean("showPhoneToOthers") == false) "nobody" else "everybody"
                        )
                        val findability = PhoneFindabilityMode.fromWire(doc.getString("phoneFindability"))
                        @Suppress("UNCHECKED_CAST")
                        val allowList = (doc.get("alwaysAllowPhoneUsers") as? List<String>).orEmpty()
                        val showLastSeen = doc.getBoolean("showLastSeenToOthers") ?: true
                        val phoneRaw = doc.getString("phoneNumber").orEmpty()
                        val canSeePhone = canViewerSeePhone(
                            visibility = visibility,
                            alwaysAllowList = allowList,
                            knownContactKeys = knownContactKeys
                        )
                        val formattedPhone = if (!canSeePhone) {
                            "Hidden by privacy"
                        } else {
                            formatPhoneForDisplay(phoneRaw)
                        }
                        val lastSeenText = if (!showLastSeen) {
                            "last seen hidden"
                        } else {
                            formatLastSeenText(doc.getTimestamp("lastSeen"))
                        }
                        val uBio = doc.getString("bio").orEmpty().ifBlank { "PulseChat user" }
                        val colorHex = doc.getLong("avatarColorHex") ?: 0xFF3B82F6
                        val pAvatar64 = doc.getString("avatarBase64").orEmpty()
                        TelegramProfileInfo(
                            uid = uid,
                            displayName = dName,
                            username = formattedUname,
                            phoneNumber = formattedPhone,
                            bio = uBio,
                            coins = null,
                            avatarColorHex = colorHex,
                            avatarBase64 = pAvatar64,
                            isCurrentUser = false,
                            lastSeenLabel = lastSeenText,
                            showPhoneToOthers = canSeePhone,
                            showLastSeenToOthers = showLastSeen,
                            phoneVisibility = visibility,
                            phoneFindability = findability,
                            alwaysAllowPhoneUsers = allowList
                        )
                    }
                    directoryProfiles.clear()
                    directoryProfiles.addAll(list)
                }
            onDispose { reg.remove() }
        }
    }

    LaunchedEffect(rooms.toList(), currentUserId, sessionGeneration) {
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        if (!isSignedIn || auth.currentUser == null || snapUid == "user_local") return@LaunchedEffect
        deduplicateRoomList(rooms.toList(), snapUid, username).forEach { rId ->
            if (isFileSaverRoomId(rId)) {
                val prev = roomMetaMap[rId] ?: RoomSummaryMeta()
                roomMetaMap[rId] = prev.copy(
                    roomTitle = "File Saver",
                    description = "Personal storage for saving photos, notes, and messages."
                )
            } else {
                val partnerId = extractDmPartnerUid(rId, snapUid)
                if (!partnerId.isNullOrBlank()) {
                    db.collection("users").document(partnerId).get()
                        .addOnSuccessListener { uDoc ->
                            if (snapGen != sessionGeneration) return@addOnSuccessListener
                            val pName = uDoc.getString("displayName").orEmpty().trim()
                            val pUser = formatActualUsernameOrEmpty(uDoc.getString("username"))
                            val pAvatar = uDoc.getString("avatarBase64").orEmpty()
                            val effectiveName = pName.ifBlank { pUser.removePrefix("@").ifBlank { "PulseChat User" } }
                            val prev = roomMetaMap[rId] ?: RoomSummaryMeta()
                            roomMetaMap[rId] = prev.copy(peerLabel = effectiveName, peerAvatarBase64 = pAvatar)
                        }
                }
            }
            db.collection("rooms").document(rId).get()
                .addOnSuccessListener { rDoc ->
                    if (snapGen != sessionGeneration) return@addOnSuccessListener
                    if (rDoc.exists()) {
                        val title = if (isFileSaverRoomId(rId)) "File Saver" else rDoc.getString("name").orEmpty()
                        val desc = rDoc.getString("description").orEmpty()
                        val rules = rDoc.getString("rules").orEmpty()
                        val createdTs = rDoc.getTimestamp("createdAt")
                        val updatedTs = rDoc.getTimestamp("updatedAt") ?: createdTs
                        val createdStr = formatCreatedDate(createdTs)
                        val kind = ChatRoomKind.fromWire(rDoc.getString("type"))
                        val owner = rDoc.getString("ownerUid").orEmpty().ifBlank {
                            if (rId == GENERAL_PULSE_ROOM_ID) GENERAL_PULSE_OWNER_ADMIN_UID else ""
                        }
                        @Suppress("UNCHECKED_CAST")
                        val adminsRaw = (rDoc.get("admins") as? List<String>).orEmpty()
                        val admins = if (rId == GENERAL_PULSE_ROOM_ID) {
                            (adminsRaw + GENERAL_PULSE_OWNER_ADMIN_UID).distinct()
                        } else {
                            adminsRaw
                        }
                        @Suppress("UNCHECKED_CAST")
                        val moderators = (rDoc.get("moderators") as? List<String>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val members = (rDoc.get("members") as? List<String>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val subs = (rDoc.get("subscribers") as? List<String>).orEmpty()
                        val combinedMembers = (members + subs + owner).filter { it.isNotBlank() }.distinct()
                        val onlineEst = estimateOnlineCount(combinedMembers.size, updatedTs)
                        val pText = rDoc.getString("pinnedText").orEmpty()
                        val pSender = rDoc.getString("pinnedSender").orEmpty()
                        val lastDocText = rDoc.getString("lastMessage").orEmpty()
                        val lastDocSender = rDoc.getString("lastSenderId").orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val lastDocSeen = (rDoc.get("lastMessageSeenBy") as? List<String>).orEmpty()
                        val prev = roomMetaMap[rId] ?: RoomSummaryMeta()
                        val actMillis = maxOf(prev.lastActivityMillis, updatedTs?.toDate()?.time ?: 0L)
                        roomMetaMap[rId] = prev.copy(
                            roomTitle = title,
                            description = desc,
                            rulesText = rules,
                            createdDateLabel = createdStr,
                            onlineCount = onlineEst,
                            lastText = prev.lastText.ifBlank { lastDocText },
                            lastTime = prev.lastTime.ifBlank { formatTimestampTime(updatedTs) },
                            lastSenderId = prev.lastSenderId.ifBlank { lastDocSender },
                            lastMessageSeenBy = if (prev.lastMessageSeenBy.isNotEmpty()) prev.lastMessageSeenBy else lastDocSeen,
                            lastActivityMillis = actMillis,
                            roomKind = kind,
                            ownerUid = owner,
                            admins = admins,
                            moderators = moderators,
                            members = combinedMembers,
                            pinnedText = pText,
                            pinnedSender = pSender
                        )
                    }
                }
            db.collection("rooms").document(rId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .get()
                .addOnSuccessListener { snap ->
                    if (snapGen != sessionGeneration) return@addOnSuccessListener
                    val latest = snap.documents.firstOrNull()
                    val unreadInRoom = if (isFileSaverRoomId(rId) || rId == currentRoomKey) {
                        0
                    } else {
                        snap.documents.count { mDoc ->
                            val sId = mDoc.getString("senderId").orEmpty()
                            @Suppress("UNCHECKED_CAST")
                            val seen = (mDoc.get("seenBy") as? List<String>).orEmpty()
                            sId.isNotBlank() && sId != snapUid && !seen.contains(snapUid)
                        }
                    }
                    val prev = roomMetaMap[rId] ?: RoomSummaryMeta()
                    if (latest != null) {
                        val lastMsgText = latest.getString("text").orEmpty()
                        val lastImg = latest.getString("imageBase64").orEmpty()
                        val preview = if (lastMsgText.isBlank() && lastImg.isNotBlank()) "📷 Photo" else lastMsgText
                        val latestTs = latest.getTimestamp("createdAt")
                        val lastMsgTime = formatTimestampTime(latestTs)
                        val latestSenderId = latest.getString("senderId").orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val latestSeenBy = (latest.get("seenBy") as? List<String>).orEmpty()
                        roomMetaMap[rId] = prev.copy(
                            lastText = preview,
                            lastTime = lastMsgTime,
                            lastSenderId = latestSenderId,
                            lastMessageSeenBy = latestSeenBy,
                            lastActivityMillis = maxOf(prev.lastActivityMillis, latestTs?.toDate()?.time ?: System.currentTimeMillis()),
                            unreadCount = unreadInRoom
                        )
                    } else {
                        roomMetaMap[rId] = prev.copy(unreadCount = unreadInRoom)
                    }
                }
        }
    }

    DisposableEffect(isSignedIn, currentUserId, sessionGeneration, hasLoadedRemoteProfile, notificationsEnabled, isActivelyViewingRoom, currentRoomKey) {
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        if (!isSignedIn || !hasLoadedRemoteProfile || snapUid == "user_local" || auth.currentUser == null) {
            onDispose {}
        } else {
            if (!rooms.contains(GENERAL_PULSE_ROOM_ID)) {
                rooms.add(GENERAL_PULSE_ROOM_ID)
            }
            val reg = db.collection("rooms")
                .whereArrayContains("members", snapUid)
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null || snapGen != sessionGeneration) return@addSnapshotListener
                    var changed = false
                    snap.documents.forEach { doc ->
                        val rawRoomId = (doc.getString("roomId") ?: doc.id).trim()
                        if (rawRoomId.isNotBlank()) {
                            if (isFileSaverRoomId(rawRoomId) && rawRoomId != myFileSaverRoomId) {
                                return@forEach
                            }
                            if (isSelfDirectRoom(rawRoomId, snapUid, username)) {
                                return@forEach
                            }
                            val partnerId = extractDmPartnerUid(rawRoomId, snapUid)
                            val roomId = if (rawRoomId.startsWith("dm_") || rawRoomId.startsWith("secret_")) {
                                if (!partnerId.isNullOrBlank()) {
                                    canonicalDirectRoomId(snapUid, partnerId).ifBlank { rawRoomId }
                                } else {
                                    rawRoomId
                                }
                            } else {
                                rawRoomId
                            }
                            val title = if (isFileSaverRoomId(roomId)) "File Saver" else doc.getString("name").orEmpty()
                            val desc = doc.getString("description").orEmpty()
                            val rules = doc.getString("rules").orEmpty()
                            val createdTs = doc.getTimestamp("createdAt")
                            val updatedTs = doc.getTimestamp("updatedAt") ?: createdTs
                            val createdStr = formatCreatedDate(createdTs)
                            val kind = ChatRoomKind.fromWire(doc.getString("type"))
                            val owner = doc.getString("ownerUid").orEmpty().ifBlank {
                                if (roomId == GENERAL_PULSE_ROOM_ID) GENERAL_PULSE_OWNER_ADMIN_UID else ""
                            }
                            @Suppress("UNCHECKED_CAST")
                            val adminsRaw = (doc.get("admins") as? List<String>).orEmpty()
                            val admins = if (roomId == GENERAL_PULSE_ROOM_ID) {
                                (adminsRaw + GENERAL_PULSE_OWNER_ADMIN_UID).distinct()
                            } else {
                                adminsRaw
                            }
                            @Suppress("UNCHECKED_CAST")
                            val moderators = (doc.get("moderators") as? List<String>).orEmpty()
                            @Suppress("UNCHECKED_CAST")
                            val members = (doc.get("members") as? List<String>).orEmpty()
                            @Suppress("UNCHECKED_CAST")
                            val subs = (doc.get("subscribers") as? List<String>).orEmpty()
                            val combinedMembers = (members + subs + owner).filter { it.isNotBlank() }.distinct()
                            val onlineEst = estimateOnlineCount(combinedMembers.size, updatedTs)
                            val pText = doc.getString("pinnedText").orEmpty()
                            val pSender = doc.getString("pinnedSender").orEmpty()
                            val lastDocText = doc.getString("lastMessage").orEmpty()
                            val lastSenderId = doc.getString("lastSenderId").orEmpty()
                            val lastSenderName = doc.getString("lastSenderName").orEmpty()
                            @Suppress("UNCHECKED_CAST")
                            val lastSeenBy = (doc.get("lastMessageSeenBy") as? List<String>).orEmpty()
                            val prev = roomMetaMap[roomId] ?: RoomSummaryMeta()
                            val newMillis = maxOf(prev.lastActivityMillis, updatedTs?.toDate()?.time ?: System.currentTimeMillis())
                            val isNewIncomingMessage = !isFileSaverRoomId(roomId) &&
                                lastDocText.isNotBlank() &&
                                lastDocText != prev.lastText &&
                                lastSenderId.isNotBlank() &&
                                lastSenderId != snapUid &&
                                !isUserInBlockedSet(lastSenderId, blockedUsers) &&
                                !mutedRooms.contains(roomId)
                            val updatedUnread = if (isFileSaverRoomId(roomId) || (isActivelyViewingRoom && currentRoomKey == roomId)) {
                                0
                            } else if (isNewIncomingMessage) {
                                prev.unreadCount + 1
                            } else {
                                prev.unreadCount
                            }

                            roomMetaMap[roomId] = prev.copy(
                                roomTitle = title,
                                description = desc,
                                rulesText = rules,
                                createdDateLabel = createdStr,
                                onlineCount = onlineEst,
                                lastText = if (lastDocText.isNotBlank()) lastDocText else prev.lastText,
                                lastTime = if (updatedTs != null) formatTimestampTime(updatedTs) else prev.lastTime,
                                lastSenderId = lastSenderId.ifBlank { prev.lastSenderId },
                                lastMessageSeenBy = if (lastSeenBy.isNotEmpty()) lastSeenBy else prev.lastMessageSeenBy,
                                lastActivityMillis = newMillis,
                                unreadCount = updatedUnread,
                                roomKind = kind,
                                ownerUid = owner,
                                admins = admins,
                                moderators = moderators,
                                members = combinedMembers,
                                pinnedText = pText,
                                pinnedSender = pSender
                            )

                            if (isNewIncomingMessage && notificationsEnabled) {
                                val sig = "$roomId:${newMillis}:$lastDocText"
                                if (!seenNotifiedSignatures.contains(sig)) {
                                    seenNotifiedSignatures.add(sig)
                                    val roomLabel = formatRoomDisplayLabel(
                                        roomId = roomId,
                                        myUid = snapUid,
                                        resolvedPeerLabel = prev.peerLabel,
                                        customTitle = title
                                    )
                                    val bannerTitle = if (lastSenderName.isNotBlank()) {
                                        "$lastSenderName • $roomLabel"
                                    } else {
                                        roomLabel
                                    }
                                    if (!isActivelyViewingRoom || currentRoomKey != roomId) {
                                        inAppBanner = InAppNotificationBanner(
                                            id = sig,
                                            roomId = roomId,
                                            title = bannerTitle,
                                            body = lastDocText
                                        )
                                        postSystemMessageNotification(
                                            context = context,
                                            roomId = roomId,
                                            senderOrTitle = bannerTitle,
                                            messageText = lastDocText,
                                            notifIdSeed = roomId.hashCode()
                                        )
                                    }
                                }
                            }

                            if (!rooms.contains(roomId)) {
                                rooms.add(roomId)
                                changed = true
                            }
                        }
                    }
                    if (changed) {
                        persistRoomsList()
                    }
                }
            onDispose { reg.remove() }
        }
    }

    DisposableEffect(currentRoomKey, currentUserId, isSignedIn, sessionGeneration) {
        val snapGen = sessionGeneration
        if (!isSignedIn || currentRoomKey.isBlank() || currentUserId == "user_local" || auth.currentUser == null) {
            onDispose {}
        } else {
            val reg = db.collection("rooms")
                .document(currentRoomKey)
                .collection("calls")
                .document("active_call")
                .addSnapshotListener { doc, err ->
                    if (err != null || doc == null || !doc.exists() || snapGen != sessionGeneration) {
                        activeCallSession = null
                        return@addSnapshotListener
                    }
                    val status = doc.getString("status").orEmpty()
                    if (status == "ended" || status == "declined" || status.isBlank()) {
                        activeCallSession = null
                    } else {
                        activeCallSession = ActiveCallSession(
                            roomId = doc.getString("roomId").orEmpty().ifBlank { currentRoomKey },
                            callerUid = doc.getString("callerUid").orEmpty(),
                            callerName = doc.getString("callerName").orEmpty(),
                            calleeUid = doc.getString("calleeUid").orEmpty(),
                            callType = doc.getString("callType").orEmpty().ifBlank { "audio" },
                            status = status,
                            startedAtMillis = doc.getLong("startedAtMillis") ?: System.currentTimeMillis()
                        )
                    }
                }
            onDispose { reg.remove() }
        }
    }

    fun launchPrivateChat(
        rawTarget: String,
        secretMode: Boolean = false,
        fallbackUid: String? = null,
        fallbackDisplayName: String? = null
    ) {
        if (isUserInBlockedSet(rawTarget, blockedUsers) || (!fallbackUid.isNullOrBlank() && isUserInBlockedSet(fallbackUid, blockedUsers))) {
            dmStatusMessage = "This user is blocked. Unblock in Settings to restore chat."
            return
        }
        openDirectOrSecretChatByUsername(
            db = db,
            currentUserId = currentUserId,
            rawUsername = rawTarget,
            isSecret = false,
            fallbackUid = fallbackUid,
            fallbackDisplayName = fallbackDisplayName,
            onRoomReady = { finalRoomId, labelName, _ ->
                if (isSelfDirectRoom(finalRoomId, currentUserId, username)) {
                    dmStatusMessage = "Your own account is shown in your profile and File Saver."
                    return@openDirectOrSecretChatByUsername
                }
                if (isUserInBlockedSet(labelName, blockedUsers)) {
                    dmStatusMessage = "This user is blocked. Unblock in Settings to restore chat."
                    return@openDirectOrSecretChatByUsername
                }
                val partnerUid = extractDmPartnerUid(finalRoomId, currentUserId).orEmpty()
                openPrivateRoomSafely(
                    db = db,
                    roomId = finalRoomId,
                    currentUid = currentUserId,
                    partnerUid = partnerUid,
                    onAllowed = { allowedRoomId ->
                        dmStatusMessage = null
                        val cleanPeerName = labelName.substringBefore(" (@").trim().ifBlank { labelName }
                        val prev = roomMetaMap[allowedRoomId] ?: RoomSummaryMeta()
                        roomMetaMap[allowedRoomId] = prev.copy(
                            peerLabel = cleanPeerName,
                            unreadCount = 0,
                            lastActivityMillis = maxOf(prev.lastActivityMillis, System.currentTimeMillis())
                        )
                        if (!rooms.contains(allowedRoomId)) {
                            rooms.add(allowedRoomId)
                            persistRoomsList()
                        }
                        inspectedPeerProfile = null
                        activeScreen = "rooms"
                        activeRoomId = allowedRoomId
                        targetRoomId = allowedRoomId
                    },
                    onDenied = { deniedReason ->
                        dmStatusMessage = deniedReason
                    }
                )
            },
            onError = { err ->
                dmStatusMessage = err
            }
        )
    }

    fun joinOrOpenDiscoverRoom(cleanRoomId: String, meta: RoomSummaryMeta?) {
        if (cleanRoomId.isBlank() || isFileSaverRoomId(cleanRoomId)) return
        db.collection("rooms").document(cleanRoomId)
            .set(
                mapOf(
                    "members" to FieldValue.arrayUnion(currentUserId),
                    "subscribers" to FieldValue.arrayUnion(currentUserId),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        val prev = roomMetaMap[cleanRoomId] ?: RoomSummaryMeta()
        roomMetaMap[cleanRoomId] = prev.copy(
            roomTitle = meta?.roomTitle.orEmpty().ifBlank { prev.roomTitle.ifBlank { cleanRoomId } },
            description = meta?.description.orEmpty().ifBlank { prev.description },
            roomKind = meta?.roomKind ?: prev.roomKind,
            ownerUid = meta?.ownerUid.orEmpty().ifBlank { prev.ownerUid },
            members = (prev.members + meta?.members.orEmpty() + currentUserId).distinct(),
            unreadCount = 0,
            lastActivityMillis = maxOf(prev.lastActivityMillis, System.currentTimeMillis())
        )
        if (!rooms.contains(cleanRoomId)) {
            rooms.add(cleanRoomId)
            persistRoomsList()
        }
        roomStatusIsError = false
        roomStatusMessage = null
        activeScreen = "rooms"
        activeRoomId = cleanRoomId
        targetRoomId = cleanRoomId
    }

    fun createOrOpenTypedRoomAction(rawRoomName: String, kind: ChatRoomKind, rawDescription: String, rawRules: String) {
        val roomName = rawRoomName.trim().ifBlank {
            if (kind == ChatRoomKind.CHANNEL) "PulseChannel" else "PulseGroup"
        }
        val welcome = if (kind == ChatRoomKind.CHANNEL) {
            "Welcome to channel $roomName"
        } else {
            "Start the conversation in this group"
        }
        createUniqueTypedRoom(
            db = db,
            uid = currentUserId,
            senderName = activeSenderName,
            rawRoomName = roomName,
            kind = kind,
            descriptionText = rawDescription,
            rulesText = rawRules,
            welcomeMessage = welcome
        ) { ok, createdId, msg ->
            if (ok && createdId.isNotBlank()) {
                roomStatusIsError = false
                roomStatusMessage = null
                newRoomDescriptionInput = ""
                newRoomRulesInput = defaultRulesText()
                val prev = roomMetaMap[createdId] ?: RoomSummaryMeta()
                roomMetaMap[createdId] = prev.copy(
                    roomTitle = roomName,
                    description = rawDescription.trim(),
                    rulesText = rawRules.trim().ifBlank { defaultRulesText() },
                    createdDateLabel = formatCreatedDate(null),
                    onlineCount = 1,
                    lastText = welcome,
                    lastTime = formatTimestampTime(Timestamp.now()),
                    lastSenderId = currentUserId,
                    lastMessageSeenBy = listOf(currentUserId),
                    lastActivityMillis = System.currentTimeMillis(),
                    unreadCount = 0,
                    roomKind = kind,
                    ownerUid = currentUserId,
                    admins = listOf(currentUserId),
                    moderators = emptyList(),
                    members = listOf(currentUserId)
                )
                if (!rooms.contains(createdId)) {
                    rooms.add(createdId)
                    persistRoomsList()
                }
                activeRoomId = createdId
                targetRoomId = createdId
            } else {
                roomStatusIsError = true
                roomStatusMessage = msg
            }
        }
    }

    val typingByRoom = remember { mutableStateMapOf<String, List<String>>() }
    val seenByMap = remember { mutableStateMapOf<String, List<String>>() }
    val reactionsMap = remember { mutableStateMapOf<String, Map<String, List<String>>>() }
    val editedIds = remember { mutableStateMapOf<String, Boolean>() }
    val replyMap = remember { mutableStateMapOf<String, Pair<String, String>>() }

    LaunchedEffect(isActivelyViewingRoom, currentRoomKey, composerText, currentUserId, sessionGeneration) {
        if (currentRoomKey.isNotBlank() && !isFileSaverRoomId(currentRoomKey) && currentUserId.isNotBlank() && currentUserId != "user_local" && auth.currentUser != null) {
            val roomDoc = db.collection("rooms").document(currentRoomKey)
            if (isActivelyViewingRoom && composerText.isNotBlank()) {
                roomDoc.set(
                    mapOf("typingUsers" to FieldValue.arrayUnion(currentUserId)),
                    SetOptions.merge()
                )
            } else {
                roomDoc.set(
                    mapOf("typingUsers" to FieldValue.arrayRemove(currentUserId)),
                    SetOptions.merge()
                )
            }
        }
    }

    DisposableEffect(currentRoomKey, currentUserId, isActivelyViewingRoom, autoDeleteMode, sessionGeneration) {
        val snapGen = sessionGeneration
        val snapUid = currentUserId
        if (currentRoomKey.isBlank() || auth.currentUser == null || snapUid == "user_local") {
            onDispose {}
        } else {
            val list = messagesByRoom.getOrPut(currentRoomKey) { mutableStateListOf() }
            val roomListener = db.collection("rooms")
                .document(currentRoomKey)
                .addSnapshotListener { roomSnap, _ ->
                    if (snapGen != sessionGeneration) return@addSnapshotListener
                    val title = if (isFileSaverRoomId(currentRoomKey)) "File Saver" else roomSnap?.getString("name").orEmpty()
                    val desc = roomSnap?.getString("description").orEmpty()
                    val rules = roomSnap?.getString("rules").orEmpty()
                    val createdTs = roomSnap?.getTimestamp("createdAt")
                    val updatedTs = roomSnap?.getTimestamp("updatedAt") ?: createdTs
                    val createdStr = formatCreatedDate(createdTs)
                    val kind = ChatRoomKind.fromWire(roomSnap?.getString("type"))
                    val owner = roomSnap?.getString("ownerUid").orEmpty().ifBlank {
                        if (currentRoomKey == GENERAL_PULSE_ROOM_ID) GENERAL_PULSE_OWNER_ADMIN_UID else ""
                    }
                    @Suppress("UNCHECKED_CAST")
                    val typers = (roomSnap?.get("typingUsers") as? List<String>).orEmpty()
                    @Suppress("UNCHECKED_CAST")
                    val adminsRaw = (roomSnap?.get("admins") as? List<String>).orEmpty()
                    val admins = if (currentRoomKey == GENERAL_PULSE_ROOM_ID) {
                        (adminsRaw + GENERAL_PULSE_OWNER_ADMIN_UID).distinct()
                    } else {
                        adminsRaw
                    }
                    @Suppress("UNCHECKED_CAST")
                    val moderators = (roomSnap?.get("moderators") as? List<String>).orEmpty()
                    @Suppress("UNCHECKED_CAST")
                    val members = (roomSnap?.get("members") as? List<String>).orEmpty()
                    @Suppress("UNCHECKED_CAST")
                    val subs = (roomSnap?.get("subscribers") as? List<String>).orEmpty()
                    val combinedMembers = (members + subs + owner).filter { it.isNotBlank() }.distinct()
                    val onlineEst = estimateOnlineCount(combinedMembers.size, updatedTs)
                    val pText = roomSnap?.getString("pinnedText").orEmpty()
                    val pSender = roomSnap?.getString("pinnedSender").orEmpty()
                    val prev = roomMetaMap[currentRoomKey] ?: RoomSummaryMeta()
                    roomMetaMap[currentRoomKey] = prev.copy(
                        roomTitle = title,
                        description = desc,
                        rulesText = rules,
                        createdDateLabel = createdStr,
                        onlineCount = onlineEst,
                        lastActivityMillis = maxOf(prev.lastActivityMillis, updatedTs?.toDate()?.time ?: 0L),
                        unreadCount = if (isActivelyViewingRoom) 0 else prev.unreadCount,
                        roomKind = kind,
                        ownerUid = owner,
                        admins = admins,
                        moderators = moderators,
                        members = combinedMembers,
                        pinnedText = pText,
                        pinnedSender = pSender
                    )
                    typingByRoom[currentRoomKey] = typers
                }

            val windowMs = autoDeleteWindowMs(autoDeleteMode)
            val cutoffMs = windowMs?.let { System.currentTimeMillis() - it }

            val registration = db.collection("rooms")
                .document(currentRoomKey)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || snapGen != sessionGeneration) return@addSnapshotListener
                    val synced = snapshot.documents.mapNotNull { doc ->
                        val text = doc.getString("text") ?: ""
                        val img64 = doc.getString("imageBase64") ?: ""
                        if (text.isBlank() && img64.isBlank()) return@mapNotNull null
                        val senderId = doc.getString("senderId") ?: ""
                        if (isUserInBlockedSet(senderId, blockedUsers)) return@mapNotNull null

                        val createdAt = doc.getTimestamp("createdAt")
                        if (cutoffMs != null && createdAt != null && createdAt.toDate().time < cutoffMs) {
                            doc.reference.delete()
                            return@mapNotNull null
                        }

                        imageByMessageId[doc.id] = img64

                        val senderName = doc.getString("senderName") ?: "User"
                        val edited = doc.getBoolean("edited") ?: false
                        val replyToSender = doc.getString("replyToSender")
                        val replyToText = doc.getString("replyToText")

                        @Suppress("UNCHECKED_CAST")
                        val rawSeenBy = (doc.get("seenBy") as? List<String>).orEmpty()
                        val effectiveSeenBy = if (isActivelyViewingRoom &&
                            senderId.isNotBlank() &&
                            senderId != snapUid &&
                            !rawSeenBy.contains(snapUid)
                        ) {
                            doc.reference.update("seenBy", FieldValue.arrayUnion(snapUid))
                            rawSeenBy + snapUid
                        } else {
                            rawSeenBy
                        }
                        seenByMap[doc.id] = effectiveSeenBy
                        editedIds[doc.id] = edited

                        if (!replyToText.isNullOrBlank()) {
                            replyMap[doc.id] = (replyToSender.orEmpty().ifBlank { "User" }) to replyToText
                        } else {
                            replyMap.remove(doc.id)
                        }

                        @Suppress("UNCHECKED_CAST")
                        val rawReactions = doc.get("reactions") as? Map<String, Any?>
                        val parsedReactions: Map<String, List<String>> = rawReactions
                            ?.mapNotNull { (k, v) ->
                                @Suppress("UNCHECKED_CAST")
                                val users = (v as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                                if (k.isNotBlank()) k to users else null
                            }
                            ?.toMap()
                            .orEmpty()
                        reactionsMap[doc.id] = parsedReactions

                        RoomMessage(
                            id = doc.id,
                            senderId = senderId,
                            senderName = senderName,
                            text = text,
                            createdAt = createdAt
                        )
                    }
                    list.clear()
                    list.addAll(synced)
                    val computedUnread = if (isFileSaverRoomId(currentRoomKey) || isActivelyViewingRoom) {
                        0
                    } else {
                        synced.count { m ->
                            m.senderId.isNotBlank() &&
                                m.senderId != snapUid &&
                                !(seenByMap[m.id]?.contains(snapUid) == true)
                        }
                    }
                    val lastDoc = snapshot.documents.lastOrNull()
                    val prev = roomMetaMap[currentRoomKey] ?: RoomSummaryMeta()
                    if (lastDoc != null) {
                        val lTs = lastDoc.getTimestamp("createdAt")
                        val lText = lastDoc.getString("text").orEmpty()
                        val lImg = lastDoc.getString("imageBase64").orEmpty()
                        val lPreview = if (lText.isBlank() && lImg.isNotBlank()) "📷 Photo" else lText
                        val lSender = lastDoc.getString("senderId").orEmpty()
                        val lSeen = seenByMap[lastDoc.id].orEmpty()
                        if (!isFileSaverRoomId(currentRoomKey) && lSender == snapUid && lSeen.any { it != snapUid }) {
                            db.collection("rooms").document(currentRoomKey)
                                .set(mapOf("lastMessageSeenBy" to lSeen), SetOptions.merge())
                        }
                        roomMetaMap[currentRoomKey] = prev.copy(
                            lastText = lPreview,
                            lastTime = formatTimestampTime(lTs),
                            lastSenderId = lSender,
                            lastMessageSeenBy = lSeen,
                            lastActivityMillis = maxOf(prev.lastActivityMillis, lTs?.toDate()?.time ?: System.currentTimeMillis()),
                            unreadCount = computedUnread
                        )
                    } else {
                        roomMetaMap[currentRoomKey] = prev.copy(unreadCount = computedUnread)
                    }
                }
            onDispose {
                if (!isFileSaverRoomId(currentRoomKey) && auth.currentUser?.uid == snapUid) {
                    db.collection("rooms").document(currentRoomKey)
                        .set(
                            mapOf("typingUsers" to FieldValue.arrayRemove(snapUid)),
                            SetOptions.merge()
                        )
                }
                roomListener.remove()
                registration.remove()
            }
        }
    }

    val currentRoomMessages = messagesByRoom[currentRoomKey].orEmpty()
    val currentTypingUsers = typingByRoom[currentRoomKey].orEmpty()
    val currentEditedSet = editedIds.filterValues { it }.keys

    if (isPasscodeLocked && passcodeEnabled && savedPasscode.isNotBlank()) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "🔒 Passcode Lock",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Enter your passcode to unlock PulseChat",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = passcodeInput,
                    onValueChange = {
                        passcodeInput = it
                        passcodeError = null
                    },
                    label = { Text("Passcode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!passcodeError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = passcodeError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (passcodeInput.trim() == savedPasscode) {
                            isPasscodeLocked = false
                            passcodeInput = ""
                            passcodeError = null
                        } else {
                            passcodeError = "Incorrect passcode"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Unlock")
                }
            }
        }
        return
    }

    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            title = { Text("Sign Out of PulseChat?") },
            text = {
                Text(
                    text = "Are you sure you want to sign out? Your messages, File Saver, profile, and Coins are safely backed up and will wait for you when you sign back in.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirmDialog = false
                        performConfirmedSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sign Out", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmDialog = false }) {
                    Text("Stay Signed In")
                }
            }
        )
    }

    if (showCreateStoryDialog && pendingStoryPhotoBase64.isNotBlank()) {
        val isEditingExisting = editingStoryItem != null
        AlertDialog(
            onDismissRequest = {
                showCreateStoryDialog = false
                editingStoryItem = null
                pendingStoryPhotoBase64 = ""
                storyCaptionInput = ""
            },
            title = {
                Text(if (isEditingExisting) "✏️ Edit 24h Photo Story" else "📸 Post 24h Photo Story")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val previewBmp = remember(pendingStoryPhotoBase64) { base64ToBitmap(pendingStoryPhotoBase64) }
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Story preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    OutlinedButton(
                        onClick = { storyPhotoPickerLauncher.launch("image/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📷 Change Story Photo")
                    }
                    OutlinedTextField(
                        value = storyCaptionInput,
                        onValueChange = { storyCaptionInput = it },
                        label = { Text("Caption (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (isEditingExisting) {
                            "Update your story caption or photo."
                        } else {
                            "Disappears automatically after 24 hours."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val photoToSave = pendingStoryPhotoBase64
                        val captionToSave = storyCaptionInput
                        val existingStory = editingStoryItem
                        showCreateStoryDialog = false
                        editingStoryItem = null
                        pendingStoryPhotoBase64 = ""
                        storyCaptionInput = ""
                        if (existingStory != null) {
                            updatePhotoStory(
                                db = db,
                                storyId = existingStory.id,
                                storyImageBase64 = photoToSave,
                                caption = captionToSave
                            ) { ok, status ->
                                roomStatusIsError = !ok
                                roomStatusMessage = status
                            }
                        } else {
                            publishPhotoStory(
                                db = db,
                                ownerUid = currentUserId,
                                ownerName = activeSenderName,
                                ownerUsername = username,
                                ownerAvatarBase64 = avatarBase64,
                                storyImageBase64 = photoToSave,
                                caption = captionToSave
                            ) { ok, status ->
                                roomStatusIsError = !ok
                                roomStatusMessage = status
                            }
                        }
                    }
                ) {
                    Text(if (isEditingExisting) "Save Changes" else "Share Story")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateStoryDialog = false
                        editingStoryItem = null
                        pendingStoryPhotoBase64 = ""
                        storyCaptionInput = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (viewingStory != null) {
        val activeStory = viewingStory!!
        StoryViewerDialog(
            story = activeStory,
            isMine = activeStory.ownerUid == currentUserId,
            onEditStory = { storyToEdit ->
                viewingStory = null
                editingStoryItem = storyToEdit
                pendingStoryPhotoBase64 = storyToEdit.storyImageBase64
                storyCaptionInput = storyToEdit.caption
                showCreateStoryDialog = true
            },
            onDeleteStory = { storyId ->
                db.collection("stories").document(storyId).delete()
                viewingStory = null
            },
            onDismiss = { viewingStory = null }
        )
    }

    if (activeCallSession != null) {
        val callNow = activeCallSession!!
        val callPeerAvatar = if (callNow.callerUid == currentUserId) {
            roomMetaMap[callNow.roomId]?.peerAvatarBase64.orEmpty()
        } else {
            directoryProfiles.firstOrNull { it.uid == callNow.callerUid }?.avatarBase64.orEmpty()
        }
        ActiveCallOverlayDialog(
            call = callNow,
            currentUserId = currentUserId,
            peerAvatarBase64 = callPeerAvatar,
            onAcceptCall = {
                activeCallSession = callNow.copy(status = "accepted")
                updateRoomCallStatus(db, callNow.roomId, "accepted")
            },
            onRejectOrEndCall = {
                updateRoomCallStatus(db, callNow.roomId, "ended")
                activeCallSession = null
            }
        )
    }

    if (showManageRoomDialog && currentRoomKey.isNotBlank() && !isFileSaverRoomId(currentRoomKey)) {
        val activeMeta = roomMetaMap[currentRoomKey]
        val activeTitle = formatRoomDisplayLabel(
            roomId = currentRoomKey,
            myUid = currentUserId,
            resolvedPeerLabel = activeMeta?.peerLabel,
            customTitle = activeMeta?.roomTitle.orEmpty()
        )
        RoomManagementDialog(
            roomId = currentRoomKey,
            roomDisplayTitle = activeTitle,
            meta = activeMeta,
            currentUserId = currentUserId,
            onDismiss = { showManageRoomDialog = false },
            onSaveInfoAndRules = { newTitle, newDesc, newRules ->
                if (activeMeta?.canEditRulesAndSettings(currentUserId) == true) {
                    val finalTitle = newTitle.ifBlank { activeTitle }
                    db.collection("rooms").document(currentRoomKey)
                        .set(
                            mapOf(
                                "name" to finalTitle,
                                "description" to newDesc,
                                "rules" to newRules
                            ),
                            SetOptions.merge()
                        )
                    val prev = roomMetaMap[currentRoomKey] ?: RoomSummaryMeta()
                    roomMetaMap[currentRoomKey] = prev.copy(
                        roomTitle = finalTitle,
                        description = newDesc,
                        rulesText = newRules
                    )
                }
                showManageRoomDialog = false
            },
            onAddMemberQuery = { rawQuery ->
                resolveUserUidByQuery(db, rawQuery) { resolvedUid ->
                    if (resolvedUid.isNotBlank()) {
                        db.collection("rooms").document(currentRoomKey)
                            .set(
                                mapOf(
                                    "members" to FieldValue.arrayUnion(resolvedUid),
                                    "subscribers" to FieldValue.arrayUnion(resolvedUid)
                                ),
                                SetOptions.merge()
                            )
                        val prev = roomMetaMap[currentRoomKey] ?: RoomSummaryMeta()
                        val updatedMembers = (prev.members + resolvedUid).distinct()
                        roomMetaMap[currentRoomKey] = prev.copy(members = updatedMembers)
                    }
                }
            },
            onRemoveMember = { targetMemberUid ->
                db.collection("rooms").document(currentRoomKey)
                    .update(
                        mapOf(
                            "members" to FieldValue.arrayRemove(targetMemberUid),
                            "subscribers" to FieldValue.arrayRemove(targetMemberUid),
                            "admins" to FieldValue.arrayRemove(targetMemberUid),
                            "moderators" to FieldValue.arrayRemove(targetMemberUid)
                        )
                    )
                val prev = roomMetaMap[currentRoomKey] ?: RoomSummaryMeta()
                roomMetaMap[currentRoomKey] = prev.copy(
                    members = prev.members.filterNot { it == targetMemberUid },
                    admins = prev.admins.filterNot { it == targetMemberUid },
                    moderators = prev.moderators.filterNot { it == targetMemberUid }
                )
            },
            onToggleAdmin = { targetMemberUid ->
                if (activeMeta?.canEditRulesAndSettings(currentUserId) == true) {
                    val isCurrentlyAdmin = activeMeta.admins.contains(targetMemberUid)
                    val op = if (isCurrentlyAdmin) {
                        FieldValue.arrayRemove(targetMemberUid)
                    } else {
                        FieldValue.arrayUnion(targetMemberUid)
                    }
                    db.collection("rooms").document(currentRoomKey)
                        .update("admins", op)
                    val prev = roomMetaMap[currentRoomKey] ?: RoomSummaryMeta()
                    val updatedAdmins = if (isCurrentlyAdmin) {
                        prev.admins.filterNot { it == targetMemberUid }
                    } else {
                        (prev.admins + targetMemberUid).distinct()
                    }
                    roomMetaMap[currentRoomKey] = prev.copy(admins = updatedAdmins)
                }
            },
            onToggleModerator = { targetMemberUid ->
                if (activeMeta?.canEditRulesAndSettings(currentUserId) == true) {
                    val isCurrentlyMod = activeMeta.moderators.contains(targetMemberUid)
                    val op = if (isCurrentlyMod) {
                        FieldValue.arrayRemove(targetMemberUid)
                    } else {
                        FieldValue.arrayUnion(targetMemberUid)
                    }
                    db.collection("rooms").document(currentRoomKey)
                        .update("moderators", op)
                    val prev = roomMetaMap[currentRoomKey] ?: RoomSummaryMeta()
                    val updatedMods = if (isCurrentlyMod) {
                        prev.moderators.filterNot { it == targetMemberUid }
                    } else {
                        (prev.moderators + targetMemberUid).distinct()
                    }
                    roomMetaMap[currentRoomKey] = prev.copy(moderators = updatedMods)
                }
            },
            onLeaveRoom = {
                val leavingRoomId = currentRoomKey
                db.collection("rooms").document(leavingRoomId)
                    .update(
                        mapOf(
                            "members" to FieldValue.arrayRemove(currentUserId),
                            "subscribers" to FieldValue.arrayRemove(currentUserId)
                        )
                    )
                showManageRoomDialog = false
                removeRoomFromList(leavingRoomId)
                navigateBackToRooms()
            }
        )
    }

    if (showCreateRoomDialog) {
        AlertDialog(
            onDismissRequest = { showCreateRoomDialog = false },
            title = { Text("Create Group or Channel") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChatRoomKind.entries.forEach { kind ->
                            val selected = selectedRoomKind == kind
                            if (selected) {
                                Button(
                                    onClick = { selectedRoomKind = kind },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("${kind.badgeSymbol} ${kind.label}")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { selectedRoomKind = kind },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("${kind.badgeSymbol} ${kind.label}")
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            roomStatusMessage = null
                            roomStatusIsError = false
                        },
                        label = { Text("${selectedRoomKind.label} name or code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newRoomDescriptionInput,
                        onValueChange = { newRoomDescriptionInput = it },
                        label = { Text("${selectedRoomKind.label} description (optional)") },
                        placeholder = { Text("What is this group about?") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newRoomRulesInput,
                        onValueChange = { newRoomRulesInput = it },
                        label = { Text("Group Rules (10 default rules included)") },
                        minLines = 4,
                        maxLines = 7,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateRoomDialog = false
                        createOrOpenTypedRoomAction(
                            searchQuery,
                            selectedRoomKind,
                            newRoomDescriptionInput,
                            newRoomRulesInput
                        )
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRoomDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showJoinCodeDialog) {
        AlertDialog(
            onDismissRequest = { showJoinCodeDialog = false },
            title = { Text("Join Group or Channel by Code") },
            text = {
                OutlinedTextField(
                    value = discoverQuery,
                    onValueChange = { discoverQuery = it },
                    label = { Text("Room/Channel code or name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rawLower = discoverQuery.trim().lowercase()
                        val cleanCode = if (rawLower == GENERAL_PULSE_CODE.lowercase() || rawLower == "general pulse") {
                            GENERAL_PULSE_ROOM_ID
                        } else {
                            rawLower.replace(Regex("[^a-z0-9_]+"), "_").trim('_')
                        }
                        showJoinCodeDialog = false
                        if (cleanCode.isNotBlank() && !isFileSaverRoomId(cleanCode)) {
                            joinOrOpenDiscoverRoom(cleanCode, roomMetaMap[cleanCode])
                        }
                    }
                ) {
                    Text("Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinCodeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDirectChatDialog) {
        AlertDialog(
            onDismissRequest = {
                showDirectChatDialog = false
                createSecretChatFlag = false
            },
            title = { Text("Chat (1-to-1 Inbox)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = recipientQuery,
                        onValueChange = {
                            recipientQuery = it
                            dmStatusMessage = null
                        },
                        label = { Text("Friend @username") },
                        placeholder = { Text("@username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Opens a private 1-to-1 inbox with this user only.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDirectChatDialog = false
                        createSecretChatFlag = false
                        launchPrivateChat(recipientQuery, secretMode = false)
                    }
                ) {
                    Text("Open Chat")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDirectChatDialog = false
                        createSecretChatFlag = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    val liveVerifiedUser = auth.currentUser
    if (!isSignedIn || liveVerifiedUser == null || !liveVerifiedUser.isEmailVerified) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            EmailAuthGate(
                onAuthenticated = {
                    val signedInUser = auth.currentUser
                    val uid = signedInUser?.uid?.trim().orEmpty()
                    if (signedInUser != null && signedInUser.isEmailVerified && uid.isNotBlank()) {
                        resetSessionStateForUid(uid)
                        prefs.edit()
                            .putBoolean("signed_in", true)
                            .putString("bound_account_uid", uid)
                            .apply()
                        isSignedIn = true
                    }
                }
            )
        }
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatarCircle(
                            displayName = displayName.ifBlank { auth.currentUser?.email ?: "P" },
                            avatarBase64 = avatarBase64,
                            colorHex = avatarColorHex,
                            sizeDp = 48
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = auth.currentUser?.email ?: formatPhoneForDisplay(phoneNumber).ifBlank { "Verified Account" },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1
                            )
                            Text(
                                text = "${displayName.ifBlank { activeSenderName }} • ${username.ifBlank { "@set_username" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    if (isAppOwner(currentUserId)) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "👑 PulseChat Owner",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Email Verified & Cloud Backed Up • Coins: $userCoins",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                HorizontalDivider()
                NavigationDrawerItem(
                    label = { Text("Channels & Groups") },
                    selected = activeScreen == "rooms" && targetRoomId.isBlank(),
                    onClick = {
                        navigateBackToRooms()
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("💾 File Saver") },
                    selected = targetRoomId == myFileSaverRoomId,
                    onClick = {
                        ensureFileSaverRoom(db, currentUserId)
                        inspectedPeerProfile = null
                        activeScreen = "rooms"
                        activeRoomId = myFileSaverRoomId
                        targetRoomId = myFileSaverRoomId
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Profile") },
                    selected = activeScreen == "profile" && inspectedPeerProfile == null,
                    onClick = {
                        targetRoomId = ""
                        inspectedPeerProfile = null
                        profileStatusMessage = null
                        activeScreen = "profile"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Search & Contacts") },
                    selected = activeScreen == "contacts",
                    onClick = {
                        targetRoomId = ""
                        inspectedPeerProfile = null
                        dmStatusMessage = null
                        activeScreen = "contacts"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Settings & Privacy") },
                    selected = activeScreen == "settings",
                    onClick = {
                        targetRoomId = ""
                        inspectedPeerProfile = null
                        accountSecurityStatus = null
                        activeScreen = "settings"
                        scope.launch { drawerState.close() }
                    }
                )
                Spacer(modifier = Modifier.weight(1f))
                HorizontalDivider()
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = "Sign Out",
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        showSignOutConfirmDialog = true
                    }
                )
            }
        }
    ) {
        val showSubScreenTopBar = targetRoomId.isBlank()
        Scaffold(
            topBar = {
                if (showSubScreenTopBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (activeScreen != "rooms") {
                                TextButton(
                                    onClick = { navigateBackToRooms() },
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = "←",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else {
                                TextButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("☰", style = MaterialTheme.typography.titleLarge)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "⚡",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (activeScreen) {
                                    "profile" -> inspectedPeerProfile?.displayName ?: "Profile"
                                    "contacts" -> "Search Users, Groups & Channels"
                                    "settings" -> "Settings & Privacy"
                                    else -> "PulseChat"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        if (passcodeEnabled && savedPasscode.isNotBlank()) {
                            TextButton(
                                onClick = { isPasscodeLocked = true },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("🔒", style = MaterialTheme.typography.titleMedium)
                            }
                        }

                        TextButton(
                            onClick = { onToggleDarkMode(!isDarkMode) },
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text(
                                text = if (isDarkMode) "☀️" else "🌙",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { isLowDataMode = !isLowDataMode }
                        ) {
                            Text(
                                text = if (isLowDataMode) "• Low Data" else "• Online + Low Data",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        UserAvatarCircle(
                            displayName = activeSenderName,
                            avatarBase64 = avatarBase64,
                            colorHex = avatarColorHex,
                            sizeDp = 32,
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable {
                                    inspectedPeerProfile = null
                                    profileStatusMessage = null
                                    activeScreen = "profile"
                                }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val activeBanner = inAppBanner
                if (activeBanner != null) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clickable {
                                inAppBanner = null
                                val prev = roomMetaMap[activeBanner.roomId] ?: RoomSummaryMeta()
                                roomMetaMap[activeBanner.roomId] = prev.copy(unreadCount = 0)
                                activeScreen = "rooms"
                                activeRoomId = activeBanner.roomId
                                targetRoomId = activeBanner.roomId
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🔔 ${activeBanner.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                                Text(
                                    text = activeBanner.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                            TextButton(
                                onClick = { inAppBanner = null },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("✕", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                when {
                    targetRoomId.isNotBlank() -> {
                        val meta = roomMetaMap[currentRoomKey]
                        val isSaver = isFileSaverRoomId(currentRoomKey)
                        val kind = meta?.roomKind ?: ChatRoomKind.GROUP
                        val role = meta?.roleFor(currentUserId) ?: GroupRole.MEMBER
                        val isDmRoom = !isSaver && (currentRoomKey.startsWith("dm_") || currentRoomKey.startsWith("secret_"))
                        val peerUidForRoom = if (isDmRoom) extractDmPartnerUid(currentRoomKey, currentUserId).orEmpty() else ""
                        val canSendInRoom = if (isSaver) true else (meta?.canPostInRoom(currentUserId, isDmRoom) ?: true)
                        val activeRoomTitle = formatRoomDisplayLabel(
                            roomId = currentRoomKey,
                            myUid = currentUserId,
                            resolvedPeerLabel = meta?.peerLabel,
                            customTitle = meta?.roomTitle.orEmpty()
                        )
                        EnhancedRoomMessagesView(
                            roomId = currentRoomKey,
                            roomDisplayTitle = activeRoomTitle,
                            peerAvatarBase64 = meta?.peerAvatarBase64.orEmpty(),
                            peerUid = peerUidForRoom,
                            roomKind = kind,
                            myRole = role,
                            isSecretChat = false,
                            memberCount = meta?.memberCount ?: 1,
                            onlineCount = meta?.onlineCount ?: 1,
                            createdDateLabel = meta?.createdDateLabel.orEmpty().ifBlank { "Recent" },
                            descriptionText = meta?.description.orEmpty(),
                            rulesText = meta?.rulesText.orEmpty().ifBlank { defaultRulesText() },
                            pinnedText = meta?.pinnedText.orEmpty(),
                            pinnedSender = meta?.pinnedSender.orEmpty(),
                            isMuted = mutedRooms.contains(currentRoomKey),
                            isPinned = pinnedRooms.contains(currentRoomKey),
                            canSendInRoom = canSendInRoom,
                            currentUserId = currentUserId,
                            availableTargetRooms = deduplicateRoomList(rooms.toList(), currentUserId, username),
                            roomMetaMap = roomMetaMap,
                            messages = currentRoomMessages,
                            imageMap = imageByMessageId,
                            typingUsers = currentTypingUsers,
                            seenByMap = seenByMap,
                            reactionsMap = reactionsMap,
                            editedIds = currentEditedSet,
                            replyMap = replyMap,
                            composerText = composerText,
                            onBackClick = { navigateBackToRooms() },
                            onOpenPeerProfile = {
                                if (peerUidForRoom.isNotBlank()) {
                                    loadPeerProfileFromFirestore(db, peerUidForRoom, knownContactKeys) { loaded ->
                                        inspectedPeerProfile = loaded
                                        activeScreen = "profile"
                                        targetRoomId = ""
                                    }
                                }
                            },
                            onStartVoiceCall = {
                                startRoomCall(
                                    db = db,
                                    roomId = currentRoomKey,
                                    callerUid = currentUserId,
                                    callerName = activeSenderName,
                                    calleeUid = peerUidForRoom,
                                    callType = "audio"
                                ) { started ->
                                    activeCallSession = started
                                }
                            },
                            onStartVideoCall = {
                                startRoomCall(
                                    db = db,
                                    roomId = currentRoomKey,
                                    callerUid = currentUserId,
                                    callerName = activeSenderName,
                                    calleeUid = peerUidForRoom,
                                    callType = "video"
                                ) { started ->
                                    activeCallSession = started
                                }
                            },
                            onOpenManageDialog = { showManageRoomDialog = true },
                            onTogglePin = { togglePinRoom(currentRoomKey) },
                            onToggleMute = { toggleMuteRoom(currentRoomKey) },
                            onClearChatHistory = { clearRoomHistory(currentRoomKey) },
                            onDeleteChatRoom = {
                                val roomToDel = currentRoomKey
                                deleteChatCompletely(roomToDel)
                                navigateBackToRooms()
                            },
                            onBlockPeerUser = {
                                if (peerUidForRoom.isNotBlank()) {
                                    val key = normalizeUserKey(peerUidForRoom)
                                    if (key.isNotBlank() && !blockedUsers.contains(key)) {
                                        blockedUsers.add(key)
                                        persistBlockedUsers()
                                    }
                                    navigateBackToRooms()
                                }
                            },
                            onPinMessage = { targetMsg ->
                                if (targetMsg == null) {
                                    db.collection("rooms").document(currentRoomKey)
                                        .set(mapOf("pinnedText" to "", "pinnedSender" to ""), SetOptions.merge())
                                } else {
                                    val pTxt = targetMsg.text.ifBlank { "📷 Photo" }
                                    db.collection("rooms").document(currentRoomKey)
                                        .set(
                                            mapOf("pinnedText" to pTxt, "pinnedSender" to targetMsg.senderName),
                                            SetOptions.merge()
                                        )
                                }
                            },
                            onComposerTextChanged = { composerText = it },
                            onSendMessage = { txt, replyTarget ->
                                sendPulseMessage(
                                    db = db,
                                    roomId = currentRoomKey,
                                    senderId = currentUserId,
                                    senderName = activeSenderName,
                                    text = txt,
                                    replyToMessageId = replyTarget?.id,
                                    replyToSender = replyTarget?.senderName,
                                    replyToText = replyTarget?.text
                                )
                                composerText = ""
                            },
                            onSendPhoto = { img64, captionTxt, replyTarget ->
                                sendPulseMessage(
                                    db = db,
                                    roomId = currentRoomKey,
                                    senderId = currentUserId,
                                    senderName = activeSenderName,
                                    text = captionTxt,
                                    imageBase64 = img64,
                                    replyToMessageId = replyTarget?.id,
                                    replyToSender = replyTarget?.senderName,
                                    replyToText = replyTarget?.text
                                )
                            },
                            onForwardMessage = { destRoomId, msgToForward ->
                                val forwardedImg = imageByMessageId[msgToForward.id].orEmpty()
                                val fwdText = if (msgToForward.text.isNotBlank()) {
                                    "↪ ${msgToForward.senderName}: ${msgToForward.text}"
                                } else {
                                    "↪ ${msgToForward.senderName}"
                                }
                                if (isFileSaverRoomId(destRoomId)) {
                                    ensureFileSaverRoom(db, currentUserId)
                                }
                                sendPulseMessage(
                                    db = db,
                                    roomId = destRoomId,
                                    senderId = currentUserId,
                                    senderName = activeSenderName,
                                    text = fwdText,
                                    imageBase64 = forwardedImg
                                )
                                if (!rooms.contains(destRoomId)) {
                                    rooms.add(destRoomId)
                                    persistRoomsList()
                                }
                            },
                            onToggleReaction = { msgId, emoji ->
                                val currentMap = reactionsMap[msgId].orEmpty()
                                val existingUsers = currentMap[emoji].orEmpty()
                                val updatedUsers = if (existingUsers.contains(currentUserId)) {
                                    existingUsers - currentUserId
                                } else {
                                    existingUsers + currentUserId
                                }
                                val nextMap = currentMap.toMutableMap()
                                if (updatedUsers.isEmpty()) {
                                    nextMap.remove(emoji)
                                } else {
                                    nextMap[emoji] = updatedUsers
                                }
                                reactionsMap[msgId] = nextMap
                                db.collection("rooms")
                                    .document(currentRoomKey)
                                    .collection("messages")
                                    .document(msgId)
                                    .update("reactions", nextMap)
                            },
                            onEditMessage = { msgId, updatedText ->
                                db.collection("rooms")
                                    .document(currentRoomKey)
                                    .collection("messages")
                                    .document(msgId)
                                    .update(mapOf("text" to updatedText, "edited" to true))
                                editedIds[msgId] = true
                            },
                            onDeleteMessage = { msgId ->
                                db.collection("rooms")
                                    .document(currentRoomKey)
                                    .collection("messages")
                                    .document(msgId)
                                    .delete()
                                messagesByRoom[currentRoomKey]?.removeAll { it.id == msgId }
                                imageByMessageId.remove(msgId)
                            }
                        )
                    }

                    activeScreen == "profile" -> {
                        val peerToShow = inspectedPeerProfile
                        if (peerToShow != null) {
                            TelegramStyleProfileScreen(
                                profile = peerToShow,
                                editableDisplayName = peerToShow.displayName,
                                editableUsername = peerToShow.username,
                                editableBio = peerToShow.bio,
                                editableAvatarColorHex = peerToShow.avatarColorHex,
                                editableAvatarBase64 = peerToShow.avatarBase64,
                                statusMessage = null,
                                onDisplayNameChange = {},
                                onUsernameChange = {},
                                onGenerateNewUsername = {},
                                onBioChange = {},
                                onAvatarColorChange = {},
                                onPickProfilePhoto = {},
                                onRemoveProfilePhoto = {},
                                onSaveSelfProfile = {},
                                onBackToRooms = { navigateBackToRooms() },
                                onStartChatWithUser = { targetKey, targetUid, targetName ->
                                    launchPrivateChat(
                                        rawTarget = targetKey,
                                        secretMode = false,
                                        fallbackUid = targetUid,
                                        fallbackDisplayName = targetName
                                    )
                                }
                            )
                        } else {
                            TelegramStyleProfileScreen(
                                profile = TelegramProfileInfo(
                                    uid = currentUserId,
                                    displayName = displayName.ifBlank { activeSenderName },
                                    username = formatActualUsernameOrEmpty(username),
                                    phoneNumber = formatPhoneForDisplay(phoneNumber),
                                    bio = bio,
                                    coins = userCoins,
                                    avatarColorHex = avatarColorHex,
                                    avatarBase64 = avatarBase64,
                                    isCurrentUser = true,
                                    lastSeenLabel = if (showLastSeenToOthers) "online" else "last seen hidden",
                                    showPhoneToOthers = phoneVisibility != PhoneVisibilityMode.NOBODY,
                                    showLastSeenToOthers = showLastSeenToOthers,
                                    phoneVisibility = phoneVisibility,
                                    phoneFindability = phoneFindability,
                                    alwaysAllowPhoneUsers = alwaysAllowPhoneUsers.toList()
                                ),
                                editableDisplayName = displayName,
                                editableUsername = username,
                                editableBio = bio,
                                editableAvatarColorHex = avatarColorHex,
                                editableAvatarBase64 = avatarBase64,
                                statusMessage = profileStatusMessage,
                                onDisplayNameChange = {
                                    displayName = it
                                    profileStatusMessage = null
                                },
                                onUsernameChange = {
                                    val cleaned = it.trim().removePrefix("@")
                                    username = if (cleaned.isEmpty()) "" else "@$cleaned"
                                    profileStatusMessage = null
                                },
                                onGenerateNewUsername = {
                                    ensureUniqueUsernameSuggestion(db, displayName.ifBlank { activeSenderName }, currentUserId, "") { fresh ->
                                        username = fresh
                                        profileStatusMessage = "Generated available $fresh — tap Save Profile"
                                    }
                                },
                                onBioChange = {
                                    bio = it
                                    profileStatusMessage = null
                                },
                                onAvatarColorChange = { pickedHex ->
                                    avatarColorHex = pickedHex
                                    profileStatusMessage = null
                                },
                                onPickProfilePhoto = {
                                    profilePhotoPickerLauncher.launch("image/*")
                                },
                                onRemoveProfilePhoto = {
                                    avatarBase64 = ""
                                    profileStatusMessage = "Profile photo removed"
                                    db.collection("users").document(currentUserId)
                                        .set(mapOf("uid" to currentUserId, "avatarBase64" to ""), SetOptions.merge())
                                },
                                onSaveSelfProfile = {
                                    val effectiveName = displayName.trim().ifBlank { activeSenderName }
                                    val candidateUsername = username.trim().ifBlank {
                                        generateSuggestedUsername(effectiveName, currentUserId)
                                    }
                                    username = candidateUsername
                                    saveUniqueUsername(
                                        db = db,
                                        uid = currentUserId,
                                        phone = phoneNumber,
                                        rawUsername = candidateUsername,
                                        displayName = effectiveName,
                                        bio = bio,
                                        avatarColorHex = avatarColorHex,
                                        avatarBase64 = avatarBase64,
                                        phoneVisibility = phoneVisibility,
                                        phoneFindability = phoneFindability,
                                        alwaysAllowPhoneUsers = alwaysAllowPhoneUsers.toList(),
                                        showLastSeenToOthers = showLastSeenToOthers
                                    ) { ok, msg ->
                                        profileStatusMessage = msg
                                        if (ok) {
                                            displayName = effectiveName
                                            username = "@${candidateUsername.removePrefix("@").lowercase().replace(Regex("[^a-z0-9_]"), "")}"
                                            syncAccountBackupToCloud()
                                        }
                                    }
                                },
                                onBackToRooms = { navigateBackToRooms() },
                                onStartChatWithUser = { _, _, _ -> }
                            )
                        }
                    }

                    activeScreen == "contacts" -> {
                        val trimmedQuery = recipientQuery.trim()
                        val qLower = trimmedQuery.lowercase().removePrefix("@")
                        val matchingProfiles = directoryProfiles.filter { prof ->
                            val cleanUname = prof.username.removePrefix("@").lowercase()
                            val cleanName = prof.displayName.lowercase()
                            if (qLower.isBlank()) {
                                cleanUname.isNotBlank()
                            } else {
                                cleanUname.contains(qLower) || cleanName.contains(qLower)
                            }
                        }
                        val matchingRooms = publicDiscoverRooms.filter { (rId, rMeta) ->
                            if (qLower.isBlank()) {
                                true
                            } else {
                                rId.lowercase().contains(qLower) ||
                                    rMeta.roomTitle.lowercase().contains(qLower) ||
                                    rMeta.description.lowercase().contains(qLower) ||
                                    rMeta.roomKind.label.lowercase().contains(qLower)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Search Users, Groups & Channels",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Find PulseChat users by @username or name, and discover groups or channels.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = recipientQuery,
                                onValueChange = {
                                    recipientQuery = it
                                    dmStatusMessage = null
                                },
                                label = { Text("Search @username, name, group, or channel") },
                                placeholder = { Text("@username or room name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { launchPrivateChat(recipientQuery, secretMode = false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Open 1-to-1 Chat")
                                }
                                OutlinedButton(
                                    onClick = {
                                        showCreateRoomDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("+ Group / Channel")
                                }
                            }

                            if (!dmStatusMessage.isNullOrBlank()) {
                                Text(
                                    text = dmStatusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            HorizontalDivider()

                            Text(
                                text = "Groups & Channels (${matchingRooms.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (matchingRooms.isEmpty()) {
                                Text(
                                    text = "No matching groups or channels found.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                matchingRooms.take(15).forEach { (rId, rMeta) ->
                                    val titleText = rMeta.roomTitle.ifBlank { rId }
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { joinOrOpenDiscoverRoom(rId, rMeta) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${rMeta.roomKind.badgeSymbol} $titleText",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = rMeta.description.ifBlank { "${rMeta.roomKind.label} • ${rMeta.memberCount} members" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                text = "Open →",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()

                            Text(
                                text = "PulseChat Users (${matchingProfiles.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (matchingProfiles.isEmpty()) {
                                Text(
                                    text = "No matching PulseChat users found.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                matchingProfiles.forEach { prof ->
                                    val cleanU = prof.username.removePrefix("@").trim()
                                    val isBlockedUser = isUserInBlockedSet(prof.uid, blockedUsers) ||
                                        isUserInBlockedSet(cleanU, blockedUsers)
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                inspectedPeerProfile = prof
                                                activeScreen = "profile"
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                UserAvatarCircle(
                                                    displayName = prof.displayName,
                                                    avatarBase64 = prof.avatarBase64,
                                                    colorHex = prof.avatarColorHex,
                                                    sizeDp = 42
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text(
                                                        text = prof.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = if (cleanU.isNotBlank()) "@$cleanU • ${prof.lastSeenLabel}" else prof.lastSeenLabel,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (isBlockedUser) {
                                                Text(
                                                    text = "Blocked",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            } else {
                                                TextButton(
                                                    onClick = {
                                                        launchPrivateChat(
                                                            rawTarget = cleanU.ifBlank { prof.uid },
                                                            secretMode = false,
                                                            fallbackUid = prof.uid,
                                                            fallbackDisplayName = prof.displayName
                                                        )
                                                    }
                                                ) {
                                                    Text("Chat")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    activeScreen == "settings" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Settings & Privacy",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "🔐 Account Email & Password Security",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Current Email: ${auth.currentUser?.email ?: "Not available"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = securityCurrentPassword,
                                        onValueChange = {
                                            securityCurrentPassword = it
                                            accountSecurityStatus = null
                                        },
                                        label = { Text("Current Password (Required to verify)") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                    OutlinedTextField(
                                        value = newEmailInput,
                                        onValueChange = {
                                            newEmailInput = it
                                            accountSecurityStatus = null
                                        },
                                        label = { Text("New Email Address") },
                                        placeholder = { Text("newname@example.com") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            isUpdatingSecurity = true
                                            accountSecurityStatus = null
                                            authManager.updateUserEmailSecurely(
                                                db = db,
                                                currentPassword = securityCurrentPassword,
                                                newEmailRaw = newEmailInput
                                            ) { ok, msg, _ ->
                                                isUpdatingSecurity = false
                                                accountSecurityStatus = msg
                                                accountSecurityIsError = !ok
                                                if (ok) {
                                                    newEmailInput = ""
                                                    securityCurrentPassword = ""
                                                }
                                            }
                                        },
                                        enabled = !isUpdatingSecurity,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (isUpdatingSecurity) "Updating..." else "Verify & Update Email")
                                    }

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                    OutlinedTextField(
                                        value = newPasswordInput,
                                        onValueChange = {
                                            newPasswordInput = it
                                            accountSecurityStatus = null
                                        },
                                        label = { Text("New Password (8+, A-Z, a-z, 0-9, symbol)") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = confirmNewPasswordInput,
                                        onValueChange = {
                                            confirmNewPasswordInput = it
                                            accountSecurityStatus = null
                                        },
                                        label = { Text("Confirm New Password") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            isUpdatingSecurity = true
                                            accountSecurityStatus = null
                                            authManager.updateUserPasswordSecurely(
                                                currentPassword = securityCurrentPassword,
                                                newPassword = newPasswordInput,
                                                confirmPassword = confirmNewPasswordInput
                                            ) { ok, msg ->
                                                isUpdatingSecurity = false
                                                accountSecurityStatus = msg
                                                accountSecurityIsError = !ok
                                                if (ok) {
                                                    newPasswordInput = ""
                                                    confirmNewPasswordInput = ""
                                                    securityCurrentPassword = ""
                                                }
                                            }
                                        },
                                        enabled = !isUpdatingSecurity,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (isUpdatingSecurity) "Updating..." else "Update Password")
                                    }

                                    if (!accountSecurityStatus.isNullOrBlank()) {
                                        Text(
                                            text = accountSecurityStatus.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (accountSecurityIsError) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "📱 Phone Number & Last Seen Privacy",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Who can see my phone number:",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    PhoneVisibilityMode.entries.forEach { mode ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    phoneVisibility = mode
                                                    persistPhonePrivacySettings()
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = phoneVisibility == mode,
                                                onClick = {
                                                    phoneVisibility = mode
                                                    persistPhonePrivacySettings()
                                                }
                                            )
                                            Text(text = mode.label, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }

                                    Text(
                                        text = "Who can find me by my number:",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    PhoneFindabilityMode.entries.forEach { fMode ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    phoneFindability = fMode
                                                    persistPhonePrivacySettings()
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = phoneFindability == fMode,
                                                onClick = {
                                                    phoneFindability = fMode
                                                    persistPhonePrivacySettings()
                                                }
                                            )
                                            Text(text = fMode.label, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }

                                    Text(
                                        text = "Always Allow (@username or ID):",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = allowExceptionInput,
                                            onValueChange = { allowExceptionInput = it },
                                            placeholder = { Text("@username") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                val key = normalizeUserKey(allowExceptionInput)
                                                if (key.isNotBlank() && !alwaysAllowPhoneUsers.contains(key)) {
                                                    alwaysAllowPhoneUsers.add(key)
                                                    persistPhonePrivacySettings()
                                                }
                                                allowExceptionInput = ""
                                            }
                                        ) {
                                            Text("Allow")
                                        }
                                    }
                                    alwaysAllowPhoneUsers.forEach { allowedKey ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("@$allowedKey", style = MaterialTheme.typography.bodySmall)
                                            TextButton(
                                                onClick = {
                                                    alwaysAllowPhoneUsers.remove(allowedKey)
                                                    persistPhonePrivacySettings()
                                                }
                                            ) {
                                                Text("Remove", color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Show Online / Last Seen Status", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = showLastSeenToOthers,
                                            onCheckedChange = { enabled ->
                                                showLastSeenToOthers = enabled
                                                prefs.edit().putBoolean("show_last_seen_to_others", enabled).apply()
                                                syncAccountBackupToCloud()
                                            }
                                        )
                                    }
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "🔔 Notifications & Auto-Delete",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Message Notifications", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = notificationsEnabled,
                                            onCheckedChange = { enabled ->
                                                notificationsEnabled = enabled
                                                prefs.edit().putBoolean("notifications_enabled", enabled).apply()
                                            }
                                        )
                                    }
                                    Text("Auto-Delete Messages:", style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("OFF", "24H", "7D", "30D").forEach { mode ->
                                            val selected = autoDeleteMode == mode
                                            if (selected) {
                                                Button(
                                                    onClick = {
                                                        autoDeleteMode = mode
                                                        prefs.edit().putString("auto_delete_mode", mode).apply()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                                ) {
                                                    Text(mode, style = MaterialTheme.typography.labelSmall)
                                                }
                                            } else {
                                                OutlinedButton(
                                                    onClick = {
                                                        autoDeleteMode = mode
                                                        prefs.edit().putString("auto_delete_mode", mode).apply()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                                ) {
                                                    Text(mode, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "🔒 App Passcode Lock",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Enable Passcode", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = passcodeEnabled,
                                            onCheckedChange = { enabled ->
                                                if (!enabled) {
                                                    passcodeEnabled = false
                                                    savedPasscode = ""
                                                    isPasscodeLocked = false
                                                    prefs.edit()
                                                        .putBoolean("passcode_enabled", false)
                                                        .putString("passcode_value", "")
                                                        .apply()
                                                    privacyNotice = "Passcode lock disabled"
                                                } else if (passcodeInput.trim().length >= 4) {
                                                    val cleanCode = passcodeInput.trim()
                                                    savedPasscode = cleanCode
                                                    passcodeEnabled = true
                                                    passcodeInput = ""
                                                    prefs.edit()
                                                        .putBoolean("passcode_enabled", true)
                                                        .putString("passcode_value", cleanCode)
                                                        .apply()
                                                    privacyNotice = "Passcode lock enabled"
                                                } else {
                                                    privacyNotice = "Enter at least 4 digits below first"
                                                }
                                            }
                                        )
                                    }
                                    OutlinedTextField(
                                        value = passcodeInput,
                                        onValueChange = { passcodeInput = it },
                                        label = { Text("Set / Change Passcode (4+ chars)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            val cleanCode = passcodeInput.trim()
                                            if (cleanCode.length >= 4) {
                                                savedPasscode = cleanCode
                                                passcodeEnabled = true
                                                passcodeInput = ""
                                                prefs.edit()
                                                    .putBoolean("passcode_enabled", true)
                                                    .putString("passcode_value", cleanCode)
                                                    .apply()
                                                privacyNotice = "Passcode saved and enabled"
                                            } else {
                                                privacyNotice = "Passcode must be at least 4 characters"
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Save Passcode")
                                    }
                                    if (!privacyNotice.isNullOrBlank()) {
                                        Text(
                                            text = privacyNotice.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "🚫 Blocked Users",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = blockInput,
                                            onValueChange = { blockInput = it },
                                            placeholder = { Text("@username or user ID") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                val key = normalizeUserKey(blockInput)
                                                if (key.isNotBlank() && !blockedUsers.contains(key)) {
                                                    blockedUsers.add(key)
                                                    persistBlockedUsers()
                                                    blockInput = ""
                                                }
                                            }
                                        ) {
                                            Text("Block")
                                        }
                                    }
                                    if (blockedUsers.isEmpty()) {
                                        Text(
                                            text = "No blocked users.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        blockedUsers.forEach { blockedKey ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = blockedKey,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                TextButton(
                                                    onClick = {
                                                        blockedUsers.remove(blockedKey)
                                                        persistBlockedUsers()
                                                    }
                                                ) {
                                                    Text("Unblock")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val dedupedRooms = remember(rooms.toList(), currentUserId, username, blockedUsers.toList()) {
                            deduplicateRoomList(rooms.toList(), currentUserId, username).filter { rId ->
                                if (isFileSaverRoomId(rId)) return@filter true
                                val isDirect = rId.startsWith("dm_") || rId.startsWith("secret_")
                                if (!isDirect) return@filter true
                                val partner = extractDmPartnerUid(rId, currentUserId)
                                val peerLabel = roomMetaMap[rId]?.peerLabel.orEmpty()
                                !isUserInBlockedSet(partner, blockedUsers) &&
                                    !isUserInBlockedSet(peerLabel, blockedUsers)
                            }
                        }

                        val qHome = homeSearchQuery.trim().lowercase().removePrefix("@")
                        val filteredRooms = remember(dedupedRooms, qHome, roomMetaMap.toMap(), currentUserId) {
                            if (qHome.isBlank()) {
                                dedupedRooms
                            } else {
                                dedupedRooms.filter { rId ->
                                    val meta = roomMetaMap[rId]
                                    val title = formatRoomDisplayLabel(
                                        roomId = rId,
                                        myUid = currentUserId,
                                        resolvedPeerLabel = meta?.peerLabel,
                                        customTitle = meta?.roomTitle.orEmpty()
                                    ).lowercase()
                                    val desc = meta?.description.orEmpty().lowercase()
                                    val lastTxt = meta?.lastText.orEmpty().lowercase()
                                    rId.lowercase().contains(qHome) ||
                                        title.contains(qHome) ||
                                        desc.contains(qHome) ||
                                        lastTxt.contains(qHome)
                                }
                            }
                        }

                        val searchMatchedRooms = remember(publicDiscoverRooms.toList(), qHome, dedupedRooms) {
                            if (qHome.isBlank()) {
                                emptyList()
                            } else {
                                publicDiscoverRooms.filter { (rId, rMeta) ->
                                    !dedupedRooms.contains(rId) && (
                                        rId.lowercase().contains(qHome) ||
                                            rMeta.roomTitle.lowercase().contains(qHome) ||
                                            rMeta.description.lowercase().contains(qHome) ||
                                            rMeta.roomKind.label.lowercase().contains(qHome)
                                        )
                                }
                            }
                        }

                        val searchMatchedUsers = remember(directoryProfiles.toList(), qHome, blockedUsers.toList()) {
                            if (qHome.isBlank()) {
                                emptyList()
                            } else {
                                directoryProfiles.filter { prof ->
                                    val cleanU = prof.username.removePrefix("@").lowercase()
                                    val cleanN = prof.displayName.lowercase()
                                    val blocked = isUserInBlockedSet(prof.uid, blockedUsers) ||
                                        isUserInBlockedSet(cleanU, blockedUsers)
                                    !blocked && (cleanU.contains(qHome) || cleanN.contains(qHome))
                                }
                            }
                        }

                        val orderedRooms = remember(
                            filteredRooms,
                            pinnedRooms.toList(),
                            roomMetaMap.toMap(),
                            myFileSaverRoomId
                        ) {
                            filteredRooms.sortedWith { a, b ->
                                if (a == myFileSaverRoomId && b != myFileSaverRoomId) return@sortedWith -1
                                if (b == myFileSaverRoomId && a != myFileSaverRoomId) return@sortedWith 1
                                if (a == GENERAL_PULSE_ROOM_ID && b != GENERAL_PULSE_ROOM_ID) return@sortedWith -1
                                if (b == GENERAL_PULSE_ROOM_ID && a != GENERAL_PULSE_ROOM_ID) return@sortedWith 1

                                val aPinned = pinnedRooms.contains(a)
                                val bPinned = pinnedRooms.contains(b)
                                if (aPinned != bPinned) {
                                    return@sortedWith if (aPinned) -1 else 1
                                }
                                val aTime = roomMetaMap[a]?.lastActivityMillis ?: 0L
                                val bTime = roomMetaMap[b]?.lastActivityMillis ?: 0L
                                bTime.compareTo(aTime)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            OutlinedTextField(
                                value = homeSearchQuery,
                                onValueChange = { homeSearchQuery = it },
                                placeholder = { Text("Search chats, groups, channels, or @users...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            val myLatestStory = remember(visibleStories, currentUserId) {
                                visibleStories.firstOrNull { it.ownerUid == currentUserId }
                            }
                            val otherStories = remember(visibleStories, currentUserId) {
                                visibleStories
                                    .filter { it.ownerUid != currentUserId }
                                    .distinctBy { it.ownerUid }
                            }

                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item(key = "my_story_slot") {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.width(68.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.BottomEnd) {
                                            UserAvatarCircle(
                                                displayName = activeSenderName,
                                                avatarBase64 = avatarBase64,
                                                colorHex = avatarColorHex,
                                                sizeDp = 54,
                                                hasActiveStory = myLatestStory != null,
                                                modifier = Modifier.clickable {
                                                    if (myLatestStory != null) {
                                                        viewingStory = myLatestStory
                                                    } else {
                                                        editingStoryItem = null
                                                        pendingStoryPhotoBase64 = ""
                                                        storyPhotoPickerLauncher.launch("image/*")
                                                    }
                                                }
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                                    .clickable {
                                                        editingStoryItem = null
                                                        pendingStoryPhotoBase64 = ""
                                                        storyPhotoPickerLauncher.launch("image/*")
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "+",
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = if (myLatestStory != null) "Your Story" else "Add Story",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                }

                                items(otherStories, key = { it.ownerUid }) { st ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(68.dp)
                                            .clickable {
                                                recordStoryView(db, st, currentUserId, activeSenderName)
                                                viewingStory = st
                                            }
                                    ) {
                                        UserAvatarCircle(
                                            displayName = st.ownerName,
                                            avatarBase64 = st.ownerAvatarBase64,
                                            colorHex = 0xFF3B82F6,
                                            sizeDp = 54,
                                            hasActiveStory = true
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = st.ownerName.substringBefore(" ").ifBlank { st.ownerName },
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            if (!roomStatusMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = roomStatusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (roomStatusIsError) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                items(orderedRooms, key = { it }) { rId ->
                                    val isSaver = isFileSaverRoomId(rId)
                                    val isDirect = !isSaver && (rId.startsWith("dm_") || rId.startsWith("secret_"))
                                    val meta = roomMetaMap[rId]
                                    val isPinned = pinnedRooms.contains(rId)
                                    val isMuted = mutedRooms.contains(rId)
                                    val titleText = formatRoomDisplayLabel(
                                        roomId = rId,
                                        myUid = currentUserId,
                                        resolvedPeerLabel = meta?.peerLabel,
                                        customTitle = meta?.roomTitle.orEmpty()
                                    )
                                    val subtitleText = if (isSaver) {
                                        meta?.lastText.orEmpty().ifBlank { "Save photos, notes & files" }
                                    } else {
                                        meta?.lastText.orEmpty().ifBlank { "Tap to open conversation" }
                                    }
                                    val timeText = meta?.lastTime.orEmpty()
                                    val unreadCount = if (isSaver) 0 else (meta?.unreadCount ?: 0)
                                    val showOutgoingTicks = !isSaver &&
                                        meta?.lastSenderId == currentUserId &&
                                        meta.lastText.isNotBlank()
                                    val seenByPeer = meta?.lastMessageSeenBy?.any { it != currentUserId } == true

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (isSaver) {
                                                    ensureFileSaverRoom(db, currentUserId)
                                                    roomStatusIsError = false
                                                    roomStatusMessage = null
                                                    activeRoomId = rId
                                                    targetRoomId = rId
                                                } else if (isDirect) {
                                                    val partnerUid = extractDmPartnerUid(rId, currentUserId).orEmpty()
                                                    openPrivateRoomSafely(
                                                        db = db,
                                                        roomId = rId,
                                                        currentUid = currentUserId,
                                                        partnerUid = partnerUid,
                                                        onAllowed = { allowedId ->
                                                            roomStatusIsError = false
                                                            roomStatusMessage = null
                                                            val prev = roomMetaMap[allowedId] ?: RoomSummaryMeta()
                                                            roomMetaMap[allowedId] = prev.copy(unreadCount = 0)
                                                            activeRoomId = allowedId
                                                            targetRoomId = allowedId
                                                        },
                                                        onDenied = { deniedMsg ->
                                                            roomStatusIsError = true
                                                            roomStatusMessage = deniedMsg
                                                        }
                                                    )
                                                } else {
                                                    roomStatusIsError = false
                                                    roomStatusMessage = null
                                                    val prev = roomMetaMap[rId] ?: RoomSummaryMeta()
                                                    roomMetaMap[rId] = prev.copy(unreadCount = 0)
                                                    activeRoomId = rId
                                                    targetRoomId = rId
                                                }
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                if (isSaver) {
                                                    UserAvatarCircle(
                                                        displayName = "File Saver",
                                                        avatarBase64 = avatarBase64,
                                                        colorHex = 0xFF22C55E,
                                                        sizeDp = 46
                                                    )
                                                } else if (isDirect) {
                                                    UserAvatarCircle(
                                                        displayName = titleText,
                                                        avatarBase64 = meta?.peerAvatarBase64.orEmpty(),
                                                        colorHex = 0xFF3B82F6,
                                                        sizeDp = 46
                                                    )
                                                } else {
                                                    val kindBadge = meta?.roomKind?.badgeSymbol ?: "👥"
                                                    Box(
                                                        modifier = Modifier
                                                            .size(46.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = if (rId == GENERAL_PULSE_ROOM_ID) "G" else titleText.firstOrNull()?.uppercaseChar()?.toString() ?: kindBadge,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.width(12.dp))

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (!isSaver && !isDirect) {
                                                            Text(
                                                                text = "${meta?.roomKind?.badgeSymbol ?: "👥"} ",
                                                                style = MaterialTheme.typography.bodyMedium
                                                            )
                                                        }
                                                        Text(
                                                            text = titleText,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        if (isPinned) {
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = "📌",
                                                                style = MaterialTheme.typography.labelMedium
                                                            )
                                                        }
                                                        if (isMuted && !isSaver) {
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = "🔇",
                                                                style = MaterialTheme.typography.labelSmall
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (showOutgoingTicks) {
                                                            Text(
                                                                text = if (seenByPeer) "✓✓ " else "✓ ",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (seenByPeer) {
                                                                    Color(0xFF38BDF8)
                                                                } else {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                                }
                                                            )
                                                        }
                                                        Text(
                                                            text = subtitleText,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }

                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (timeText.isNotBlank()) {
                                                    Text(
                                                        text = timeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (unreadCount > 0) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        }
                                                    )
                                                }
                                                if (unreadCount > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (searchMatchedRooms.isNotEmpty()) {
                                    item(key = "discover_rooms_header") {
                                        Text(
                                            text = "Groups & Channels (${searchMatchedRooms.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                        )
                                    }
                                    items(searchMatchedRooms, key = { "disc_room_${it.first}" }) { (dRoomId, dMeta) ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { joinOrOpenDiscoverRoom(dRoomId, dMeta) },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${dMeta.roomKind.badgeSymbol} ${dMeta.roomTitle.ifBlank { dRoomId }}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = dMeta.description.ifBlank { "${dMeta.roomKind.label} • ${dMeta.memberCount} members" },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                                Text(
                                                    text = "Join",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }

                                if (searchMatchedUsers.isNotEmpty()) {
                                    item(key = "discover_users_header") {
                                        Text(
                                            text = "Users (${searchMatchedUsers.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                        )
                                    }
                                    items(searchMatchedUsers, key = { "disc_user_${it.uid}" }) { uProf ->
                                        val cleanHandle = uProf.username.removePrefix("@").trim()
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    launchPrivateChat(
                                                        rawTarget = cleanHandle.ifBlank { uProf.uid },
                                                        secretMode = false,
                                                        fallbackUid = uProf.uid,
                                                        fallbackDisplayName = uProf.displayName
                                                    )
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    UserAvatarCircle(
                                                        displayName = uProf.displayName,
                                                        avatarBase64 = uProf.avatarBase64,
                                                        colorHex = uProf.avatarColorHex,
                                                        sizeDp = 42
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(
                                                            text = uProf.displayName,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            text = if (cleanHandle.isNotBlank()) "@$cleanHandle" else "PulseChat user",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "Chat",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        recipientQuery = ""
                                        dmStatusMessage = null
                                        createSecretChatFlag = false
                                        showDirectChatDialog = true
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Chat", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        roomStatusMessage = null
                                        roomStatusIsError = false
                                        selectedRoomKind = ChatRoomKind.GROUP
                                        newRoomDescriptionInput = ""
                                        newRoomRulesInput = defaultRulesText()
                                        showCreateRoomDialog = true
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("+ Room", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        discoverQuery = ""
                                        showJoinCodeDialog = true
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Join Code", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
