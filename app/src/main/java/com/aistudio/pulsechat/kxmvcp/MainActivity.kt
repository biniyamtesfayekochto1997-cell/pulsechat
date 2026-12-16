package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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

@Composable
private fun PulseChatMainHost() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("pulsechat_prefs", Context.MODE_PRIVATE)
    }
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

    val currentUserId = remember { "user_local" }
    var displayName by remember {
        mutableStateOf(prefs.getString("display_name", "PulseChat") ?: "PulseChat")
    }
    var username by remember {
        mutableStateOf(prefs.getString("username", "@pulse_user") ?: "@pulse_user")
    }
    var userCoins by remember { mutableIntStateOf(100) }
    var activeScreen by remember { mutableStateOf("rooms") }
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
    var codeSent by remember { mutableStateOf(false) }
    var verificationCode by remember { mutableStateOf("123456") }
    var authError by remember { mutableStateOf<String?>(null) }

    val rooms = remember { mutableStateListOf<String>() }
    val messagesByRoom = remember { mutableStateMapOf<String, MutableList<RoomMessage>>() }
    val currentRoomKey = activeRoomId.ifBlank { targetRoomId }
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
                        text = "Local Preview • Coins: $userCoins",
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
                        activeScreen = "rooms"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Profile") },
                    selected = activeScreen == "profile",
                    onClick = {
                        targetRoomId = ""
                        activeScreen = "profile"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Contacts") },
                    selected = activeScreen == "contacts",
                    onClick = {
                        targetRoomId = ""
                        activeScreen = "contacts"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Settings") },
                    selected = activeScreen == "settings",
                    onClick = {
                        targetRoomId = ""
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
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    TextButton(onClick = { activeScreen = "profile" }) {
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
                                    val roomList = messagesByRoom.getOrPut(currentRoomKey) {
                                        mutableStateListOf()
                                    }
                                    roomList.add(
                                        RoomMessage(
                                            id = "msg_${roomList.size + 1}_${System.currentTimeMillis()}",
                                            senderId = currentUserId,
                                            senderName = displayName,
                                            text = cleanText
                                        )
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
                            onDeleteMessage = { _ -> },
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
                                isSignedIn = false
                                codeSent = false
                            }
                        )
                    }

                    activeScreen == "profile" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "My Profile",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Phone: +251${phoneNumber.trim()}")
                                    Text("Coins: $userCoins")
                                }
                            }
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Display name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Username") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    prefs.edit()
                                        .putString("display_name", displayName.trim().ifBlank { "PulseChat" })
                                        .putString("username", username.trim().ifBlank { "@pulse_user" })
                                        .apply()
                                    activeScreen = "rooms"
                                }
                            ) {
                                Text("Save Profile")
                            }
                        }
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
                                onValueChange = { recipientQuery = it },
                                label = { Text("Friend username or ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        val cleanTarget = recipientQuery.trim().ifBlank { "friend_1" }
                                        repository.openOrCreateDirectRoom(
                                            uid = currentUserId,
                                            senderName = displayName,
                                            recipientUid = cleanTarget,
                                            recipientName = cleanTarget
                                        ).getOrNull()?.let { dmRoomId ->
                                            if (!rooms.contains(dmRoomId)) {
                                                rooms.add(dmRoomId)
                                            }
                                            activeRoomId = dmRoomId
                                            targetRoomId = dmRoomId
                                        }
                                    }
                                }
                            ) {
                                Text("Start Private Chat")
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
                            Text(
                                text = "No messages yet"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("Room name") },
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        val roomName = searchQuery.ifBlank {
                                            "PulseChat"
                                        }
                                        val welcome = "Start the conversation in this room"
                                        repository.createRoom(
                                            uid = currentUserId,
                                            senderName = displayName,
                                            roomName = roomName,
                                            welcomeMessage = welcome
                                        ).getOrNull()?.let { createdId ->
                                            if (createdId.isNotBlank()) {
                                                if (!rooms.contains(createdId)) {
                                                    rooms.add(createdId)
                                                }
                                                activeRoomId = createdId
                                                targetRoomId = createdId
                                            }
                                        }
                                    }
                                }
                            ) {
                                Text("Save")
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                            OutlinedTextField(
                                value = recipientQuery,
                                onValueChange = { recipientQuery = it },
                                label = { Text("Friend username or ID") },
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val cleanTarget = recipientQuery.trim().ifBlank { "friend_1" }
                                        repository.openOrCreateDirectRoom(
                                            uid = currentUserId,
                                            senderName = displayName,
                                            recipientUid = cleanTarget,
                                            recipientName = cleanTarget
                                        ).getOrNull()?.let { dmRoomId ->
                                            if (!rooms.contains(dmRoomId)) {
                                                rooms.add(dmRoomId)
                                            }
                                            activeRoomId = dmRoomId
                                            targetRoomId = dmRoomId
                                        }
                                    }
                                }
                            ) {
                                Text("Start Private Chat")
                            }
                        }
                    }
                }
            }
        }
    }
}
