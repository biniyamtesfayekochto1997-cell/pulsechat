package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

private const val PREFS_NAME = "pulsechat_prefs"
private const val KEY_PREVIEW_UID = "preview_uid"
private const val KEY_PREVIEW_NAME = "preview_name"
private const val KEY_PREVIEW_PHONE = "preview_phone"
private const val KEY_LOW_DATA = "low_data_mode"
private const val KEY_DARK_THEME = "dark_theme"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContext = applicationContext
        val auth = FirebaseAuth.getInstance()
        val repository: ChatRepository = FirestoreChatRepository()

        setContent {
            val prefs = remember { appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
            var darkTheme by remember { mutableStateOf(prefs.getBoolean(KEY_DARK_THEME, false)) }
            var lowDataMode by remember { mutableStateOf(prefs.getBoolean(KEY_LOW_DATA, false)) }

            MaterialTheme(colorScheme = MaterialTheme.colorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PulseChatRootApp(
                        appContext = appContext,
                        auth = auth,
                        repository = repository,
                        darkTheme = darkTheme,
                        lowDataMode = lowDataMode,
                        onToggleDarkTheme = { enabled ->
                            darkTheme = enabled
                            prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
                        },
                        onToggleLowDataMode = { enabled ->
                            lowDataMode = enabled
                            prefs.edit().putBoolean(KEY_LOW_DATA, enabled).apply()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PulseChatRootApp(
    appContext: Context,
    auth: FirebaseAuth,
    repository: ChatRepository,
    darkTheme: Boolean,
    lowDataMode: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleLowDataMode: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val prefs = remember { appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    var currentUserId by remember {
        mutableStateOf(
            auth.currentUser?.uid
                ?: prefs.getString(KEY_PREVIEW_UID, "").orEmpty()
        )
    }
    var currentUserName by remember {
        mutableStateOf(
            auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: prefs.getString(KEY_PREVIEW_NAME, "Pulse User") ?: "Pulse User"
        )
    }
    var currentUserPhone by remember {
        mutableStateOf(
            auth.currentUser?.phoneNumber.orEmpty().ifBlank {
                prefs.getString(KEY_PREVIEW_PHONE, "").orEmpty()
            }
        )
    }
    var activeRoomId by remember { mutableStateOf<String?>(null) }
    var activeScreen by remember { mutableStateOf("home") }
    var searchQuery by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val profile by remember(currentUserId) {
        repository.observeUserProfile(currentUserId)
    }.collectAsState(initial = null)

    val rooms by remember(currentUserId) {
        repository.observeRooms(currentUserId)
    }.collectAsState(initial = emptyList())

    LaunchedEffect(currentUserId) {
        if (currentUserId.isNotBlank()) {
            repository.syncCurrentUserProfile(
                uid = currentUserId,
                displayName = currentUserName,
                photoUrl = auth.currentUser?.photoUrl?.toString(),
                phoneNumber = currentUserPhone
            )
            repository.ensureDefaultRoom(
                uid = currentUserId,
                senderName = currentUserName,
                defaultRoomName = appContext.getString(R.string.app_name),
                welcomeMessage = appContext.getString(R.string.empty_feed_subtitle)
            )
            if (activeRoomId == null) {
                val firstRoom = rooms.firstOrNull()
                if (firstRoom != null) {
                    activeRoomId = firstRoom.id
                }
            }
        }
    }

    LaunchedEffect(rooms) {
        if (activeRoomId == null && rooms.isNotEmpty()) {
            activeRoomId = rooms.first().id
        }
    }

    if (currentUserId.isBlank()) {
        QuickSignInScreen(
            onSignIn = { nameInput, phoneInput ->
                val cleanName = nameInput.trim().ifBlank { "Pulse User" }
                val cleanPhone = phoneInput.trim()
                val guestUid = auth.currentUser?.uid
                    ?: prefs.getString(KEY_PREVIEW_UID, null)
                    ?: "user_${cleanPhone.filter { it.isDigit() }.takeLast(8).ifBlank { "guest01" }}"

                prefs.edit()
                    .putString(KEY_PREVIEW_UID, guestUid)
                    .putString(KEY_PREVIEW_NAME, cleanName)
                    .putString(KEY_PREVIEW_PHONE, cleanPhone)
                    .apply()

                currentUserId = guestUid
                currentUserName = cleanName
                currentUserPhone = cleanPhone

                scope.launch {
                    repository.syncCurrentUserProfile(
                        uid = guestUid,
                        displayName = cleanName,
                        photoUrl = auth.currentUser?.photoUrl?.toString(),
                        phoneNumber = cleanPhone
                    )
                    repository.ensureDefaultRoom(
                        uid = guestUid,
                        senderName = cleanName,
                        defaultRoomName = appContext.getString(R.string.app_name),
                        welcomeMessage = appContext.getString(R.string.empty_feed_subtitle)
                    )
                }
            }
        )
        return
    }

    when (activeScreen) {
        "settings" -> {
            SettingsFallbackScreen(
                darkTheme = darkTheme,
                lowDataMode = lowDataMode,
                onToggleDarkTheme = onToggleDarkTheme,
                onToggleLowDataMode = onToggleLowDataMode,
                onOpenAppSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", appContext.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                },
                onSignOut = {
                    auth.signOut()
                    prefs.edit()
                        .remove(KEY_PREVIEW_UID)
                        .remove(KEY_PREVIEW_NAME)
                        .remove(KEY_PREVIEW_PHONE)
                        .apply()
                    currentUserId = ""
                    activeRoomId = null
                    activeScreen = "home"
                },
                onBack = { activeScreen = "home" }
            )
        }

        "profile" -> {
            ProfileFallbackScreen(
                displayName = profile?.displayName ?: currentUserName,
                username = profile?.username.orEmpty(),
                statusBio = profile?.statusBio.orEmpty(),
                phoneNumber = profile?.phoneNumber ?: currentUserPhone,
                coins = profile?.coins ?: 0L,
                onClaimCoins = {
                    scope.launch {
                        repository.claimBonusCoins(currentUserId, 100L)
                        statusNotice = "+100 coins"
                    }
                },
                onSave = { name, username, bio, phone ->
                    scope.launch {
                        repository.updateUserProfile(
                            uid = currentUserId,
                            displayName = name,
                            username = username,
                            statusBio = bio,
                            phoneNumber = phone,
                            avatarBadge = profile?.avatarBadge.orEmpty()
                        )
                        currentUserName = name.ifBlank { currentUserName }
                        currentUserPhone = phone
                        statusNotice = appContext.getString(R.string.action_save)
                        activeScreen = "home"
                    }
                },
                onBack = { activeScreen = "home" }
            )
        }

        else -> {
            val targetRoomId = activeRoomId ?: rooms.firstOrNull()?.id.orEmpty()
            val vm: ChatRoomViewModel = viewModel(
                key = "room_${targetRoomId}_$currentUserId",
                factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                        return ChatRoomViewModel(
                            repository = repository,
                            roomId = targetRoomId,
                            currentUserId = currentUserId,
                            currentUserName = profile?.displayName ?: currentUserName
                        ) as T
                    }
                }
            )

            LaunchedEffect(targetRoomId, currentUserId) {
                if (targetRoomId.isNotBlank() && currentUserId.isNotBlank()) {
                    vm.startObserving(targetRoomId, currentUserId)
                }
            }

            Scaffold(
                topBar = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = profile?.displayName ?: currentUserName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row {
                            TextButton(onClick = { activeScreen = "profile" }) {
                                Text("Profile (${profile?.coins ?: 0L})")
                            }
                            TextButton(onClick = { activeScreen = "settings" }) {
                                Text("Settings")
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (targetRoomId.isNotBlank()) {
                        ChatRoomScreen(
                            viewModel = vm,
                            onClose = {
                                val nextRoom = rooms.firstOrNull { it.id != targetRoomId }
                                if (nextRoom != null) {
                                    activeRoomId = nextRoom.id
                                } else {
                                    scope.launch {
                                        val created = repository.createRoom(
                                            uid = currentUserId,
                                            senderName = currentUserName,
                                            roomName = appContext.getString(R.string.app_name),
                                            welcomeMessage = ""
                                        ).getOrNull()
                                        if (!created.isNullOrBlank()) {
                                            activeRoomId = created
                                        }
                                    }
                                }
                            }
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = appContext.getString(R.string.empty_feed_title))
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text(appContext.getString(R.string.dialog_room_name_label)) },
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = {
                                scope.launch {
                                    val room = repository.createRoom(
                                        uid = currentUserId,
                                        senderName = currentUserName,
                                        roomName = searchQuery.ifBlank { "General" },
                                        welcomeMessage = appContext.getString(R.string.empty_feed_subtitle)
                                    ).getOrNull()
                                    if (!room.isNullOrBlank()) {
                                        activeRoomId = room
                                    }
                                }
                            }) {
                                Text(appContext.getString(R.string.action_save))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSignInScreen(
    onSignIn: (name: String, phone: String) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = context.getString(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Display name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(context.getString(R.string.dialog_recipient_label)) },
            placeholder = { Text(context.getString(R.string.dialog_recipient_placeholder)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { onSignIn(name, phone) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(context.getString(R.string.action_send))
        }
    }
}

@Composable
private fun ProfileFallbackScreen(
    displayName: String,
    username: String,
    statusBio: String,
    phoneNumber: String,
    coins: Long,
    onClaimCoins: () -> Unit,
    onSave: (name: String, username: String, bio: String, phone: String) -> Unit,
    onBack: () -> Unit
) {
    var nameState by remember(displayName) { mutableStateOf(displayName) }
    var usernameState by remember(username) { mutableStateOf(username) }
    var bioState by remember(statusBio) { mutableStateOf(statusBio) }
    var phoneState by remember(phoneNumber) { mutableStateOf(phoneNumber) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Profile • Coins: $coins", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = nameState,
            onValueChange = { nameState = it },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = usernameState,
            onValueChange = { usernameState = it },
            label = { Text("Username") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = phoneState,
            onValueChange = { phoneState = it },
            label = { Text("Phone") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = bioState,
            onValueChange = { bioState = it },
            label = { Text("Bio") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = onClaimCoins, modifier = Modifier.fillMaxWidth()) {
            Text("Claim +100 Coins")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                Text("Back")
            }
            Button(
                onClick = { onSave(nameState, usernameState, bioState, phoneState) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun SettingsFallbackScreen(
    darkTheme: Boolean,
    lowDataMode: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleLowDataMode: (Boolean) -> Unit,
    onOpenAppSettings: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dark Theme: ${if (darkTheme) "ON" else "OFF"}")
                Button(onClick = { onToggleDarkTheme(!darkTheme) }) {
                    Text("Toggle")
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Low Data Mode: ${if (lowDataMode) "ON" else "OFF"}")
                Button(onClick = { onToggleLowDataMode(!lowDataMode) }) {
                    Text("Toggle")
                }
            }
        }
        OutlinedButton(onClick = onOpenAppSettings, modifier = Modifier.fillMaxWidth()) {
            Text("App Settings")
        }
        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
            Text("Sign Out")
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Back")
        }
    }
}
