package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private val PulseChatDarkColors = darkColorScheme(
    primary = Color(0xFF22C55E),
    onPrimary = Color(0xFF052E16),
    background = Color(0xFF071015),
    onBackground = Color(0xFFE5EEF5),
    surface = Color(0xFF0E1A21),
    onSurface = Color(0xFFE5EEF5),
    surfaceVariant = Color(0xFF16252F),
    onSurfaceVariant = Color(0xFF9FB2C0),
    outline = Color(0xFF2A3E4C)
)

private data class TelegramProfileInfo(
    val displayName: String,
    val username: String,
    val phoneNumber: String,
    val bio: String,
    val coins: Int? = null,
    val isCurrentUser: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = PulseChatDarkColors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PulseChatMainHost()
                }
            }
        }
    }
}

private fun sendPulseMessage(
    db: FirebaseFirestore,
    roomId: String,
    senderId: String,
    senderName: String,
    text: String
) {
    if (roomId.isBlank() || text.isBlank()) return
    val payload = hashMapOf(
        "senderId" to senderId,
        "senderName" to senderName,
        "text" to text,
        "createdAt" to FieldValue.serverTimestamp()
    )
    db.collection("rooms")
        .document(roomId)
        .collection("messages")
        .add(payload)
}

private fun saveUniqueUsername(
    db: FirebaseFirestore,
    uid: String,
    rawUsername: String,
    displayName: String,
    bio: String,
    onResult: (Boolean, String) -> Unit
) {
    val cleanUsername = rawUsername.trim()
        .removePrefix("@")
        .lowercase()
        .replace(Regex("[^a-z0-9_]"), "")

    if (cleanUsername.length < 3) {
        onResult(false, "Username must be at least 3 characters")
        return
    }

    val usernameRef = db.collection("usernames").document(cleanUsername)
    val userRef = db.collection("users").document(uid)

    db.runTransaction { tx ->
        val existing = tx.get(usernameRef)
        val ownerUid = existing.getString("uid")
        if (existing.exists() && ownerUid != null && ownerUid != uid) {
            throw IllegalStateException("Username @$cleanUsername is already taken")
        }

        tx.set(
            usernameRef,
            mapOf(
                "uid" to uid,
                "username" to "@$cleanUsername"
            )
        )
        tx.set(
            userRef,
            mapOf(
                "displayName" to displayName,
                "username" to "@$cleanUsername",
                "bio" to bio
            ),
            SetOptions.merge()
        )
    }.addOnSuccessListener {
        onResult(true, "Saved @$cleanUsername")
    }.addOnFailureListener { e ->
        onResult(false, e.message ?: "Failed to save username")
    }
}

private fun createUniqueRoom(
    db: FirebaseFirestore,
    uid: String,
    senderName: String,
    rawRoomName: String,
    welcomeMessage: String,
    onResult: (Boolean, String, String) -> Unit
) {
    val cleanRoomId = rawRoomName.trim()
        .lowercase()
        .replace(Regex("[^a-z0-9_]+"), "_")
        .trim('_')

    if (cleanRoomId.length < 3) {
        onResult(false, "", "Room name must be at least 3 characters")
        return
    }

    val registryRef = db.collection("room_names").document(cleanRoomId)
    val roomRef = db.collection("rooms").document(cleanRoomId)

    db.runTransaction { tx ->
        val existing = tx.get(registryRef)
        val ownerUid = existing.getString("uid")
        if (existing.exists() && ownerUid != null && ownerUid.isNotBlank() && ownerUid != uid) {
            throw IllegalStateException("Room name '$cleanRoomId' is already taken")
        }

        tx.set(
            registryRef,
            mapOf(
                "roomId" to cleanRoomId,
                "uid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        tx.set(
            roomRef,
            mapOf(
                "roomId" to cleanRoomId,
                "name" to rawRoomName.trim(),
                "ownerUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
    }.addOnSuccessListener {
        if (welcomeMessage.isNotBlank()) {
            sendPulseMessage(
                db = db,
                roomId = cleanRoomId,
                senderId = uid,
                senderName = senderName,
                text = welcomeMessage
            )
        }
        onResult(true, cleanRoomId, "Created room '$cleanRoomId'")
    }.addOnFailureListener { e ->
        onResult(false, "", e.message ?: "Failed to create room")
    }
}

private fun openPrivateRoomSafely(
    db: FirebaseFirestore,
    roomId: String,
    currentUid: String,
    partnerUid: String,
    onAllowed: (String) -> Unit,
    onDenied: (String) -> Unit
) {
    val cleanRoomId = roomId.trim()
    if (cleanRoomId.isBlank()) {
        onDenied("Invalid room ID")
        return
    }

    val roomRef = db.collection("rooms").document(cleanRoomId)
    val allowedMembers = listOf(currentUid, partnerUid)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()

    roomRef.get()
        .addOnSuccessListener { doc ->
            if (!doc.exists()) {
                roomRef.set(
                    mapOf(
                        "roomId" to cleanRoomId,
                        "isPrivate" to true,
                        "members" to allowedMembers,
                        "createdAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).addOnSuccessListener {
                    onAllowed(cleanRoomId)
                }.addOnFailureListener { e ->
                    onDenied(e.message ?: "Failed to create private room")
                }
            } else {
                val isPrivate = doc.getBoolean("isPrivate") ?: false
                @Suppress("UNCHECKED_CAST")
                val members = (doc.get("members") as? List<String>).orEmpty()
                if (isPrivate && members.isNotEmpty() && !members.contains(currentUid)) {
                    onDenied("This is a private room. Access denied.")
                } else {
                    if (isPrivate && partnerUid.isNotBlank() && !members.contains(partnerUid)) {
                        roomRef.update("members", FieldValue.arrayUnion(currentUid, partnerUid))
                    }
                    onAllowed(cleanRoomId)
                }
            }
        }
        .addOnFailureListener { e ->
            onDenied(e.message ?: "Unable to verify room access")
        }
}

@Composable
private fun TelegramProfileRow(
    label: String,
    value: String,
    subtitle: String? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle?.let { "$label • $it" } ?: label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TelegramStyleProfileScreen(
    profile: TelegramProfileInfo,
    editableDisplayName: String,
    editableUsername: String,
    editableBio: String,
    statusMessage: String?,
    onDisplayNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onSaveSelfProfile: () -> Unit,
    onStartChatWithUser: (String) -> Unit
) {
    val avatarLetter = profile.displayName
        .trim()
        .removePrefix("@")
        .firstOrNull()
        ?.uppercaseChar()
        ?.toString()
        ?: "P"

    val normalizedUsername = if (profile.username.startsWith("@")) {
        profile.username
    } else {
        "@${profile.username.ifBlank { "pulse_user" }}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(top = 20.dp, bottom = 20.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = avatarLetter,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = profile.displayName.ifBlank { "PulseChat" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (profile.isCurrentUser) "online" else "PulseChat member",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (profile.phoneNumber.isNotBlank()) {
                    TelegramProfileRow(
                        label = "Phone",
                        value = profile.phoneNumber,
                        subtitle = "Mobile"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                }
                TelegramProfileRow(
                    label = "Username",
                    value = normalizedUsername
                )
                if (profile.bio.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    TelegramProfileRow(
                        label = "Bio",
                        value = profile.bio
                    )
                }
                if (profile.coins != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    TelegramProfileRow(
                        label = "Wallet Balance",
                        value = "${profile.coins} Coins"
                    )
                }
            }
        }

        if (profile.isCurrentUser) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Edit Profile",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = editableDisplayName,
                        onValueChange = onDisplayNameChange,
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editableUsername,
                        onValueChange = onUsernameChange,
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editableBio,
                        onValueChange = onBioChange,
                        label = { Text("Bio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (statusMessage.startsWith("Saved")) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                    Button(
                        onClick = onSaveSelfProfile,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Profile")
                    }
                }
            }
        } else {
            Button(
                onClick = { onStartChatWithUser(profile.username.removePrefix("@")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Text("Send Message")
            }
        }
    }
}

@Composable
private fun PulseChatMainHost() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("pulsechat_prefs", Context.MODE_PRIVATE)
    }
    val db = remember { FirebaseFirestore.getInstance() }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val repository = remember {
        object : ChatRepository {
            override fun observeUserProfile(uid: String): Flow<UserProfile?> = flowOf(null)
            override fun observeContacts(uid: String): Flow<List<SavedContact>> = flowOf(emptyList())
            override fun observeRooms(uid: String): Flow<List<ChatRoom>> = flowOf(emptyList())
            override fun observeRoom(roomId: String): Flow<ChatRoom?> = flowOf(null)
            override fun observeMessages(roomId: String, uid: String): Flow<List<RoomMessage>> =
                flowOf(emptyList())

            override suspend fun syncCurrentUserProfile(
                uid: String,
                displayName: String,
                photoUrl: String?,
                phoneNumber: String?
            ): Result<Unit> = Result.success(Unit)

            override suspend fun updateUserProfile(
                uid: String,
                displayName: String,
                username: String,
                statusBio: String,
                phoneNumber: String,
                avatarBase64: String
            ): Result<Unit> = Result.success(Unit)

            override suspend fun updateUsername(uid: String, newUsername: String): Result<String> =
                Result.success(newUsername)

            override suspend fun claimBonusCoins(uid: String, amount: Long): Result<Unit> =
                Result.success(Unit)

            override suspend fun resolveRecipient(query: String): Result<DirectoryEntry?> =
                Result.success(null)

            override suspend fun saveContact(
                uid: String,
                contactId: String?,
                name: String,
                phoneNumber: String,
                username: String
            ): Result<Unit> = Result.success(Unit)

            override suspend fun deleteContact(uid: String, contactId: String): Result<Unit> =
                Result.success(Unit)

            override suspend fun ensureDefaultRoom(
                uid: String,
                senderName: String,
                defaultRoomName: String,
                welcomeMessage: String
            ): Result<Unit> = Result.success(Unit)

            override suspend fun openOrCreateDirectRoom(
                uid: String,
                senderName: String,
                recipientUid: String,
                recipientName: String
            ): Result<String> {
                val baseId = recipientUid.trim().ifBlank {
                    recipientName.trim().ifBlank { "direct_user" }
                }.lowercase()
                    .replace(Regex("[^a-z0-9_]+"), "_")
                    .trim('_')
                    .ifBlank { "direct_user" }
                return Result.success("dm_$baseId")
            }

            override suspend fun addMemberToRoom(
                uid: String,
                roomId: String,
                phoneOrUsername: String
            ): Result<String> = Result.success(phoneOrUsername.trim())

            override suspend fun joinRoomByCode(uid: String, rawCode: String): Result<String> {
                val cleanCode = rawCode.trim().lowercase()
                    .replace(Regex("[^a-z0-9_]+"), "_")
                    .trim('_')
                    .ifBlank { "room_general" }
                return Result.success(cleanCode)
            }

            override suspend fun renameRoom(uid: String, roomId: String, newName: String): Result<Unit> =
                Result.success(Unit)

            override suspend fun leaveRoom(uid: String, roomId: String): Result<Unit> =
                Result.success(Unit)

            override suspend fun sendMessage(
                roomId: String,
                uid: String,
                senderName: String,
                text: String,
                memberUids: List<String>
            ): Result<Unit> = Result.success(Unit)

            override suspend fun sendGift(
                roomId: String,
                uid: String,
                senderName: String,
                gift: PulseGift,
                memberUids: List<String>,
                currentCoins: Long
            ): Result<Unit> = Result.success(Unit)

            override suspend fun deleteMessage(roomId: String, messageId: String): Result<Unit> =
                Result.success(Unit)

            override suspend fun toggleReaction(
                roomId: String,
                messageId: String,
                uid: String,
                emoji: String,
                currentReactions: Map<String, List<String>>
            ): Result<Unit> = Result.success(Unit)

            override suspend fun createRoom(
                uid: String,
                senderName: String,
                roomName: String,
                welcomeMessage: String
            ): Result<String> {
                val generatedId = roomName.trim().ifBlank { "room_general" }
                    .lowercase()
                    .replace(Regex("[^a-z0-9_]+"), "_")
                    .trim('_')
                    .ifBlank { "room_general" }
                return Result.success(generatedId)
            }
        }
    }

    var displayName by remember {
        mutableStateOf(prefs.getString("display_name", "PulseChat") ?: "PulseChat")
    }
    var username by remember {
        mutableStateOf(prefs.getString("username", "@pulse_user") ?: "@pulse_user")
    }
    var bio by remember {
        mutableStateOf(prefs.getString("bio", "Building PulseChat") ?: "Building PulseChat")
    }
    var profileStatusMessage by remember { mutableStateOf<String?>(null) }
    var roomStatusMessage by remember { mutableStateOf<String?>(null) }
    var dmStatusMessage by remember { mutableStateOf<String?>(null) }
    var userCoins by remember { mutableIntStateOf(100) }
    var activeScreen by remember { mutableStateOf("rooms") }
    var inspectedPeerProfile by remember { mutableStateOf<TelegramProfileInfo?>(null) }
    var targetRoomId by remember { mutableStateOf("") }
    var activeRoomId by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var recipientQuery by remember { mutableStateOf("") }
    var composerText by remember { mutableStateOf("") }
    var actionError by remember { mutableStateOf<String?>(null) }
    var isLowDataMode by remember { mutableStateOf(false) }
    var isDarkTheme by remember { mutableStateOf(true) }

    var isSignedIn by remember {
        mutableStateOf(prefs.getBoolean("signed_in", false))
    }
    var phoneNumber by remember {
        mutableStateOf(prefs.getString("phone_number", "90961446") ?: "90961446")
    }
    val currentUserId = remember(phoneNumber) {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isNotBlank()) "251$cleanPhone" else "user_local"
    }
    var codeSent by remember { mutableStateOf(false) }
    var verificationCode by remember { mutableStateOf("123456") }
    var authError by remember { mutableStateOf<String?>(null) }

    val rooms = remember {
        mutableStateListOf<String>().apply {
            val saved = prefs.getString("saved_rooms", "") ?: ""
            if (saved.isNotBlank()) {
                saved.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { if (!contains(it)) add(it) }
            }
        }
    }

    fun persistRoomsList() {
        prefs.edit().putString("saved_rooms", rooms.joinToString(",")).apply()
    }

    fun launchPrivateChat(rawTarget: String) {
        val cleanTarget = rawTarget.trim().ifBlank { "friend_1" }
        val normalizedTargetId = cleanTarget.removePrefix("@")
            .lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .ifBlank { "friend_1" }
        val candidateRoomId = "dm_$normalizedTargetId"
        openPrivateRoomSafely(
            db = db,
            roomId = candidateRoomId,
            currentUid = currentUserId,
            partnerUid = normalizedTargetId,
            onAllowed = { allowedRoomId ->
                dmStatusMessage = null
                if (!rooms.contains(allowedRoomId)) {
                    rooms.add(allowedRoomId)
                    persistRoomsList()
                }
                inspectedPeerProfile = null
                activeRoomId = allowedRoomId
                targetRoomId = allowedRoomId
            },
            onDenied = { deniedReason ->
                dmStatusMessage = deniedReason
            }
        )
    }

    val messagesByRoom = remember { mutableStateMapOf<String, MutableList<RoomMessage>>() }
    val currentRoomKey = activeRoomId.ifBlank { targetRoomId }

    DisposableEffect(currentRoomKey) {
        if (currentRoomKey.isBlank()) {
            onDispose {}
        } else {
            val list = messagesByRoom.getOrPut(currentRoomKey) { mutableStateListOf() }
            val registration = db.collection("rooms")
                .document(currentRoomKey)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val synced = snapshot.documents.mapNotNull { doc ->
                        val text = doc.getString("text") ?: return@mapNotNull null
                        val senderId = doc.getString("senderId") ?: ""
                        val senderName = doc.getString("senderName") ?: "PulseChat"
                        RoomMessage(
                            id = doc.id,
                            senderId = senderId,
                            senderName = senderName,
                            text = text
                        )
                    }
                    list.clear()
                    list.addAll(synced)
                }
            onDispose {
                registration.remove()
            }
        }
    }

    val currentRoomMessages = messagesByRoom[currentRoomKey].orEmpty()

    if (!isSignedIn) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PulseChat Sign In",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (!codeSent) {
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = {
                            phoneNumber = it
                            authError = null
                        },
                        label = { Text("Phone number (+251)") },
                        prefix = { Text("+251 ") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (phoneNumber.trim().isNotEmpty()) {
                                codeSent = true
                                authError = null
                            } else {
                                authError = "Enter your phone number"
                            }
                        }
                    ) {
                        Text("Send Verification Code")
                    }
                } else {
                    Text(text = "Sent to +251${phoneNumber.trim()} (test code: 123456)")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = verificationCode,
                        onValueChange = {
                            verificationCode = it
                            authError = null
                        },
                        label = { Text("6-digit code") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                codeSent = false
                                authError = null
                            }
                        ) {
                            Text("Change number")
                        }
                        Button(
                            onClick = {
                                if (verificationCode.trim() == "123456") {
                                    prefs.edit()
                                        .putBoolean("signed_in", true)
                                        .putString("phone_number", phoneNumber.trim())
                                        .apply()
                                    isSignedIn = true
                                    authError = null
                                } else {
                                    authError = "Enter 123456 to continue"
                                }
                            }
                        ) {
                            Text("Verify & Continue")
                        }
                    }
                }

                if (authError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = authError.orEmpty(),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "+251${phoneNumber.trim()}",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$displayName • $username",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Firestore Sync • Coins: $userCoins",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                HorizontalDivider()
                NavigationDrawerItem(
                    label = { Text("Channels & Rooms") },
                    selected = activeScreen == "rooms" && targetRoomId.isBlank(),
                    onClick = {
                        targetRoomId = ""
                        inspectedPeerProfile = null
                        roomStatusMessage = null
                        dmStatusMessage = null
                        activeScreen = "rooms"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Profile") },
                    selected = activeScreen == "profile" && inspectedPeerProfile == null,
                    onClick = {
                        targetRoomId = ""
                        inspectedPeerProfile = null
                        profileStatusMessage = null
                        activeScreen = "profile"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Contacts") },
                    selected = activeScreen == "contacts",
                    onClick = {
                        targetRoomId = ""
                        inspectedPeerProfile = null
                        dmStatusMessage = null
                        activeScreen = "contacts"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Settings") },
                    selected = activeScreen == "settings",
                    onClick = {
                        targetRoomId = ""
                        inspectedPeerProfile = null
                        activeScreen = "settings"
                        scope.launch { drawerState.close() }
                    }
                )
                Spacer(modifier = Modifier.weight(1f))
                HorizontalDivider()
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = "Sign Out",
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        prefs.edit().putBoolean("signed_in", false).apply()
                        targetRoomId = ""
                        inspectedPeerProfile = null
                        isSignedIn = false
                        codeSent = false
                    }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { scope.launch { drawerState.open() } }
                        ) {
                            Text("Menu")
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (activeScreen == "profile") "User Info" else displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    TextButton(
                        onClick = {
                            inspectedPeerProfile = null
                            profileStatusMessage = null
                            activeScreen = "profile"
                        }
                    ) {
                        Text("Profile ($userCoins)")
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when {
                    targetRoomId.isNotBlank() -> {
                        ChatRoomScreen(
                            currentUserId = currentUserId,
                            currentUserName = displayName,
                            userCoins = userCoins,
                            roomState = activeRoomId.ifBlank { targetRoomId },
                            messagesState = currentRoomMessages,
                            networkState = null,
                            isLowDataMode = isLowDataMode,
                            isDarkTheme = isDarkTheme,
                            composerText = composerText,
                            actionError = actionError,
                            onBackClick = {
                                targetRoomId = ""
                            },
                            onComposerTextChanged = { updated ->
                                composerText = updated
                            },
                            onSendMessage = { text ->
                                val cleanText = text.trim()
                                if (cleanText.isNotEmpty() && currentRoomKey.isNotBlank()) {
                                    sendPulseMessage(
                                        db = db,
                                        roomId = currentRoomKey,
                                        senderId = currentUserId,
                                        senderName = displayName,
                                        text = cleanText
                                    )
                                    composerText = ""
                                }
                            },
                            onSendGift = { _, cost, _ ->
                                if (userCoins >= cost) {
                                    userCoins -= cost
                                } else {
                                    actionError = "Not enough coins"
                                }
                            },
                            onDeleteMessage = { messageId ->
                                if (currentRoomKey.isNotBlank() && messageId.isNotBlank()) {
                                    db.collection("rooms")
                                        .document(currentRoomKey)
                                        .collection("messages")
                                        .document(messageId)
                                        .delete()
                                }
                            },
                            onRenameRoom = { newName ->
                                if (newName.isNotBlank()) {
                                    activeRoomId = newName
                                }
                            },
                            onAddMember = { _ -> },
                            onClaimBonusCoins = {
                                userCoins += 25
                            },
                            onToggleReaction = { _, _ -> },
                            onLeaveRoom = {
                                val nextRoom = rooms.firstOrNull { it != targetRoomId }
                                if (nextRoom != null) {
                                    activeRoomId = nextRoom
                                    targetRoomId = nextRoom
                                } else {
                                    targetRoomId = ""
                                }
                            },
                            onToggleLowDataMode = { enabled ->
                                isLowDataMode = enabled
                            },
                            onToggleDarkTheme = { enabled ->
                                isDarkTheme = enabled
                            },
                            onClearError = {
                                actionError = null
                            },
                            onSignOut = {
                                prefs.edit().putBoolean("signed_in", false).apply()
                                targetRoomId = ""
                                inspectedPeerProfile = null
                                isSignedIn = false
                                codeSent = false
                            }
                        )
                    }

                    activeScreen == "profile" -> {
                        val activeProfile = inspectedPeerProfile ?: TelegramProfileInfo(
                            displayName = displayName,
                            username = username,
                            phoneNumber = "+251${phoneNumber.trim()}",
                            bio = bio,
                            coins = userCoins,
                            isCurrentUser = true
                        )
                        TelegramStyleProfileScreen(
                            profile = activeProfile,
                            editableDisplayName = displayName,
                            editableUsername = username,
                            editableBio = bio,
                            statusMessage = profileStatusMessage,
                            onDisplayNameChange = { displayName = it },
                            onUsernameChange = {
                                username = it
                                profileStatusMessage = null
                            },
                            onBioChange = { bio = it },
                            onSaveSelfProfile = {
                                val cleanName = displayName.trim().ifBlank { "PulseChat" }
                                val cleanBio = bio.trim().ifBlank { "Building PulseChat" }
                                saveUniqueUsername(
                                    db = db,
                                    uid = currentUserId,
                                    rawUsername = username,
                                    displayName = cleanName,
                                    bio = cleanBio
                                ) { ok, msg ->
                                    if (ok) {
                                        val rawUser = username.trim()
                                            .removePrefix("@")
                                            .lowercase()
                                            .replace(Regex("[^a-z0-9_]"), "")
                                        val cleanUser = "@$rawUser"
                                        displayName = cleanName
                                        username = cleanUser
                                        bio = cleanBio
                                        profileStatusMessage = msg
                                        prefs.edit()
                                            .putString("display_name", cleanName)
                                            .putString("username", cleanUser)
                                            .putString("bio", cleanBio)
                                            .apply()
                                        activeScreen = "rooms"
                                    } else {
                                        profileStatusMessage = msg
                                    }
                                }
                            },
                            onStartChatWithUser = { peerId ->
                                launchPrivateChat(peerId)
                            }
                        )
                    }

                    activeScreen == "contacts" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Contacts",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            OutlinedTextField(
                                value = recipientQuery,
                                onValueChange = {
                                    recipientQuery = it
                                    dmStatusMessage = null
                                },
                                label = { Text("Friend username or ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { launchPrivateChat(recipientQuery) }
                                ) {
                                    Text("Start Private Chat")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cleanTarget = recipientQuery.trim().ifBlank { "friend_1" }
                                        inspectedPeerProfile = TelegramProfileInfo(
                                            displayName = cleanTarget,
                                            username = "@${cleanTarget.lowercase()}",
                                            phoneNumber = "",
                                            bio = "PulseChat Contact",
                                            coins = null,
                                            isCurrentUser = false
                                        )
                                        activeScreen = "profile"
                                    }
                                ) {
                                    Text("View Profile")
                                }
                            }
                            if (!dmStatusMessage.isNullOrBlank()) {
                                Text(
                                    text = dmStatusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    activeScreen == "settings" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Low Data Mode")
                                Switch(
                                    checked = isLowDataMode,
                                    onCheckedChange = { isLowDataMode = it }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    prefs.edit().putBoolean("signed_in", false).apply()
                                    isSignedIn = false
                                    codeSent = false
                                }
                            ) {
                                Text("Sign Out")
                            }
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (rooms.isNotEmpty()) {
                                Text(
                                    text = "Saved Rooms & Chats",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                rooms.forEach { roomItem ->
                                    OutlinedButton(
                                        onClick = {
                                            activeRoomId = roomItem
                                            targetRoomId = roomItem
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Text(roomItem)
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            } else {
                                Text(
                                    text = "No messages yet"
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it
                                    roomStatusMessage = null
                                },
                                label = { Text("Room name") },
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val roomName = searchQuery.trim().ifBlank {
                                        "PulseChat"
                                    }
                                    val welcome = "Start the conversation in this room"
                                    createUniqueRoom(
                                        db = db,
                                        uid = currentUserId,
                                        senderName = displayName,
                                        rawRoomName = roomName,
                                        welcomeMessage = welcome
                                    ) { ok, createdId, msg ->
                                        if (ok && createdId.isNotBlank()) {
                                            roomStatusMessage = null
                                            if (!rooms.contains(createdId)) {
                                                rooms.add(createdId)
                                                persistRoomsList()
                                            }
                                            activeRoomId = createdId
                                            targetRoomId = createdId
                                        } else {
                                            roomStatusMessage = msg
                                        }
                                    }
                                }
                            ) {
                                Text("Save")
                            }
                            if (!roomStatusMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = roomStatusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                            OutlinedTextField(
                                value = recipientQuery,
                                onValueChange = {
                                    recipientQuery = it
                                    dmStatusMessage = null
                                },
                                label = { Text("Friend username or ID") },
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { launchPrivateChat(recipientQuery) }
                            ) {
                                Text("Start Private Chat")
                            }
                            if (!dmStatusMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = dmStatusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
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
