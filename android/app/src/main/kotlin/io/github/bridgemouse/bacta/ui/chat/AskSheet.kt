package io.github.bridgemouse.bacta.ui.chat

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bridgemouse.bacta.R
import io.github.bridgemouse.bacta.data.repository.ChatRole
import io.github.bridgemouse.bacta.data.repository.ChatSkill
import io.github.bridgemouse.bacta.domain.Section
import io.github.bridgemouse.bacta.ui.asString
import io.github.bridgemouse.bacta.ui.designsystem.BactaPalette
import io.github.bridgemouse.bacta.ui.designsystem.JetBrainsMono
import io.github.bridgemouse.bacta.ui.designsystem.bactaTexture
import io.github.bridgemouse.bacta.ui.designsystem.components.MarkdownBlock
import io.github.bridgemouse.bacta.ui.designsystem.components.inlineMarkdown
import io.github.bridgemouse.bacta.ui.designsystem.components.markdownBlocks
import io.github.bridgemouse.bacta.ui.designsystem.textSecondary
import io.github.bridgemouse.bacta.ui.designsystem.viz.MX4Sigil
import io.github.bridgemouse.bacta.ui.designsystem.viz.SigilMood

private val Bubble = 14.dp
private val Tail = 4.dp

/** Ask MX-4: the conversation slides up over whatever screen the owner is on, in that section's accent. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskSheet(section: Section, onDismiss: () -> Unit) {
    val vm: ChatViewModel = hiltViewModel(LocalActivity.current as ComponentActivity)
    val state by vm.state.collectAsStateWithLifecycle()
    val input = rememberTextFieldState()
    LaunchedEffect(Unit) { vm.open() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BactaPalette.Base,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        AskSheetContent(
            state = state,
            accent = BactaPalette.accent(section),
            input = input,
            onSend = { vm.send(it, section) },
            onClearView = vm::clearView,
            onClose = onDismiss,
        )
    }
}

/** The sheet's body, with no view model, so every state can be previewed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskSheetContent(
    state: ChatUiState,
    accent: Color,
    input: TextFieldState,
    onSend: (String) -> Unit,
    onClearView: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Follow the reply as it is written: every new message and every new word keeps the end of the conversation in view.
    val tail = state.messages.lastOrNull()?.text?.let { (it as? io.github.bridgemouse.bacta.ui.UiText.Literal)?.value?.length } ?: 0
    LaunchedEffect(state.messages.size, tail) {
        if (state.messages.isNotEmpty()) {
            listState.scrollToItem(state.messages.size)
            listState.scrollBy(Float.MAX_VALUE)
        }
    }
    Column(modifier.fillMaxWidth().fillMaxHeight(0.88f).bactaTexture(accent).imePadding()) {
        Header(streaming = state.streaming, canClear = state.messages.isNotEmpty(), accent = accent, onClearView = onClearView, onClose = onClose)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Greeting(accent) }
            itemsIndexed(state.messages) { index, bubble ->
                val color = bubble.section?.let(BactaPalette::accent) ?: BactaPalette.Mx4
                if (bubble.role == ChatRole.User) {
                    UserBubble(bubble, color)
                } else {
                    val live = state.streaming && index == state.messages.lastIndex
                    AssistantBubble(bubble, color, live = live, tools = if (live) state.tools else emptyList())
                }
            }
            if (state.messages.isEmpty()) item { Suggestions(state.skills, accent, onSend) }
        }
        HorizontalDivider(color = BactaPalette.Line)
        InputBar(input, accent, canSend = !state.streaming, onSend = onSend)
    }
}

@Composable
private fun Header(streaming: Boolean, canClear: Boolean, accent: Color, onClearView: () -> Unit, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        MX4Sigil(if (streaming) SigilMood.Think else SigilMood.Transmit, 30.dp, color = accent)
        Column(Modifier.weight(1f).padding(start = 11.dp)) {
            Text(stringResource(R.string.chat_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = accent)
            Text(stringResource(R.string.chat_subtitle), style = MaterialTheme.typography.labelSmall, color = BactaPalette.TextMuted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (canClear) {
            Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClearView).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.chat_clear_view), style = MaterialTheme.typography.labelSmall, color = BactaPalette.TextMuted)
            }
        }
        val closeLabel = stringResource(R.string.cd_chat_close)
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClose).semantics { role = Role.Button; contentDescription = closeLabel },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(32.dp).border(1.dp, BactaPalette.Line, CircleShape).background(BactaPalette.Surface, CircleShape)) {
                val a = size.minDimension * 0.34f
                val c = Offset(size.width / 2, size.height / 2)
                val w = 2.dp.toPx()
                drawLine(BactaPalette.TextSecondary, c - Offset(a, a) * 0.6f, c + Offset(a, a) * 0.6f, w, StrokeCap.Round)
                drawLine(BactaPalette.TextSecondary, c + Offset(a, -a) * 0.6f, c + Offset(-a, a) * 0.6f, w, StrokeCap.Round)
            }
        }
    }
}

private val chatText: TextStyle @Composable get() = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono, fontSize = 13.sp, lineHeight = 21.sp)

@Composable
private fun Greeting(accent: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        MX4Sigil(SigilMood.Pleased, 26.dp, Modifier.padding(top = 2.dp), color = accent)
        Text(
            stringResource(R.string.chat_greeting),
            Modifier
                .widthIn(max = 320.dp)
                .background(accent.copy(alpha = 0.08f), RoundedCornerShape(Tail, Bubble, Bubble, Bubble))
                .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(Tail, Bubble, Bubble, Bubble))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            style = chatText,
            color = BactaPalette.Text,
        )
    }
}

@Composable
private fun UserBubble(bubble: ChatBubble, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Text(
            bubble.text.asString(),
            Modifier
                .widthIn(max = 300.dp)
                .background(color.copy(alpha = 0.15f), RoundedCornerShape(Bubble, Tail, Bubble, Bubble))
                .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(Bubble, Tail, Bubble, Bubble))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            style = chatText,
            color = BactaPalette.Text,
        )
    }
}

@Composable
private fun AssistantBubble(bubble: ChatBubble, color: Color, live: Boolean, tools: List<String>) {
    Column(Modifier.fillMaxWidth().semantics { if (live) liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MX4Sigil(if (live) SigilMood.Think else SigilMood.Pleased, 18.dp, color = color)
            Text(stringResource(R.string.chat_speaker), style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.6f))
        }
        Row(Modifier.height(IntrinsicSize.Min)) {
            Spacer(Modifier.width(2.dp).fillMaxHeight().background(color.copy(alpha = 0.25f)))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                tools.forEachIndexed { i, label -> ToolLine(label, color, active = i == tools.lastIndex) }
                if (tools.isNotEmpty() && bubble.text.asString().isNotEmpty()) Spacer(Modifier.height(7.dp))
                val text = bubble.text.asString()
                if (bubble.failed) {
                    Text(text, style = chatText, color = BactaPalette.Flag)
                } else {
                    Markdown(text, color)
                }
                if (live) Cursor(color)
            }
        }
    }
}

@Composable
private fun ToolLine(label: String, color: Color, active: Boolean) {
    Row(Modifier.padding(bottom = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (active) {
            Spacer(Modifier.size(5.dp).alpha(blink()).background(color, CircleShape))
        } else {
            Text(stringResource(R.string.bullet_dot), Modifier.width(5.dp), style = MaterialTheme.typography.labelSmall, color = BactaPalette.TextMuted)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) color.copy(alpha = 0.75f) else BactaPalette.TextMuted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
private fun Cursor(color: Color) {
    Spacer(Modifier.padding(start = 3.dp).size(width = 6.dp, height = 14.dp).alpha(blink()).background(color))
}

@Composable
private fun blink(): Float {
    val alpha by rememberInfiniteTransition(label = "blink").animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(keyframes { durationMillis = 1100; 1f at 0; 0f at 550 }, RepeatMode.Restart),
        label = "blink-alpha",
    )
    return alpha
}

@Composable
private fun Markdown(text: String, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        markdownBlocks(text).forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> Text(
                    block.text.uppercase(),
                    Modifier.padding(top = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (block.level == 2) accent else MaterialTheme.colorScheme.textSecondary,
                )
                is MarkdownBlock.Bullet -> Row {
                    Text(stringResource(R.string.bullet), Modifier.padding(end = 8.dp), style = chatText, color = accent)
                    Text(inlineMarkdown(block.text), style = chatText, color = BactaPalette.Text)
                }
                is MarkdownBlock.Paragraph -> Text(inlineMarkdown(block.text), style = chatText, color = BactaPalette.Text)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Suggestions(skills: List<ChatSkill>, accent: Color, onSend: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.chat_suggested), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = BactaPalette.TextMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(R.string.chat_prompt_recovery, R.string.chat_prompt_training, R.string.chat_prompt_hrv, R.string.chat_prompt_week).forEach { id ->
                val prompt = stringResource(id)
                Text(
                    prompt,
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(BactaPalette.Surface, RoundedCornerShape(24.dp))
                        .border(1.dp, BactaPalette.Line, RoundedCornerShape(24.dp))
                        .clickable(role = Role.Button) { onSend(prompt) }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.textSecondary,
                )
            }
        }
        if (skills.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                skills.forEach { skill ->
                    Text(
                        stringResource(R.string.chat_skill_pill, skill.label),
                        Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(accent.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
                            .clickable(role = Role.Button) { onSend(skill.prompt) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun InputBar(input: TextFieldState, accent: Color, canSend: Boolean, onSend: (String) -> Unit) {
    val ready = canSend && input.text.isNotBlank()
    fun submit() {
        if (!ready) return
        onSend(input.text.toString())
        input.clearText()
    }
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        BasicTextField(
            state = input,
            modifier = Modifier.weight(1f),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = BactaPalette.Text),
            cursorBrush = SolidColor(accent),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 4),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            onKeyboardAction = KeyboardActionHandler { submit() },
            decorator = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(BactaPalette.Surface, RoundedCornerShape(11.dp))
                        .border(1.dp, BactaPalette.Line, RoundedCornerShape(11.dp))
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (input.text.isEmpty()) {
                        Text(stringResource(R.string.chat_input_hint), style = MaterialTheme.typography.bodyLarge, color = BactaPalette.TextMuted)
                    }
                    inner()
                }
            },
        )
        val sendLabel = stringResource(R.string.cd_chat_send)
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = if (ready) 0.14f else 0.05f), RoundedCornerShape(11.dp))
                .border(1.dp, accent.copy(alpha = if (ready) 0.5f else 0.2f), RoundedCornerShape(11.dp))
                .clickable(enabled = ready, role = Role.Button, onClick = ::submit)
                .semantics { contentDescription = sendLabel },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(18.dp)) {
                val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val unit = size.width / 24f
                fun p(x: Float, y: Float) = Offset(x * unit, y * unit)
                drawLine(accent, p(6f, 18f), p(18f, 6f), stroke.width, stroke.cap)
                drawLine(accent, p(9f, 6f), p(18f, 6f), stroke.width, stroke.cap)
                drawLine(accent, p(18f, 6f), p(18f, 15f), stroke.width, stroke.cap)
            }
        }
    }
}
