package io.github.bridgemouse.bacta.ui.chat

import io.github.bridgemouse.bacta.R
import io.github.bridgemouse.bacta.data.network.ChatEvent
import io.github.bridgemouse.bacta.data.repository.ChatMessage
import io.github.bridgemouse.bacta.data.repository.ChatRepository
import io.github.bridgemouse.bacta.data.repository.ChatRole
import io.github.bridgemouse.bacta.data.repository.ChatSkill
import io.github.bridgemouse.bacta.domain.Section
import io.github.bridgemouse.bacta.ui.UiText
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

private class FakeChat : ChatRepository {
    var history: Result<List<ChatMessage>> = Result.success(emptyList())
    var skills: Result<List<ChatSkill>> = Result.success(emptyList())
    var reply: (String) -> Flow<ChatEvent> = { flow { } }
    val sent = mutableListOf<Triple<String, String, Section?>>()
    var historyCalls = 0

    override suspend fun history(sessionId: String): Result<List<ChatMessage>> { historyCalls++; return history }
    override suspend fun skills() = skills
    override fun send(sessionId: String, text: String, section: Section?): Flow<ChatEvent> {
        sent += Triple(sessionId, text, section)
        return reply(text)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val now = Instant.parse("2026-12-16T21:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val chat = FakeChat()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm() = ChatViewModel(chat, clock)
    private fun stored(role: ChatRole, text: String, at: String? = "2026-12-16T20:00:00Z", section: Section? = null) =
        ChatMessage(role, text, section, at?.let(Instant::parse))

    @Test
    fun openingLoadsTodaysConversationAndTheSkillPills() = runTest {
        chat.history = Result.success(listOf(stored(ChatRole.User, "Hi", section = Section.Sleep), stored(ChatRole.Assistant, "Hello")))
        chat.skills = Result.success(listOf(ChatSkill("WEEK", "Summarize my week")))
        val vm = vm().apply { open() }

        assertEquals(listOf(ChatRole.User, ChatRole.Assistant), vm.state.value.messages.map { it.role })
        assertEquals(UiText.Literal("Hello"), vm.state.value.messages[1].text)
        assertEquals(Section.Sleep, vm.state.value.messages[0].section)
        assertEquals(listOf(ChatSkill("WEEK", "Summarize my week")), vm.state.value.skills)
    }

    @Test
    fun aHistoryThatFailsToLoadLeavesTheConversationAsItWas() = runTest {
        chat.history = Result.failure(IOException("down"))
        val vm = vm().apply { open() }
        assertTrue(vm.state.value.messages.isEmpty())
    }

    @Test
    fun sendingShowsTheQuestionAndTheReplyAsItIsWritten() = runTest {
        val events = Channel<ChatEvent>(Channel.UNLIMITED)
        chat.reply = { events.consumeAsFlow() }
        val vm = vm()

        vm.send("How is my HRV?", Section.Recovery)
        assertTrue(vm.state.value.streaming)
        assertEquals(listOf("chat-2026-12-16", "How is my HRV?", Section.Recovery), chat.sent.single().toList())
        assertEquals(listOf(ChatRole.User, ChatRole.Assistant), vm.state.value.messages.map { it.role })
        assertEquals(UiText.Literal(""), vm.state.value.messages[1].text)

        events.send(ChatEvent.Text("Up "))
        events.send(ChatEvent.Text("12%."))
        assertEquals(UiText.Literal("Up 12%."), vm.state.value.messages.last().text)

        events.close()
        assertFalse(vm.state.value.streaming)
    }

    @Test
    fun toolLabelsShowWhileMx4WorksAndKeepOnlyTheLastThree() = runTest {
        val events = Channel<ChatEvent>(Channel.UNLIMITED)
        chat.reply = { events.consumeAsFlow() }
        val vm = vm()
        vm.send("Plan today", null)

        listOf("a", "b", "c", "d").forEach { events.send(ChatEvent.Tool(it)) }
        assertEquals(listOf("b", "c", "d"), vm.state.value.tools)

        events.close()
        assertTrue(vm.state.value.tools.isEmpty())
    }

    @Test
    fun toolLabelsClearShortlyAfterTheFirstWords() = runTest {
        val events = Channel<ChatEvent>(Channel.UNLIMITED)
        chat.reply = { events.consumeAsFlow() }
        val vm = vm()
        vm.send("Plan today", null)

        events.send(ChatEvent.Tool("a"))
        events.send(ChatEvent.Text("Here"))
        assertEquals(listOf("a"), vm.state.value.tools)
        advanceTimeBy(ChatViewModel.TOOLS_LINGER_MS + 1)
        assertTrue(vm.state.value.tools.isEmpty())
        assertTrue(vm.state.value.streaming)
        events.close()
    }

    @Test
    fun aFailureFromTheServerReplacesTheReplyAndIsMarkedAsAFailure() = runTest {
        chat.reply = { flow { emit(ChatEvent.Failure("MX-4 is rate limited")) } }
        val vm = vm()
        vm.send("Hi", null)

        val reply = vm.state.value.messages.last()
        assertEquals(UiText.Literal("MX-4 is rate limited"), reply.text)
        assertTrue(reply.failed)
        assertFalse(vm.state.value.streaming)
    }

    @Test
    fun aLostConnectionSaysSoAndLeavesTheInputUsable() = runTest {
        chat.reply = { flow { throw IOException("reset") } }
        val vm = vm()
        vm.send("Hi", null)

        val reply = vm.state.value.messages.last()
        assertEquals(UiText.of(R.string.chat_connection_lost), reply.text)
        assertTrue(reply.failed)
        assertFalse(vm.state.value.streaming)
    }

    @Test
    fun blankMessagesAndMessagesWhileStreamingAreIgnored() = runTest {
        val events = Channel<ChatEvent>(Channel.UNLIMITED)
        chat.reply = { events.consumeAsFlow() }
        val vm = vm()

        vm.send("   ", null)
        assertTrue(chat.sent.isEmpty())

        vm.send("First", null)
        vm.send("Second", null)
        assertEquals(listOf("First"), chat.sent.map { it.second })
        events.close()
    }

    @Test
    fun theMessageIsTrimmedBeforeItIsSent() = runTest {
        val vm = vm()
        vm.send("  hello  ", null)
        assertEquals("hello", chat.sent.single().second)
    }

    @Test
    fun reopeningWhileAReplyIsStreamingDoesNotReplaceIt() = runTest {
        val events = Channel<ChatEvent>(Channel.UNLIMITED)
        chat.reply = { events.consumeAsFlow() }
        val vm = vm()
        vm.send("Hi", null)
        events.send(ChatEvent.Text("Partial"))

        vm.open()

        assertEquals(0, chat.historyCalls)
        assertEquals(UiText.Literal("Partial"), vm.state.value.messages.last().text)
        events.close()
    }

    @Test
    fun clearViewHidesEarlierMessagesAndTheyStayHiddenAfterAReload() = runTest {
        chat.history = Result.success(listOf(stored(ChatRole.User, "old", at = "2026-12-16T20:00:00Z")))
        val vm = vm().apply { open() }
        assertEquals(1, vm.state.value.messages.size)

        vm.clearView()
        assertTrue(vm.state.value.messages.isEmpty())

        chat.history = Result.success(listOf(
            stored(ChatRole.User, "old", at = "2026-12-16T20:00:00Z"),
            stored(ChatRole.User, "new", at = "2026-12-16T21:30:00Z"),
        ))
        vm.open()
        assertEquals(listOf(UiText.Literal("new")), vm.state.value.messages.map { it.text })
    }
}
