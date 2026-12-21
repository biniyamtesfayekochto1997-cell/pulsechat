package com.aistudio.pulsechat.kxmvcp

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal const val MAX_PROFILE_PHOTOS = 3

internal fun decodeBase64ToImageBitmap(rawBase64: String): ImageBitmap? {
    if (rawBase64.isBlank()) return null
    return runCatching {
        val cleanB64 = rawBase64.substringAfter("base64,", rawBase64)
        val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

internal fun buildUserProfilePhotosList(
    data: Map<String, Any>,
    primaryAvatarBase64: String
): List<String> {
    @Suppress("UNCHECKED_CAST")
    val rawList = (data["avatarPhotos"] as? List<*>)
        ?.mapNotNull { it?.toString()?.trim() }
        ?.filter { it.isNotEmpty() }
        ?: emptyList()

    val combined = buildList {
        if (primaryAvatarBase64.isNotBlank()) add(primaryAvatarBase64.trim())
        rawList.forEach { photo ->
            if (!contains(photo)) add(photo)
        }
    }
    return combined.take(MAX_PROFILE_PHOTOS)
}

@Composable
internal fun ProfilePhotoGalleryFullscreenDialog(
    photos: List<String>,
    ownerName: String,
    initialIndex: Int = 0,
    onSetAsMainPhoto: ((Int) -> Unit)? = null,
    onDeletePhoto: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val safePhotos = photos.filter { it.isNotBlank() }.take(MAX_PROFILE_PHOTOS)
    if (safePhotos.isEmpty()) {
        onDismiss()
        return
    }
    var currentIndex by remember(safePhotos, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, safePhotos.lastIndex))
    }
    val bitmap = remember(safePhotos, currentIndex) {
        decodeBase64ToImageBitmap(safePhotos[currentIndex])
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = ownerName,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Photo ${currentIndex + 1} of ${safePhotos.size} (Max $MAX_PROFILE_PHOTOS)",
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                if (onSetAsMainPhoto != null && currentIndex > 0) {
                    TextButton(onClick = {
                        onSetAsMainPhoto(currentIndex)
                        currentIndex = 0
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Set Main", color = Color.White)
                    }
                }

                if (onDeletePhoto != null) {
                    IconButton(onClick = {
                        val idxToRemove = currentIndex
                        onDeletePhoto(idxToRemove)
                        if (safePhotos.size <= 1) {
                            onDismiss()
                        } else {
                            currentIndex = idxToRemove.coerceAtMost(safePhotos.size - 2)
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete Photo",
                            tint = Color(0xFFF87171)
                        )
                    }
                }
            }

            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "$ownerName photo ${currentIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 72.dp, horizontal = 8.dp)
                )
            }

            if (safePhotos.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        IconButton(onClick = {
                            currentIndex = if (currentIndex > 0) currentIndex - 1 else safePhotos.lastIndex
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronLeft,
                                contentDescription = "Previous",
                                tint = Color.White
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        IconButton(onClick = {
                            currentIndex = if (currentIndex < safePhotos.lastIndex) currentIndex + 1 else 0
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Next",
                                tint = Color.White
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    safePhotos.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .size(if (idx == currentIndex) 10.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == currentIndex) Color(0xFF22C55E)
                                    else Color.White.copy(alpha = 0.4f)
                                )
                                .clickable { currentIndex = idx }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TelegramFullProfileScreen(
    profile: TelegramProfileInfo,
    profilePhotos: List<String>,
    userStories: List<PhotoStoryItem>,
    isBlocked: Boolean,
    isBlockedByPeer: Boolean,
    isMuted: Boolean,
    onBackClick: () -> Unit,
    onMessageClick: () -> Unit,
    onMuteClick: () -> Unit,
    onAudioCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onToggleBlockClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onAddProfilePhotoBase64: (String) -> Unit,
    onSelectMainPhotoIndex: (Int) -> Unit,
    onDeletePhotoIndex: (Int) -> Unit,
    onOpenStory: (PhotoStoryItem) -> Unit
) {
    val context = LocalContext.current
    val hideDetailsForPrivacy = !profile.isCurrentUser && isBlockedByPeer
    val photos = remember(profile.avatarBase64, profilePhotos, hideDetailsForPrivacy) {
        if (hideDetailsForPrivacy) emptyList()
        else {
            val list = buildList {
                if (profile.avatarBase64.isNotBlank()) add(profile.avatarBase64.trim())
                profilePhotos.forEach { p ->
                    if (p.isNotBlank() && !contains(p.trim())) add(p.trim())
                }
            }
            list.take(MAX_PROFILE_PHOTOS)
        }
    }

    var activePhotoIndex by remember(photos) { mutableIntStateOf(0) }
    var showFullscreenGallery by remember { mutableStateOf(false) }

    val addPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && photos.size < MAX_PROFILE_PHOTOS) {
            val encoded = uriToCompressedBase64(context, uri, maxDimension = 760, quality = 65, maxBase64Chars = 240_000)
            if (encoded != null) {
                onAddProfilePhotoBase64(encoded)
            }
        }
    }

    val currentMainBitmap = remember(photos, activePhotoIndex) {
        if (photos.isEmpty()) null
        else decodeBase64ToImageBitmap(photos[activePhotoIndex.coerceIn(0, photos.lastIndex)])
    }

    Dialog(
        onDismissRequest = onBackClick,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0F172A))
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                if (profile.isCurrentUser) {
                    TextButton(onClick = onEditProfileClick) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit Info", color = Color(0xFF4ADE80))
                    }
                } else {
                    TextButton(onClick = onToggleBlockClick) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = if (isBlocked) Color(0xFF4ADE80) else Color(0xFFF87171),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isBlocked) "Unblock" else "Block",
                            color = if (isBlocked) Color(0xFF4ADE80) else Color(0xFFF87171)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(if (hideDetailsForPrivacy) Color.DarkGray else Color(profile.avatarColorHex))
                        .clickable {
                            if (currentMainBitmap != null) {
                                showFullscreenGallery = true
                            } else if (profile.isCurrentUser) {
                                addPhotoLauncher.launch("image/*")
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (currentMainBitmap != null) {
                        Image(
                            bitmap = currentMainBitmap,
                            contentDescription = profile.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = profile.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (photos.isNotEmpty() || profile.isCurrentUser) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(photos) { idx, photoB64 ->
                            val thumbBmp = remember(photoB64) { decodeBase64ToImageBitmap(photoB64) }
                            val selected = idx == activePhotoIndex
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Color(0xFF22C55E) else Color(0xFF1E293B),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        if (selected) {
                                            showFullscreenGallery = true
                                        } else {
                                            activePhotoIndex = idx
                                        }
                                    }
                            ) {
                                if (thumbBmp != null) {
                                    Image(
                                        bitmap = thumbBmp,
                                        contentDescription = "Photo ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(if (selected) 2.dp else 0.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                            }
                        }

                        if (profile.isCurrentUser && photos.size < MAX_PROFILE_PHOTOS) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF1E293B),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable { addPhotoLauncher.launch("image/*") }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddPhotoAlternate,
                                            contentDescription = "Add Profile Photo",
                                            tint = Color(0xFF4ADE80)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = if (photos.isNotEmpty()) {
                            "Tap photo for full screen • ${photos.size}/$MAX_PROFILE_PHOTOS profile photos"
                        } else {
                            "Add up to $MAX_PROFILE_PHOTOS profile photos"
                        },
                        color = Color.White.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = profile.displayName,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        hideDetailsForPrivacy -> "Blocked by ${profile.displayName}"
                        isBlocked -> "Blocked"
                        else -> profile.lastSeenLabel.ifBlank { "last seen recently" }
                    },
                    color = if (hideDetailsForPrivacy || isBlocked) Color(0xFFF87171) else Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (!profile.isCurrentUser) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onMessageClick() }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Message", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onMuteClick() }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = if (isMuted) Color(0xFF4ADE80) else Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(if (isMuted) "Unmute" else "Mute", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (!isBlocked && !isBlockedByPeer) onAudioCallClick()
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Call", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (!isBlocked && !isBlockedByPeer) onVideoCallClick()
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Video", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1E293B),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val usernameValue = when {
                        hideDetailsForPrivacy -> "Hidden"
                        profile.username.isNotBlank() -> {
                            if (profile.username.startsWith("@")) profile.username else "@${profile.username}"
                        }
                        else -> "Not set"
                    }
                    Text(
                        text = usernameValue,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Username",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    Spacer(modifier = Modifier.height(12.dp))

                    val bioValue = when {
                        hideDetailsForPrivacy -> "Profile details are hidden because you are blocked."
                        profile.bio.isNotBlank() -> profile.bio
                        else -> "No bio added yet."
                    }
                    Text(
                        text = bioValue,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Bio",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "24h Stories (${userStories.size})",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (userStories.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No active 24h stories.",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        items(userStories, key = { it.id }) { st ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF1E293B),
                                modifier = Modifier
                                    .height(104.dp)
                                    .clickable { onOpenStory(st) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = st.caption.ifBlank { "24h Story" },
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showFullscreenGallery && photos.isNotEmpty()) {
        ProfilePhotoGalleryFullscreenDialog(
            photos = photos,
            ownerName = profile.displayName,
            initialIndex = activePhotoIndex,
            onSetAsMainPhoto = if (profile.isCurrentUser) { idx ->
                onSelectMainPhotoIndex(idx)
                activePhotoIndex = 0
            } else null,
            onDeletePhoto = if (profile.isCurrentUser) { idx ->
                onDeletePhotoIndex(idx)
            } else null,
            onDismiss = { showFullscreenGallery = false }
        )
    }
}
