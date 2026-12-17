package io.github.bridgemouse.bacta.data.network

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okio.BufferedSource

/** What the chat endpoint streams: reply text as it is written, the label of the tool MX-4 is using, or a failure the server reports. */
sealed interface ChatEvent {
    data class Text(val delta: String) : ChatEvent
    data class Tool(val label: String) : ChatEvent
    data class Failure(val message: String) : ChatEvent
    data object Done : ChatEvent
}

private const val DATA_PREFIX = "data: "
private const val DONE_MARKER = "[DONE]"

/** One server-sent-events line: a JSON string is text, `{"tool"}` and `{"error"}` are the object forms. Anything else is ignored. */
fun parseChatLine(line: String): ChatEvent? {
    if (!line.startsWith(DATA_PREFIX)) return null
    val data = line.removePrefix(DATA_PREFIX)
    if (data == DONE_MARKER) return ChatEvent.Done
    val element: JsonElement = runCatching { BactaJson.parseToJsonElement(data) }.getOrNull() ?: return null
    return when {
        element is JsonPrimitive && element.isString -> ChatEvent.Text(element.content)
        element is JsonObject -> {
            (element["tool"] as? JsonPrimitive)?.contentOrNull?.let { ChatEvent.Tool(it) }
                ?: (element["error"] as? JsonPrimitive)?.contentOrNull?.let { ChatEvent.Failure(it) }
        }
        else -> null
    }
}

/** Reads events as they arrive and stops at the server's `[DONE]`; a stream that just ends yields what it delivered. */
fun chatEvents(source: BufferedSource): Sequence<ChatEvent> = sequence {
    while (true) {
        val line = source.readUtf8Line() ?: break
        val event = parseChatLine(line) ?: continue
        if (event == ChatEvent.Done) break
        yield(event)
    }
}
