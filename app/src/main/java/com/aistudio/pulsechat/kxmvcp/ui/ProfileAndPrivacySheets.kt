package com.aistudio.pulsechat.kxmvcp

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

internal data class ActiveSessionInfo(
    val sessionId: String,
    val deviceName: String,
    val osVersion: String,
    val lastActiveLabel: String,
    val isCurrentSession: Boolean = false
)

internal data class SecurityLoginAlert(
    val id: String,
    val title: String,
    val detail: String,
    val timestampLabel: String,
    val suspicious: Boolean = false
)

@Composable
internal fun TelegramUserProfileDialog(
    profile: TelegramProfileInfo,
    profilePhotos: List<String> = emptyList(),
    userStories: List<PhotoStoryItem> = emptyList(),
    isBlocked: Boolean = false,
    isBlockedByPeer: Boolean = false,
    isMuted: Boolean = false,
    onToggleBlock: (() -> Unit)? = null,
    onSendMessageClick: (() -> Unit)? = null,
    onMuteClick: (() -> Unit)? = null,
    onAudioCallClick: (() -> Unit)? = null,
    onVideoCallClick: (() -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    onAddProfilePhotoBase64: ((String) -> Unit)? = null,
    onSelectMainPhotoIndex: ((Int) -> Unit)? = null,
    onDeletePhotoIndex: ((Int) -> Unit)? = null,
    onOpenStory: ((PhotoStoryItem) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    TelegramFullProfileScreen(
        profile = profile,
        profilePhotos = profilePhotos,
        userStories = userStories,
        isBlocked = isBlocked,
        isBlockedByPeer = isBlockedByPeer,
        isMuted = isMuted,
        onBackClick = onDismiss,
        onMessageClick = {
            onDismiss()
            onSendMessageClick?.invoke()
        },
        onMuteClick = {
            onMuteClick?.invoke()
        },
        onAudioCallClick = {
            onAudioCallClick?.invoke()
        },
        onVideoCallClick = {
            onVideoCallClick?.invoke()
        },
        onToggleBlockClick = {
            onToggleBlock?.invoke()
            Toast.makeText(
                context,
                if (isBlocked) "User unblocked" else "User blocked",
                Toast.LENGTH_SHORT
            ).show()
        },
        onEditProfileClick = {
            onDismiss()
            onEditClick?.invoke()
        },
        onAddProfilePhotoBase64 = { newB64 ->
            onAddProfilePhotoBase64?.invoke(newB64)
            Toast.makeText(context, "Profile photo added (Max $MAX_PROFILE_PHOTOS)", Toast.LENGTH_SHORT).show()
        },
        onSelectMainPhotoIndex = { idx ->
            onSelectMainPhotoIndex?.invoke(idx)
            Toast.makeText(context, "Main profile photo updated", Toast.LENGTH_SHORT).show()
        },
        onDeletePhotoIndex = { idx ->
            onDeletePhotoIndex?.invoke(idx)
            Toast.makeText(context, "Profile photo removed", Toast.LENGTH_SHORT).show()
        },
        onOpenStory = { story ->
            onDismiss()
            onOpenStory?.invoke(story)
        }
    )
}

@Composable
internal fun EditTelegramProfileDialog(
    initialProfile: TelegramProfileInfo,
    initialPhotos: List<String> = emptyList(),
    currentUid: String,
    onSave: (
        displayName: String,
        username: String,
        phoneNumber: String,
        bio: String,
        avatarColorHex: Long,
        avatarBase64: String?,
        avatarPhotos: List<String>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var nameInput by remember(initialProfile) { mutableStateOf(initialProfile.displayName) }
    var usernameInput by remember(initialProfile) {
        mutableStateOf(
            initialProfile.username.ifBlank {
                generateSuggestedUsername(
                    rawName = initialProfile.displayName,
                    fallbackUid = currentUid
                )
            }
        )
    }
    var phoneInput by remember(initialProfile) { mutableStateOf(initialProfile.phoneNumber) }
    var bioInput by remember(initialProfile) { mutableStateOf(initialProfile.bio) }
    var selectedColor by remember(initialProfile) { mutableStateOf(initialProfile.avatarColorHex) }

    val startingPhotos = remember(initialProfile, initialPhotos) {
        buildList {
            if (initialProfile.avatarBase64.isNotBlank()) add(initialProfile.avatarBase64.trim())
            initialPhotos.forEach { p ->
                if (p.isNotBlank() && !contains(p.trim())) add(p.trim())
            }
        }.take(MAX_PROFILE_PHOTOS)
    }
    var photosList by remember(startingPhotos) { mutableStateOf(startingPhotos) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            if (photosList.size >= MAX_PROFILE_PHOTOS) {
                Toast.makeText(context, "You can post up to $MAX_PROFILE_PHOTOS profile photos.", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            val encoded = uriToCompressedBase64(
                context = context,
                uri = uri,
                maxDimension = 760,
                quality = 65,
                maxBase64Chars = 240_000
            )
            if (encoded != null) {
                photosList = (photosList + encoded).distinct().take(MAX_PROFILE_PHOTOS)
                Toast.makeText(
                    context,
                    "Photo ${photosList.size}/$MAX_PROFILE_PHOTOS added. Tap Save to apply.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(context, "Could not process selected photo.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val mainAvatarPreview = photosList.firstOrNull().orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("✏️ Edit Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatarCircle(
                        displayName = nameInput.ifBlank { "User" },
                        avatarBase64 = mainAvatarPreview,
                        colorHex = selectedColor,
                        sizeDp = 58
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { photoPickerLauncher.launch("image/*") },
                            enabled = photosList.size < MAX_PROFILE_PHOTOS
                        ) {
                            Text(
                                if (photosList.size < MAX_PROFILE_PHOTOS) {
                                    "📷 Add Photo (${photosList.size}/$MAX_PROFILE_PHOTOS)"
                                } else {
                                    "Max $MAX_PROFILE_PHOTOS Photos Reached"
                                }
                            )
                        }
                        if (photosList.isNotEmpty()) {
                            TextButton(
                                onClick = { photosList = emptyList() },
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Remove All Photos", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                if (photosList.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        itemsIndexed(photosList) { idx, b64 ->
                            val bmp = remember(b64) { decodeBase64ToImageBitmap(b64) }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(64.dp)
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "Photo ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                val reordered = buildList {
                                                    add(b64)
                                                    photosList.forEachIndexed { i, item ->
                                                        if (i != idx) add(item)
                                                    }
                                                }
                                                photosList = reordered
                                            }
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        photosList = photosList.filterIndexed { i, _ -> i != idx }
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Remove photo",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Color:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AvatarPalette.forEach { hex ->
                        val active = selectedColor == hex
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(hex).copy(alpha = if (active) 1f else 0.35f),
                            modifier = Modifier
                                .height(26.dp)
                                .width(26.dp)
                                .clickable { selectedColor = hex }
                        ) {}
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(50) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = { usernameInput = it.take(24) },
                    label = { Text("Username (@handle)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it.take(20) },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bioInput,
                    onValueChange = { bioInput = it.take(140) },
                    label = { Text("Bio") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalUsername = usernameInput.trim().ifBlank {
                        generateSuggestedUsername(
                            rawName = nameInput.ifBlank { initialProfile.displayName },
                            fallbackUid = currentUid
                        )
                    }
                    val cappedPhotos = photosList.take(MAX_PROFILE_PHOTOS)
                    onSave(
                        nameInput.trim().ifBlank { initialProfile.displayName },
                        finalUsername,
                        phoneInput.trim(),
                        bioInput.trim(),
                        selectedColor,
                        cappedPhotos.firstOrNull().orEmpty(),
                        cappedPhotos
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun PhoneNumberPrivacySheetDialog(
    initialVisibility: PhoneVisibilityMode,
    initialFindability: PhoneFindabilityMode,
    initialAlwaysAllow: List<String>,
    initialTwoFactorEnabled: Boolean = false,
    initialTwoFactorCode: String = "",
    activeSessions: List<ActiveSessionInfo> = emptyList(),
    securityAlerts: List<SecurityLoginAlert> = emptyList(),
    onSavePrivacy: (
        visibility: PhoneVisibilityMode,
        findability: PhoneFindabilityMode,
        alwaysAllow: List<String>
    ) -> Unit,
    onSaveTwoFactor: ((enabled: Boolean, code: String) -> Unit)? = null,
    onTerminateSession: ((String) -> Unit)? = null,
    onClearSecurityAlerts: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedVisibility by remember(initialVisibility) { mutableStateOf(initialVisibility) }
    var selectedFindability by remember(initialFindability) { mutableStateOf(initialFindability) }
    var allowList by remember(initialAlwaysAllow) { mutableStateOf(initialAlwaysAllow.distinct()) }
    var newAllowInput by remember { mutableStateOf("") }

    var twoFactorEnabled by remember(initialTwoFactorEnabled) { mutableStateOf(initialTwoFactorEnabled) }
    var twoFactorCodeInput by remember(initialTwoFactorEnabled) { mutableStateOf("") }
    var showChangeCodeField by remember(initialTwoFactorEnabled, initialTwoFactorCode) {
        mutableStateOf(!initialTwoFactorEnabled || initialTwoFactorCode.isBlank())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🔒 Privacy, 2FA & Active Sessions") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Two-Step Verification",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (twoFactorEnabled) "On" else "Off",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (twoFactorEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Two-Step Verification",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (twoFactorEnabled) "On • Extra verification code is active" else "Off",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = twoFactorEnabled,
                                onCheckedChange = { checked ->
                                    twoFactorEnabled = checked
                                    twoFactorCodeInput = ""
                                    if (checked) {
                                        showChangeCodeField = initialTwoFactorCode.isBlank()
                                    } else {
                                        showChangeCodeField = false
                                    }
                                }
                            )
                        }

                        if (twoFactorEnabled) {
                            if (showChangeCodeField) {
                                OutlinedTextField(
                                    value = twoFactorCodeInput,
                                    onValueChange = { twoFactorCodeInput = it.take(8) },
                                    label = { Text("New 2FA Code (4–8 chars)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        val cleanCode = twoFactorCodeInput.trim()
                                        if (cleanCode.length < 4) {
                                            Toast.makeText(
                                                context,
                                                "Enter at least 4 characters for 2FA code.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            onSaveTwoFactor?.invoke(true, cleanCode)
                                            twoFactorCodeInput = ""
                                            showChangeCodeField = false
                                            Toast.makeText(context, "2FA code updated", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Save 2FA Settings")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        twoFactorCodeInput = ""
                                        showChangeCodeField = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Change 2FA Code")
                                }
                            }
                        } else if (initialTwoFactorEnabled) {
                            OutlinedButton(
                                onClick = {
                                    twoFactorCodeInput = ""
                                    showChangeCodeField = false
                                    onSaveTwoFactor?.invoke(false, "")
                                    Toast.makeText(context, "2FA turned off", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Turn Off 2FA")
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Active Sessions (${activeSessions.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (activeSessions.isEmpty()) {
                    Text(
                        text = "Current device session is active.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    activeSessions.forEach { sess ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (sess.isCurrentSession) "${sess.deviceName} (This device)" else sess.deviceName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${sess.osVersion} • ${sess.lastActiveLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!sess.isCurrentSession && onTerminateSession != null) {
                                    TextButton(
                                        onClick = { onTerminateSession(sess.sessionId) },
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text(
                                            text = "Terminate",
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (securityAlerts.isNotEmpty()) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Login & Security Alerts (${securityAlerts.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (onClearSecurityAlerts != null) {
                            TextButton(
                                onClick = onClearSecurityAlerts,
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Clear", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    securityAlerts.forEach { alert ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (alert.suspicious) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = alert.detail,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (alert.timestampLabel.isNotBlank()) {
                                    Text(
                                        text = alert.timestampLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Who can see my phone number?",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                listOf(
                    PhoneVisibilityMode.EVERYBODY to "Everybody — Anyone viewing your profile can see your number.",
                    PhoneVisibilityMode.MY_CONTACTS to "My Contacts — Only people in your chat contacts can see it.",
                    PhoneVisibilityMode.NOBODY to "Nobody — Hidden from others unless listed in Always Allow."
                ).forEach { (mode, desc) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedVisibility == mode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedVisibility = mode }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = (if (selectedVisibility == mode) "✓ " else "") + mode.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Who can find me by my number?",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                listOf(
                    PhoneFindabilityMode.EVERYBODY to "Everybody — People who know your phone number can look you up.",
                    PhoneFindabilityMode.MY_CONTACTS to "My Contacts — Only contacts can match you via phone lookup."
                ).forEach { (mode, desc) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedFindability == mode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedFindability = mode }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = (if (selectedFindability == mode) "✓ " else "") + mode.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Always Allow (@username or ID)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newAllowInput,
                        onValueChange = { newAllowInput = it },
                        label = { Text("@username or user ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = newAllowInput.trim()
                            if (clean.isNotBlank() && !allowList.any { it.equals(clean, ignoreCase = true) }) {
                                allowList = allowList + clean
                                newAllowInput = ""
                            }
                        }
                    ) {
                        Text("Add")
                    }
                }

                if (allowList.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        allowList.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = entry, style = MaterialTheme.typography.bodySmall)
                                    TextButton(
                                        onClick = { allowList = allowList.filterNot { it == entry } },
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Remove", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSavePrivacy(selectedVisibility, selectedFindability, allowList)
                }
            ) {
                Text("Save Privacy")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun BlockedUsersSheetDialog(
    blockedUsers: List<String>,
    onUnblockUser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🚫 Blocked Users (${blockedUsers.size})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (blockedUsers.isEmpty()) {
                    Text(
                        text = "You haven't blocked anyone yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    blockedUsers.forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (entry.startsWith("@")) entry else entry,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onUnblockUser(entry) }
                                ) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
internal fun RoomGroupInfoDialog(
    roomId: String,
    meta: RoomSummaryMeta,
    currentUid: String,
    onSaveRoomInfo: (newTitle: String, newDescription: String, newRules: String) -> Unit,
    onLeaveOrDeleteRoom: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val canEdit = meta.canEditRulesAndSettings(currentUid)
    val myRole = meta.roleFor(currentUid)
    var titleInput by remember(meta.roomTitle, roomId) {
        mutableStateOf(meta.roomTitle.ifBlank { roomId })
    }
    var descInput by remember(meta.description, roomId) {
        mutableStateOf(meta.description)
    }
    var rulesInput by remember(meta.rulesText, roomId) {
        mutableStateOf(meta.rulesText.ifBlank { defaultRulesText() })
    }
    var showFullPhoto by remember { mutableStateOf(false) }

    if (showFullPhoto) {
        ProfilePhotoFullscreenDialog(
            displayName = titleInput.ifBlank { roomId },
            username = "",
            avatarBase64 = meta.peerAvatarBase64,
            colorHex = 0xFF3B82F6,
            onDismiss = { showFullPhoto = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserAvatarCircle(
                    displayName = titleInput.ifBlank { roomId },
                    avatarBase64 = meta.peerAvatarBase64,
                    colorHex = 0xFF3B82F6,
                    sizeDp = 52,
                    modifier = Modifier.clickable { showFullPhoto = true }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleInput.ifBlank { roomId },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${meta.roomKind.badgeSymbol} ${meta.roomKind.label} • ${meta.memberCount} members (${meta.onlineCount} online)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Created: ${meta.createdDateLabel.ifBlank { "Recently" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Your Role: ${myRole.label}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (canEdit) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it.take(50) },
                        label = { Text("${meta.roomKind.label} Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it.take(180) },
                        label = { Text("Description") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rulesInput,
                        onValueChange = { rulesInput = it.take(2500) },
                        label = { Text("Rules (1 per line)") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveRoomInfo(titleInput.trim(), descInput.trim(), rulesInput.trim())
                            Toast.makeText(context, "Saved ${meta.roomKind.label.lowercase()} info", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("💾 Save ${meta.roomKind.label} Info")
                    }
                } else {
                    Text(
                        text = descInput.ifBlank { "No description set yet." },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = rulesInput.ifBlank { defaultRulesText() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (roomId != GENERAL_PULSE_ROOM_ID) {
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = onLeaveOrDeleteRoom,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🚪 Leave ${meta.roomKind.label}")
                    }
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
