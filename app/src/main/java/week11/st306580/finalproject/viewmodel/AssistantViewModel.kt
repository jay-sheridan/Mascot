package week11.st306580.finalproject.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import week11.st306580.finalproject.data.model.ChatMessage
import week11.st306580.finalproject.data.model.ChatSession
import week11.st306580.finalproject.data.repository.AIRepository
import week11.st306580.finalproject.data.repository.ChatRepository

data class AssistantUiState(
    val chatId: String? = null,
    val chats: List<ChatSession> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val lastFailedMessage: String? = null
)

class AssistantViewModel : ViewModel() {

    private val aiRepository = AIRepository()
    private val chatRepository = ChatRepository()

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null

    init {
        observeChats()
    }

    private fun observeChats() {
        viewModelScope.launch {
            chatRepository.observeChats().collect { chats ->
                _uiState.update { it.copy(chats = chats) }
            }
        }
    }

    fun updateInputText(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun startNewChat() {
        messagesJob?.cancel()
        _uiState.update {
            it.copy(
                chatId = null,
                messages = emptyList(),
                inputText = "",
                isLoading = false,
                error = null,
                lastFailedMessage = null
            )
        }
    }

    fun loadChat(chatId: String) {
        messagesJob?.cancel()
        _uiState.update { it.copy(chatId = chatId, error = null, lastFailedMessage = null) }
        messagesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            chatRepository.observeMessages(chatId).collect { messages ->
                _uiState.update {
                    it.copy(
                        messages = messages,
                        isLoading = false,
                        error = null
                    )
                }
            }
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, lastFailedMessage = null, inputText = "") }

            var currentChatId = _uiState.value.chatId

            if (currentChatId == null) {
                val title = if (text.length > 40) text.take(40) + "..." else text
                val createResult = chatRepository.createChat(title)
                createResult.onSuccess { newId ->
                    currentChatId = newId
                    _uiState.update { it.copy(chatId = newId) }
                    loadChat(newId)
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = err.message ?: "Failed to create chat session.",
                            lastFailedMessage = text
                        )
                    }
                    return@launch
                }
            }

            val addMsgResult = chatRepository.addMessage(currentChatId!!, "user", text)
            addMsgResult.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Failed to save message.",
                        lastFailedMessage = text
                    )
                }
                return@launch
            }

            val currentMessages = _uiState.value.messages
            val aiResult = aiRepository.askQuestion(currentMessages, text)

            aiResult.onSuccess { replyText ->
                val addReplyResult = chatRepository.addMessage(currentChatId!!, "assistant", replyText)
                addReplyResult.onSuccess {
                    _uiState.update { it.copy(isLoading = false, error = null) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = err.message ?: "Failed to save AI reply.",
                            lastFailedMessage = text
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "AI generation failed.",
                        lastFailedMessage = text
                    )
                }
            }
        }
    }

    fun retry() {
        val failedMsg = _uiState.value.lastFailedMessage
        if (failedMsg != null) {
            sendMessage(failedMsg)
        }
    }

    fun breakDownTopic(topic: String) {
        val promptText = "Please break down the topic '$topic' into 4-6 smaller subtopics with a suggested study order."
        sendMessage(promptText)
    }
}
