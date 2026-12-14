package com.aistudio.pulsechat.kxmvcp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatRoomUiState(
    val currentUserId: String = "",
    val currentUserName: String = "Pulse User",
    val currentCoins: Long = 0L,
    val roomId: String = "",
    val roomName: String = "Channel",
    val roomCode: String = "",
    val memberUids: List<String> = emptyList(),
    val messages: List<RoomMessage> = emptyList(),
    val composerText: String = "",
    val isLoading: Boolean = true,
    val isSending: Boolean = false,
    val showGiftTray: Boolean = false,
    val showRenameDialog: Boolean = false,
    val showAddMemberDialog: Boolean = false,
    val errorMessage: String? = null,
    val noticeMessage: String? = null
)

class ChatRoomViewModel(
    private val repository: ChatRepository = FirestoreChatRepository(),
    private val roomId: String = "",
    private val currentUserId: String = "",
    private val currentUserName: String = "Pulse User"
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ChatRoomUiState(
            currentUserId = currentUserId,
            currentUserName = currentUserName.ifBlank { "Pulse User" },
            roomId = roomId
        )
    )
    val uiState: StateFlow<ChatRoomUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null

    init {
        if (roomId.isNotBlank()) {
            startObserving(roomId, currentUserId)
        } else {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun startObserving(targetRoomId: String, uid: String = currentUserId) {
        if (targetRoomId.isBlank()) return
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _uiState.update { it.copy(roomId = targetRoomId, currentUserId = uid, isLoading = true) }

            val profileFlow = repository.observeUserProfile(uid)
            val roomFlow = repository.observeRoom(targetRoomId)
            val messagesFlow = repository.observeMessages(targetRoomId, uid)

            combine(profileFlow, roomFlow, messagesFlow) { profile, room, msgs ->
                Triple(profile, room, msgs)
            }.collect { (profile, room, msgs) ->
                _uiState.update { state ->
                    state.copy(
                        currentUserName = profile?.displayName?.takeIf { it.isNotBlank() }
                            ?: state.currentUserName,
                        currentCoins = profile?.coins ?: state.currentCoins,
                        roomName = room?.name?.takeIf { it.isNotBlank() } ?: state.roomName,
                        roomCode = room?.id?.take(6)?.uppercase().orEmpty().ifBlank { state.roomCode },
                        memberUids = room?.memberUids ?: state.memberUids,
                        messages = msgs,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun onComposerTextChanged(text: String) {
        _uiState.update { it.copy(composerText = text) }
    }

    fun sendMessage(customText: String? = null) {
        val state = _uiState.value
        val textToSend = (customText ?: state.composerText).trim()
        val activeRoomId = state.roomId
        val activeUid = state.currentUserId
        if (textToSend.isBlank() || activeRoomId.isBlank() || activeUid.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null) }
            val result = repository.sendMessage(
                roomId = activeRoomId,
                uid = activeUid,
                senderName = state.currentUserName,
                text = textToSend,
                memberUids = state.memberUids
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            composerText = if (customText == null) "" else it.composerText
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            errorMessage = err.message ?: "Failed to send message"
                        )
                    }
                }
            )
        }
    }

    fun sendGift(gift: PulseGift) {
        val state = _uiState.value
        val activeRoomId = state.roomId
        val activeUid = state.currentUserId
        if (activeRoomId.isBlank() || activeUid.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, errorMessage = null) }
            val result = repository.sendGift(
                roomId = activeRoomId,
                uid = activeUid,
                senderName = state.currentUserName,
                gift = gift,
                memberUids = state.memberUids,
                currentCoins = state.currentCoins
            )
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isSending = false, showGiftTray = false) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            errorMessage = err.message ?: "Failed to send gift"
                        )
                    }
                }
            )
        }
    }

    fun deleteMessage(messageId: String) {
        val activeRoomId = _uiState.value.roomId
        if (activeRoomId.isBlank() || messageId.isBlank()) return
        viewModelScope.launch {
            repository.deleteMessage(activeRoomId, messageId).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Failed to delete message") }
            }
        }
    }

    fun toggleReaction(messageId: String, emoji: String, currentReactions: Map<String, List<String>>) {
        val activeRoomId = _uiState.value.roomId
        val activeUid = _uiState.value.currentUserId
        if (activeRoomId.isBlank() || messageId.isBlank() || activeUid.isBlank()) return
        viewModelScope.launch {
            repository.toggleReaction(
                roomId = activeRoomId,
                messageId = messageId,
                uid = activeUid,
                emoji = emoji,
                currentReactions = currentReactions
            ).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Failed to update reaction") }
            }
        }
    }

    fun renameRoom(newName: String) {
        val state = _uiState.value
        val clean = newName.trim()
        if (clean.isBlank() || state.roomId.isBlank() || state.currentUserId.isBlank()) return
        viewModelScope.launch {
            repository.renameRoom(state.currentUserId, state.roomId, clean).fold(
                onSuccess = {
                    _uiState.update { it.copy(roomName = clean, showRenameDialog = false) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to rename room") }
                }
            )
        }
    }

    fun addMember(phoneOrUsername: String) {
        val state = _uiState.value
        val clean = phoneOrUsername.trim()
        if (clean.isBlank() || state.roomId.isBlank() || state.currentUserId.isBlank()) return
        viewModelScope.launch {
            repository.addMemberToRoom(state.currentUserId, state.roomId, clean).fold(
                onSuccess = { addedLabel ->
                    _uiState.update {
                        it.copy(
                            showAddMemberDialog = false,
                            noticeMessage = "Added $addedLabel"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to add member") }
                }
            )
        }
    }

    fun setGiftTrayVisible(visible: Boolean) {
        _uiState.update { it.copy(showGiftTray = visible) }
    }

    fun setRenameDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showRenameDialog = visible) }
    }

    fun setAddMemberDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showAddMemberDialog = visible) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearNotice() {
        _uiState.update { it.copy(noticeMessage = null) }
    }
}
