package io.github.bridgemouse.bacta.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.bridgemouse.bacta.R
import io.github.bridgemouse.bacta.data.network.ChatEvent
import io.github.bridgemouse.bacta.data.repository.ChatMessage
import io.github.bridgemouse.bacta.data.repository.ChatRepository
import io.github.bridgemouse.bacta.data.repository.ChatRole
import io.github.bridgemouse.bacta.data.repository.ChatSkill
import io.github.bridgemouse.bacta.data.repository.chatSessionId
import io.github.bridgemouse.bacta.domain.Section
import io.github.bridgemouse.bacta.ui.UiText
import java.io.IOException
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One message as the sheet shows it. [section] picks the accent; [failed] marks a reply that is the app's or the server's error, not MX-4's words. */
data class ChatBubble(val role: ChatRole, val text: UiText, val section: Section?, val sentAt: Instant? = null, val failed: Boolean = false)

data class ChatUiState(
    val messages: List<ChatBubble> = emptyList(),
    val streaming: Boolean = false,
    /** The last few tools MX-4 has used for the answer being written, newest last. */
    val tools: List<String> = emptyList(),
    val skills: List<ChatSkill> = emptyList(),
)

/** App-wide, so a reply that is still arriving keeps arriving when the sheet is closed or the screen changes. */
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chat: ChatRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var hiddenBefore: Instant? = null
    private var toolsClear: Job? = null

    /** Called when the sheet opens: today's conversation and the owner's skill pills. A reply still being written is not disturbed. */
    fun open() {
        if (_state.value.streaming) return
        viewModelScope.launch {
            chat.history(chatSessionId(clock)).onSuccess { stored ->
                if (!_state.value.streaming) _state.update { it.copy(messages = stored.map { m -> m.toBubble() }.visible()) }
            }
        }
        viewModelScope.launch { chat.skills().onSuccess { skills -> _state.update { it.copy(skills = skills) } } }
    }

    fun send(text: String, section: Section?) {
        val message = text.trim()
        if (message.isEmpty() || _state.value.streaming) return
        toolsClear?.cancel()
        _state.update {
            it.copy(
                streaming = true,
                tools = emptyList(),
                messages = it.messages + ChatBubble(ChatRole.User, UiText.Literal(message), section) + ChatBubble(ChatRole.Assistant, UiText.Literal(""), section),
            )
        }
        viewModelScope.launch { stream(message, section) }
    }

    /** Hides what is on screen now. Nothing is deleted on the server, and a reload keeps it hidden. */
    fun clearView() {
        hiddenBefore = clock.instant()
        _state.update { it.copy(messages = it.messages.visible()) }
    }

    private suspend fun stream(message: String, section: Section?) {
        var wrote = false
        try {
            chat.send(chatSessionId(clock), message, section).collect { event ->
                when (event) {
                    is ChatEvent.Text -> {
                        if (!wrote) {
                            wrote = true
                            toolsClear = viewModelScope.launch { delay(TOOLS_LINGER_MS); _state.update { it.copy(tools = emptyList()) } }
                        }
                        replaceReply { current -> current.copy(text = UiText.Literal((current.text as UiText.Literal).value + event.delta)) }
                    }
                    is ChatEvent.Tool -> _state.update { it.copy(tools = (it.tools + event.label).takeLast(MAX_TOOLS)) }
                    is ChatEvent.Failure -> replaceReply { it.copy(text = UiText.Literal(event.message), failed = true) }
                    ChatEvent.Done -> Unit
                }
            }
        } catch (e: IOException) {
            replaceReply { it.copy(text = UiText.of(R.string.chat_connection_lost), failed = true) }
        } finally {
            toolsClear?.cancel()
            _state.update { it.copy(streaming = false, tools = emptyList()) }
        }
    }

    private fun replaceReply(change: (ChatBubble) -> ChatBubble) = _state.update { state ->
        val last = state.messages.lastOrNull() ?: return@update state
        state.copy(messages = state.messages.dropLast(1) + change(last))
    }

    private fun List<ChatBubble>.visible(): List<ChatBubble> {
        val cutoff = hiddenBefore ?: return this
        return filter { it.sentAt == null || it.sentAt > cutoff }
    }

    private fun ChatMessage.toBubble() = ChatBubble(role, UiText.Literal(content), section, createdAt)

    companion object {
        /** How long the tool labels stay once the words start, and how many are shown at once. */
        const val TOOLS_LINGER_MS = 800L
        const val MAX_TOOLS = 3
    }
}
