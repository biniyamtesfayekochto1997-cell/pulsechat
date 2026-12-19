package com.aistudio.pulsechat.kxmvcp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ==========================================
// 1. THEME & COLOR TOKENS
// ==========================================
data class PulseChatColorScheme(
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceLow: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentText: Color,
    val danger: Color,
    val warning: Color,
    val badgeBg: Color,
    val isDark: Boolean
)

val LightPulseChatColors = PulseChatColorScheme(
    bgTop = Color(0xFFF6FBF7),
    bgBottom = Color(0xFFECF6EF),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFF3F8F5),
    surfaceLow = Color(0xFFEAF3EC),
    border = Color(0xFFD6E5DB),
    textPrimary = Color(0xFF102016),
    textSecondary = Color(0xFF475C4E),
    textMuted = Color(0xFF728779),
    accent = Color(0xFF1E8E4E),
    accentSoft = Color(0xFFE1F4E8),
    accentText = Color(0xFFFFFFFF),
    danger = Color(0xFFC93A3A),
    warning = Color(0xFFB7791F),
    badgeBg = Color(0xFFE6F2EA),
    isDark = false
)

val DarkPulseChatColors = PulseChatColorScheme(
    bgTop = Color(0xFF0A110D),
    bgBottom = Color(0xFF101B14),
    surface = Color(0xFF15221A),
    surfaceHigh = Color(0xFF1B2B21),
    surfaceLow = Color(0xFF111C15),
    border = Color(0xFF263B2E),
    textPrimary = Color(0xFFEAF5EE),
    textSecondary = Color(0xFF9FB6A7),
    textMuted = Color(0xFF6B8374),
    accent = Color(0xFF2EC26E),
    accentSoft = Color(0xFF193725),
    accentText = Color(0xFF06130B),
    danger = Color(0xFFF26464),
    warning = Color(0xFFE6A93C),
    badgeBg = Color(0xFF1B3324),
    isDark = true
)

val LocalPulseChatColors = compositionLocalOf { LightPulseChatColors }

// ==========================================
// 2. DATA MODELS
// ==========================================
data class AccountProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val username: String = "",
    val status: String = "Online",
    val photoUrl: String = "",
    val bio: String = "",
    val coins: Long = 100L,
    val themeMode: String = "light",
    val lowDataMode: Boolean = true,
    val hideLastSeen: Boolean = false,
    val hideReadReceipts: Boolean = false,
    val hideOnlineStatus: Boolean = false,
    val pushNotificationsEnabled: Boolean = true,
    val messagePreviewsEnabled: Boolean = true,
    val autoDownloadMedia: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockPin: String = ""
)

data class RoomSummary(
    val id: String = "",
    val title: String = "Room",
    val type: String = "group", // "group", "channel", "direct"
    val joinCode: String = "",
    val memberCount: Int = 1,
    val lastMessage: String = "",
    val lastMessageAt: Long = 0L,
    val lastSenderId: String = "",
    val lastMessageType: String = "text",
    val ownerUid: String = "",
    val members: List<String> = emptyList(),
    val admins: List<String> = emptyList(),
    val moderators: List<String> = emptyList(),
    val pinnedMessageId: String? = null,
    val pinnedMessageText: String? = null,
    val description: String = "",
    val rules: String = "",
    val slowModeSeconds: Int = 0,
    val isPublic: Boolean = true,
    val photoUrl: String = "",
    val peerUid: String? = null,
    val peerDisplayName: String? = null,
    val peerUsername: String? = null,
    val peerStatus: String? = null,
    val peerPhotoUrl: String? = null,
    val peerHideLastSeen: Boolean = false,
    val peerHideOnlineStatus: Boolean = false,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false
)

data class ChatStory(
    val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val caption: String = "",
    val createdAt: Long = 0L,
    val expiresAt: Long = 0L,
    val viewedBy: List<String> = emptyList()
)

data class SearchDirectoryUser(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val status: String = "",
    val photoUrl: String = "",
    val bio: String = ""
)

data class ActiveCallRecord(
    val id: String = "",
    val roomId: String = "",
    val roomTitle: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val callType: String = "voice",
    val status: String = "ringing",
    val createdAt: Long = 0L,
    val participants: List<String> = emptyList()
)

// ==========================================
// 3. AUTHENTICATION & EMAIL VERIFICATION
// ==========================================
sealed class AuthUiState {
    data object Checking : AuthUiState()
    data object Unauthenticated : AuthUiState()
    data class AwaitingVerification(
        val email: String,
        val displayName: String,
        val username: String,
        val statusMessage: String? = null,
        val isError: Boolean = false
    ) : AuthUiState()
    data class Authenticated(val userId: String) : AuthUiState()
}

data class PasswordValidationResult(
    val minLength: Boolean,
    val hasUppercase: Boolean,
    val hasLowercase: Boolean,
    val hasDigit: Boolean,
    val hasSpecialChar: Boolean
) {
    val isStrong: Boolean
        get() = minLength && hasUppercase && hasLowercase && hasDigit && hasSpecialChar
}

fun validateStrongPassword(password: String): PasswordValidationResult {
    return PasswordValidationResult(
        minLength = password.length >= 8,
        hasUppercase = password.any { it.isUpperCase() },
        hasLowercase = password.any { it.isLowerCase() },
        hasDigit = password.any { it.isDigit() },
        hasSpecialChar = password.any { !it.isLetterOrDigit() }
    )
}

object EmailAuthManager {
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    fun currentUser() = auth.currentUser

    fun buildSafeUsername(displayName: String, email: String, uid: String): String {
        val raw = displayName
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        val base = when {
            raw.length >= 3 -> raw.take(14)
            else -> email.substringBefore("@")
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9_]"), "")
                .take(10)
                .ifBlank { "pulse_user" }
        }
        val suffix = uid.takeLast(4).lowercase(Locale.ROOT).ifBlank { "1001" }
        return "${base}_$suffix"
    }

    fun signInWithEmailPassword(
        emailInput: String,
        passwordInput: String,
        onResult: (success: Boolean, message: String, needsVerification: Boolean, email: String) -> Unit
    ) {
        val email = emailInput.trim()
        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            onResult(false, "Please enter a valid email address.", false, email)
            return
        }
        if (passwordInput.isBlank()) {
            onResult(false, "Please enter your password.", false, email)
            return
        }

        auth.signInWithEmailAndPassword(email, passwordInput)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user == null) {
                    onResult(false, "Unable to load account details.", false, email)
                    return@addOnSuccessListener
                }
                user.reload().addOnCompleteListener {
                    if (user.isEmailVerified) {
                        ensureUserProfileDocument(
                            uid = user.uid,
                            email = user.email ?: email,
                            preferredName = user.displayName ?: email.substringBefore("@"),
                            preferredUsername = null
                        ) { _, _ ->
                            onResult(true, "Signed in successfully.", false, email)
                        }
                    } else {
                        auth.signOut()
                        onResult(
                            false,
                            "Email not verified yet. Check your inbox (and Spam folder) for your verification link.",
                            true,
                            email
                        )
                    }
                }
            }
            .addOnFailureListener { e ->
                onResult(
                    false,
                    e.localizedMessage ?: "Sign in failed. Check your email and password.",
                    false,
                    email
                )
            }
    }

    fun registerWithEmailPassword(
        displayNameInput: String,
        usernameInput: String,
        emailInput: String,
        passwordInput: String,
        confirmPasswordInput: String,
        onResult: (success: Boolean, message: String, needsVerification: Boolean, email: String, displayName: String, username: String) -> Unit
    ) {
        val cleanName = displayNameInput.trim().ifBlank { "Pulse Member" }
        val email = emailInput.trim()
        val pwCheck = validateStrongPassword(passwordInput)

        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            onResult(false, "Please enter a valid email address.", false, email, cleanName, usernameInput.trim())
            return
        }
        if (!pwCheck.isStrong) {
            onResult(
                false,
                "Password must be 8+ characters with uppercase, lowercase, number, and special character.",
                false,
                email,
                cleanName,
                usernameInput.trim()
            )
            return
        }
        if (passwordInput != confirmPasswordInput) {
            onResult(false, "Passwords do not match.", false, email, cleanName, usernameInput.trim())
            return
        }

        auth.createUserWithEmailAndPassword(email, passwordInput)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user == null) {
                    onResult(false, "Account creation failed.", false, email, cleanName, usernameInput.trim())
                    return@addOnSuccessListener
                }

                val requestedUsername = usernameInput.trim()
                    .lowercase(Locale.ROOT)
                    .replace(Regex("[^a-z0-9_]"), "_")
                    .replace(Regex("_+"), "_")
                    .trim('_')
                val finalUsername = if (requestedUsername.length >= 3) {
                    requestedUsername.take(18)
                } else {
                    buildSafeUsername(cleanName, email, user.uid)
                }

                ensureUserProfileDocument(
                    uid = user.uid,
                    email = email,
                    preferredName = cleanName,
                    preferredUsername = finalUsername
                ) { _, _ ->
                    user.sendEmailVerification()
                        .addOnSuccessListener {
                            auth.signOut()
                            onResult(
                                true,
                                "Account created! A verification email was sent to $email. Verify it before signing in.",
                                true,
                                email,
                                cleanName,
                                finalUsername
                            )
                        }
                        .addOnFailureListener { sendErr ->
                            auth.signOut()
                            onResult(
                                false,
                                "Account created, but sending verification email failed: ${sendErr.localizedMessage ?: "try again"}",
                                true,
                                email,
                                cleanName,
                                finalUsername
                            )
                        }
                }
            }
            .addOnFailureListener { e ->
                onResult(
                    false,
                    e.localizedMessage ?: "Registration failed.",
                    false,
                    email,
                    cleanName,
                    usernameInput.trim()
                )
            }
    }

    fun resendVerificationEmail(
        emailInput: String,
        passwordInput: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val current = auth.currentUser
        if (current != null) {
            current.sendEmailVerification()
                .addOnSuccessListener {
                    auth.signOut()
                    onResult(true, "Verification email sent again. Please check your inbox and Spam folder.")
                }
                .addOnFailureListener { e ->
                    onResult(false, e.localizedMessage ?: "Could not resend verification email.")
                }
            return
        }

        val email = emailInput.trim()
        if (email.isBlank() || passwordInput.isBlank()) {
            onResult(false, "Enter your email and password above, then tap Resend Verification.")
            return
        }

        auth.signInWithEmailAndPassword(email, passwordInput)
            .addOnSuccessListener { res ->
                val user = res.user
                if (user == null) {
                    onResult(false, "Unable to locate account.")
                    return@addOnSuccessListener
                }
                user.reload().addOnCompleteListener {
                    if (user.isEmailVerified) {
                        ensureUserProfileDocument(
                            uid = user.uid,
                            email = user.email ?: email,
                            preferredName = user.displayName ?: email.substringBefore("@"),
                            preferredUsername = null
                        ) { _, _ ->
                            onResult(true, "Your email is already verified! You are signed in.")
                        }
                    } else {
                        user.sendEmailVerification()
                            .addOnSuccessListener {
                                auth.signOut()
                                onResult(true, "Verification email sent to $email. Check your inbox and Spam folder.")
                            }
                            .addOnFailureListener { err ->
                                auth.signOut()
                                onResult(false, err.localizedMessage ?: "Failed to send verification email.")
                            }
                    }
                }
            }
            .addOnFailureListener { e ->
                onResult(false, e.localizedMessage ?: "Could not verify credentials to resend email.")
            }
    }

    fun sendPasswordReset(
        emailInput: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val email = emailInput.trim()
        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            onResult(false, "Enter your registered email address first.")
            return
        }
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                onResult(true, "Password reset link sent to $email.")
            }
            .addOnFailureListener { e ->
                onResult(false, e.localizedMessage ?: "Failed to send password reset email.")
            }
    }

    fun ensureUserProfileDocument(
        uid: String,
        email: String,
        preferredName: String,
        preferredUsername: String?,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val safeName = preferredName.trim().ifBlank { email.substringBefore("@").ifBlank { "Pulse Member" } }
        val safeUsername = preferredUsername?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.length >= 3 }
            ?: buildSafeUsername(safeName, email, uid)

        val userRef = db.collection("users").document(uid)
        userRef.get()
            .addOnSuccessListener { snap ->
                val existingUsername = snap.getString("username")?.trim().orEmpty()
                val existingName = snap.getString("displayName")?.trim().orEmpty()
                val payload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "email" to email,
                    "displayName" to if (existingName.isNotBlank()) existingName else safeName,
                    "username" to if (existingUsername.isNotBlank()) existingUsername else safeUsername,
                    "updatedAt" to System.currentTimeMillis()
                )
                if (!snap.exists()) {
                    payload["status"] = "Online"
                    payload["bio"] = ""
                    payload["photoUrl"] = ""
                    payload["coins"] = 100L
                    payload["themeMode"] = "light"
                    payload["lowDataMode"] = true
                    payload["hideLastSeen"] = false
                    payload["hideReadReceipts"] = false
                    payload["hideOnlineStatus"] = false
                    payload["pushNotificationsEnabled"] = true
                    payload["messagePreviewsEnabled"] = true
                    payload["autoDownloadMedia"] = false
                    payload["appLockEnabled"] = false
                    payload["appLockPin"] = ""
                }
                userRef.set(payload, SetOptions.merge())
                    .addOnSuccessListener { onComplete(true, null) }
                    .addOnFailureListener { e -> onComplete(false, e.localizedMessage) }
            }
            .addOnFailureListener { e ->
                onComplete(false, e.localizedMessage)
            }
    }

    fun signOut(onDone: () -> Unit = {}) {
        try {
            auth.signOut()
        } finally {
            onDone()
        }
    }
}

// ==========================================
// 4. IMAGE & MEDIA HELPERS (CUSTOM AVATAR & PHOTOS)
// ==========================================
fun uriToCompressedBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int = 720,
    maxBase64Chars: Int = 650_000
): String? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > maxDimension * 2 || origH / sampleSize > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: return null

        val scale = minOf(
            maxDimension.toFloat() / decoded.width.coerceAtLeast(1),
            maxDimension.toFloat() / decoded.height.coerceAtLeast(1),
            1f
        )
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaledBitmap = if (targetW != decoded.width || targetH != decoded.height) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else {
            decoded
        }
        if (scaledBitmap != decoded) {
            decoded.recycle()
        }

        var quality = 82
        var encoded = ""
        while (quality >= 25) {
            val baos = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Chars) {
                break
            }
            quality -= 12
        }
        scaledBitmap.recycle()

        if (encoded.length > maxBase64Chars) null else encoded
    } catch (_: Exception) {
        null
    }
}

fun base64ToBitmap(raw: String?): ImageBitmap? {
    if (raw.isNullOrBlank()) return null
    return try {
        val clean = if (raw.startsWith("data:image")) raw.substringAfter(",") else raw
        val bytes = Base64.decode(clean, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

fun createTempCameraUri(context: Context): Uri? {
    return try {
        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        val file = File(dir, "pulse_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) {
        null
    }
}

// ==========================================
// 5. REUSABLE AVATAR & UI COMPONENTS
// ==========================================
@Composable
fun PulseAvatar(
    name: String,
    photoUrl: String?,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    showOnlineDot: Boolean = false,
    isOnline: Boolean = false
) {
    val colors = LocalPulseChatColors.current
    val bitmap = remember(photoUrl) {
        if (!photoUrl.isNullOrBlank() && !photoUrl.startsWith("http")) {
            base64ToBitmap(photoUrl)
        } else {
            null
        }
    }
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(colors.accentSoft)
                .border(1.dp, colors.border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "$name avatar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = initial,
                    color = colors.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.4f).sp.coerceIn(12.sp, 28.sp)
                )
            }
        }

        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.28f).coerceIn(9.dp, 14.dp))
                    .clip(CircleShape)
                    .background(colors.surface)
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(if (isOnline) colors.accent else colors.textMuted)
                )
            }
        }
    }
}

@Composable
fun FullScreenPhotoDialog(
    photoBase64OrUrl: String,
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit
) {
    val bitmap = remember(photoBase64OrUrl) { base64ToBitmap(photoBase64OrUrl) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0C120E),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                color = Color(0xFFB6C7BC),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close photo",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp, max = 440.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1A261F)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Unable to display image", color = Color.White)
                    }
                }
            }
        }
    }
}

// ==========================================
// 6. AUTHENTICATION & VERIFICATION SCREEN
// ==========================================
@Composable
fun AuthScreen(
    authState: AuthUiState,
    onAuthStateChange: (AuthUiState) -> Unit,
    onAuthenticated: (String) -> Unit
) {
    val colors = LocalPulseChatColors.current
    val initialAwaiting = authState as? AuthUiState.AwaitingVerification

    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var displayName by rememberSaveable { mutableStateOf(initialAwaiting?.displayName ?: "") }
    var username by rememberSaveable { mutableStateOf(initialAwaiting?.username ?: "") }
    var email by rememberSaveable { mutableStateOf(initialAwaiting?.email ?: "") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var isLoading by rememberSaveable { mutableStateOf(false) }
    var feedbackMessage by rememberSaveable { mutableStateOf(initialAwaiting?.statusMessage) }
    var feedbackIsError by rememberSaveable { mutableStateOf(initialAwaiting?.isError ?: false) }
    var showVerificationBanner by rememberSaveable { mutableStateOf(initialAwaiting != null) }

    LaunchedEffect(authState) {
        if (authState is AuthUiState.AwaitingVerification) {
            email = authState.email
            if (authState.displayName.isNotBlank()) displayName = authState.displayName
            if (authState.username.isNotBlank()) username = authState.username
            feedbackMessage = authState.statusMessage
            feedbackIsError = authState.isError
            showVerificationBanner = true
        }
    }

    val pwStrength = remember(password) { validateStrongPassword(password) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgTop)
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.accentSoft)
                    .border(1.dp, colors.border, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "PulseChat",
                    tint = colors.accent,
                    modifier = Modifier.size(38.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "PulseChat",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = if (isRegisterMode) {
                    "Create an account & verify your email"
                } else {
                    "Sign in with your verified email address"
                },
                fontSize = 14.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceLow)
                            .padding(4.dp)
                    ) {
                        listOf(false to "Sign In", true to "Create Account").forEach { (regMode, label) ->
                            val selected = isRegisterMode == regMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) colors.accent else Color.Transparent)
                                    .clickable {
                                        isRegisterMode = regMode
                                        feedbackMessage = null
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) colors.accentText else colors.textSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isRegisterMode) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username (optional)") },
                            placeholder = { Text("e.g. abebe_t") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle password visibility"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (isRegisterMode) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            label = { Text("Confirm Password") },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            leadingIcon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surfaceHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Password requirements:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val rules = listOf(
                                    pwStrength.minLength to "At least 8 characters",
                                    pwStrength.hasUppercase to "1 uppercase letter (A-Z)",
                                    pwStrength.hasLowercase to "1 lowercase letter (a-z)",
                                    pwStrength.hasDigit to "1 number (0-9)",
                                    pwStrength.hasSpecialChar to "1 special character (!@#...)"
                                )
                                rules.forEach { (met, label) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 1.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (met) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (met) colors.accent else colors.textMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            color = if (met) colors.textPrimary else colors.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    isLoading = true
                                    EmailAuthManager.sendPasswordReset(email) { ok, msg ->
                                        isLoading = false
                                        feedbackMessage = msg
                                        feedbackIsError = !ok
                                    }
                                }
                            ) {
                                Text("Forgot password?", color = colors.accent, fontSize = 13.sp)
                            }
                        }
                    }

                    if (!feedbackMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (feedbackIsError) colors.danger.copy(alpha = 0.12f) else colors.accentSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = feedbackMessage!!,
                                color = if (feedbackIsError) colors.danger else colors.accent,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            isLoading = true
                            feedbackMessage = null
                            if (isRegisterMode) {
                                EmailAuthManager.registerWithEmailPassword(
                                    displayNameInput = displayName,
                                    usernameInput = username,
                                    emailInput = email,
                                    passwordInput = password,
                                    confirmPasswordInput = confirmPassword
                                ) { ok, msg, needsVerif, em, dn, un ->
                                    isLoading = false
                                    feedbackMessage = msg
                                    feedbackIsError = !ok
                                    if (needsVerif) {
                                        showVerificationBanner = true
                                        onAuthStateChange(
                                            AuthUiState.AwaitingVerification(
                                                email = em,
                                                displayName = dn,
                                                username = un,
                                                statusMessage = msg,
                                                isError = !ok
                                            )
                                        )
                                    }
                                }
                            } else {
                                EmailAuthManager.signInWithEmailPassword(email, password) { ok, msg, needsVerif, em ->
                                    isLoading = false
                                    feedbackMessage = msg
                                    feedbackIsError = !ok
                                    if (needsVerif) {
                                        showVerificationBanner = true
                                        onAuthStateChange(
                                            AuthUiState.AwaitingVerification(
                                                email = em,
                                                displayName = displayName,
                                                username = username,
                                                statusMessage = msg,
                                                isError = true
                                            )
                                        )
                                    } else if (ok) {
                                        val uid = EmailAuthManager.currentUser()?.uid
                                        if (!uid.isNullOrBlank()) {
                                            onAuthenticated(uid)
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentText
                        )
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = colors.accentText,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (isRegisterMode) "Create Account & Send Verification" else "Sign In",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (showVerificationBanner) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceHigh,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Email Verification Required",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Open your email inbox (or Spam folder), tap the verification link, and then tap Sign In.",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            isLoading = true
                                            EmailAuthManager.resendVerificationEmail(email, password) { ok, msg ->
                                                isLoading = false
                                                feedbackMessage = msg
                                                feedbackIsError = !ok
                                            }
                                        },
                                        enabled = !isLoading,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Resend Link", fontSize = 12.sp)
                                    }
                                    Button(
                                        onClick = {
                                            isLoading = true
                                            EmailAuthManager.signInWithEmailPassword(email, password) { ok, msg, _, _ ->
                                                isLoading = false
                                                feedbackMessage = msg
                                                feedbackIsError = !ok
                                                if (ok) {
                                                    val uid = EmailAuthManager.currentUser()?.uid
                                                    if (!uid.isNullOrBlank()) onAuthenticated(uid)
                                                }
                                            }
                                        },
                                        enabled = !isLoading,
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.accentText
                                        )
                                    ) {
                                        Text("I Verified", fontSize = 12.sp)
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

// ==========================================
// 7. MAIN HOST & NAVIGATION SHELL
// ==========================================
@Composable
fun PulseChatMainHost(
    currentUid: String,
    sessionGeneration: Int,
    onSignOut: () -> Unit,
    onOpenRoom: (RoomSummary) -> Unit,
    onOpenDirectChat: (peerUid: String, peerName: String, peerUsername: String?, peerPhoto: String?) -> Unit,
    onShowCreateRoomDialog: () -> Unit,
    onShowJoinCodeDialog: (initialCode: String) -> Unit,
    onShowDirectChatDialog: () -> Unit,
    onOpenProfileView: () -> Unit,
    onOpenContactsView: () -> Unit,
    onOpenSavedMessages: () -> Unit,
    onOpenCallsView: () -> Unit,
    onOpenSettingsView: () -> Unit
) {
    val colors = LocalPulseChatColors.current
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var profile by remember(currentUid, sessionGeneration) {
        mutableStateOf(AccountProfile(uid = currentUid))
    }
    var rooms by remember(currentUid, sessionGeneration) {
        mutableStateOf<List<RoomSummary>>(emptyList())
    }
    var directoryUsers by remember(currentUid, sessionGeneration) {
        mutableStateOf<List<SearchDirectoryUser>>(emptyList())
    }
    var globalSearchQuery by rememberSaveable(currentUid, sessionGeneration) {
        mutableStateOf("")
    }
    var stories by remember(currentUid, sessionGeneration) {
        mutableStateOf<List<ChatStory>>(emptyList())
    }
    var activeCalls by remember(currentUid, sessionGeneration) {
        mutableStateOf<List<ActiveCallRecord>>(emptyList())
    }
    var blockedUsers by remember(currentUid, sessionGeneration) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var roomPreferences by remember(currentUid, sessionGeneration) {
        mutableStateOf>>(emptyMap())
    }
    var previewPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showStoryCreator by remember { mutableStateOf(false) }
    var storyCaption by remember { mutableStateOf("") }
    var selectedStoryUri by remember { mutableStateOf<Uri?>(null) }

    // Account profile listener
    DisposableEffect(currentUid, sessionGeneration) {
        val reg = db.collection("users").document(currentUid)
            .addSnapshotListener { snap, _ ->
                if (snap != null && snap.exists()) {
                    profile = AccountProfile(
                        uid = currentUid,
                        email = snap.getString("email") ?: "",
                        displayName = snap.getString("displayName") ?: "Pulse Member",
                        username = snap.getString("username") ?: "",
                        status = snap.getString("status") ?: "Online",
                        photoUrl = snap.getString("photoUrl") ?: "",
                        bio = snap.getString("bio") ?: "",
                        coins = snap.getLong("coins") ?: 100L,
                        themeMode = snap.getString("themeMode") ?: "light",
                        lowDataMode = snap.getBoolean("lowDataMode") ?: true,
                        hideLastSeen = snap.getBoolean("hideLastSeen") ?: false,
                        hideReadReceipts = snap.getBoolean("hideReadReceipts") ?: false,
                        hideOnlineStatus = snap.getBoolean("hideOnlineStatus") ?: false,
                        pushNotificationsEnabled = snap.getBoolean("pushNotificationsEnabled") ?: true,
                        messagePreviewsEnabled = snap.getBoolean("messagePreviewsEnabled") ?: true,
                        autoDownloadMedia = snap.getBoolean("autoDownloadMedia") ?: false,
                        appLockEnabled = snap.getBoolean("appLockEnabled") ?: false,
                        appLockPin = snap.getString("appLockPin") ?: ""
                    )
                }
            }
        onDispose { reg.remove() }
    }

    // Blocked users listener
    DisposableEffect(currentUid, sessionGeneration) {
        val reg = db.collection("users").document(currentUid).collection("blocked")
            .addSnapshotListener { snap, _ ->
                blockedUsers = snap?.documents?.map { it.id }?.toSet() ?: emptySet()
            }
        onDispose { reg.remove() }
    }

    // Per-room preferences listener (pin / mute / unread)
    DisposableEffect(currentUid, sessionGeneration) {
        val reg = db.collection("users").document(currentUid).collection("roomPrefs")
            .addSnapshotListener { snap, _ ->
                val map = mutableMapOf<String, Map<String, Any>>()
                snap?.documents?.forEach { doc ->
                    doc.data?.let { map[doc.id] = it }
                }
                roomPreferences = map
            }
        onDispose { reg.remove() }
    }

    // Directory users listener for global search (@username / displayName)
    DisposableEffect(currentUid, sessionGeneration) {
        val reg = db.collection("users")
            .limit(200)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.mapNotNull { doc ->
                    val uid = doc.id
                    if (uid == currentUid || uid in blockedUsers) return@mapNotNull null
                    SearchDirectoryUser(
                        uid = uid,
                        displayName = doc.getString("displayName") ?: "Pulse User",
                        username = doc.getString("username") ?: "",
                        status = doc.getString("status") ?: "",
                        photoUrl = doc.getString("photoUrl") ?: "",
                        bio = doc.getString("bio") ?: ""
                    )
                }.orEmpty()
                directoryUsers = list
            }
        onDispose { reg.remove() }
    }

    // Rooms listener
    DisposableEffect(currentUid, sessionGeneration, roomPreferences, blockedUsers) {
        val reg = db.collection("rooms")
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.mapNotNull { doc ->
                    val members = (doc.get("members") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                    val isPublic = doc.getBoolean("isPublic") ?: true
                    val type = doc.getString("type") ?: "group"
                    if (currentUid !in members && !isPublic) return@mapNotNull null
                    if (type == "direct" && currentUid !in members) return@mapNotNull null

                    val peerUid = if (type == "direct") {
                        members.firstOrNull { it != currentUid }
                    } else null
                    if (peerUid != null && peerUid in blockedUsers) return@mapNotNull null

                    val prefs = roomPreferences[doc.id].orEmpty()
                    val isPinned = prefs["pinned"] as? Boolean ?: false
                    val isMuted = prefs["muted"] as? Boolean ?: false
                    val unread = (prefs["unread"] as? Number)?.toInt() ?: 0

                    RoomSummary(
                        id = doc.id,
                        title = doc.getString("title") ?: "Room",
                        type = type,
                        joinCode = doc.getString("joinCode") ?: "",
                        memberCount = (doc.getLong("memberCount")?.toInt() ?: members.size).coerceAtLeast(1),
                        lastMessage = doc.getString("lastMessage") ?: "",
                        lastMessageAt = doc.getLong("lastMessageAt") ?: 0L,
                        lastSenderId = doc.getString("lastSenderId") ?: "",
                        lastMessageType = doc.getString("lastMessageType") ?: "text",
                        ownerUid = doc.getString("ownerUid") ?: "",
                        members = members,
                        admins = (doc.get("admins") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
                        moderators = (doc.get("moderators") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty(),
                        pinnedMessageId = doc.getString("pinnedMessageId"),
                        pinnedMessageText = doc.getString("pinnedMessageText"),
                        description = doc.getString("description") ?: "",
                        rules = doc.getString("rules") ?: "",
                        slowModeSeconds = doc.getLong("slowModeSeconds")?.toInt() ?: 0,
                        isPublic = isPublic,
                        photoUrl = doc.getString("photoUrl") ?: "",
                        peerUid = peerUid,
                        peerDisplayName = doc.getString("peerDisplayName"),
                        peerUsername = doc.getString("peerUsername"),
                        peerStatus = doc.getString("peerStatus"),
                        peerPhotoUrl = doc.getString("peerPhotoUrl"),
                        peerHideLastSeen = doc.getBoolean("peerHideLastSeen") ?: false,
                        peerHideOnlineStatus = doc.getBoolean("peerHideOnlineStatus") ?: false,
                        unreadCount = unread,
                        isPinned = isPinned,
                        isMuted = isMuted
                    )
                }.orEmpty()
                    .sortedWith(
                        compareByDescending<RoomSummary> { it.isPinned }
                            .thenByDescending { it.lastMessageAt }
                    )
                rooms = list
            }
        onDispose { reg.remove() }
    }

    // Active 24h stories listener
    DisposableEffect(currentUid, sessionGeneration) {
        val now = System.currentTimeMillis()
        val reg = db.collection("stories")
            .whereGreaterThan("expiresAt", now)
            .orderBy("expiresAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                val currentTime = System.currentTimeMillis()
                stories = snap?.documents?.mapNotNull { doc ->
                    val expires = doc.getLong("expiresAt") ?: 0L
                    if (expires <= currentTime) return@mapNotNull null
                    val author = doc.getString("authorUid") ?: ""
                    if (author in blockedUsers) return@mapNotNull null
                    ChatStory(
                        id = doc.id,
                        authorUid = author,
                        authorName = doc.getString("authorName") ?: "Member",
                        authorPhotoUrl = doc.getString("authorPhotoUrl") ?: "",
                        caption = doc.getString("caption") ?: "",
                        createdAt = doc.getLong("createdAt") ?: 0L,
                        expiresAt = expires,
                        viewedBy = (doc.get("viewedBy") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                    )
                }.orEmpty()
            }
        onDispose { reg.remove() }
    }

    // Active calls listener
    DisposableEffect(currentUid, sessionGeneration) {
        val reg = db.collection("calls")
            .whereIn("status", listOf("ringing", "active"))
            .addSnapshotListener { snap, _ ->
                activeCalls = snap?.documents?.mapNotNull { doc ->
                    val participants = (doc.get("participants") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                    val caller = doc.getString("callerUid") ?: ""
                    if (currentUid != caller && currentUid !in participants) return@mapNotNull null
                    ActiveCallRecord(
                        id = doc.id,
                        roomId = doc.getString("roomId") ?: "",
                        roomTitle = doc.getString("roomTitle") ?: "Call",
                        callerUid = caller,
                        callerName = doc.getString("callerName") ?: "Caller",
                        callType = doc.getString("callType") ?: "voice",
                        status = doc.getString("status") ?: "ringing",
                        createdAt = doc.getLong("createdAt") ?: 0L,
                        participants = participants
                    )
                }.orEmpty()
            }
        onDispose { reg.remove() }
    }

    val storyPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedStoryUri = uri
            showStoryCreator = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = colors.surface,
                drawerContentColor = colors.textPrimary
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceHigh)
                        .padding(18.dp)
                ) {
                    PulseAvatar(
                        name = profile.displayName,
                        photoUrl = profile.photoUrl,
                        size = 56.dp,
                        showOnlineDot = !profile.hideOnlineStatus,
                        isOnline = profile.status.equals("Online", ignoreCase = true),
                        modifier = Modifier.clickable {
                            if (profile.photoUrl.isNotBlank()) {
                                previewPhoto = profile.photoUrl to profile.displayName
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = profile.displayName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colors.textPrimary
                    )
                    if (profile.username.isNotBlank()) {
                        Text(
                            text = "@${profile.username}",
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.accentSoft
                    ) {
                        Text(
                            text = "${profile.coins} coins",
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val drawerItems = listOf(
                    Triple(Icons.Rounded.Person, "My Profile") { onOpenProfileView() },
                    Triple(Icons.Rounded.Contacts, "Contacts & People") { onOpenContactsView() },
                    Triple(Icons.Rounded.Bookmark, "Saved Messages") { onOpenSavedMessages() },
                    Triple(Icons.Rounded.Call, "Calls (${activeCalls.size})") { onOpenCallsView() },
                    Triple(Icons.Rounded.Settings, "Settings & Privacy") { onOpenSettingsView() }
                )

                drawerItems.forEach { (icon, label, action) ->
                    NavigationDrawerItem(
                        icon = { Icon(icon, contentDescription = null, tint = colors.accent) },
                        label = { Text(label, color = colors.textPrimary, fontWeight = FontWeight.Medium) },
                        selected = false,
                        onClick = { action() },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))
                HorizontalDivider(color = colors.border)
                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.Logout, contentDescription = null, tint = colors.danger) },
                    label = { Text("Sign Out", color = colors.danger, fontWeight = FontWeight.SemiBold) },
                    selected = false,
                    onClick = { onSignOut() },
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    ) {
        Scaffold(
            containerColor = colors.bgTop,
            topBar = {
                Surface(
                    color = colors.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onOpenProfileView() }) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Open menu",
                                tint = colors.textPrimary
                            )
                        }

                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pulse",
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = colors.textPrimary
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = {
                                val nextMode = if (colors.isDark) "light" else "dark"
                                db.collection("users").document(currentUid)
                                    .set(mapOf("themeMode" to nextMode), SetOptions.merge())
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle theme",
                                tint = colors.warning,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.surfaceHigh,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.clickable {
                                val nextLowData = !profile.lowDataMode
                                db.collection("users").document(currentUid)
                                    .set(mapOf("lowDataMode" to nextLowData), SetOptions.merge())
                            }
                        ) {
                            Text(
                                text = if (profile.lowDataMode) "• Online + Low Data" else "• Online",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        PulseAvatar(
                            name = profile.displayName,
                            photoUrl = profile.photoUrl,
                            size = 34.dp,
                            modifier = Modifier.clickable { onOpenProfileView() }
                        )
                    }
                }
            }
        ) { innerPadding ->
            val trimmedQuery = globalSearchQuery.trim()
            val normalizedQuery = trimmedQuery.removePrefix("@").lowercase(Locale.ROOT)
            val isSearching = trimmedQuery.isNotEmpty()

            val matchedUsers = remember(normalizedQuery, directoryUsers, currentUid) {
                if (!isSearching) emptyList()
                else directoryUsers.filter { user ->
                    user.uid != currentUid && (
                        user.username.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                            user.displayName.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                            user.uid.lowercase(Locale.ROOT).contains(normalizedQuery)
                        )
                }
            }

            val matchedRooms = remember(normalizedQuery, rooms) {
                if (!isSearching) rooms
                else rooms.filter { room ->
                    room.title.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                        room.type.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                        room.joinCode.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                        (room.peerUsername?.lowercase(Locale.ROOT)?.contains(normalizedQuery) == true) ||
                        (room.peerDisplayName?.lowercase(Locale.ROOT)?.contains(normalizedQuery) == true)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Channels & Groups",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.accentSoft,
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = null,
                                    tint = colors.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${profile.coins} coins",
                                    color = colors.accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                // 24h Photo Stories Card
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "24h Photo Stories",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = colors.textPrimary
                                    )
                                }
                                Text(
                                    text = "${stories.size} active",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        storyPickerLauncher.launch("image/*")
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentSoft)
                                            .border(1.5.dp, colors.accent, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddAPhoto,
                                            contentDescription = "Add Story",
                                            tint = colors.accent
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "My Story",
                                        fontSize = 11.sp,
                                        color = colors.textPrimary
                                    )
                                }

                                stories.forEach { story ->
                                    val label = if (story.authorUid == currentUid) "You" else story.authorName
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable {
                                            if (story.authorUid != currentUid && currentUid !in story.viewedBy) {
                                                db.collection("stories").document(story.id)
                                                    .update("viewedBy", FieldValue.arrayUnion(currentUid))
                                            }
                                            previewPhoto = story.caption to label
                                        }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, colors.accent, CircleShape)
                                                .padding(2.dp)
                                        ) {
                                            PulseAvatar(
                                                name = label,
                                                photoUrl = story.authorPhotoUrl,
                                                size = 52.dp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Search @username, group, channel or code bar
                item {
                    OutlinedTextField(
                        value = globalSearchQuery,
                        onValueChange = { globalSearchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = colors.textMuted
                            )
                        },
                        trailingIcon = {
                            if (globalSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { globalSearchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = colors.textMuted
                                    )
                                }
                            }
                        },
                        placeholder = {
                            Text(
                                text = "Search @username, group, channel or code..",
                                fontSize = 13.sp,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.surface,
                            unfocusedContainerColor = colors.surface,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            cursorColor = colors.accent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Action Row: 1-to-1 | Code | + Room
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onShowDirectChatDialog() },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.surface,
                                contentColor = colors.textPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("1-to-1", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = { onShowJoinCodeDialog("") },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.surface,
                                contentColor = colors.textPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Code", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = { onShowCreateRoomDialog() },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.accentText
                            )
                        ) {
                            Text("+ Room", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Matching Users Section when searching
                if (isSearching && matchedUsers.isNotEmpty()) {
                    item {
                        Text(
                            text = "Users (${matchedUsers.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    items(matchedUsers, key = { "user_${it.uid}" }) { user ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenDirectChat(
                                        user.uid,
                                        user.displayName,
                                        user.username.ifBlank { null },
                                        user.photoUrl.ifBlank { null }
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PulseAvatar(
                                    name = user.displayName,
                                    photoUrl = user.photoUrl,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.displayName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (user.username.isNotBlank()) "@${user.username}" else user.status,
                                        fontSize = 12.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = colors.accentSoft
                                ) {
                                    Text(
                                        text = "Message",
                                        color = colors.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Matching Groups / Channels / Rooms Section Header when searching
                if (isSearching) {
                    item {
                        Text(
                            text = "Groups, Channels & Chats (${matchedRooms.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                // Empty State or Room Cards
                if (matchedRooms.isEmpty() && (!isSearching || matchedUsers.isEmpty())) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (isSearching) {
                                        "No matching @username, group, channel or code found for \"$trimmedQuery\"."
                                    } else {
                                        "No channels or groups yet. Tap + Room or Code to join or create one."
                                    },
                                    color = colors.textSecondary,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(matchedRooms, key = { it.id }) { room ->
                        val isDirect = room.type.equals("direct", ignoreCase = true)
                        val displayTitle = if (isDirect && !room.peerDisplayName.isNullOrBlank()) {
                            if (!room.peerUsername.isNullOrBlank()) {
                                "${room.peerDisplayName} (@${room.peerUsername})"
                            } else {
                                room.peerDisplayName
                            }
                        } else {
                            room.title
                        }
                        val avatarPhoto = if (isDirect) room.peerPhotoUrl else room.photoUrl
                        val timeText = remember(room.lastMessageAt) {
                            if (room.lastMessageAt > 0L) {
                                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(room.lastMessageAt))
                            } else {
                                ""
                            }
                        }
                        val subtitleText = when {
                            room.lastMessageType == "photo" -> "📷 Photo"
                            room.lastMessage.isNotBlank() -> room.lastMessage
                            room.type.equals("channel", ignoreCase = true) -> "Channel"
                            isDirect -> "1-to-1 chat"
                            else -> "Start the conversation in this group"
                        }
                        val rightMeta = when {
                            room.type.equals("channel", ignoreCase = true) -> "📢 Channel • ${room.memberCount}"
                            isDirect -> "1-to-1"
                            else -> "👥 Group • ${room.memberCount}"
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenRoom(room) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                PulseAvatar(
                                    name = displayTitle,
                                    photoUrl = avatarPhoto,
                                    size = 46.dp,
                                    modifier = Modifier.clickable {
                                        if (!avatarPhoto.isNullOrBlank()) {
                                            previewPhoto = avatarPhoto to displayTitle
                                        }
                                    }
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = displayTitle,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = timeText,
                                            fontSize = 12.sp,
                                            color = colors.textSecondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = subtitleText,
                                            fontSize = 13.sp,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = buildString {
                                                if (room.isPinned) append("📌 ")
                                                append(rightMeta)
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.textPrimary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(
                                            text = if (room.isPinned) "Unpin" else "Pin",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accent,
                                            modifier = Modifier.clickable {
                                                db.collection("users").document(currentUid)
                                                    .collection("roomPrefs").document(room.id)
                                                    .set(mapOf("pinned" to !room.isPinned), SetOptions.merge())
                                            }
                                        )
                                        Text(
                                            text = if (room.isMuted) "Unmute" else "Mute",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accent,
                                            modifier = Modifier.clickable {
                                                db.collection("users").document(currentUid)
                                                    .collection("roomPrefs").document(room.id)
                                                    .set(mapOf("muted" to !room.isMuted), SetOptions.merge())
                                            }
                                        )
                                        Text(
                                            text = "Clear",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accent,
                                            modifier = Modifier.clickable {
                                                db.collection("rooms").document(room.id)
                                                    .set(
                                                        mapOf(
                                                            "lastMessage" to "",
                                                            "lastMessageType" to "text"
                                                        ),
                                                        SetOptions.merge()
                                                    )
                                            }
                                        )
                                        Text(
                                            text = "Delete",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.danger,
                                            modifier = Modifier.clickable {
                                                if (room.ownerUid == currentUid || isDirect) {
                                                    db.collection("rooms").document(room.id).delete()
                                                } else {
                                                    db.collection("rooms").document(room.id)
                                                        .update(
                                                            "members", FieldValue.arrayRemove(currentUid),
                                                            "memberCount", FieldValue.increment(-1)
                                                        )
                                                }
                                            }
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

    if (showStoryCreator && selectedStoryUri != null) {
        AlertDialog(
            onDismissRequest = {
                showStoryCreator = false
                selectedStoryUri = null
                storyCaption = ""
            },
            title = { Text("Post 24h Photo Story") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your story will stay visible for 24 hours.",
                        fontSize = 13.sp,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = storyCaption,
                        onValueChange = { storyCaption = it },
                        label = { Text("Caption (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = selectedStoryUri ?: return@TextButton
                        val base64Img = uriToCompressedBase64(context, uri, maxDimension = 720)
                        if (base64Img != null) {
                            val now = System.currentTimeMillis()
                            val storyDoc = mapOf(
                                "authorUid" to currentUid,
                                "authorName" to profile.displayName,
                                "authorPhotoUrl" to profile.photoUrl,
                                "caption" to base64Img,
                                "createdAt" to now,
                                "expiresAt" to (now + 24L * 60L * 60L * 1000L),
                                "viewedBy" to listOf(currentUid)
                            )
                            db.collection("stories").add(storyDoc)
                            Toast.makeText(context, "Story published for 24h", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not process story image", Toast.LENGTH_SHORT).show()
                        }
                        showStoryCreator = false
                        selectedStoryUri = null
                        storyCaption = ""
                    }
                ) {
                    Text("Publish", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showStoryCreator = false
                        selectedStoryUri = null
                        storyCaption = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (previewPhoto != null) {
        val (imgData, imgTitle) = previewPhoto!!
        FullScreenPhotoDialog(
            photoBase64OrUrl = imgData,
            title = imgTitle,
            onDismiss = { previewPhoto = null }
        )
    }
}

// ==========================================
// 8. ROOM MESSAGES, REACTIONS, REPLIES & MEDIA
// ==========================================
@Composable
fun EnhancedRoomMessagesView(
    roomId: String,
    currentUid: String,
    currentDisplayName: String,
    hideReadReceipts: Boolean,
    lowDataMode: Boolean,
    imageByMessageId: Map<String, String>,
    onCacheImage: (String, String) -> Unit,
    onPreviewPhoto: (base64OrUrl: String, title: String, subtitle: String?) -> Unit
) {
    val colors = LocalPulseChatColors.current
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }

    var messages by remember(roomId) { mutableStateOf<List>>(emptyList()) }
    var messageText by rememberSaveable(roomId) { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var editingMessage by remember { mutableStateOf<Pair<String, String>?>(null) }
    var searchQuery by rememberSaveable(roomId) { mutableStateOf("") }
    var showSearchBar by rememberSaveable(roomId) { mutableStateOf(false) }

    DisposableEffect(roomId) {
        val reg = db.collection("rooms").document(roomId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(120)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { doc ->
                    val data = doc.data.orEmpty().toMutableMap()
                    data["id"] = doc.id
                    data
                }.orEmpty()
                messages = list
            }
        onDispose { reg.remove() }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val encoded = uriToCompressedBase64(
                context = context,
                uri = uri,
                maxDimension = if (lowDataMode) 600 else 960
            )
            if (encoded != null) {
                val now = System.currentTimeMillis()
                val msgDoc = hashMapOf<String, Any>(
                    "senderId" to currentUid,
                    "senderName" to currentDisplayName,
                    "text" to "Photo",
                    "type" to "photo",
                    "imageBase64" to encoded,
                    "createdAt" to now,
                    "reactions" to emptyMap<String, List<String>>()
                )
                db.collection("rooms").document(roomId).collection("messages")
                    .add(msgDoc)
                    .addOnSuccessListener { created ->
                        onCacheImage(created.id, encoded)
                    }
                db.collection("rooms").document(roomId).set(
                    mapOf(
                        "lastMessage" to "Photo",
                        "lastMessageType" to "photo",
                        "lastMessageAt" to now,
                        "lastSenderId" to currentUid
                    ),
                    SetOptions.merge()
                )
            } else {
                Toast.makeText(context, "Image too large or unreadable", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun sendOrSaveText() {
        val clean = messageText.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()

        val editTarget = editingMessage
        if (editTarget != null) {
            db.collection("rooms").document(roomId).collection("messages")
                .document(editTarget.first)
                .set(mapOf("text" to clean, "editedAt" to now), SetOptions.merge())
            editingMessage = null
            messageText = ""
            return
        }

        val payload = hashMapOf<String, Any>(
            "senderId" to currentUid,
            "senderName" to currentDisplayName,
            "text" to clean,
            "type" to "text",
            "createdAt" to now,
            "reactions" to emptyMap<String, List<String>>()
        )
        replyingTo?.let { (replyId, replySnippet) ->
            payload["replyToId"] = replyId
            payload["replyToText"] = replySnippet
        }

        db.collection("rooms").document(roomId).collection("messages").add(payload)
        db.collection("rooms").document(roomId).set(
            mapOf(
                "lastMessage" to clean,
                "lastMessageType" to "text",
                "lastMessageAt" to now,
                "lastSenderId" to currentUid
            ),
            SetOptions.merge()
        )
        messageText = ""
        replyingTo = null
    }

    val visibleMessages = remember(messages, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) messages
        else messages.filter { m ->
            val txt = (m["text"] as? String).orEmpty().lowercase(Locale.ROOT)
            val sender = (m["senderName"] as? String).orEmpty().lowercase(Locale.ROOT)
            txt.contains(q) || sender.contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(onClick = {
                showSearchBar = !showSearchBar
                if (!showSearchBar) searchQuery = ""
            }) {
                Icon(
                    imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "Search in room",
                    tint = colors.textSecondary
                )
            }
        }

        if (showSearchBar) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search messages...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(visibleMessages, key = { (it["id"] as? String) ?: it.hashCode().toString() }) { msg ->
                val msgId = (msg["id"] as? String).orEmpty()
                val senderId = (msg["senderId"] as? String).orEmpty()
                val senderName = (msg["senderName"] as? String).orEmpty().ifBlank { "Member" }
                val text = (msg["text"] as? String).orEmpty()
                val type = (msg["type"] as? String).orEmpty()
                val isMine = senderId == currentUid
                val createdAt = (msg["createdAt"] as? Number)?.toLong() ?: 0L
                val editedAt = (msg["editedAt"] as? Number)?.toLong() ?: 0L
                val replySnippet = msg["replyToText"] as? String
                val rawReactions = msg["reactions"] as? Map<*, *>

                val inlinePhoto = msg["imageBase64"] as? String
                val resolvedPhoto = when {
                    !inlinePhoto.isNullOrBlank() -> inlinePhoto
                    !imageByMessageId[msgId].isNullOrBlank() -> imageByMessageId[msgId]
                    else -> null
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isMine) colors.accentSoft else colors.surface,
                        border = BorderStroke(1.dp, if (isMine) colors.accent.copy(alpha = 0.3f) else colors.border),
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (!isMine) {
                                Text(
                                    text = senderName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = colors.accent
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                            }

                            if (!replySnippet.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colors.surfaceHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                ) {
                                    Text(
                                        text = "↩ $replySnippet",
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }

                            if (type == "photo" && !resolvedPhoto.isNullOrBlank()) {
                                val bmp = remember(resolvedPhoto) { base64ToBitmap(resolvedPhoto) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "Photo message",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 120.dp, max = 230.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onPreviewPhoto(
                                                    resolvedPhoto,
                                                    senderName,
                                                    if (createdAt > 0L) {
                                                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                                                            .format(Date(createdAt))
                                                    } else null
                                                )
                                            },
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }

                            if (text.isNotBlank() && !(type == "photo" && text == "Photo" && resolvedPhoto != null)) {
                                Text(
                                    text = text,
                                    fontSize = 14.sp,
                                    color = colors.textPrimary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (editedAt > 0L) {
                                    Text(
                                        text = "edited · ",
                                        fontSize = 10.sp,
                                        color = colors.textMuted
                                    )
                                }
                                if (createdAt > 0L) {
                                    Text(
                                        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(createdAt)),
                                        fontSize = 10.sp,
                                        color = colors.textMuted
                                    )
                                }
                                if (isMine && !hideReadReceipts) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.DoneAll,
                                        contentDescription = "Delivered",
                                        tint = colors.accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }

                            if (rawReactions != null && rawReactions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    rawReactions.entries.forEach { (emojiKey, usersList) ->
                                        val emoji = emojiKey?.toString().orEmpty()
                                        val users = (usersList as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                                        if (emoji.isNotBlank() && users.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = colors.surfaceHigh,
                                                modifier = Modifier.clickable {
                                                    if (msgId.isNotBlank()) {
                                                        val updateOp = if (currentUid in users) {
                                                            FieldValue.arrayRemove(currentUid)
                                                        } else {
                                                            FieldValue.arrayUnion(currentUid)
                                                        }
                                                        db.collection("rooms").document(roomId)
                                                            .collection("messages").document(msgId)
                                                            .update("reactions.$emoji", updateOp)
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    text = "$emoji ${users.size}",
                                                    fontSize = 11.sp,
                                                    color = colors.textPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("👍", "❤️", "🔥").forEach { quickEmoji ->
                            Text(
                                text = quickEmoji,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    if (msgId.isNotBlank()) {
                                        db.collection("rooms").document(roomId)
                                            .collection("messages").document(msgId)
                                            .update("reactions.$quickEmoji", FieldValue.arrayUnion(currentUid))
                                    }
                                }
                            )
                        }
                        Text(
                            text = "Reply",
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            modifier = Modifier.clickable {
                                replyingTo = msgId to (if (text.isNotBlank()) text else "Photo")
                            }
                        )
                        if (isMine && type == "text" && msgId.isNotBlank()) {
                            Text(
                                text = "Edit",
                                fontSize = 11.sp,
                                color = colors.accent,
                                modifier = Modifier.clickable {
                                    editingMessage = msgId to text
                                    messageText = text
                                }
                            )
                            Text(
                                text = "Delete",
                                fontSize = 11.sp,
                                color = colors.danger,
                                modifier = Modifier.clickable {
                                    db.collection("rooms").document(roomId)
                                        .collection("messages").document(msgId)
                                        .delete()
                                }
                            )
                        }
                    }
                }
            }
        }

        if (replyingTo != null || editingMessage != null) {
            Surface(
                color = colors.surfaceHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (editingMessage != null) {
                            "Editing message"
                        } else {
                            "Replying to: ${replyingTo?.second.orEmpty()}"
                        },
                        fontSize = 12.sp,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            replyingTo = null
                            if (editingMessage != null) {
                                editingMessage = null
                                messageText = ""
                            }
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Surface(
            color = colors.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { photoPickerLauncher.launch("image/*") }) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = "Send photo",
                        tint = colors.accent
                    )
                }

                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    placeholder = { Text("Write a message...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = { sendOrSaveText() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Send",
                        tint = colors.accentText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// 9. ROOM MANAGEMENT, PRIVACY & APP LOCK
// ==========================================
@Composable
fun RoomManagementSheetContent(
    room: RoomSummary,
    currentUid: String,
    onUpdateRoom: (Map<String, Any>) -> Unit
) {
    val colors = LocalPulseChatColors.current
    val isOwner = room.ownerUid == currentUid
    val isAdmin = isOwner || currentUid in room.admins
    val isModerator = isAdmin || currentUid in room.moderators

    var description by remember(room.id, room.description) { mutableStateOf(room.description) }
    var rules by remember(room.id, room.rules) { mutableStateOf(room.rules) }
    var slowModeText by remember(room.id, room.slowModeSeconds) { mutableStateOf(room.slowModeSeconds.toString()) }
    var isPublic by remember(room.id, room.isPublic) { mutableStateOf(room.isPublic) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Room Details & Permissions",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = colors.textPrimary
        )

        Text(
            text = "Type: ${room.type.uppercase(Locale.ROOT)} • Code: ${room.joinCode.ifBlank { "Private" }} • Members: ${room.memberCount}",
            fontSize = 12.sp,
            color = colors.textSecondary
        )

        val roleLabel = when {
            isOwner -> "Owner"
            currentUid in room.admins -> "Admin"
            currentUid in room.moderators -> "Moderator"
            else -> "Member"
        }
        Text(
            text = "Your role: $roleLabel",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.accent
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            enabled = isAdmin,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = rules,
            onValueChange = { rules = it },
            label = { Text("Group / Channel Rules") },
            enabled = isModerator,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = slowModeText,
            onValueChange = { slowModeText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Slow mode (seconds)") },
            enabled = isModerator,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Publicly discoverable", color = colors.textPrimary, fontSize = 14.sp)
            Switch(
                checked = isPublic,
                onCheckedChange = { if (isAdmin) isPublic = it },
                enabled = isAdmin
            )
        }

        if (isModerator) {
            Button(
                onClick = {
                    val slowSec = slowModeText.toIntOrNull()?.coerceIn(0, 3600) ?: 0
                    val updates = mutableMapOf<String, Any>(
                        "rules" to rules.trim(),
                        "slowModeSeconds" to slowSec
                    )
                    if (isAdmin) {
                        updates["description"] = description.trim()
                        updates["isPublic"] = isPublic
                    }
                    onUpdateRoom(updates)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentText
                )
            ) {
                Text("Save Room Settings", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PrivacyAndLockScreen(
    currentUid: String,
    profile: AccountProfile,
    blockedUsers: Set<String>,
    onBack: () -> Unit
) {
    val colors = LocalPulseChatColors.current
    val db = remember { FirebaseFirestore.getInstance() }

    var hideLastSeen by remember(profile.hideLastSeen) { mutableStateOf(profile.hideLastSeen) }
    var hideReadReceipts by remember(profile.hideReadReceipts) { mutableStateOf(profile.hideReadReceipts) }
    var hideOnlineStatus by remember(profile.hideOnlineStatus) { mutableStateOf(profile.hideOnlineStatus) }
    var appLockEnabled by remember(profile.appLockEnabled) { mutableStateOf(profile.appLockEnabled) }
    var pinInput by remember(profile.appLockPin) { mutableStateOf(profile.appLockPin) }

    fun savePrivacy(field: String, value: Boolean) {
        db.collection("users").document(currentUid)
            .set(mapOf(field to value), SetOptions.merge())
    }

    Scaffold(
        containerColor = colors.bgTop,
        topBar = {
            TopAppBar(
                title = { Text("Privacy & App Lock", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Presence & Read Receipts", fontWeight = FontWeight.Bold, color = colors.textPrimary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hide online status", color = colors.textPrimary, fontSize = 14.sp)
                        Switch(
                            checked = hideOnlineStatus,
                            onCheckedChange = {
                                hideOnlineStatus = it
                                savePrivacy("hideOnlineStatus", it)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hide last seen", color = colors.textPrimary, fontSize = 14.sp)
                        Switch(
                            checked = hideLastSeen,
                            onCheckedChange = {
                                hideLastSeen = it
                                savePrivacy("hideLastSeen", it)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hide read receipts", color = colors.textPrimary, fontSize = 14.sp)
                        Switch(
                            checked = hideReadReceipts,
                            onCheckedChange = {
                                hideReadReceipts = it
                                savePrivacy("hideReadReceipts", it)
                            }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Passcode Lock", fontWeight = FontWeight.Bold, color = colors.textPrimary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Require PIN on launch", color = colors.textPrimary, fontSize = 14.sp)
                        Switch(
                            checked = appLockEnabled,
                            onCheckedChange = { enabled ->
                                appLockEnabled = enabled
                                savePrivacy("appLockEnabled", enabled)
                            }
                        )
                    }

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("4-6 digit PIN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Button(
                        onClick = {
                            if (pinInput.length >= 4) {
                                db.collection("users").document(currentUid)
                                    .set(
                                        mapOf(
                                            "appLockPin" to pinInput,
                                            "appLockEnabled" to true
                                        ),
                                        SetOptions.merge()
                                    )
                                appLockEnabled = true
                            }
                        },
                        enabled = pinInput.length >= 4,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentText
                        )
                    ) {
                        Text("Save PIN")
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Blocked Users (${blockedUsers.size})", fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    if (blockedUsers.isEmpty()) {
                        Text("No blocked accounts.", fontSize = 13.sp, color = colors.textSecondary)
                    } else {
                        blockedUsers.forEach { blockedId ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(blockedId, fontSize = 13.sp, color = colors.textPrimary)
                                TextButton(onClick = {
                                    db.collection("users").document(currentUid)
                                        .collection("blocked").document(blockedId)
                                        .delete()
                                }) {
                                    Text("Unblock", color = colors.accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppPinLockScreen(
    expectedPin: String,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = LocalPulseChatColors.current
    var enteredPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgTop)
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "PulseChat Locked",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = colors.textPrimary
                )
                OutlinedTextField(
                    value = enteredPin,
                    onValueChange = {
                        enteredPin = it.filter { ch -> ch.isDigit() }.take(6)
                        errorMsg = null
                    },
                    label = { Text("Enter PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = colors.danger, fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        if (enteredPin == expectedPin) {
                            onUnlocked()
                        } else {
                            errorMsg = "Incorrect PIN"
                            enteredPin = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentText
                    )
                ) {
                    Text("Unlock", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onSignOut) {
                    Text("Sign Out", color = colors.textSecondary)
                }
            }
        }
    }
}

// ==========================================
// 10. MAIN ACTIVITY & ROOT FLOW
// ==========================================
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val auth = remember { FirebaseAuth.getInstance() }
            val db = remember { FirebaseFirestore.getInstance() }
            val context = LocalContext.current

            var sessionGeneration by rememberSaveable { mutableIntStateOf(0) }
            var authState by remember { mutableStateOf<AuthUiState>(AuthUiState.Checking) }
            var currentProfile by remember(sessionGeneration) { mutableStateOf<AccountProfile?>(null) }
            var isPinUnlocked by remember(sessionGeneration) { mutableStateOf(false) }

            LaunchedEffect(sessionGeneration) {
                val firebaseUser = auth.currentUser
                if (firebaseUser == null) {
                    authState = AuthUiState.Unauthenticated
                } else {
                    firebaseUser.reload().addOnCompleteListener {
                        val refreshed = auth.currentUser
                        if (refreshed != null && refreshed.isEmailVerified) {
                            EmailAuthManager.ensureUserProfileDocument(
                                uid = refreshed.uid,
                                email = refreshed.email ?: "",
                                preferredName = refreshed.displayName ?: refreshed.email?.substringBefore("@") ?: "Pulse Member",
                                preferredUsername = null
                            ) { _, _ ->
                                authState = AuthUiState.Authenticated(refreshed.uid)
                            }
                        } else {
                            val pendingEmail = refreshed?.email.orEmpty()
                            auth.signOut()
                            authState = if (pendingEmail.isNotBlank()) {
                                AuthUiState.AwaitingVerification(
                                    email = pendingEmail,
                                    displayName = "",
                                    username = "",
                                    statusMessage = "Please verify your email address before signing in."
                                )
                            } else {
                                AuthUiState.Unauthenticated
                            }
                        }
                    }
                }
            }

            val activeUid = (authState as? AuthUiState.Authenticated)?.userId
            DisposableEffect(activeUid, sessionGeneration) {
                if (activeUid.isNullOrBlank()) {
                    currentProfile = null
                    onDispose { }
                } else {
                    val reg = db.collection("users").document(activeUid)
                        .addSnapshotListener { snap, _ ->
                            if (snap != null && snap.exists()) {
                                currentProfile = AccountProfile(
                                    uid = activeUid,
                                    email = snap.getString("email") ?: "",
                                    displayName = snap.getString("displayName") ?: "Pulse Member",
                                    username = snap.getString("username") ?: "",
                                    themeMode = snap.getString("themeMode") ?: "light",
                                    appLockEnabled = snap.getBoolean("appLockEnabled") ?: false,
                                    appLockPin = snap.getString("appLockPin") ?: ""
                                )
                            }
                        }
                    onDispose { reg.remove() }
                }
            }

            val useDarkTheme = currentProfile?.themeMode.equals("dark", ignoreCase = true)
            val palette = if (useDarkTheme) DarkPulseChatColors else LightPulseChatColors

            CompositionLocalProvider(LocalPulseChatColors provides palette) {
                when (val state = authState) {
                    is AuthUiState.Checking -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.bgTop),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    }

                    is AuthUiState.Unauthenticated, is AuthUiState.AwaitingVerification -> {
                        AuthScreen(
                            authState = state,
                            onAuthStateChange = { next -> authState = next },
                            onAuthenticated = { uid ->
                                isPinUnlocked = false
                                authState = AuthUiState.Authenticated(uid)
                            }
                        )
                    }

                    is AuthUiState.Authenticated -> {
                        val lockEnabled = currentProfile?.appLockEnabled == true &&
                            !currentProfile?.appLockPin.isNullOrBlank()
                        if (lockEnabled && !isPinUnlocked) {
                            AppPinLockScreen(
                                expectedPin = currentProfile?.appLockPin.orEmpty(),
                                onUnlocked = { isPinUnlocked = true },
                                onSignOut = {
                                    EmailAuthManager.signOut {
                                        currentProfile = null
                                        sessionGeneration += 1
                                        authState = AuthUiState.Unauthenticated
                                    }
                                }
                            )
                        } else {
                            PulseChatMainHost(
                                currentUid = state.userId,
                                sessionGeneration = sessionGeneration,
                                onSignOut = {
                                    EmailAuthManager.signOut {
                                        currentProfile = null
                                        sessionGeneration += 1
                                        authState = AuthUiState.Unauthenticated
                                    }
                                },
                                onOpenRoom = { room ->
                                    Toast.makeText(context, "Opening ${room.title}", Toast.LENGTH_SHORT).show()
                                },
                                onOpenDirectChat = { _, peerName, _, _ ->
                                    Toast.makeText(context, "Opening chat with $peerName", Toast.LENGTH_SHORT).show()
                                },
                                onShowCreateRoomDialog = {
                                    Toast.makeText(context, "Create Room", Toast.LENGTH_SHORT).show()
                                },
                                onShowJoinCodeDialog = { code ->
                                    Toast.makeText(context, "Join with code $code", Toast.LENGTH_SHORT).show()
                                },
                                onShowDirectChatDialog = {
                                    Toast.makeText(context, "Start 1-to-1 chat", Toast.LENGTH_SHORT).show()
                                },
                                onOpenProfileView = {
                                    Toast.makeText(context, "Profile", Toast.LENGTH_SHORT).show()
                                },
                                onOpenContactsView = {
                                    Toast.makeText(context, "Contacts", Toast.LENGTH_SHORT).show()
                                },
                                onOpenSavedMessages = {
                                    Toast.makeText(context, "Saved Messages", Toast.LENGTH_SHORT).show()
                                },
                                onOpenCallsView = {
                                    Toast.makeText(context, "Calls", Toast.LENGTH_SHORT).show()
                                },
                                onOpenSettingsView = {
                                    Toast.makeText(context, "Settings", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
