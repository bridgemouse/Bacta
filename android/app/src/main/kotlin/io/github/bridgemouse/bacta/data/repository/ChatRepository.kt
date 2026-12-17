package io.github.bridgemouse.bacta.data.repository

import io.github.bridgemouse.bacta.data.network.BactaApi
import io.github.bridgemouse.bacta.data.network.ChatEvent
import io.github.bridgemouse.bacta.data.network.ChatMessageDto
import io.github.bridgemouse.bacta.data.network.ChatRequest
import io.github.bridgemouse.bacta.data.network.chatEvents
import io.github.bridgemouse.bacta.domain.Section
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

enum class ChatRole { User, Assistant }

/** [createdAt] is when the server stored it; null if the server's timestamp could not be read. */
data class ChatMessage(val role: ChatRole, val content: String, val section: Section?, val createdAt: Instant?)

/** A shortcut pill the owner configured on the server: [label] is shown, [prompt] is what gets sent. */
data class ChatSkill(val label: String, val prompt: String)

/** One conversation per UTC day, the same id the web app uses, so both clients continue the same thread. */
fun chatSessionId(clock: Clock): String = "chat-${clock.instant().atOffset(ZoneOffset.UTC).toLocalDate()}"

interface ChatRepository {
    suspend fun history(sessionId: String): Result<List<ChatMessage>>
    suspend fun skills(): Result<List<ChatSkill>>

    /** Emits the reply as it is written. Throws [IOException] if the server cannot be reached or refuses the message. */
    fun send(sessionId: String, text: String, section: Section?): Flow<ChatEvent>
}

class DefaultChatRepository @Inject constructor(private val api: BactaApi) : ChatRepository {
    override suspend fun history(sessionId: String): Result<List<ChatMessage>> =
        resultOf { api.chatHistory(sessionId).mapNotNull { it.toDomain() } }

    override suspend fun skills(): Result<List<ChatSkill>> =
        resultOf { api.customSkills().skills.map { ChatSkill(it.label, it.prompt) } }

    override fun send(sessionId: String, text: String, section: Section?): Flow<ChatEvent> = flow {
        val response = api.chat(ChatRequest(text, sessionId, section?.key))
        val body = response.body()
        if (!response.isSuccessful || body == null) throw IOException("chat failed: HTTP ${response.code()}")
        body.use {
            for (event in chatEvents(it.source())) {
                currentCoroutineContext().ensureActive()
                emit(event)
            }
        }
    }.flowOn(Dispatchers.IO)
}

private fun ChatMessageDto.toDomain(): ChatMessage? {
    val parsedRole = when (role) {
        "user" -> ChatRole.User
        "assistant" -> ChatRole.Assistant
        else -> return null
    }
    return ChatMessage(parsedRole, content, Section.entries.firstOrNull { it.key == section }, createdAt?.let(::serverInstant))
}

/** SQLite stamps rows as `YYYY-MM-DD HH:MM:SS` in UTC; ISO strings are accepted too. */
private fun serverInstant(raw: String): Instant? =
    runCatching { Instant.parse(if (raw.contains('T')) raw else raw.replace(' ', 'T') + "Z") }.getOrNull()
