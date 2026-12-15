package com.aistudio.pulsechat.kxmvcp

import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.pulsechat.kxmvcp.R
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatRoomScreen(
    currentUserId: String,
    currentUserName: String,
    userCoins: Int,
    roomState: Any?,
    messagesState: List<RoomMessage> = emptyList(),
    networkState: Any? = null,
    isLowDataMode: Boolean = false,
    isDarkTheme: Boolean = false,
    composerText: String = "",
    actionError: String? = null,
    onBackClick: () -> Unit = {},
    onComposerTextChanged: (String) -> Unit = {},
    onSendMessage: (String) -> Unit = {},
    onSendGift: (String, Int, String) -> Unit = { _, _, _ -> },
    onDeleteMessage: (String) -> Unit = {},
    onRenameRoom: (String) -> Unit = {},
    onAddMember: (String) -> Unit = {},
    onClaimBonusCoins: () -> Unit = {},
    onToggleReaction: (String, String) -> Unit = { _, _ -> },
    onLeaveRoom: () -> Unit = {},
    onToggleLowDataMode: (Boolean) -> Unit = {},
    onToggleDarkTheme: (Boolean) -> Unit = {},
    onClearError: () -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var activeReactionTargetId by remember { mutableStateOf<String?>(null) }
    var showGiftSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var recipientInput by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val roomCode = remember(roomState) {
        roomState?.toString()?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name)
    }

    LaunchedEffect(messagesState.size) {
        if (messagesState.isNotEmpty()) {
            listState.animateScrollToItem(messagesState.lastIndex)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.coins_balance_format, userCoins),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_close)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(roomCode))
                            statusNotice = context.getString(R.string.code_copied_notice)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.cd_share_code)
                        )
                    }
                    IconButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_room_subject))
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    context.getString(R.string.share_room_body, roomCode)
                                )
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    shareIntent,
                                    context.getString(R.string.share_room_subject)
                                )
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = stringResource(R.string.cd_share_code)
                        )
                    }
                    IconButton(
                        onClick = {
                            renameInput = ""
                            showRenameDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.dialog_rename_room_title)
                        )
                    }
                    IconButton(
                        onClick = {
                            recipientInput = ""
                            showAddMemberDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = stringResource(R.string.dialog_add_member_title)
                        )
                    }
                    IconButton(onClick = onLeaveRoom) {
                        Icon(
                            imageVector = Icons.Default.ExitToApp,
                            contentDescription = stringResource(R.string.action_close)
                        )
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                val effectiveError = actionError ?: statusNotice
                if (!effectiveError.isNullOrBlank()) {
                    Surface(
                        color = if (actionError != null) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = effectiveError,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    statusNotice = null
                                    onClearError()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.action_close)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showGiftSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.CardGiftcard,
                            contentDescription = stringResource(R.string.cd_send_gift)
                        )
                    }
                    OutlinedTextField(
                        value = composerText,
                        onValueChange = onComposerTextChanged,
                        placeholder = {
                            Text(text = stringResource(R.string.composer_placeholder))
                        },
                        modifier = Modifier.weight(1f),
                        maxLines = 4
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val trimmed = composerText.trim()
                            if (trimmed.isNotEmpty()) {
                                if (userCoins < 0) {
                                    statusNotice = context.getString(R.string.error_insufficient_coins)
                                } else {
                                    onSendMessage(trimmed)
                                    onComposerTextChanged("")
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.cd_send_message)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.action_send))
                    }
                }
            }
        }
    ) { innerPadding ->
        if (messagesState.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.empty_feed_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.empty_feed_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(onClick = onClaimBonusCoins) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.coins_balance_format, userCoins))
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = messagesState,
                    key = { it.id }
                ) { message ->
                    val type = message.messageType()
                    val isSystem = type == MessageType.SYSTEM
                    val isGift = type == MessageType.GIFT
                    val isMe = !isSystem && message.senderId == currentUserId
                    MessageBubble(
                        message = message,
                        currentUserId = currentUserId,
                        isMe = isMe,
                        isSystem = isSystem,
                        isGift = isGift,
                        showReactionPicker = activeReactionTargetId == message.id,
                        maxBubbleWidth = 300.dp,
                        onLongPress = {
                            activeReactionTargetId =
                                if (activeReactionTargetId == message.id) null else message.id
                        },
                        onSelectReaction = { emoji ->
                            onToggleReaction(message.id, emoji)
                            activeReactionTargetId = null
                        },
                        onDeleteMessage = { onDeleteMessage(message.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showGiftSheet) {
        ModalBottomSheet(onDismissRequest = { showGiftSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.gift_tray_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.coins_balance_format, userCoins),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                HorizontalDivider()
                val giftCost = 10
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("🌹", "🎉", "💎").forEach { emoji ->
                        Button(
                            onClick = {
                                if (userCoins < giftCost) {
                                    statusNotice = context.getString(R.string.error_insufficient_coins)
                                } else {
                                    onSendGift(emoji, giftCost, currentUserName)
                                }
                                showGiftSheet = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "$emoji • ${stringResource(R.string.gift_cost_badge, giftCost)}"
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.NetworkCheck, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.gift_badge_label))
                    }
                    Switch(
                        checked = isLowDataMode,
                        onCheckedChange = onToggleLowDataMode
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = if (isDarkTheme) "Dark" else "Light")
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = onToggleDarkTheme
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(text = stringResource(R.string.dialog_rename_room_title)) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text(text = stringResource(R.string.dialog_room_name_label)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameInput.isNotBlank()) {
                            onRenameRoom(renameInput.trim())
                        }
                        showRenameDialog = false
                    }
                ) {
                    Text(text = stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showAddMemberDialog) {
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text(text = stringResource(R.string.dialog_add_member_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = stringResource(R.string.dialog_recipient_label))
                    OutlinedTextField(
                        value = recipientInput,
                        onValueChange = { recipientInput = it },
                        placeholder = { Text(text = stringResource(R.string.dialog_recipient_placeholder)) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (recipientInput.isNotBlank()) {
                            onAddMember(recipientInput.trim())
                        }
                        showAddMemberDialog = false
                    }
                ) {
                    Text(text = stringResource(R.string.action_add_member))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemberDialog = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: RoomMessage,
    currentUserId: String,
    isMe: Boolean,
    isSystem: Boolean,
    isGift: Boolean,
    showReactionPicker: Boolean,
    maxBubbleWidth: Dp,
    onLongPress: () -> Unit,
    onSelectReaction: (String) -> Unit,
    onDeleteMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeMillis = message.createdAt?.toDate()?.time
    val formattedTime = remember(timeMillis) {
        timeMillis?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) }.orEmpty()
    }

    val bubbleShape = if (isMe) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    }

    val containerColor = when {
        isGift -> MaterialTheme.colorScheme.primaryContainer
        isMe -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surface
    }

    val textColor = when {
        isGift -> MaterialTheme.colorScheme.onPrimaryContainer
        isMe -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    val borderStroke = when {
        isGift -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
        isMe -> null
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }

    val alignment = when {
        isSystem -> Alignment.CenterHorizontally
        isMe -> Alignment.End
        else -> Alignment.Start
    }

    Column(
        modifier = modifier,
        horizontalAlignment = alignment
    ) {
        if (showReactionPicker) {
            Row(
                modifier = Modifier.padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("👍", "❤️", "😂", "🔥").forEach { emoji ->
                    FilterChip(
                        selected = false,
                        onClick = { onSelectReaction(emoji) },
                        label = { Text(text = emoji) }
                    )
                }
                if (isMe || message.senderId == currentUserId) {
                    IconButton(onClick = onDeleteMessage) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.action_delete_message)
                        )
                    }
                }
            }
        }

        Card(
            shape = bubbleShape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = borderStroke,
            modifier = Modifier
                .widthIn(max = maxBubbleWidth)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {
                        if (showReactionPicker) onLongPress()
                    },
                    onLongClick = onLongPress
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                val senderLabel = when {
                    isSystem -> stringResource(R.string.sender_system)
                    isMe -> stringResource(R.string.sender_you)
                    else -> message.senderName.ifBlank { stringResource(R.string.sender_system) }
                }
                Text(
                    text = senderLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (isGift) {
                    Text(
                        text = stringResource(R.string.gift_sent_caption),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor
                )
                if (formattedTime.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}
