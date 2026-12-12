
package com.aistudio.pulsechat.kxmvcp
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.credentials.CredentialManager
import com.example.data.contacts.AndroidContactsRepository
import com.example.data.network.AndroidNetworkMonitor
import com.example.data.preferences.DataStoreUserPreferencesRepository
import com.example.data.remote.PreviewAuthUser
import com.example.data.remote.performSignOut
import com.example.data.repository.ChatRepository
import com.example.data.repository.FirestoreChatRepository
import com.example.data.repository.PreviewChatRepositoryProvider
import com.example.model.AppSettings
import com.example.model.AutoLockTimeout
import com.example.model.AvatarBadges
import com.example.ui.AppLockScreen
import com.example.ui.AuthScreen
import com.example.ui.ChannelsScreen
import com.example.ui.ChannelsViewModel
import com.example.ui.ChatRoomScreen
import com.example.ui.ChatRoomViewModel
import com.example.ui.ContactsScreen
import com.example.ui.ContactsViewModel
import com.example.ui.ProfileScreen
import com.example.ui.ProfileViewModel
import com.example.ui.SettingsScreen
import com.example.ui.SettingsViewModel
import com.example.ui.theme.PulseChatTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val preferencesRepository = DataStoreUserPreferencesRepository(applicationContext)

        setContent {
            val isDarkTheme by preferencesRepository.isDarkTheme
                .collectAsStateWithLifecycle(initialValue = true)

            PulseChatTheme(darkTheme = isDarkTheme) {
                PulseChatRoot(preferencesRepository = preferencesRepository)
            }
        }
    }
}

@Composable
private fun PulseChatRoot(
    preferencesRepository: DataStoreUserPreferencesRepository
) {
    val auth = remember { Firebase.auth }
    val scope = rememberCoroutineScope()
    var firebaseUser by remember { mutableStateOf(auth.currentUser) }
    val previewUser by preferencesRepository.previewSession
        .collectAsStateWithLifecycle(initialValue = null)

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            firebaseUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val activeFirebaseUser = firebaseUser
    val activePreviewUser = previewUser

    when {
        activeFirebaseUser != null -> {
            val uid = activeFirebaseUser.uid
            val phone = activeFirebaseUser.phoneNumber.orEmpty()
            val displayName = activeFirebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: phone.takeIf { it.isNotBlank() }
                ?: "Pulse User"
            val photoUrl = activeFirebaseUser.photoUrl?.toString()

            key(uid, false) {
                AuthenticatedPulseChatApp(
                    currentUserId = uid,
                    currentUserName = displayName,
                    currentUserPhone = phone,
                    currentUserPhotoUrl = photoUrl,
                    previewAuthUser = null,
                    preferencesRepository = preferencesRepository
                )
            }
        }

        activePreviewUser != null -> {
            key(activePreviewUser.uid, true) {
                AuthenticatedPulseChatApp(
                    currentUserId = activePreviewUser.uid,
                    currentUserName = activePreviewUser.displayName,
                    currentUserPhone = activePreviewUser.phoneNumber,
                    currentUserPhotoUrl = null,
                    previewAuthUser = activePreviewUser,
                    preferencesRepository = preferencesRepository
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = { firebaseUser = auth.currentUser },
                onPreviewAuthSuccess = { preview ->
                    scope.launch {
                        preferencesRepository.savePreviewSession(preview)
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedPulseChatApp(
    currentUserId: String,
    currentUserName: String,
    currentUserPhone: String,
    currentUserPhotoUrl: String?,
    previewAuthUser: PreviewAuthUser?,
    preferencesRepository: DataStoreUserPreferencesRepository
) {
    val isPreviewSession = previewAuthUser != null
    val appContext = LocalContext.current.applicationContext
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val repository: ChatRepository = remember(currentUserId, previewAuthUser) {
        if (previewAuthUser != null) {
            PreviewChatRepositoryProvider.getOrCreate(
                uid = currentUserId,
                initialUser = previewAuthUser,
                preferencesRepository = preferencesRepository
            )
        } else {
            val db = FirebaseFirestore.getInstance(
                appContext.getString(R.string.firestore_database_id)
            )
            FirestoreChatRepository(db)
        }
    }

    val appSettings by preferencesRepository.appSettings
        .collectAsStateWithLifecycle(initialValue = AppSettings())
    var isAppLocked by remember { mutableStateOf(false) }
    var lastBackgroundedAtMillis by remember { mutableLongStateOf(0L) }

    LaunchedEffect(currentUserId, isPreviewSession) {
        val persisted = preferencesRepository.appSettings.first()
        if (persisted.appLockEnabled &&
            persisted.hasAppLockPin &&
            persisted.autoLockTimeout != AutoLockTimeout.NEVER
        ) {
            isAppLocked = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, appSettings) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (appSettings.appLockEnabled && appSettings.hasAppLockPin) {
                        lastBackgroundedAtMillis = SystemClock.elapsedRealtime()
                    }
                }

                Lifecycle.Event.ON_START -> {
                    val stoppedAt = lastBackgroundedAtMillis
                    lastBackgroundedAtMillis = 0L
                    if (stoppedAt > 0L &&
                        appSettings.appLockEnabled &&
                        appSettings.hasAppLockPin
                    ) {
                        val elapsedMillis = SystemClock.elapsedRealtime() - stoppedAt
                        val shouldLock = when (appSettings.autoLockTimeout) {
                            AutoLockTimeout.IMMEDIATE -> true
                            AutoLockTimeout.ONE_MINUTE -> elapsedMillis >= 60_000L
                            AutoLockTimeout.FIVE_MINUTES -> elapsedMillis >= 300_000L
                            AutoLockTimeout.NEVER -> false
                        }
                        if (shouldLock) {
                            isAppLocked = true
                        }
                    }
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val credentialManager = remember(appContext) { CredentialManager.create(appContext) }
    val onSignOut: () -> Unit = {
        isAppLocked = false
        PreviewChatRepositoryProvider.reset()
        scope.launch {
            performSignOut(credentialManager)
            preferencesRepository.clearPreviewSession()
        }
    }

    val openProfile: () -> Unit = {
        navController.navigate(ROUTE_PROFILE) {
            launchSingleTop = true
        }
    }

    val openSettings: () -> Unit = {
        navController.navigate(ROUTE_SETTINGS) {
            launchSingleTop = true
        }
    }

    val openContacts: () -> Unit = {
        navController.navigate(ROUTE_CONTACTS) {
            launchSingleTop = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = ROUTE_CHANNELS
        ) {
            composable(ROUTE_CHANNELS) {
                val channelsViewModel: ChannelsViewModel = viewModel(
                    key = "channels_${currentUserId}_$isPreviewSession",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            ChannelsViewModel(
                                repository = repository,
                                preferencesRepository = preferencesRepository,
                                networkMonitor = AndroidNetworkMonitor(app),
                                currentUserId = currentUserId,
                                currentUserName = currentUserName,
                                currentUserPhotoUrl = currentUserPhotoUrl,
                                defaultRoomName = app.getString(R.string.welcome_room_name),
                                welcomeMessage = app.getString(R.string.welcome_message),
                                currentUserPhone = currentUserPhone.takeIf { it.isNotBlank() }
                            )
                        }
                    }
                )

                val roomsState by channelsViewModel.roomsState.collectAsStateWithLifecycle()
                val userProfile by channelsViewModel.userProfile.collectAsStateWithLifecycle()
                val userCoins by channelsViewModel.userCoins.collectAsStateWithLifecycle()
                val searchQuery by channelsViewModel.searchQuery.collectAsStateWithLifecycle()
                val networkState by channelsViewModel.networkState.collectAsStateWithLifecycle()
                val isLowDataMode by channelsViewModel.isLowDataMode.collectAsStateWithLifecycle()
                val isDarkTheme by channelsViewModel.isDarkTheme.collectAsStateWithLifecycle()
                val isSubmitting by channelsViewModel.isSubmitting.collectAsStateWithLifecycle()
                val actionError by channelsViewModel.actionError.collectAsStateWithLifecycle()

                val effectiveName = userProfile?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
                val effectiveUsername = userProfile?.username?.takeIf { it.isNotBlank() }
                    ?: previewAuthUser?.username.orEmpty()
                val effectivePhone = userProfile?.phoneNumber?.takeIf { it.isNotBlank() }
                    ?: currentUserPhone
                val effectiveBadge = userProfile?.avatarBadge?.takeIf { it.isNotBlank() }
                    ?: previewAuthUser?.avatarBadge
                    ?: AvatarBadges.INITIAL_KEY
                val effectiveBio = userProfile?.statusBio ?: previewAuthUser?.statusBio.orEmpty()

                ChannelsScreen(
                    currentUserId = currentUserId,
                    isCloudSynced = !isPreviewSession,
                    userName = effectiveName,
                    userUsername = effectiveUsername,
                    userPhone = effectivePhone,
                    userCoins = userCoins,
                    userAvatarBadge = effectiveBadge,
                    userStatusBio = effectiveBio,
                    roomsState = roomsState,
                    searchQuery = searchQuery,
                    networkState = networkState,
                    isLowDataMode = isLowDataMode,
                    isDarkTheme = isDarkTheme,
                    isSubmitting = isSubmitting,
                    actionError = actionError,
                    onSearchQueryChanged = channelsViewModel::onSearchQueryChanged,
                    onClaimBonusCoins = channelsViewModel::claimBonusCoins,
                    onOpenContacts = openContacts,
                    onOpenProfile = openProfile,
                    onOpenSettings = openSettings,
                    onOpenRoom = { roomId ->
                        navController.navigate("room/$roomId")
                    },
                    onCreateRoom = { name ->
                        channelsViewModel.createRoom(name) { roomId ->
                            navController.navigate("room/$roomId")
                        }
                    },
                    onJoinRoom = { code ->
                        channelsViewModel.joinRoomByCode(code) { roomId ->
                            navController.navigate("room/$roomId")
                        }
                    },
                    onStartDirectChat = { query ->
                        channelsViewModel.startDirectChat(query) { roomId ->
                            navController.navigate("room/$roomId")
                        }
                    },
                    onToggleLowDataMode = channelsViewModel::setLowDataMode,
                    onToggleDarkTheme = channelsViewModel::setDarkTheme,
                    onClearError = channelsViewModel::clearActionError,
                    onRetry = channelsViewModel::bootstrapUserSession,
                    onSignOut = onSignOut
                )
            }

            composable(ROUTE_PROFILE) {
                val profileViewModel: ProfileViewModel = viewModel(
                    key = "profile_${currentUserId}_$isPreviewSession",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            ProfileViewModel(
                                repository = repository,
                                preferencesRepository = preferencesRepository,
                                networkMonitor = AndroidNetworkMonitor(app),
                                currentUserId = currentUserId,
                                fallbackDisplayName = currentUserName,
                                fallbackPhoneNumber = currentUserPhone,
                                fallbackPhotoUrl = currentUserPhotoUrl,
                                isPreviewSession = isPreviewSession
                            )
                        }
                    }
                )

                val profileState by profileViewModel.profileState.collectAsStateWithLifecycle()
                val networkState by profileViewModel.networkState.collectAsStateWithLifecycle()
                val isLowDataMode by profileViewModel.isLowDataMode.collectAsStateWithLifecycle()
                val isDarkTheme by profileViewModel.isDarkTheme.collectAsStateWithLifecycle()
                val isSaving by profileViewModel.isSaving.collectAsStateWithLifecycle()
                val actionError by profileViewModel.actionError.collectAsStateWithLifecycle()

                ProfileScreen(
                    profileState = profileState,
                    networkState = networkState,
                    isLowDataMode = isLowDataMode,
                    isDarkTheme = isDarkTheme,
                    isSaving = isSaving,
                    actionError = actionError,
                    onBackClick = { navController.popBackStack() },
                    onOpenSettings = openSettings,
                    onSaveProfile = profileViewModel::saveProfile,
                    onClaimBonusCoins = profileViewModel::claimBonusCoins,
                    onToggleLowDataMode = profileViewModel::setLowDataMode,
                    onToggleDarkTheme = profileViewModel::setDarkTheme,
                    onClearError = profileViewModel::clearActionError,
                    onRetry = profileViewModel::refreshProfile,
                    onSignOut = onSignOut
                )
            }

            composable(ROUTE_SETTINGS) {
                val settingsViewModel: SettingsViewModel = viewModel(
                    key = "settings_${currentUserId}_$isPreviewSession",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            SettingsViewModel(
                                preferencesRepository = preferencesRepository,
                                contactsRepository = AndroidContactsRepository(app),
                                networkMonitor = AndroidNetworkMonitor(app),
                                chatRepository = repository,
                                currentUserId = currentUserId,
                                isPreviewSession = isPreviewSession
                            )
                        }
                    }
                )

                val settingsState by settingsViewModel.appSettings.collectAsStateWithLifecycle()
                val networkState by settingsViewModel.networkState.collectAsStateWithLifecycle()
                val contacts by settingsViewModel.contacts.collectAsStateWithLifecycle()
                val hasContactsPermission by settingsViewModel.hasContactsPermission.collectAsStateWithLifecycle()
                val isContactsLoading by settingsViewModel.isContactsLoading.collectAsStateWithLifecycle()
                val isSavingUsername by settingsViewModel.isSavingUsername.collectAsStateWithLifecycle()
                val notice by settingsViewModel.notice.collectAsStateWithLifecycle()
                val userProfile by repository.observeUserProfile(currentUserId)
                    .collectAsStateWithLifecycle(initialValue = null)

                val effectiveName = userProfile?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
                val effectiveUsername = userProfile?.username?.takeIf { it.isNotBlank() }
                    ?: previewAuthUser?.username.orEmpty()
                val effectiveCoins = userProfile?.coins ?: 100L
                val effectiveBadge = userProfile?.avatarBadge?.takeIf { it.isNotBlank() }
                    ?: previewAuthUser?.avatarBadge
                    ?: AvatarBadges.INITIAL_KEY
                val effectiveBio = userProfile?.statusBio ?: previewAuthUser?.statusBio.orEmpty()

                SettingsScreen(
                    userName = effectiveName,
                    userUsername = effectiveUsername,
                    userCoins = effectiveCoins,
                    userAvatarBadge = effectiveBadge,
                    userStatusBio = effectiveBio,
                    appSettings = settingsState,
                    networkState = networkState,
                    contacts = contacts,
                    hasContactsPermission = hasContactsPermission,
                    isContactsLoading = isContactsLoading,
                    isSavingUsername = isSavingUsername,
                    notice = notice,
                    onBackClick = { navController.popBackStack() },
                    onSaveUsername = { rawHandle, onResult ->
                        settingsViewModel.saveUsername(
                            rawUsername = rawHandle,
                            invalidFormatError = appContext.getString(R.string.profile_username_error_format),
                            savedNotice = appContext.getString(R.string.settings_username_saved),
                            onResult = onResult
                        )
                    },
                    onOpenContacts = openContacts,
                    onContactsPermissionResult = { granted ->
                        settingsViewModel.onContactsPermissionResult(
                            granted = granted,
                            deniedMessage = appContext.getString(R.string.settings_contacts_denied)
                        )
                    },
                    onSetContactsSync = settingsViewModel::setContactsSyncEnabled,
                    onRefreshContacts = settingsViewModel::refreshContacts,
                    onSetOnlinePrivacy = settingsViewModel::setOnlinePrivacy,
                    onEnableExistingAppLock = settingsViewModel::enableExistingAppLock,
                    onSaveAppLockPin = { requireCurrent, currentPin, newPin, confirmPin ->
                        settingsViewModel.saveAppLockPin(
                            requireCurrentPin = requireCurrent,
                            currentPin = currentPin,
                            newPin = newPin,
                            confirmPin = confirmPin,
                            lengthError = appContext.getString(R.string.pin_error_length),
                            mismatchError = appContext.getString(R.string.pin_error_mismatch),
                            wrongCurrentError = appContext.getString(R.string.pin_error_wrong_current)
                        )
                    },
                    onDisableAppLock = { currentPin ->
                        settingsViewModel.disableAppLock(
                            currentPin = currentPin,
                            wrongCurrentError = appContext.getString(R.string.pin_error_wrong_current)
                        )
                    },
                    onSetAutoLockTimeout = settingsViewModel::setAutoLockTimeout,
                    onLockNow = {
                        if (settingsState.appLockEnabled && settingsState.hasAppLockPin) {
                            isAppLocked = true
                        }
                    },
                    onToggleLowDataMode = settingsViewModel::setLowDataMode,
                    onToggleDarkTheme = settingsViewModel::setDarkTheme,
                    onToggleNotifications = settingsViewModel::setNotificationsEnabled,
                    onToggleMessagePreviews = settingsViewModel::setMessagePreviewNotifications,
                    onShowNotice = settingsViewModel::showNotice,
                    onClearNotice = settingsViewModel::clearNotice,
                    onClaimBonusCoins = {
                        scope.launch {
                            repository.claimBonusCoins(currentUserId, 50L)
                        }
                    },
                    onOpenProfile = openProfile,
                    onSignOut = onSignOut
                )
            }

            composable(ROUTE_CONTACTS) {
                val contactsViewModel: ContactsViewModel = viewModel(
                    key = "contacts_${currentUserId}_$isPreviewSession",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            ContactsViewModel(
                                repository = repository,
                                preferencesRepository = preferencesRepository,
                                contactsRepository = AndroidContactsRepository(app),
                                networkMonitor = AndroidNetworkMonitor(app),
                                currentUserId = currentUserId
                            )
                        }
                    }
                )

                val contactsState by contactsViewModel.contactsState.collectAsStateWithLifecycle()
                val deviceContacts by contactsViewModel.deviceContacts.collectAsStateWithLifecycle()
                val hasContactsPermission by contactsViewModel.hasContactsPermission.collectAsStateWithLifecycle()
                val searchQuery by contactsViewModel.searchQuery.collectAsStateWithLifecycle()
                val networkState by contactsViewModel.networkState.collectAsStateWithLifecycle()
                val isLowDataMode by contactsViewModel.isLowDataMode.collectAsStateWithLifecycle()
                val isDarkTheme by contactsViewModel.isDarkTheme.collectAsStateWithLifecycle()
                val isSaving by contactsViewModel.isSaving.collectAsStateWithLifecycle()
                val actionError by contactsViewModel.actionError.collectAsStateWithLifecycle()
                val notice by contactsViewModel.notice.collectAsStateWithLifecycle()
                val userProfile by repository.observeUserProfile(currentUserId)
                    .collectAsStateWithLifecycle(initialValue = null)

                val effectiveName = userProfile?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
                val effectiveUsername = userProfile?.username?.takeIf { it.isNotBlank() }
                    ?: previewAuthUser?.username.orEmpty()
                val effectiveCoins = userProfile?.coins ?: 100L
                val effectiveBadge = userProfile?.avatarBadge?.takeIf { it.isNotBlank() }
                    ?: previewAuthUser?.avatarBadge
                    ?: AvatarBadges.INITIAL_KEY
                val effectiveBio = userProfile?.statusBio ?: previewAuthUser?.statusBio.orEmpty()

                ContactsScreen(
                    userName = effectiveName,
                    userUsername = effectiveUsername,
                    userCoins = effectiveCoins,
                    userAvatarBadge = effectiveBadge,
                    userStatusBio = effectiveBio,
                    contactsState = contactsState,
                    deviceContacts = deviceContacts,
                    hasContactsPermission = hasContactsPermission,
                    searchQuery = searchQuery,
                    networkState = networkState,
                    isLowDataMode = isLowDataMode,
                    isDarkTheme = isDarkTheme,
                    isSaving = isSaving,
                    actionError = actionError,
                    notice = notice,
                    onBackClick = { navController.popBackStack() },
                    onOpenProfile = openProfile,
                    onOpenSettings = openSettings,
                    onSearchQueryChanged = contactsViewModel::onSearchQueryChanged,
                    onSaveContact = { contactId, name, phone, username, onSuccess ->
                        contactsViewModel.saveContact(
                            contactId = contactId,
                            name = name,
                            phoneNumber = phone,
                            username = username,
                            savedNotice = appContext.getString(R.string.contacts_saved_notice),
                            onSuccess = onSuccess
                        )
                    },
                    onDeleteContact = { contactId ->
                        contactsViewModel.deleteContact(
                            contactId = contactId,
                            deletedNotice = appContext.getString(R.string.contacts_deleted_notice)
                        )
                    },
                    onChatContact = { contact ->
                        contactsViewModel.startChatWithContact(
                            contact = contact,
                            currentUserName = effectiveName,
                            notFoundMessage = appContext.getString(R.string.contacts_not_registered_notice)
                        ) { roomId ->
                            navController.navigate("room/$roomId")
                        }
                    },
                    onContactsPermissionResult = { granted ->
                        contactsViewModel.onContactsPermissionResult(
                            granted = granted,
                            deniedMessage = appContext.getString(R.string.settings_contacts_denied)
                        )
                    },
                    onClaimBonusCoins = {
                        scope.launch {
                            repository.claimBonusCoins(currentUserId, 50L)
                        }
                    },
                    onToggleLowDataMode = contactsViewModel::setLowDataMode,
                    onToggleDarkTheme = contactsViewModel::setDarkTheme,
                    onClearError = contactsViewModel::clearActionError,
                    onClearNotice = contactsViewModel::clearNotice,
                    onSignOut = onSignOut
                )
            }

            composable(
                route = ROUTE_ROOM,
                arguments = listOf(navArgument("roomId") { type = NavType.StringType })
            ) { backStackEntry ->
                val roomId = backStackEntry.arguments?.getString("roomId") ?: return@composable

                val roomViewModel: ChatRoomViewModel = viewModel(
                    key = "room_${currentUserId}_${isPreviewSession}_$roomId",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            ChatRoomViewModel(
                                repository = repository,
                                preferencesRepository = preferencesRepository,
                                networkMonitor = AndroidNetworkMonitor(app),
                                roomId = roomId,
                                currentUserId = currentUserId,
                                currentUserName = currentUserName
                            )
                        }
                    }
                )

                val roomState by roomViewModel.roomState.collectAsStateWithLifecycle()
                val messagesState by roomViewModel.messagesState.collectAsStateWithLifecycle()
                val userProfile by roomViewModel.userProfile.collectAsStateWithLifecycle()
                val userCoins by roomViewModel.userCoins.collectAsStateWithLifecycle()
                val networkState by roomViewModel.networkState.collectAsStateWithLifecycle()
                val isLowDataMode by roomViewModel.isLowDataMode.collectAsStateWithLifecycle()
                val isDarkTheme by roomViewModel.isDarkTheme.collectAsStateWithLifecycle()
                val composerText by roomViewModel.composerText.collectAsStateWithLifecycle()
                val actionError by roomViewModel.actionError.collectAsStateWithLifecycle()
                val actionNotice by roomViewModel.actionNotice.collectAsStateWithLifecycle()

                val effectiveName = userProfile?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
                val effectiveBadge = userProfile?.avatarBadge?.takeIf { it.isNotBlank() }
                    ?: previewAuthUser?.avatarBadge
                    ?: AvatarBadges.INITIAL_KEY
                val effectiveBio = userProfile?.statusBio ?: previewAuthUser?.statusBio.orEmpty()

                ChatRoomScreen(
                    currentUserId = currentUserId,
                    currentUserName = effectiveName,
                    userCoins = userCoins,
                    userAvatarBadge = effectiveBadge,
                    userStatusBio = effectiveBio,
                    roomState = roomState,
                    messagesState = messagesState,
                    networkState = networkState,
                    isLowDataMode = isLowDataMode,
                    isDarkTheme = isDarkTheme,
                    composerText = composerText,
                    actionError = actionError,
                    actionNotice = actionNotice,
                    onBackClick = { navController.popBackStack() },
                    onOpenProfile = openProfile,
                    onComposerTextChanged = roomViewModel::onComposerTextChanged,
                    onSendMessage = roomViewModel::sendMessage,
                    onSendGift = roomViewModel::sendGift,
                    onDeleteMessage = roomViewModel::deleteMessage,
                    onRenameRoom = roomViewModel::renameRoom,
                    onAddMember = { query ->
                        roomViewModel.addMemberByQuery(query) { addedName ->
                            appContext.getString(R.string.room_member_added_notice, addedName)
                        }
                    },
                    onClaimBonusCoins = roomViewModel::claimBonusCoins,
                    onToggleReaction = roomViewModel::toggleReaction,
                    onLeaveRoom = {
                        roomViewModel.leaveRoom {
                            navController.popBackStack()
                        }
                    },
                    onToggleLowDataMode = roomViewModel::setLowDataMode,
                    onToggleDarkTheme = roomViewModel::setDarkTheme,
                    onClearError = roomViewModel::clearActionError,
                    onClearNotice = roomViewModel::clearNotice,
                    onSignOut = onSignOut
                )
            }
        }

        if (isAppLocked && appSettings.appLockEnabled && appSettings.hasAppLockPin) {
            AppLockScreen(
                storedPinHash = appSettings.appLockPinHash,
                onUnlocked = { isAppLocked = false },
                onSignOut = onSignOut
            )
        }
    }
}

private const val ROUTE_CHANNELS = "channels"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_CONTACTS = "contacts"
private const val ROUTE_ROOM = "room/{roomId}"
