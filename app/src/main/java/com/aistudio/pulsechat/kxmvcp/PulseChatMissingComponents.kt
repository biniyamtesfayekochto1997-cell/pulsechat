package com.aistudio.pulsechat.kxmvcp

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private val Context.pulseChatDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pulsechat_prefs"
)

data class PreviewAuthUser(
    val uid: String = "preview_user",
    val displayName: String? = "Pulse User",
    val photoUrl: String? = null,
    val phoneNumber: String? = null
)

class DataStoreUserPreferencesRepository(
    private val context: Context
) {
    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val IS_LOW_DATA_MODE = booleanPreferencesKey("is_low_data_mode")
        val AUTO_LOCK_TIMEOUT = stringPreferencesKey("auto_lock_timeout")
        val PREVIEW_SESSION = stringPreferencesKey("preview_session")
    }

    val isDarkTheme: Flow<Boolean> = context.pulseChatDataStore.data.map { prefs ->
        prefs[Keys.IS_DARK_THEME] ?: true
    }

    val isLowDataMode: Flow<Boolean> = context.pulseChatDataStore.data.map { prefs ->
        prefs[Keys.IS_LOW_DATA_MODE] ?: false
    }

    val autoLockTimeout: Flow<AutoLockTimeout> = context.pulseChatDataStore.data.map { prefs ->
        val raw = prefs[Keys.AUTO_LOCK_TIMEOUT] ?: AutoLockTimeout.NEVER.name
        runCatching { AutoLockTimeout.valueOf(raw) }.getOrDefault(AutoLockTimeout.NEVER)
    }

    val previewSession: Flow<PreviewAuthUser?> = context.pulseChatDataStore.data.map { prefs ->
        val raw = prefs[Keys.PREVIEW_SESSION].orEmpty()
        if (raw.isBlank()) null
        else {
            val parts = raw.split("|")
            PreviewAuthUser(
                uid = parts.getOrNull(0).orEmpty().ifBlank { "preview_user" },
                displayName = parts.getOrNull(1)?.ifBlank { null },
                photoUrl = parts.getOrNull(2)?.ifBlank { null },
                phoneNumber = parts.getOrNull(3)?.ifBlank { null }
            )
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.pulseChatDataStore.edit { it[Keys.IS_DARK_THEME] = enabled }
    }

    suspend fun setLowDataMode(enabled: Boolean) {
        context.pulseChatDataStore.edit { it[Keys.IS_LOW_DATA_MODE] = enabled }
    }

    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        context.pulseChatDataStore.edit { it[Keys.AUTO_LOCK_TIMEOUT] = timeout.name }
    }

    suspend fun setPreviewSession(user: PreviewAuthUser?) {
        context.pulseChatDataStore.edit { prefs ->
            if (user == null) {
                prefs.remove(Keys.PREVIEW_SESSION)
            } else {
                prefs[Keys.PREVIEW_SESSION] = listOf(
                    user.uid,
                    user.displayName.orEmpty(),
                    user.photoUrl.orEmpty(),
                    user.phoneNumber.orEmpty()
                ).joinToString("|")
            }
        }
    }
}

class AndroidNetworkMonitor(
    private val context: Context
) {
    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            _isOnline.value = hasActiveConnection()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _isOnline.value = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }

    init {
        _isOnline.value = hasActiveConnection()
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, callback)
        }
    }

    private fun hasActiveConnection(): Boolean {
        val cm = connectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun close() {
        runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
    }
}

class AndroidContactsRepository(
    private val context: Context
) {
    fun observeContacts(): Flow<List<SavedContact>> = flowOf(emptyList())
}

object PreviewChatRepositoryProvider {
    fun create(): ChatRepository = object : ChatRepository {
        override suspend fun syncCurrentUserProfile(
            uid: String,
            displayName: String,
            photoUrl: String?,
            phoneNumber: String?
        ): Result<Unit> = Result.success(Unit)

        override fun observeUserProfile(uid: String): Flow<UserProfile?> =
            flowOf(UserProfile(uid = uid, displayName = "Pulse User", coins = 100L))

        override suspend fun updateUserProfile(
            uid: String,
            displayName: String,
            username: String,
            statusBio: String,
            phoneNumber: String,
            avatarBadge: String
        ): Result<Unit> = Result.success(Unit)

        override suspend fun updateUsername(uid: String, rawUsername: String): Result<String> =
            Result.success(rawUsername)

        override suspend fun claimBonusCoins(uid: String, amount: Long): Result<Unit> =
            Result.success(Unit)

        override suspend fun resolveRecipient(query: String): Result<DirectoryEntry?> =
            Result.success(null)

        override fun observeContacts(uid: String): Flow<List<SavedContact>> =
            flowOf(emptyList())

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

        override fun observeRooms(uid: String): Flow<List<ChatRoom>> =
            flowOf(emptyList())

        override fun observeRoom(roomId: String): Flow<ChatRoom?> =
            flowOf(null)

        override fun observeMessages(roomId: String, uid: String): Flow<List<RoomMessage>> =
            flowOf(emptyList())

        override suspend fun createRoom(
            uid: String,
            senderName: String,
            roomName: String,
            welcomeMessage: String
        ): Result<String> = Result.success("ROOM01")

        override suspend fun openOrCreateDirectRoom(
            uid: String,
            senderName: String,
            recipientUid: String,
            recipientName: String
        ): Result<String> = Result.success("DIRECT01")

        override suspend fun addMemberToRoom(
            uid: String,
            roomId: String,
            phoneOrUsername: String
        ): Result<String> = Result.success(phoneOrUsername)

        override suspend fun joinRoomByCode(uid: String, rawCode: String): Result<String> =
            Result.success(rawCode)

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
    }
}

class ChannelsViewModel(
    private val repository: ChatRepository = PreviewChatRepositoryProvider.create()
) : ViewModel() {
    val roomsState = MutableStateFlow<UiState<List<ChatRoom>>>(UiState.Success(emptyList()))
    val contactsState = MutableStateFlow<UiState<List<SavedContact>>>(UiState.Success(emptyList()))
}

class ContactsViewModel(
    private val repository: ChatRepository = PreviewChatRepositoryProvider.create()
) : ViewModel() {
    val contactsState = MutableStateFlow<UiState<List<SavedContact>>>(UiState.Success(emptyList()))
}

suspend fun performSignOut(
    auth: FirebaseAuth,
    preferencesRepository: DataStoreUserPreferencesRepository
) {
    runCatching { auth.signOut() }
    preferencesRepository.setPreviewSession(null)
}

suspend fun clearPreviewSession(
    preferencesRepository: DataStoreUserPreferencesRepository
) {
    preferencesRepository.setPreviewSession(null)
}

@Composable
fun AppLockScreen(
    onUnlock: () -> Unit = {},
    modifier: Modifier = Modifier,
    storedPinHash: String? = null,
    onUnlocked: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = "App Locked",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "PulseChat Locked",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                onUnlock()
                onUnlocked?.invoke()
            }
        ) {
            Text("Unlock")
        }
        if (onSignOut != null) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onSignOut) {
                Text("Sign Out")
            }
        }
    }
}

@Composable
fun AuthScreen(
    onSignedIn: () -> Unit,
    onContinueGuest: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "PulseChat",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Sign in to continue",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Display Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Phone Number") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onSignedIn,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Continue")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onContinueGuest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Continue as Guest")
        }
    }
}

@Composable
fun ChannelsScreen(
    repository: ChatRepository,
    viewModel: ChannelsViewModel,
    isDarkTheme: Boolean,
    isLowDataMode: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleLowDataMode: (Boolean) -> Unit,
    onOpenRoom: (String) -> Unit,
    onSignOut: () -> Unit,
    preferencesRepository: Any? = null,
    networkMonitor: Any? = null,
    currentUserId: String = "",
    currentUserName: String = "",
    currentUserPhotoUrl: String? = null,
    defaultRoomName: String = "General",
    welcomeMessage: String = "Welcome!",
    currentUserPhone: String = "",
    userProfile: Any? = null,
    userCoins: Long = 0L,
    searchQuery: String = "",
    networkState: Any? = null,
    isCloudSynced: Boolean = false,
    userName: String = "",
    userUsername: String = "",
    userPhone: String = "",
    userAvatarBadge: String = "",
    userStatusBio: String = "",
    roomsState: Any? = null,
    isSubmitting: Boolean = false,
    actionError: String? = null,
    onSearchQueryChanged: (String) -> Unit = {},
    onClaimBonusCoins: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = currentUserName.ifBlank { userName.ifBlank { "PulseChat" } },
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = { onOpenRoom("default_room") }) {
            Text("Open Chat")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onSignOut) {
            Text("Sign Out")
        }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit = {},
    isDarkTheme: Boolean = true,
    isLowDataMode: Boolean = false,
    onToggleDarkTheme: (Boolean) -> Unit = {},
    onToggleLowDataMode: (Boolean) -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
            Text("Dark Theme")
            Switch(checked = isDarkTheme, onCheckedChange = onToggleDarkTheme)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Low Data Mode")
            Switch(checked = isLowDataMode, onCheckedChange = onToggleLowDataMode)
        }
        Button(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
            Text("Sign Out")
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Back")
        }
    }
}

@Composable
fun PulseChatHeader(
    title: String,
    networkState: Any? = null,
    onStatusPillClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleCode: String? = null,
    onCopyCode: (() -> Unit)? = null,
    onShareCode: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (onBackClick != null) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
                Column(modifier = Modifier.padding(start = if (onBackClick == null) 8.dp else 0.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitleCode.isNullOrBlank()) {
                        Text(
                            text = "Code: $subtitleCode",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!subtitleCode.isNullOrBlank() && onCopyCode != null) {
                    IconButton(onClick = onCopyCode) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy Code"
                        )
                    }
                }
                if (!subtitleCode.isNullOrBlank() && onShareCode != null) {
                    IconButton(onClick = onShareCode) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share Code"
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = CircleShape,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onStatusPillClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = networkState?.toString() ?: "ONLINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun SessionDiagnosticsSheetContent(
    userName: String,
    coins: Long,
    avatarBadge: String,
    statusBio: String,
    onOpenProfile: (() -> Unit)?,
    networkState: Any? = null,
    isLowDataMode: Boolean,
    isDarkTheme: Boolean,
    onClaimBonusCoins: () -> Unit,
    onToggleLowDataMode: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onAddMember: (() -> Unit)?,
    onRenameRoom: (() -> Unit)?,
    onLeaveRoom: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "$userName • $coins Coins",
            style = MaterialTheme.typography.titleMedium
        )
        if (statusBio.isNotBlank()) {
            Text(
                text = statusBio,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "Status: ${networkState?.toString() ?: "ONLINE"} • Badge: $avatarBadge",
            style = MaterialTheme.typography.labelMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Dark Theme")
            Switch(checked = isDarkTheme, onCheckedChange = onToggleDarkTheme)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Low Data Mode")
            Switch(checked = isLowDataMode, onCheckedChange = onToggleLowDataMode)
        }
        Button(onClick = onClaimBonusCoins, modifier = Modifier.fillMaxWidth()) {
            Text("Claim Bonus Coins")
        }
        if (onOpenProfile != null) {
            OutlinedButton(onClick = onOpenProfile, modifier = Modifier.fillMaxWidth()) {
                Text("Profile")
            }
        }
        if (onAddMember != null) {
            OutlinedButton(onClick = onAddMember, modifier = Modifier.fillMaxWidth()) {
                Text("Add Member")
            }
        }
        if (onRenameRoom != null) {
            OutlinedButton(onClick = onRenameRoom, modifier = Modifier.fillMaxWidth()) {
                Text("Rename Channel")
            }
        }
        OutlinedButton(onClick = onLeaveRoom, modifier = Modifier.fillMaxWidth()) {
            Text("Leave Room")
        }
        TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
            Text("Sign Out", color = MaterialTheme.colorScheme.error)
        }
        Spacer(modifier = Modifier.size(8.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("Close")
        }
    }
}
