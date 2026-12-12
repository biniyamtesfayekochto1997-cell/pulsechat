package com.aistudio.pulsechat.kxmvcp

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.network.NetworkMonitor
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ChatRepository
import com.example.model.ChatRoom
import com.example.model.NetworkState
import com.example.model.PulseGift
import com.example.model.RoomMessage
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatRoomViewModel(
    private val repository: ChatRepository,
    private val preferencesRepository: UserPreferencesRepository,
    networkMonitor: NetworkMonitor,
    private val roomId: String,
    private val currentUserId: String,
    private val currentUserName: String
) : ViewModel() {

    val roomState: StateFlow<UiState<ChatRoom?>> = repository.observeRoom(roomId)
        .map<ChatRoom?, UiState<ChatRoom?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing room $roomId", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load channel"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val messagesState: StateFlow<UiState<List<RoomMessage>>> = repository.observeMessages(roomId, currentUserId)
        .map<List<RoomMessage>, UiState<List<RoomMessage>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing messages for $roomId", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load messages"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing user profile", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val userCoins: StateFlow<Long> = userProfile
        .map { it?.coins ?: DEFAULT_COINS }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DEFAULT_COINS
        )

    val isLowDataMode: StateFlow<Boolean> = preferencesRepository.isLowDataMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = true
        )

    val isDarkTheme: StateFlow<Boolean> = preferencesRepository.isDarkTheme
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = true
        )

    val networkState: StateFlow<NetworkState> = combine(
        networkMonitor.isOnline,
        preferencesRepository.isLowDataMode
    ) { isOnline, lowData ->
        when {
            !isOnline -> NetworkState.OFFLINE_PREVIEW
            lowData -> NetworkState.ONLINE_LOW_DATA
            else -> NetworkState.ONLINE_STANDARD
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = NetworkState.ONLINE_LOW_DATA
    )

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _actionNotice = MutableStateFlow<String?>(null)
    val actionNotice: StateFlow<String?> = _actionNotice.asStateFlow()

    fun onComposerTextChanged(newText: String) {
        _composerText.value = newText
    }

    fun sendMessage() {
        val draft = _composerText.value.trim()
        if (draft.isEmpty()) return
        val roomMembers = (roomState.value as? UiState.Success)?.data?.memberUids ?: listOf(currentUserId)
        val senderName = userProfile.value?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
        _composerText.value = ""
        _actionError.value = null

        viewModelScope.launch {
            repository.sendMessage(
                roomId = roomId,
                uid = currentUserId,
                senderName = senderName,
                text = draft,
                memberUids = roomMembers
            ).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Message failed to send."
            }
        }
    }

    fun addMemberByQuery(query: String, addedNoticeFormat: (String) -> String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return
        _actionError.value = null
        viewModelScope.launch {
            repository.addMemberToRoom(currentUserId, roomId, cleanQuery)
                .onSuccess { addedName ->
                    _actionNotice.value = addedNoticeFormat(addedName)
                }
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Unable to add member."
                }
        }
    }

    fun sendGift(gift: PulseGift) {
        val roomMembers = (roomState.value as? UiState.Success)?.data?.memberUids ?: listOf(currentUserId)
        val senderName = userProfile.value?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
        val availableCoins = userCoins.value
        _actionError.value = null

        viewModelScope.launch {
            repository.sendGift(
                roomId = roomId,
                uid = currentUserId,
                senderName = senderName,
                gift = gift,
                memberUids = roomMembers,
                currentCoins = availableCoins
            ).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Failed to send Pulse Gift."
            }
        }
    }

    fun deleteMessage(messageId: String) {
        _actionError.value = null
        viewModelScope.launch {
            repository.deleteMessage(roomId = roomId, messageId = messageId)
                .onFailure { error ->
                    _actionError.value = error.localizedMessage ?: "Failed to delete message."
                }
        }
    }

    fun renameRoom(newName: String) {
        _actionError.value = null
        viewModelScope.launch {
            repository.renameRoom(
                uid = currentUserId,
                roomId = roomId,
                newName = newName
            ).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Failed to rename channel."
            }
        }
    }

    fun claimBonusCoins() {
        _actionError.value = null
        viewModelScope.launch {
            repository.claimBonusCoins(currentUserId, BONUS_COINS_AMOUNT)
                .onFailure { error ->
                    _actionError.value = error.localizedMessage ?: "Failed to claim bonus coins."
                }
        }
    }

    fun toggleReaction(message: RoomMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(
                roomId = roomId,
                messageId = message.id,
                uid = currentUserId,
                emoji = emoji,
                currentReactions = message.reactions
            ).onFailure { error ->
                _actionError.value = error.localizedMessage ?: "Could not update reaction."
            }
        }
    }

    fun leaveRoom(onLeft: () -> Unit) {
        viewModelScope.launch {
            repository.leaveRoom(currentUserId, roomId)
                .onSuccess { onLeft() }
                .onFailure { error ->
                    _actionError.value = error.localizedMessage ?: "Unable to leave channel."
                }
        }
    }

    fun setLowDataMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLowDataMode(enabled)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDarkTheme(enabled)
        }
    }

    fun showError(message: String) {
        _actionError.value = message
    }

    fun clearActionError() {
        _actionError.value = null
    }

    fun clearNotice() {
        _actionNotice.value = null
    }

    private companion object {
        const val TAG = "ChatRoomVM"
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val DEFAULT_COINS = 100L
        const val BONUS_COINS_AMOUNT = 50L
    }
}
