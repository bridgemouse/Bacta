package io.github.bridgemouse.bacta.data.network

import kotlin.test.assertEquals
import kotlin.test.assertNull
import okio.Buffer
import org.junit.Test

class ChatStreamTest {
    @Test
    fun aJsonStringIsATextDelta() = assertEquals(ChatEvent.Text("Hello, "), parseChatLine("""data: "Hello, """"))

    @Test
    fun escapesInADeltaAreDecoded() = assertEquals(ChatEvent.Text("a\nb \"c\""), parseChatLine("""data: "a\nb \"c\"""""))

    @Test
    fun aToolObjectIsAToolLabel() = assertEquals(ChatEvent.Tool("Reading the wiki"), parseChatLine("""data: {"tool":"Reading the wiki"}"""))

    @Test
    fun anErrorObjectIsAFailureWithTheServersMessage() = assertEquals(ChatEvent.Failure("Rate limited"), parseChatLine("""data: {"error":"Rate limited"}"""))

    @Test
    fun doneEndsTheStream() = assertEquals(ChatEvent.Done, parseChatLine("data: [DONE]"))

    @Test
    fun blankLinesCommentsAndMalformedPayloadsAreIgnored() {
        assertNull(parseChatLine(""))
        assertNull(parseChatLine(": keep-alive"))
        assertNull(parseChatLine("data: {not json"))
        assertNull(parseChatLine("data: 42"))
        assertNull(parseChatLine("""data: {"other":"x"}"""))
    }

    @Test
    fun readingStopsAtDoneAndSkipsNoise() {
        val body = Buffer().writeUtf8("data: {\"tool\":\"T\"}\n\n: ping\ndata: \"Hi\"\n\ndata: [DONE]\n\ndata: \"late\"\n\n")
        assertEquals(listOf(ChatEvent.Tool("T"), ChatEvent.Text("Hi")), chatEvents(body).toList())
    }

    @Test
    fun aStreamThatEndsWithoutDoneStillYieldsWhatArrived() {
        val body = Buffer().writeUtf8("data: \"Hi\"\n\n")
        assertEquals(listOf(ChatEvent.Text("Hi")), chatEvents(body).toList())
    }
}
