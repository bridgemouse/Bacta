package io.github.bridgemouse.bacta.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.bridgemouse.bacta.data.repository.ChatRole
import io.github.bridgemouse.bacta.data.repository.ChatSkill
import io.github.bridgemouse.bacta.domain.Section
import io.github.bridgemouse.bacta.ui.UiText
import io.github.bridgemouse.bacta.R
import io.github.bridgemouse.bacta.ui.designsystem.BactaPalette
import io.github.bridgemouse.bacta.ui.designsystem.BactaTheme

private fun user(text: String, section: Section? = null) = ChatBubble(ChatRole.User, UiText.Literal(text), section)
private fun reply(text: String, section: Section? = null, failed: Boolean = false) =
    ChatBubble(ChatRole.Assistant, UiText.Literal(text), section, failed = failed)

@Composable
private fun Frame(state: ChatUiState, section: Section = Section.Home, draft: String = "") = BactaTheme {
    Box(Modifier.fillMaxSize().background(BactaPalette.Base)) {
        AskSheetContent(state, BactaPalette.accent(section), rememberTextFieldState(draft), onSend = {}, onClearView = {}, onClose = {})
    }
}

@Preview(widthDp = 411, heightDp = 800, showBackground = true, backgroundColor = 0xFF0F1117)
@Composable
private fun AskEmptyWithSkills() = Frame(ChatUiState(skills = listOf(ChatSkill("WEEK REVIEW", "x"), ChatSkill("RACE PREP", "y"))))

@Preview(widthDp = 411, heightDp = 800, showBackground = true, backgroundColor = 0xFF0F1117)
@Composable
private fun AskConversation() = Frame(
    ChatUiState(
        messages = listOf(
            user("How is my recovery trending?", Section.Recovery),
            reply(
                "## Recovery\nSynthetic readout for layout only.\n- **HRV** is steady across the week\n- Body battery recovers *fully* overnight\n\nNothing here needs action.",
                Section.Recovery,
            ),
            user("Why is my HRV up?", Section.Recovery),
            reply("Checking the trend", Section.Recovery),
        ),
        streaming = true,
        tools = listOf("Reading HRV history", "Checking sleep stages", "Cross-checking training load"),
    ),
    section = Section.Recovery,
    draft = "",
)

@Preview(widthDp = 411, heightDp = 800, showBackground = true, backgroundColor = 0xFF0F1117)
@Composable
private fun AskFailedReply() = Frame(
    ChatUiState(
        messages = listOf(
            user("Plan today's training", Section.Training),
            ChatBubble(ChatRole.Assistant, UiText.of(R.string.chat_connection_lost), Section.Training, failed = true),
        ),
    ),
    section = Section.Training,
    draft = "Try again",
)
