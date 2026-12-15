package uz.gapir.app.ui.home

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.gapir.app.R
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.app.ui.common.styledWords
import uz.gapir.core.DictationPhase
import uz.gapir.core.DictationState
import uz.gapir.core.TextProcessor
import uz.gapir.core.paragraphs
import uz.gapir.core.processed

@Composable
fun TranscriptView(state: DictationState, processors: List<TextProcessor>, modifier: Modifier = Modifier) {
    val language = state.language.orEmpty()
    val transcript = state.transcript
    val committed = remember(transcript.committed, language, processors) {
        transcript.committed.processed(language, processors).paragraphs()
    }
    val open = transcript.open.processed(language, processors)
    val tail = transcript.tail.processed(language, processors)
    val scroll = rememberScrollState()
    var follow by remember { mutableStateOf(true) }
    val dragged by scroll.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) follow = false }
    LaunchedEffect(scroll) {
        snapshotFlow { !scroll.isScrollInProgress && scroll.maxValue - scroll.value < 100 }
            .collect { atEnd -> if (atEnd) follow = true }
    }
    LaunchedEffect(scroll.maxValue) { if (follow) scroll.animateScrollTo(scroll.maxValue) }

    val style = Gapir.type.reading.copy(fontSize = 21.sp, lineHeight = 31.sp)
    val openStyle = SpanStyle(color = Gapir.colors.label.copy(alpha = 0.7f))
    val tailStyle = SpanStyle(color = Gapir.colors.secondaryLabel)

    SelectionContainer(modifier) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val newParagraph = transcript.committed.lastOrNull()?.isBreak == true
            val finished = if (newParagraph) committed else committed.dropLast(1)
            for (paragraph in finished) Text(styledWords(paragraph to null), style = style)
            val last = if (newParagraph) emptyList() else committed.lastOrNull().orEmpty()
            val live = styledWords(last to null, open to openStyle, tail to tailStyle)
            if (live.isNotEmpty()) {
                Text(live, style = style)
            } else if (state.phase == DictationPhase.Recording && finished.isEmpty()) {
                Text(stringResource(R.string.listening), style = style, color = Gapir.colors.secondaryLabel)
            }
        }
    }
}
