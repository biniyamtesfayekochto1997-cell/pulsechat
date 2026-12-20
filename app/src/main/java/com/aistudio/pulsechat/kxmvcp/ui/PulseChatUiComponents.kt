package com.aistudio.pulsechat.kxmvcp

import android.media.ToneGenerator
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun UserAvatarCircle(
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
internal fun StoryViewerDialog(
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
internal fun ActiveCallOverlayDialog(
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
internal fun ChatPhotoFullscreenDialog(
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
internal fun ProfilePhotoFullscreenDialog(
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

@Composable
internal fun GroupRulesDialog(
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
