package com.aistudio.pulsechat.kxmvcp

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal data class ChatRoomMessageItem(
    val id: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val imageBase64: String = "",
    val seenBy: List<String> = emptyList(),
    val reactions: Map<String, List<String>> = emptyMap(),
    val edited: Boolean = false,
    val replyToMessageId: String = "",
    val replyToSenderName: String = "",
    val replyToText: String = "",
    val pinned: Boolean = false,
    val createdAtMillis: Long = 0L
)

@Composable
internal fun ChatRoomConversationSection(
    roomId: String,
    meta: RoomSummaryMeta,
    messages: List<ChatRoomMessageItem>,
    currentUserId: String,
    currentUserName: String,
    draftText: String,
    pendingPhotoBase64: String,
    editingMessage: ChatRoomMessageItem?,
    replyingToMessage: ChatRoomMessageItem?,
    canSendInRoom: Boolean,
    onDraftTextChange: (String) -> Unit,
    onPickPhotoClick: () -> Unit,
    onClearPendingPhoto: () -> Unit,
    onCancelEditOrReply: () -> Unit,
    onSendMessage: () -> Unit,
    onStartReply: (ChatRoomMessageItem) -> Unit,
    onStartEdit: (ChatRoomMessageItem) -> Unit,
    onDeleteMessage: (ChatRoomMessageItem) -> Unit,
    onToggleReaction: (ChatRoomMessageItem, String) -> Unit,
    onTogglePin: (ChatRoomMessageItem) -> Unit,
    onOpenPhotoFullscreen: (photoBase64: String, senderName: String) -> Unit,
    onOpenSenderProfile: (senderUid: String, senderName: String) -> Unit,
    onStartCall: (callType: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val pinnedMessage = remember(messages) { messages.lastOrNull { it.pinned } }
    val isDirect = roomId.startsWith("dm_") || roomId.startsWith("secret_")
    val isSaver = isFileSaverRoomId(roomId)

    LaunchedEffect(messages.size, roomId) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (isDirect && !isSaver) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = meta.peerLabel.orEmpty().ifBlank { "Direct Chat" },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onStartCall("audio") }) {
                            Text("📞 Voice")
                        }
                        TextButton(onClick = { onStartCall("video") }) {
                            Text("📹 Video")
                        }
                    }
                }
            }
        }

        if (pinnedMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📌 Pinned: ${pinnedMessage.senderName}: ${pinnedMessage.text.ifBlank { "[Photo]" }}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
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
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == currentUserId && currentUserId.isNotBlank()
                val isSystem = msg.senderId == "system_pulse"
                var msgMenuExpanded by remember(msg.id) { mutableStateOf(false) }

                if (isSystem) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                    ) {
                        if (!isMine && !isDirect) {
                            Text(
                                text = msg.senderName.ifBlank { "Member" },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(start = 6.dp, bottom = 2.dp)
                                    .clickable {
                                        onOpenSenderProfile(msg.senderId, msg.senderName)
                                    }
                            )
                        }

                        Box {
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
                                modifier = Modifier
                                    .widthIn(min = 72.dp, max = 300.dp)
                                    .clickable { msgMenuExpanded = true }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (msg.replyToText.isNotBlank() || msg.replyToSenderName.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                                Text(
                                                    text = msg.replyToSenderName.ifBlank { "Reply" },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = msg.replyToText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    if (msg.imageBase64.isNotBlank()) {
                                        val bmp = remember(msg.imageBase64) { base64ToBitmap(msg.imageBase64) }
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Attachment",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 140.dp, max = 240.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        onOpenPhotoFullscreen(msg.imageBase64, msg.senderName)
                                                    }
                                            )
                                        }
                                    }

                                    if (msg.text.isNotBlank()) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isMine) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (msg.pinned) {
                                            Text(
                                                text = "📌 ",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        if (msg.edited) {
                                            Text(
                                                text = "edited • ",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = formatMessageTimestamp(msg.createdAtMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isMine && !isSaver) {
                                            val seenByOther = msg.seenBy.any { it.isNotBlank() && it != currentUserId }
                                            Text(
                                                text = if (seenByOther) " ✓✓" else " ✓",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (seenByOther) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = msgMenuExpanded,
                                onDismissRequest = { msgMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("↩ Reply") },
                                    onClick = {
                                        msgMenuExpanded = false
                                        onStartReply(msg)
                                    }
                                )
                                listOf("👍", "❤️", "😂", "🔥").forEach { emoji ->
                                    DropdownMenuItem(
                                        text = { Text("React $emoji") },
                                        onClick = {
                                            msgMenuExpanded = false
                                            onToggleReaction(msg, emoji)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (msg.pinned) "Unpin Message" else "📌 Pin Message") },
                                    onClick = {
                                        msgMenuExpanded = false
                                        onTogglePin(msg)
                                    }
                                )
                                if (isMine) {
                                    DropdownMenuItem(
                                        text = { Text("✏️ Edit") },
                                        onClick = {
                                            msgMenuExpanded = false
                                            onStartEdit(msg)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("🗑 Delete") },
                                        onClick = {
                                            msgMenuExpanded = false
                                            onDeleteMessage(msg)
                                        }
                                    )
                                }
                            }
                        }

                        val activeReactions = msg.reactions.filterValues { it.isNotEmpty() }
                        if (activeReactions.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
                            ) {
                                activeReactions.forEach { (emoji, users) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.clickable { onToggleReaction(msg, emoji) }
                                    ) {
                                        Text(
                                            text = "$emoji ${users.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (editingMessage != null || replyingToMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val label = if (editingMessage != null) {
                        "Editing: ${editingMessage.text.ifBlank { "[Photo]" }}"
                    } else {
                        "Replying to ${replyingToMessage?.senderName.orEmpty().ifBlank { "message" }}: ${replyingToMessage?.text.orEmpty()}"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancelEditOrReply) {
                        Text("✕")
                    }
                }
            }
        }

        if (pendingPhotoBase64.isNotBlank()) {
            val previewBmp = remember(pendingPhotoBase64) { base64ToBitmap(pendingPhotoBase64) }
            Surface(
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (previewBmp != null) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = "Selected photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = "Photo ready to send (${currentUserName.ifBlank { "You" }})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(onClick = onClearPendingPhoto) {
                        Text("Remove")
                    }
                }
            }
        }

        if (!canSendInRoom) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Only channel admins can post messages in this channel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickPhotoClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("📷")
                    }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = onDraftTextChange,
                        placeholder = {
                            Text(if (isSaver) "Save note or caption..." else "Message...")
                        },
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onSendMessage,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(if (editingMessage != null) "Save" else "Send")
                    }
                }
            }
        }
    }
}
