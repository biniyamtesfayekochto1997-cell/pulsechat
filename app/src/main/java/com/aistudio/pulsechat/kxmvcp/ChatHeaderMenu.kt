package com.aistudio.pulsechat.kxmvcp

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

internal fun decodeBase64Image(base64Str: String): ImageBitmap? {
    if (base64Str.isBlank()) return null
    return runCatching {
        val cleanB64 = base64Str.substringAfter("base64,", base64Str)
        val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

@Composable
internal fun AvatarCircle(bitmap: ImageBitmap?, fallbackLabel: String, sizeDp: Int) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = fallbackLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = fallbackLabel.firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

internal fun extractPeerUidFromRoomId(roomId: String, currentUserId: String): String {
    if (!roomId.startsWith("dm_")) return ""
    return roomId.removePrefix("dm_").split("_").firstOrNull { it.isNotBlank() && it != currentUserId }.orEmpty()
}

internal fun clearChatHistoryInFirestore(
    db: FirebaseFirestore,
    roomId: String,
    onDone: () -> Unit = {}
) {
    if (roomId.isBlank()) return
    db.collection("rooms").document(roomId).collection("messages").get()
        .addOnSuccessListener { snap ->
            val batch = db.batch()
            snap.documents.forEach { doc -> batch.delete(doc.reference) }
            batch.set(
                db.collection("rooms").document(roomId),
                mapOf(
                    "lastMessage" to "",
                    "lastSenderName" to "",
                    "lastSenderId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            batch.commit().addOnCompleteListener { onDone() }
        }
        .addOnFailureListener { onDone() }
}

internal fun deleteChatRoomInFirestore(
    db: FirebaseFirestore,
    roomId: String,
    currentUserId: String,
    onRemoved: () -> Unit
) {
    if (roomId.isBlank()) return
    if (currentUserId.isNotBlank()) {
        db.collection("users").document(currentUserId).set(
            mapOf(
                "joinedRooms" to FieldValue.arrayRemove(roomId),
                "pinnedRooms" to FieldValue.arrayRemove(roomId),
                "mutedRooms" to FieldValue.arrayRemove(roomId)
            ),
            SetOptions.merge()
        )
    }
    db.collection("rooms").document(roomId).delete()
    onRemoved()
}

@Composable
internal fun ChatTopHeaderWithMenu(
    roomId: String,
    roomTitle: String,
    peerSubtitle: String,
    peerAvatarBase64: String,
    currentUserId: String,
    isBlocked: Boolean,
    isMuted: Boolean,
    isPinned: Boolean,
    inChatSearchActive: Boolean,
    chatSearchQuery: String,
    onToggleChatSearch: () -> Unit,
    onChatSearchQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onAudioCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onToggleBlockUser: () -> Unit,
    onClearHistory: () -> Unit,
    onDeleteChat: () -> Unit,
    onOpenProfileView: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePinChat: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    val peerBitmap = remember(peerAvatarBase64) { decodeBase64Image(peerAvatarBase64) }
    val peerUid = remember(roomId, currentUserId) { extractPeerUidFromRoomId(roomId, currentUserId) }

    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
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
                AvatarCircle(peerBitmap, roomTitle, 40)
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
                    val subtitleText = if (isMuted) "$peerSubtitle • Muted" else peerSubtitle
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onAudioCallClick, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Call, contentDescription = "Voice Call")
                }

                // Video call ትንሽ ወደ ግራ ጠጋ እንዲል የተስተካከለ spacing
                Spacer(modifier = Modifier.width(2.dp))
                IconButton(onClick = onVideoCallClick, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "Video Call")
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (peerUid.isNotBlank()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isBlocked) "Unblock user" else "block user",
                                        color = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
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
                            leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                confirmClearHistory = true
                            }
                        )

                        DropdownMenuItem(
                            text = { Text("Delete chat", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteForever,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                confirmDeleteChat = true
                            }
                        )

                        DropdownMenuItem(
                            text = { Text("Search") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onToggleChatSearch()
                            }
                        )

                        DropdownMenuItem(
                            text = { Text("Profile view") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenProfileView()
                            }
                        )

                        DropdownMenuItem(
                            text = { Text(if (isMuted) "Unmute" else "mute") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleMute()
                            }
                        )

                        DropdownMenuItem(
                            text = { Text(if (isPinned) "Unpin chat" else "Pin chat") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePinChat()
                            }
                        )
                    }
                }
            }
        }

        if (inChatSearchActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = chatSearchQuery,
                    onValueChange = onChatSearchQueryChange,
                    placeholder = { Text("Search in chat...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(onClick = {
                    onChatSearchQueryChange("")
                    onToggleChatSearch()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close search")
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear history") },
            text = { Text("All messages in this chat will be cleared permanently.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearHistory = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmDeleteChat) {
        AlertDialog(
            onDismissRequest = { confirmDeleteChat = false },
            title = { Text("Delete chat") },
            text = { Text("Remove this chat from your list and delete room data?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteChat = false
                        onDeleteChat()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteChat = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun PeerProfileInfoDialog(
    profile: TelegramProfileInfo,
    isBlocked: Boolean,
    onToggleBlock: () -> Unit,
    onDismiss: () -> Unit
) {
    val avatarBitmap = remember(profile.avatarBase64) { decodeBase64Image(profile.avatarBase64) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(profile.avatarColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        AvatarCircle(avatarBitmap, profile.displayName, 56)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = profile.displayName.ifBlank { "User" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = profile.lastSeenLabel.ifBlank { "online" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = if (profile.username.isNotBlank()) profile.username else "Not set",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text("Username", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Text(
                    text = profile.bio.ifBlank { "No bio added yet." },
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("Bio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(modifier = Modifier.height(4.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (!profile.isCurrentUser) {
                        TextButton(onClick = onToggleBlock) {
                            Text(
                                text = if (isBlocked) "Unblock user" else "block user",
                                color = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
