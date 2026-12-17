package io.github.bridgemouse.bacta.data.repository

import io.github.bridgemouse.bacta.data.network.ChatEvent
import io.github.bridgemouse.bacta.data.network.FakeSessionStore
import io.github.bridgemouse.bacta.data.network.ServerConfig
import io.github.bridgemouse.bacta.data.network.SessionCookieJar
import io.github.bridgemouse.bacta.data.network.SessionEvents
import io.github.bridgemouse.bacta.data.network.createBactaApi
import io.github.bridgemouse.bacta.data.network.createHttpClient
import io.github.bridgemouse.bacta.domain.Section
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Interceptor
import org.junit.After
import org.junit.Before
import org.junit.Test

class ChatRepositoryTest {
    private val server = MockWebServer()
    private lateinit var repo: DefaultChatRepository
    private val seenReadTimeouts = mutableListOf<Pair<String, Int>>()

    @Before
    fun setUp() {
        server.start()
        val client = createHttpClient(ServerConfig(listOf(server.url("/"))), SessionCookieJar(FakeSessionStore()), SessionEvents())
            .newBuilder()
            .addInterceptor(Interceptor { chain ->
                seenReadTimeouts += chain.request().url.encodedPath to chain.readTimeoutMillis()
                chain.proceed(chain.request())
            })
            .build()
        repo = DefaultChatRepository(createBactaApi(client))
    }

    @After
    fun tearDown() = server.close()

    private fun json(body: String, code: Int = 200) =
        MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()

    private fun sse(body: String) =
        MockResponse.Builder().code(200).addHeader("Content-Type", "text/event-stream").body(body).build()

    @Test
    fun theSessionIsTheUtcDayLikeTheWebApp() {
        val late = Clock.fixed(Instant.parse("2026-12-16T23:30:00-05:00"), ZoneId.of("America/New_York"))
        assertEquals("chat-2026-12-17", chatSessionId(late))
    }

    @Test
    fun historyDecodesRolesSectionsAndServerTimestamps() = runTest {
        server.enqueue(json("""[{"role":"user","content":"Hi","section":"sleep","created_at":"2026-12-16 21:05:09"},{"role":"assistant","content":"Hello","created_at":"2026-12-16T21:05:12.000Z"}]"""))
        val messages = repo.history("chat-2026-12-16").getOrThrow()

        assertEquals("/api/mx4/chat/chat-2026-12-16", server.takeRequest().url.encodedPath)
        assertEquals(listOf(ChatRole.User, ChatRole.Assistant), messages.map { it.role })
        assertEquals(Section.Sleep, messages[0].section)
        assertNull(messages[1].section)
        assertEquals(Instant.parse("2026-12-16T21:05:09Z"), messages[0].createdAt)
        assertEquals(Instant.parse("2026-12-16T21:05:12Z"), messages[1].createdAt)
    }

    @Test
    fun historyDropsRowsWithAnUnknownRole() = runTest {
        server.enqueue(json("""[{"role":"system","content":"x","created_at":"2026-12-16 21:05:09"},{"role":"user","content":"Hi","created_at":"2026-12-16 21:05:10"}]"""))
        assertEquals(listOf("Hi"), repo.history("s").getOrThrow().map { it.content })
    }

    @Test
    fun historyFailureIsAResultNotAThrow() = runTest {
        server.enqueue(json("nope", code = 500))
        assertTrue(repo.history("s").isFailure)
    }

    @Test
    fun skillsAreTheCustomPromptPills() = runTest {
        server.enqueue(json("""{"skills":[{"label":"WEEK","prompt":"Summarize my week"}]}"""))
        assertEquals(listOf(ChatSkill("WEEK", "Summarize my week")), repo.skills().getOrThrow())
        assertEquals("/api/settings/custom-skills", server.takeRequest().url.encodedPath)
    }

    @Test
    fun sendPostsTheMessageAndStreamsEventsInOrder() = runTest {
        server.enqueue(sse("data: {\"tool\":\"Checking HRV\"}\n\ndata: \"Hel\"\n\ndata: \"lo\"\n\ndata: [DONE]\n\n"))
        val events = repo.send("chat-2026-12-16", "How is my HRV?", Section.Recovery).toList()

        assertEquals(listOf(ChatEvent.Tool("Checking HRV"), ChatEvent.Text("Hel"), ChatEvent.Text("lo")), events)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/mx4/chat", request.url.encodedPath)
        assertEquals("""{"message":"How is my HRV?","sessionId":"chat-2026-12-16","section":"recovery"}""", request.body?.utf8())
    }

    @Test
    fun aMessageWithoutASectionOmitsIt() = runTest {
        server.enqueue(sse("data: [DONE]\n\n"))
        repo.send("s", "Hi", null).toList()
        assertEquals("""{"message":"Hi","sessionId":"s"}""", server.takeRequest().body?.utf8())
    }

    @Test
    fun aServerErrorSurfacesAsAnIoFailureOfTheFlow() = runTest {
        server.enqueue(json("""{"error":"x"}""", code = 500))
        assertFailsWith<IOException> { repo.send("s", "Hi", null).toList() }
    }

    @Test
    fun theChatRequestWaitsLongerThanOrdinaryOnes() = runTest {
        server.enqueue(sse("data: [DONE]\n\n"))
        server.enqueue(json("[]"))
        repo.send("s", "Hi", null).toList()
        repo.history("s")

        val (chat, other) = seenReadTimeouts
        assertEquals("/api/mx4/chat", chat.first)
        assertTrue(chat.second >= TimeUnit.SECONDS.toMillis(60), "chat read timeout was ${chat.second} ms")
        assertTrue(other.second < chat.second)
    }
}
