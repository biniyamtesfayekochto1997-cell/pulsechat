package com.aistudio.pulsechat.kxmvcp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun PhotoStoryBarSection(
    stories: List<PhotoStoryItem>,
    currentUserId: String,
    currentUserName: String,
    currentUserUsername: String,
    currentUserAvatarBase64: String,
    onAddStoryClick: () -> Unit,
    onOpenStory: (PhotoStoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeStories = remember(stories) {
        val now = System.currentTimeMillis()
        stories.filter { it.expiresAtMillis > now && it.storyImageBase64.isNotBlank() }
    }
    val myLatestStory = remember(activeStories, currentUserId) {
        activeStories
            .filter { it.ownerUid == currentUserId && currentUserId.isNotBlank() && currentUserId != "user_local" }
            .maxByOrNull { it.createdAtMillis }
    }
    val peerStories = remember(activeStories, currentUserId) {
        activeStories
            .filter { it.ownerUid != currentUserId }
            .groupBy { it.ownerUid }
            .mapNotNull { (_, list) -> list.maxByOrNull { it.createdAtMillis } }
            .sortedByDescending { it.createdAtMillis }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clickable {
                        if (myLatestStory != null) {
                            onOpenStory(myLatestStory)
                        } else {
                            onAddStoryClick()
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    UserAvatarCircle(
                        displayName = currentUserName.ifBlank { "Your Story" },
                        avatarBase64 = myLatestStory?.storyImageBase64?.takeIf { it.isNotBlank() }
                            ?: currentUserAvatarBase64,
                        colorHex = 0xFF22C55E,
                        sizeDp = 54,
                        hasActiveStory = myLatestStory != null
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onAddStoryClick() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (myLatestStory != null) "My Story" else "Add Story",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            peerStories.forEach { story ->
                val isViewed = currentUserId.isNotBlank() && story.viewedByUids.contains(currentUserId)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clickable { onOpenStory(story) }
                ) {
                    UserAvatarCircle(
                        displayName = story.ownerName,
                        avatarBase64 = story.ownerAvatarBase64,
                        colorHex = 0xFF3B82F6,
                        sizeDp = 54,
                        hasActiveStory = !isViewed
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = story.ownerName.substringBefore(" ").ifBlank {
                            story.ownerUsername.removePrefix("@").ifBlank { "Story" }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isViewed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun ChatRoomListSection(
    roomIds: List<String>,
    roomMetaMap: Map<String, RoomSummaryMeta>,
    currentUserId: String,
    currentUserUsername: String = "",
    blockedUsers: Set<String> = emptySet(),
    searchQuery: String,
    selectedFilter: String,
    onOpenRoom: (String) -> Unit,
    onOpenRoomInfo: (String) -> Unit,
    onLeaveRoom: (String) -> Unit,
    onOpenPeerProfile: (roomId: String, peerLabel: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanQuery = searchQuery.trim().lowercase()
    val filteredRooms = remember(
        roomIds,
        roomMetaMap,
        currentUserId,
        currentUserUsername,
        blockedUsers,
        cleanQuery,
        selectedFilter
    ) {
        val visibleBaseRooms = deduplicateRoomList(
            rawRooms = roomIds,
            myUid = currentUserId,
            myUsername = currentUserUsername
        ).filter { rId ->
            if (isFileSaverRoomId(rId)) return@filter true
            val isDirect = rId.startsWith("dm_") || rId.startsWith("secret_")
            if (!isDirect) return@filter true
            val partnerUid = extractDmPartnerUid(rId, currentUserId).orEmpty()
            val peerLabel = roomMetaMap[rId]?.peerLabel.orEmpty()
            val blockedById = isUserInBlockedSet(partnerUid, blockedUsers)
            val blockedByPeer = blockedUsers.any { b ->
                val normB = normalizeUserKey(b)
                normB.isNotBlank() && peerLabel.lowercase().contains(normB)
            }
            !blockedById && !blockedByPeer
        }

        val sorted = visibleBaseRooms.sortedWith { a, b ->
            if (isFileSaverRoomId(a) && !isFileSaverRoomId(b)) return@sortedWith -1
            if (!isFileSaverRoomId(a) && isFileSaverRoomId(b)) return@sortedWith 1
            if (a == GENERAL_PULSE_ROOM_ID && b != GENERAL_PULSE_ROOM_ID) return@sortedWith -1
            if (b == GENERAL_PULSE_ROOM_ID && a != GENERAL_PULSE_ROOM_ID) return@sortedWith 1
            val timeA = roomMetaMap[a]?.lastActivityMillis ?: 0L
            val timeB = roomMetaMap[b]?.lastActivityMillis ?: 0L
            timeB.compareTo(timeA)
        }

        sorted.filter { rId ->
            val meta = roomMetaMap[rId]
            val title = formatRoomDisplayLabel(
                roomId = rId,
                myUid = currentUserId,
                resolvedPeerLabel = meta?.peerLabel,
                customTitle = meta?.roomTitle.orEmpty()
            )
            val isDirect = rId.startsWith("dm_") || rId.startsWith("secret_")
            val matchesFilter = when (selectedFilter) {
                "DIRECT" -> isDirect && !isFileSaverRoomId(rId)
                "GROUPS" -> !isDirect && !isFileSaverRoomId(rId) && (meta?.roomKind ?: ChatRoomKind.GROUP) == ChatRoomKind.GROUP
                "CHANNELS" -> !isDirect && !isFileSaverRoomId(rId) && (meta?.roomKind ?: ChatRoomKind.GROUP) == ChatRoomKind.CHANNEL
                else -> true
            }
            val matchesSearch = cleanQuery.isEmpty() ||
                title.lowercase().contains(cleanQuery) ||
                meta?.lastText?.lowercase()?.contains(cleanQuery) == true
            matchesFilter && matchesSearch
        }
    }

    if (filteredRooms.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (cleanQuery.isNotEmpty()) {
                    "No chats match \"$searchQuery\"."
                } else {
                    "No chats yet. Tap + to create a room, join by code, or message a user."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            items(filteredRooms, key = { it }) { roomId ->
                val meta = roomMetaMap[roomId] ?: RoomSummaryMeta()
                val isSaver = isFileSaverRoomId(roomId)
                val isDirect = roomId.startsWith("dm_") || roomId.startsWith("secret_")
                val title = formatRoomDisplayLabel(
                    roomId = roomId,
                    myUid = currentUserId,
                    resolvedPeerLabel = meta.peerLabel,
                    customTitle = meta.roomTitle
                )
                val subtitle = when {
                    isSaver -> meta.lastText.ifBlank { "Save photos, notes, and files here anytime." }
                    meta.lastText.isNotBlank() -> {
                        if (!isDirect && meta.lastSenderId.isNotBlank() && meta.lastSenderId != currentUserId) {
                            meta.lastText
                        } else {
                            meta.lastText
                        }
                    }
                    else -> "Tap to open conversation"
                }

                var menuExpanded by remember(roomId) { mutableStateOf(false) }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenRoom(roomId) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.clickable {
                                if (isDirect && !meta.peerLabel.isNullOrBlank()) {
                                    onOpenPeerProfile(roomId, meta.peerLabel)
                                } else {
                                    onOpenRoomInfo(roomId)
                                }
                            }
                        ) {
                            UserAvatarCircle(
                                displayName = if (isSaver) "Saved" else title,
                                avatarBase64 = meta.peerAvatarBase64,
                                colorHex = if (isSaver) {
                                    0xFF3B82F6
                                } else {
                                    AvatarPalette[Math.abs(roomId.hashCode()) % AvatarPalette.size]
                                },
                                sizeDp = 50
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (!isDirect && !isSaver && meta.roomKind == ChatRoomKind.CHANNEL) {
                                        Text(
                                            text = "📢 ",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (meta.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = meta.lastTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (meta.unreadCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(3.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (meta.unreadCount > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = meta.unreadCount.coerceAtMost(99).toString(),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Box {
                            Text(
                                text = "⋮",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clickable { menuExpanded = true }
                                    .padding(start = 8.dp, top = 4.dp, bottom = 4.dp, end = 2.dp)
                            )
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Open Chat") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenRoom(roomId)
                                    }
                                )
                                if (isDirect && !meta.peerLabel.isNullOrBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("View Profile") },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenPeerProfile(roomId, meta.peerLabel)
                                        }
                                    )
                                } else if (!isSaver) {
                                    DropdownMenuItem(
                                        text = { Text("${meta.roomKind.label} Info & Rules") },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenRoomInfo(roomId)
                                        }
                                    )
                                }
                                if (roomId != GENERAL_PULSE_ROOM_ID && !isSaver) {
                                    DropdownMenuItem(
                                        text = { Text("Leave / Remove", color = Color(0xFFEF4444)) },
                                        onClick = {
                                            menuExpanded = false
                                            onLeaveRoom(roomId)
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
