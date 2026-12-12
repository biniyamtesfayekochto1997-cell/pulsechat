package com.aistudio.pulsechat.kxmvcp

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AvatarBadges
import com.example.model.ChatRoom
import com.example.model.MessageType
import com.example.model.NetworkState
import com.example.model.PulseGift
import com.example.model.PulseGifts
import com.example.model.RoomMessage
import com.example.model.RoomType
import com.example.model.UiState
import com.example.ui.components.PulseChatHeader
import com.example.ui.components.SessionDiagnosticsSheetContent
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private val QUICK_REACTIONS = listOf("⚡", "👍", "❤️", "🔥")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    currentUserId: String,
    currentUserName: String,
    userCoins: Long,
    userAvatarBadge: String = AvatarBadges.INITIAL_KEY,
    userStatusBio: String = "",
    roomState: UiState<ChatRoom?>,
    messagesState: UiState<List<RoomMessage>>,
    networkState: NetworkState,
    isLowDataMode: Boolean,
    isDarkTheme: Boolean,
    composerText: String,
    actionError: String?,
    actionNotice: String? = null,
    onBackClick: () -> Unit,
    onOpenProfile: (() -> Unit)? = null,
    onComposerTextChanged: (String) -> Unit,
    onSendMessage: () -> Unit,
    onSendGift: (PulseGift) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onRenameRoom: (String) -> Unit,
    onAddMember: (String) -> Unit = {},
    onClaimBonusCoins: () -> Unit,
    onToggleReaction: (RoomMessage, String) -> Unit,
    onLeaveRoom: () -> Unit,
    onToggleLowDataMode: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onClearError: () -> Unit,
    onClearNotice: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSessionSheet by rememberSaveable { mutableStateOf(false) }
    var showGiftTray by rememberSaveable { mutableStateOf(false) }
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var showAddMemberDialog by rememberSaveable { mutableStateOf(false) }
    var activeReactionTargetId by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(actionNotice) {
        if (!actionNotice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(actionNotice)
            onClearNotice()
        }
    }

    val room = (roomState as? UiState.Success)?.data
    val isDirectRoom = room?.resolvedRoomType() == RoomType.DIRECT
    val headerTitle = room?.displayTitleFor(currentUserId) ?: stringResource(R.string.app_name)
    val roomCode = if (isDirectRoom) null else room?.joinCode
    val isRoomCreator = room?.createdBy == currentUserId

    val primaryGlow = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.08f),
                            primaryGlow.copy(alpha = 0f)
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.08f),
                        radius = size.maxDimension * 0.55f
                    )
                )
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            PulseChatHeader(
                title = headerTitle,
                networkState = networkState,
                onStatusPillClick = { showSessionSheet = true },
                subtitleCode = roomCode,
                onCopyCode = roomCode?.let { code ->
                    {
                        clipboard.setText(AnnotatedString(code))
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.code_copied_notice, code)
                            )
                        }
                    }
                },
                onShareCode = if (!isDirectRoom && room != null) {
                    {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_room_subject))
                            putExtra(
                                Intent.EXTRA_TEXT,
                                context.getString(R.string.share_room_body, room.name, room.joinCode)
                            )
                        }
                        context.startActivity(
                            Intent.createChooser(shareIntent, context.getString(R.string.cd_share_code))
                        )
                    }
                } else null,
                onBackClick = onBackClick
            )

            AnimatedVisibility(visible = actionError != null) {
                actionError?.let { errorMsg ->
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearError) {
                                Text(text = stringResource(R.string.action_close))
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                when (messagesState) {
                    UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("loading_indicator")
                            )
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = messagesState.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is UiState.Success -> {
                        MessageFeed(
                            messages = messagesState.data,
                            currentUserId = currentUserId,
                            activeReactionTargetId = activeReactionTargetId,
                            onBubbleLongPress = { msgId ->
                                activeReactionTargetId =
                                    if (activeReactionTargetId == msgId) null else msgId
                            },
                            onSelectReaction = { message, emoji ->
                                activeReactionTargetId = null
                                onToggleReaction(message, emoji)
                            },
                            onDeleteMessage = { messageId ->
                                activeReactionTargetId = null
                                onDeleteMessage(messageId)
                            },
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxSize()
                        )
                    }
                }
            }

            ComposerBar(
                text = composerText,
                userCoins = userCoins,
                showGiftTray = showGiftTray,
                onToggleGiftTray = { showGiftTray = !showGiftTray },
                onSendGift = { gift ->
                    if (userCoins < gift.cost) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.error_insufficient_coins)
                            )
                        }
                    } else {
                        showGiftTray = false
                        onSendGift(gift)
                    }
                },
                onTextChanged = onComposerTextChanged,
                onSend = onSendMessage
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp)
        )

        if (showRenameDialog && room != null) {
            RenameRoomDialog(
                initialName = room.name,
                onDismiss = { showRenameDialog = false },
                onConfirm = { newName ->
                    showRenameDialog = false
                    onRenameRoom(newName)
                }
            )
        }

        if (showAddMemberDialog && room != null) {
            AddMemberDialog(
                onDismiss = { showAddMemberDialog = false },
                onConfirm = { query ->
                    showAddMemberDialog = false
                    onAddMember(query)
                }
            )
        }

        if (showSessionSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSessionSheet = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                SessionDiagnosticsSheetContent(
                    userName = currentUserName,
                    coins = userCoins,
                    avatarBadge = userAvatarBadge,
                    statusBio = userStatusBio,
                    onOpenProfile = onOpenProfile?.let { openProfile ->
                        {
                            showSessionSheet = false
                            openProfile()
                        }
                    },
                    networkState = networkState,
                    isLowDataMode = isLowDataMode,
                    isDarkTheme = isDarkTheme,
                    onClaimBonusCoins = onClaimBonusCoins,
                    onToggleLowDataMode = onToggleLowDataMode,
                    onToggleDarkTheme = onToggleDarkTheme,
                    onAddMember = if (isRoomCreator && !isDirectRoom) {
                        {
                            showSessionSheet = false
                            showAddMemberDialog = true
                        }
                    } else null,
                    onRenameRoom = if (isRoomCreator && !isDirectRoom) {
                        {
                            showSessionSheet = false
                            showRenameDialog = true
                        }
                    } else null,
                    onLeaveRoom = {
                        showSessionSheet = false
                        onLeaveRoom()
                    },
                    onSignOut = {
                        showSessionSheet = false
                        onSignOut()
                    },
                    onDismiss = { showSessionSheet = false }
                )
            }
        }
    }
}

@Composable
private fun MessageFeed(
    messages: List<RoomMessage>,
    currentUserId: String,
    activeReactionTargetId: String?,
    onBubbleLongPress: (String) -> Unit,
    onSelectReaction: (RoomMessage, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (messages.isEmpty()) {
        Box(
            modifier = modifier.padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.empty_feed_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.empty_feed_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier) {
        val maxBubbleWidth = (maxWidth * 0.82f).coerceAtMost(440.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("message_feed"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = messages,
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
                    maxBubbleWidth = maxBubbleWidth,
                    onLongPress = { onBubbleLongPress(message.id) },
                    onSelectReaction = { emoji -> onSelectReaction(message, emoji) },
                    onDeleteMessage = { onDeleteMessage(message.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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

    val giftMeta = remember(message.giftId) { PulseGifts.findById(message.giftId) }
    val msgType = message.messageType()

    Column(
        modifier = modifier,
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = containerColor,
            shape = bubbleShape,
            border = borderStroke,
            tonalElevation = if (isMe && !isGift) 0.dp else 1.dp,
            modifier = Modifier
                .widthIn(min = 90.dp, max = maxBubbleWidth)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress
                )
                .testTag("message_bubble_${message.id}")
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!isMe || isGift) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 3.dp)
                    ) {
                        Text(
                            text = when {
                                isSystem -> stringResource(R.string.sender_system)
                                isMe -> stringResource(R.string.sender_you)
                                else -> message.senderName
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isGift) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = stringResource(R.string.gift_badge_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                when (msgType) {
                    MessageType.GIFT -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = giftMeta?.emoji ?: "🎁",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Column {
                                Text(
                                    text = giftMeta?.let {
                                        stringResource(R.string.gift_sent_caption, it.label)
                                    } ?: message.text,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = textColor
                                )
                                val cost = message.giftCost ?: giftMeta?.cost
                                if (cost != null) {
                                    Text(
                                        text = stringResource(R.string.gift_cost_badge, cost),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isMe) FontWeight.Medium else FontWeight.Normal
                            ),
                            color = textColor
                        )
                    }
                }

                if (formattedTime.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.72f),
                        textAlign = TextAlign.End,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }

        if (message.reactions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                message.reactions.forEach { (emoji, users) ->
                    if (users.isNotEmpty()) {
                        val reactedByMe = currentUserId in users
                        Surface(
                            color = if (reactedByMe) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                if (reactedByMe) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                }
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSelectReaction(emoji) }
                                .testTag("reaction_chip_${message.id}_$emoji")
                        ) {
                            Text(
                                text = "$emoji ${users.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reactedByMe) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showReactionPicker) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QUICK_REACTIONS.forEach { emoji ->
                        Text(
                            text = emoji,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSelectReaction(emoji) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (isMe && !isSystem) {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onDeleteMessage)
                                .testTag("delete_message_${message.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_delete_message),
                                    style = MaterialTheme.typography.labelMedium,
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

@Composable
private fun ComposerBar(
    text: String,
    userCoins: Long,
    showGiftTray: Boolean,
    onToggleGiftTray: () -> Unit,
    onSendGift: (PulseGift) -> Unit,
    onTextChanged: (String) -> Unit,
    onSend: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(durationMillis = 150),
        label = "composer_border"
    )
    val canSend = text.isNotBlank()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {

            AnimatedVisibility(visible = showGiftTray) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.gift_tray_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.coins_balance_format, userCoins),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("gift_tray")
                    ) {
                        items(PulseGifts.CATALOG, key = { it.id }) { gift ->
                            val affordable = userCoins >= gift.cost
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(
                                    1.dp,
                                    if (affordable) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    }
                                ),
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onSendGift(gift) }
                                    .testTag("gift_item_${gift.id}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = gift.emoji,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = gift.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.gift_cost_badge, gift.cost),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (affordable) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
            )
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onToggleGiftTray,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(
                                if (showGiftTray) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .testTag("gift_tray_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = stringResource(R.string.cd_send_gift),
                            tint = if (showGiftTray) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp, max = 120.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.composer_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = { if (it.length <= 1000) onTextChanged(it) },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { if (canSend) onSend() }
                            ),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isFocused = it.isFocused }
                                .testTag("message_input")
                        )
                    }

                    Button(
                        onClick = onSend,
                        enabled = canSend,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("send_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_send),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RenameRoomDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.dialog_rename_room_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                label = { Text(stringResource(R.string.dialog_room_name_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_room_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_rename_room_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun AddMemberDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.dialog_add_member_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            OutlinedTextField(
                value = query,
                onValueChange = { if (it.length <= 64) query = it },
                label = { Text(stringResource(R.string.dialog_recipient_label)) },
                placeholder = { Text(stringResource(R.string.dialog_recipient_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_member_query_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(query) },
                enabled = query.trim().length >= 3,
                modifier = Modifier.testTag("confirm_add_member_button")
            ) {
                Text(stringResource(R.string.action_add_member))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
