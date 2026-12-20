package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatMessageTimestamp(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    return try {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMillis))
    } catch (_: Exception) {
        ""
    }
}

internal fun RoomSummaryMeta.canPostMessages(uid: String): Boolean {
    if (uid.isBlank()) return false
    return when (roomKind) {
        ChatRoomKind.CHANNEL -> ownerUid == uid || admins.contains(uid)
        ChatRoomKind.GROUP, ChatRoomKind.DIRECT, ChatRoomKind.SECRET_CHAT, ChatRoomKind.FILE_SAVER -> true
    }
}

internal object CallAudioController {
    fun configureCallAudioSession(context: Context, isVideo: Boolean, speakerOn: Boolean) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = isVideo || speakerOn
            audioManager.isMicrophoneMute = false
        } catch (_: Exception) {
        }
    }

    fun releaseCallAudioSession(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            audioManager.isSpeakerphoneOn = false
            audioManager.isMicrophoneMute = false
            audioManager.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }

    fun playCallTone(toneType: Int) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70)
            tg.startTone(toneType, 180)
        } catch (_: Exception) {
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = FirebaseFirestore.getInstance()
        val auth = FirebaseAuth.getInstance()

        setContent {
            MaterialTheme {
                PulseChatModularHost(db = db, auth = auth)
            }
        }
    }
}

@Composable
private fun PulseChatModularHost(
    db: FirebaseFirestore,
    auth: FirebaseAuth
) {
    val context = LocalContext.current
    var currentUserId by remember { mutableStateOf(auth.currentUser?.uid ?: "user_local") }
    var currentUserName by remember { mutableStateOf(auth.currentUser?.displayName ?: "PulseChat User") }
    var currentUserUsername by remember { mutableStateOf("") }
    var currentUserAvatarBase64 by remember { mutableStateOf("") }
    var currentUserAvatarColor by remember { mutableStateOf(0xFF22C55E) }

    val roomIds = remember { mutableStateListOf<String>() }
    val roomMetaMap = remember { mutableStateOf(emptyMap<String, RoomSummaryMeta>()) }
    val stories = remember { mutableStateListOf<PhotoStoryItem>() }
    val blockedUsers = remember { mutableStateOf(emptySet<String>()) }

    var activeRoomId by remember { mutableStateOf<String?>(null) }
    val messages = remember { mutableStateListOf<ChatRoomMessageItem>() }
    var draftText by remember { mutableStateOf("") }
    var pendingPhotoBase64 by remember { mutableStateOf("") }
    var editingMessage by remember { mutableStateOf<ChatRoomMessageItem?>(null) }
    var replyingToMessage by remember { mutableStateOf<ChatRoomMessageItem?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }

    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }
    var showDirectChatDialog by remember { mutableStateOf(false) }
    var showSearchUsersDialog by remember { mutableStateOf(false) }
    var userSearchQuery by remember { mutableStateOf("") }
    var allUsersList by remember { mutableStateOf(emptyList<TelegramProfileInfo>()) }

    var viewingStory by remember { mutableStateOf<PhotoStoryItem?>(null) }
    var pendingStoryUri by remember { mutableStateOf<Uri?>(null) }
    var storyCaptionInput by remember { mutableStateOf("") }
    var showAddStoryDialog by remember { mutableStateOf(false) }

    var activeCall by remember { mutableStateOf<ActiveCallSession?>(null) }
    var fullscreenPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var viewingProfile by remember { mutableStateOf<TelegramProfileInfo?>(null) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var infoRoomId by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val encoded = uriToCompressedBase64(
                context = context,
                uri = uri,
                maxDimension = 900,
                quality = 70,
                maxBase64Chars = 320_000
            )
            if (encoded != null) {
                pendingPhotoBase64 = encoded
            }
        }
    }

    val storyPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingStoryUri = uri
            storyCaptionInput = ""
            showAddStoryDialog = true
        }
    }

    LaunchedEffect(currentUserId) {
        ensureGeneralPulseRoomExists(db, currentUserId)
        ensureFileSaverRoomForUser(db, currentUserId) { saverId ->
            if (!roomIds.contains(saverId)) {
                roomIds.add(0, saverId)
            }
        }
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isBlank() || currentUserId == "user_local") return@LaunchedEffect
        db.collection("users").document(currentUserId).addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) {
                val data = doc.data.orEmpty()
                val profile = buildTelegramProfileFromDoc(
                    uid = currentUserId,
                    data = data,
                    isCurrentUser = true,
                    fallbackName = currentUserName,
                    fallbackUsername = currentUserUsername
                )
                currentUserName = profile.displayName
                currentUserUsername = profile.username
                currentUserAvatarBase64 = profile.avatarBase64
                currentUserAvatarColor = profile.avatarColorHex

                @Suppress("UNCHECKED_CAST")
                val joined = (data["joinedRooms"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                (listOf(GENERAL_PULSE_ROOM_ID) + joined).distinct().forEach { rId ->
                    if (!roomIds.contains(rId)) roomIds.add(rId)
                }

                @Suppress("UNCHECKED_CAST")
                val blocked = (data["blockedUsers"] as? List<*>)?.mapNotNull { it?.toString() }?.toSet() ?: emptySet()
                blockedUsers.value = blocked
            }
        }
    }

    LaunchedEffect(Unit) {
        db.collection("stories")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val parsed = snap.documents.mapNotNull { d ->
                        parsePhotoStoryDoc(d.id, d.data.orEmpty())
                    }
                    stories.clear()
                    stories.addAll(parsed)
                }
            }

        db.collection("users").limit(100).addSnapshotListener { snap, _ ->
            if (snap != null) {
                allUsersList = snap.documents.mapNotNull { d ->
                    if (d.id == currentUserId) null
                    else buildTelegramProfileFromDoc(uid = d.id, data = d.data.orEmpty(), isCurrentUser = false)
                }
            }
        }
    }

    LaunchedEffect(roomIds.toList()) {
        roomIds.forEach { rId ->
            db.collection("rooms").document(rId).addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val data = doc.data.orEmpty()
                    val currentMap = roomMetaMap.value.toMutableMap()
                    val prev = currentMap[rId] ?: RoomSummaryMeta()
                    val kind = ChatRoomKind.fromWire(data["roomKind"] as? String)
                    @Suppress("UNCHECKED_CAST")
                    val members = (data["members"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    @Suppress("UNCHECKED_CAST")
                    val admins = (data["admins"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    @Suppress("UNCHECKED_CAST")
                    val moderators = (data["moderators"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    val lastTs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: prev.lastActivityMillis
                    currentMap[rId] = prev.copy(
                        roomTitle = (data["title"] as? String).orEmpty().ifBlank { prev.roomTitle },
                        roomKind = kind,
                        description = (data["description"] as? String).orEmpty(),
                        rulesText = (data["rulesText"] as? String).orEmpty(),
                        ownerUid = (data["ownerUid"] as? String).orEmpty(),
                        admins = admins,
                        moderators = moderators,
                        lastText = (data["lastMessage"] as? String).orEmpty().ifBlank { prev.lastText },
                        lastTime = formatMessageTimestamp(lastTs),
                        lastActivityMillis = lastTs
                    )
                    roomMetaMap.value = currentMap
                }
            }
        }
    }

    LaunchedEffect(activeRoomId) {
        val rId = activeRoomId ?: return@LaunchedEffect
        var msgReg: ListenerRegistration? = null
        var callReg: ListenerRegistration? = null

        msgReg = db.collection("rooms").document(rId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val items = snap.documents.map { d ->
                        val data = d.data.orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val seenBy = (data["seenBy"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        @Suppress("UNCHECKED_CAST")
                        val rawReactions = data["reactions"] as? Map<*, *>
                        val reactionsMap = mutableMapOf<String, List<String>>()
                        rawReactions?.forEach { (k, v) ->
                            val key = k?.toString().orEmpty()
                            val list = (v as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                            if (key.isNotBlank() && list.isNotEmpty()) reactionsMap[key] = list
                        }
                        val ms = (data["createdAt"] as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis()
                        ChatRoomMessageItem(
                            id = d.id,
                            senderId = (data["senderId"] as? String).orEmpty(),
                            senderName = (data["senderName"] as? String).orEmpty(),
                            text = (data["text"] as? String).orEmpty(),
                            imageBase64 = (data["imageBase64"] as? String).orEmpty(),
                            seenBy = seenBy,
                            reactions = reactionsMap,
                            edited = (data["edited"] as? Boolean) ?: false,
                            replyToMessageId = (data["replyToMessageId"] as? String).orEmpty(),
                            replyToSenderName = (data["replyToSenderName"] as? String).orEmpty(),
                            replyToText = (data["replyToText"] as? String).orEmpty(),
                            pinned = (data["pinned"] as? Boolean) ?: false,
                            createdAtMillis = ms
                        )
                    }
                    messages.clear()
                    messages.addAll(items)
                }
            }

        callReg = db.collection("rooms").document(rId)
            .collection("calls").document("active")
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    val d = doc.data.orEmpty()
                    val status = (d["status"] as? String).orEmpty()
                    if (status == "ringing" || status == "accepted") {
                        activeCall = ActiveCallSession(
                            roomId = rId,
                            callerUid = (d["callerUid"] as? String).orEmpty(),
                            callerName = (d["callerName"] as? String).orEmpty(),
                            calleeUid = (d["calleeUid"] as? String).orEmpty(),
                            callType = (d["callType"] as? String).orEmpty().ifBlank { "audio" },
                            status = status
                        )
                    } else {
                        activeCall = null
                    }
                }
            }

        while (activeRoomId == rId) {
            delay(500L)
        }
        msgReg.remove()
        callReg.remove()
    }

    fun sendOrSaveMessage() {
        val rId = activeRoomId ?: return
        val text = draftText.trim()
        val img = pendingPhotoBase64.trim()
        if (text.isEmpty() && img.isEmpty()) return

        val editing = editingMessage
        if (editing != null) {
            db.collection("rooms").document(rId)
                .collection("messages").document(editing.id)
                .set(mapOf("text" to text, "edited" to true), SetOptions.merge())
            editingMessage = null
            draftText = ""
            return
        }

        val payload = hashMapOf<String, Any>(
            "senderId" to currentUserId,
            "senderName" to currentUserName,
            "text" to text,
            "imageBase64" to img,
            "seenBy" to listOf(currentUserId),
            "reactions" to emptyMap<String, List<String>>(),
            "edited" to false,
            "replyToMessageId" to (replyingToMessage?.id ?: ""),
            "replyToSenderName" to (replyingToMessage?.senderName ?: ""),
            "replyToText" to (replyingToMessage?.text ?: ""),
            "pinned" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("rooms").document(rId).collection("messages").add(payload)
        db.collection("rooms").document(rId).set(
            mapOf(
                "lastMessage" to text.ifBlank { "馃摲 Photo" },
                "lastSenderName" to currentUserName,
                "lastSenderId" to currentUserId,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        draftText = ""
        pendingPhotoBase64 = ""
        replyingToMessage = null
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val currentRoomId = activeRoomId
        if (currentRoomId != null) {
            val meta = roomMetaMap.value[currentRoomId] ?: RoomSummaryMeta()
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { activeRoomId = null }) {
                            Text("鈫� Back")
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = formatRoomDisplayLabel(currentRoomId, currentUserId, meta.peerLabel, meta.roomTitle),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isFileSaverRoomId(currentRoomId) && !(currentRoomId.startsWith("dm_") || currentRoomId.startsWith("secret_"))) {
                            TextButton(onClick = { infoRoomId = currentRoomId }) {
                                Text("Info")
                            }
                        }
                    }
                }

                ChatRoomConversationSection(
                    roomId = currentRoomId,
                    meta = meta,
                    messages = messages,
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    draftText = draftText,
                    pendingPhotoBase64 = pendingPhotoBase64,
                    editingMessage = editingMessage,
                    replyingToMessage = replyingToMessage,
                    canSendInRoom = meta.canPostMessages(currentUserId),
                    onDraftTextChange = { draftText = it },
                    onPickPhotoClick = { photoPickerLauncher.launch("image/*") },
                    onClearPendingPhoto = { pendingPhotoBase64 = "" },
                    onCancelEditOrReply = {
                        editingMessage = null
                        replyingToMessage = null
                    },
                    onSendMessage = { sendOrSaveMessage() },
                    onStartReply = { replyingToMessage = it },
                    onStartEdit = {
                        editingMessage = it
                        draftText = it.text
                    },
                    onDeleteMessage = { msg ->
                        db.collection("rooms").document(currentRoomId).collection("messages").document(msg.id).delete()
                    },
                    onToggleReaction = { msg, emoji ->
                        val existing = msg.reactions[emoji].orEmpty().toMutableList()
                        if (existing.contains(currentUserId)) existing.remove(currentUserId) else existing.add(currentUserId)
                        db.collection("rooms").document(currentRoomId)
                            .collection("messages").document(msg.id)
                            .set(mapOf("reactions" to mapOf(emoji to existing)), SetOptions.merge())
                    },
                    onTogglePin = { msg ->
                        db.collection("rooms").document(currentRoomId)
                            .collection("messages").document(msg.id)
                            .set(mapOf("pinned" to !msg.pinned), SetOptions.merge())
                    },
                    onOpenPhotoFullscreen = { b64, sender -> fullscreenPhoto = b64 to sender },
                    onOpenSenderProfile = { uid, _ ->
                        val found = allUsersList.firstOrNull { it.uid == uid }
                        if (found != null) viewingProfile = found
                    },
                    onStartCall = { callType ->
                        val partnerUid = extractDmPartnerUid(currentRoomId, currentUserId).orEmpty()
                        startCallSessionInFirestore(db, currentRoomId, currentUserId, currentUserName, partnerUid, callType)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            var menuOpen by remember { mutableStateOf(false) }
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PulseChat",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showSearchUsersDialog = true }) { Text("馃攳") }
                        TextButton(onClick = { showDirectChatDialog = true }) { Text("鉁夛笍") }
                        TextButton(onClick = { showCreateRoomDialog = true }) { Text("+") }
                        Box {
                            TextButton(onClick = { menuOpen = true }) { Text("鈰�") }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("My Profile") },
                                    onClick = {
                                        menuOpen = false
                                        viewingProfile = TelegramProfileInfo(
                                            uid = currentUserId,
                                            displayName = currentUserName,
                                            username = currentUserUsername,
                                            phoneNumber = "",
                                            bio = "",
                                            avatarBase64 = currentUserAvatarBase64,
                                            avatarColorHex = currentUserAvatarColor,
                                            isCurrentUser = true,
                                            lastSeenLabel = "online"
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Join by Code") },
                                    onClick = {
                                        menuOpen = false
                                        showJoinCodeDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Blocked Users (${blockedUsers.value.size})") },
                                    onClick = {
                                        menuOpen = false
                                        showBlockedDialog = true
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search chats...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "DIRECT", "GROUPS", "CHANNELS").forEach { tag ->
                        if (selectedFilter == tag) {
                            Button(onClick = { selectedFilter = tag }) { Text(tag) }
                        } else {
                            OutlinedButton(onClick = { selectedFilter = tag }) { Text(tag) }
                        }
                    }
                }

                PhotoStoryBarSection(
                    stories = stories,
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserUsername = currentUserUsername,
                    currentUserAvatarBase64 = currentUserAvatarBase64,
                    onAddStoryClick = { storyPickerLauncher.launch("image/*") },
                    onOpenStory = { story ->
                        viewingStory = story
                        if (story.ownerUid != currentUserId) {
                            markStoryViewedInFirestore(db, story.id, currentUserId, currentUserName)
                        }
                    }
                )

                ChatRoomListSection(
                    roomIds = roomIds,
                    roomMetaMap = roomMetaMap.value,
                    currentUserId = currentUserId,
                    currentUserUsername = currentUserUsername,
                    blockedUsers = blockedUsers.value,
                    searchQuery = searchQuery,
                    selectedFilter = selectedFilter,
                    onOpenRoom = { activeRoomId = it },
                    onOpenRoomInfo = { infoRoomId = it },
                    onLeaveRoom = { rId ->
                        roomIds.remove(rId)
                        if (currentUserId.isNotBlank() && currentUserId != "user_local") {
                            db.collection("users").document(currentUserId)
                                .set(mapOf("joinedRooms" to FieldValue.arrayRemove(rId)), SetOptions.merge())
                        }
                    },
                    onOpenPeerProfile = { _, peer ->
                        val matched = allUsersList.firstOrNull {
                            it.displayName.equals(peer, true) || it.username.equals(peer, true)
                        }
                        if (matched != null) viewingProfile = matched
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (showCreateRoomDialog) {
            CreateRoomOrChannelDialog(
                onCreate = { title, kind, desc, rules ->
                    createRoomInFirestore(db, context, title, kind, desc, rules, currentUserId) { createdId, _ ->
                        if (!roomIds.contains(createdId)) roomIds.add(createdId)
                        activeRoomId = createdId
                    }
                },
                onDismiss = { showCreateRoomDialog = false }
            )
        }

        if (showJoinCodeDialog) {
            JoinRoomByCodeDialog(
                onJoinCode = { code ->
                    joinRoomByCodeInFirestore(db, context, code, currentUserId) { joinedId, _ ->
                        if (!roomIds.contains(joinedId)) roomIds.add(joinedId)
                        activeRoomId = joinedId
                    }
                },
                onDismiss = { showJoinCodeDialog = false }
            )
        }

        if (showDirectChatDialog) {
            DirectMessageByUsernameDialog(
                onStartChat = { rawHandle ->
                    val cleanKey = normalizeUserKey(rawHandle)
                    val target = allUsersList.firstOrNull { normalizeUserKey(it.username) == cleanKey }
                    if (target != null && target.uid.isNotBlank() && target.uid != currentUserId) {
                        val sorted = listOf(currentUserId, target.uid).sorted()
                        val dmId = "dm_${sorted[0]}_${sorted[1]}"
                        if (!roomIds.contains(dmId)) roomIds.add(dmId)
                        val map = roomMetaMap.value.toMutableMap()
                        map[dmId] = (map[dmId] ?: RoomSummaryMeta()).copy(
                            roomTitle = target.displayName,
                            peerLabel = target.username.ifBlank { target.displayName },
                            peerAvatarBase64 = target.avatarBase64
                        )
                        roomMetaMap.value = map
                        activeRoomId = dmId
                    }
                },
                onDismiss = { showDirectChatDialog = false }
            )
        }

        if (showSearchUsersDialog) {
            val filteredUsers = remember(allUsersList, userSearchQuery) {
                val q = userSearchQuery.trim().lowercase()
                if (q.isBlank()) allUsersList
                else allUsersList.filter {
                    it.displayName.lowercase().contains(q) || it.username.lowercase().contains(q)
                }
            }
            SearchUsersDialog(
                query = userSearchQuery,
                onQueryChange = { userSearchQuery = it },
                candidates = filteredUsers,
                onSelectUser = { user ->
                    showSearchUsersDialog = false
                    viewingProfile = user
                },
                onDismiss = { showSearchUsersDialog = false }
            )
        }

        if (showAddStoryDialog && pendingStoryUri != null) {
            AlertDialog(
                onDismissRequest = {
                    showAddStoryDialog = false
                    pendingStoryUri = null
                },
                title = { Text("馃摳 New 24h Story") },
                text = {
                    OutlinedTextField(
                        value = storyCaptionInput,
                        onValueChange = { storyCaptionInput = it.take(180) },
                        label = { Text("Caption (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val uri = pendingStoryUri ?: return@Button
                            publishPhotoStoryToFirestore(
                                db = db,
                                context = context,
                                imageUri = uri,
                                caption = storyCaptionInput,
                                ownerUid = currentUserId,
                                ownerName = currentUserName,
                                ownerUsername = currentUserUsername,
                                ownerAvatarBase64 = currentUserAvatarBase64
                            ) { _, _ -> }
                            showAddStoryDialog = false
                            pendingStoryUri = null
                        }
                    ) { Text("Post") }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showAddStoryDialog = false
                            pendingStoryUri = null
                        }
                    ) { Text("Cancel") }
                }
            )
        }

        viewingStory?.let { story ->
            StoryViewerDialog(
                story = story,
                isMine = story.ownerUid == currentUserId,
                onEditStory = { viewingStory = null },
                onDeleteStory = { id ->
                    deleteExpiredOrOwnStoryInFirestore(db, id)
                    viewingStory = null
                },
                onDismiss = { viewingStory = null }
            )
        }

        activeCall?.let { call ->
            ActiveCallOverlayDialog(
                call = call,
                currentUserId = currentUserId,
                peerAvatarBase64 = "",
                onAcceptCall = { updateCallStatusInFirestore(db, call.roomId, "accepted") },
                onRejectOrEndCall = {
                    updateCallStatusInFirestore(db, call.roomId, "ended")
                    activeCall = null
                }
            )
        }

        fullscreenPhoto?.let { (b64, sender) ->
            ChatPhotoFullscreenDialog(
                photoBase64 = b64,
                senderName = sender,
                onDismiss = { fullscreenPhoto = null }
            )
        }

        viewingProfile?.let { prof ->
            val isBl = isUserInBlockedSet(prof.uid, blockedUsers.value) ||
                isUserInBlockedSet(prof.username, blockedUsers.value)
            TelegramUserProfileDialog(
                profile = prof,
                isBlocked = isBl,
                onToggleBlock = {
                    val key = prof.username.ifBlank { prof.uid }
                    val updated = blockedUsers.value.toMutableSet()
                    if (isBl) updated.remove(key) else updated.add(key)
                    blockedUsers.value = updated
                    if (currentUserId.isNotBlank() && currentUserId != "user_local") {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("blockedUsers" to updated.toList()), SetOptions.merge())
                    }
                },
                onSendMessageClick = {
                    if (prof.uid.isNotBlank() && prof.uid != currentUserId) {
                        val sorted = listOf(currentUserId, prof.uid).sorted()
                        val dmId = "dm_${sorted[0]}_${sorted[1]}"
                        if (!roomIds.contains(dmId)) roomIds.add(dmId)
                        activeRoomId = dmId
                    }
                },
                onEditClick = { showEditProfileDialog = true },
                onDismiss = { viewingProfile = null }
            )
        }

        if (showEditProfileDialog) {
            EditTelegramProfileDialog(
                initialProfile = TelegramProfileInfo(
                    uid = currentUserId,
                    displayName = currentUserName,
                    username = currentUserUsername,
                    phoneNumber = "",
                    bio = "",
                    avatarBase64 = currentUserAvatarBase64,
                    avatarColorHex = currentUserAvatarColor,
                    isCurrentUser = true
                ),
                currentUid = currentUserId,
                onSave = { name, uname, phone, bio, color, avatarB64 ->
                    saveUserProfileToFirestore(
                        db = db,
                        uid = currentUserId,
                        displayName = name,
                        username = uname,
                        phoneNumber = phone,
                        bio = bio,
                        avatarColorHex = color,
                        avatarBase64 = avatarB64,
                        previousUsername = currentUserUsername
                    ) { _, _ -> }
                    showEditProfileDialog = false
                },
                onDismiss = { showEditProfileDialog = false }
            )
        }

        if (showBlockedDialog) {
            BlockedUsersSheetDialog(
                blockedUsers = blockedUsers.value.toList(),
                onUnblockUser = { entry ->
                    val updated = blockedUsers.value.toMutableSet().apply { remove(entry) }
                    blockedUsers.value = updated
                    if (currentUserId.isNotBlank() && currentUserId != "user_local") {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("blockedUsers" to updated.toList()), SetOptions.merge())
                    }
                },
                onDismiss = { showBlockedDialog = false }
            )
        }

        infoRoomId?.let { rId ->
            val meta = roomMetaMap.value[rId] ?: RoomSummaryMeta()
            RoomGroupInfoDialog(
                roomId = rId,
                meta = meta,
                currentUid = currentUserId,
                onSaveRoomInfo = { newTitle, newDesc, newRules ->
                    db.collection("rooms").document(rId).set(
                        mapOf(
                            "title" to newTitle,
                            "description" to newDesc,
                            "rulesText" to newRules,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                },
                onLeaveOrDeleteRoom = {
                    roomIds.remove(rId)
                    if (currentUserId.isNotBlank() && currentUserId != "user_local") {
                        db.collection("users").document(currentUserId)
                            .set(mapOf("joinedRooms" to FieldValue.arrayRemove(rId)), SetOptions.merge())
                    }
                    infoRoomId = null
                    if (activeRoomId == rId) activeRoomId = null
                },
                onDismiss = { infoRoomId = null }
            )
        }
    }
}
