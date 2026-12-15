package uz.gapir.app.ui.note

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.gapir.app.R
import uz.gapir.app.share.copyText
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.LanguagesScreen
import uz.gapir.app.ui.LocalContainer
import uz.gapir.app.ui.Navigator
import uz.gapir.app.ui.common.LanguagePicker
import uz.gapir.app.ui.common.dateTime
import uz.gapir.app.ui.common.duration
import uz.gapir.app.ui.common.languageLabel
import uz.gapir.app.ui.kit.Alert
import uz.gapir.app.ui.kit.AlertButton
import uz.gapir.app.ui.kit.BackAction
import uz.gapir.app.ui.kit.ButtonRole
import uz.gapir.app.ui.kit.IconAction
import uz.gapir.app.ui.kit.Menu
import uz.gapir.app.ui.kit.MenuItem
import uz.gapir.app.ui.kit.NavigationBar
import uz.gapir.app.ui.kit.PrimaryButton
import uz.gapir.app.ui.kit.TextAction
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.LanguageMode
import uz.gapir.core.ModelState
import uz.gapir.core.Note
import uz.gapir.core.Word
import uz.gapir.core.paragraphs
import uz.gapir.core.plainText
import uz.gapir.core.processed

@Composable
fun NoteDetails(navigator: Navigator, id: String) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val colors = Gapir.colors
    val summaries by container.notes.notes.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val modelStates by container.models.states.collectAsStateWithLifecycle()
    val summary = summaries.firstOrNull { it.id == id }
    val loaded by produceState<Note?>(null, id, summary) { value = container.notes.load(id) }
    var draft by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var shareMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var pickLanguage by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val collapsed by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 60 } }

    val note = loaded ?: return Box(Modifier.fillMaxSize().background(colors.grouped))
    val audio = remember(id) { container.notes.audioFile(id) }
    val player = remember(audio) { runCatching { NotePlayer(audio) }.getOrNull() }
    DisposableEffect(player) { onDispose { player?.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player?.pause() }
    LaunchedEffect(player?.playing) {
        while (player?.playing == true) {
            player.refresh()
            delay(50)
        }
    }

    val words = remember(note, settings.textProcessors) { note.words.processed(note.language, settings.textProcessors) }
    val text = note.editedText ?: words.plainText()
    val generated = words.paragraphs().joinToString("\n\n") { it.plainText() }
    val content = NoteContent(note, text, words, audio)

    fun save(updated: Note) {
        container.scope.launch { container.notes.save(updated) }
    }

    fun retranscribe() {
        if (container.files.state.value.active) {
            Toast.makeText(context, R.string.busy, Toast.LENGTH_SHORT).show()
        } else {
            pickLanguage = true
        }
    }

    val title = note.sourceName ?: dateTime(note.createdAt)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 44.dp
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(colors.grouped)) {
        val editing = draft
        if (editing != null) {
            BasicTextField(
                editing,
                onValueChange = { draft = it },
                textStyle = Gapir.type.reading,
                cursorBrush = SolidColor(colors.tint),
                modifier = Modifier.fillMaxSize().imePadding().padding(top = top + 8.dp, start = 20.dp, end = 20.dp, bottom = 16.dp),
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(top = top, bottom = bottom + if (player != null) 170.dp else 24.dp),
            ) {
                item(key = "title") {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 18.dp)) {
                        Text(title, style = Gapir.type.title1, maxLines = 3)
                        val meta = listOfNotNull(
                            dateTime(note.createdAt).takeIf { note.sourceName != null },
                            duration(note.durationMs),
                            note.language.ifEmpty { null }?.let { languageLabel(it) },
                            stringResource(R.string.edited).takeIf { note.editedText != null },
                        ).joinToString("  ·  ")
                        Text(meta, style = Gapir.type.subheadline, color = colors.secondaryLabel, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                when {
                    note.editedText != null -> item(key = "edited") {
                        Text(note.editedText.orEmpty(), style = Gapir.type.reading, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                    words.isEmpty() -> item(key = "empty") {
                        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.not_transcribed), style = Gapir.type.body, color = colors.secondaryLabel)
                            PrimaryButton(stringResource(R.string.transcribe), ::retranscribe, Modifier.padding(top = 16.dp))
                        }
                    }
                    else -> transcript(words, player)
                }
            }
        }

        NavigationBar(
            backgroundAlpha = if (collapsed || editing != null) 1f else 0f,
            leading = {
                if (editing != null) {
                    TextAction(stringResource(R.string.cancel), { draft = null })
                } else {
                    BackAction(stringResource(R.string.recordings), navigator::back)
                }
            },
            actions = {
                if (editing != null) {
                    TextAction(stringResource(R.string.done), {
                        save(note.copy(editedText = editing.trim().takeIf { it != generated }))
                        draft = null
                    }, bold = true)
                    return@NavigationBar
                }
                Box {
                    IconAction(AppIcons.Share, stringResource(R.string.share), { shareMenu = true })
                    Menu(
                        shareMenu,
                        { shareMenu = false },
                        noteActions.map { action -> MenuItem(action.label(context), action.icon) { action.run(context, content) } },
                    )
                }
                Box {
                    IconAction(AppIcons.More, stringResource(R.string.more), { moreMenu = true })
                    Menu(
                        moreMenu,
                        { moreMenu = false },
                        listOfNotNull(
                            MenuItem(stringResource(R.string.edit), AppIcons.Pencil) {
                                player?.pause()
                                draft = note.editedText ?: generated
                            },
                            MenuItem(stringResource(R.string.retranscribe), AppIcons.Globe, onClick = ::retranscribe),
                            MenuItem(stringResource(R.string.restore_original), AppIcons.Back) { save(note.copy(editedText = null)) }
                                .takeIf { note.editedText != null },
                            MenuItem(stringResource(R.string.delete), AppIcons.Trash, destructive = true) { confirmDelete = true },
                        ),
                    )
                }
            },
        ) {
            if (collapsed && editing == null) Text(title, style = Gapir.type.headline, maxLines = 1)
        }

        if (player != null && editing == null) {
            PlayerBar(player, onCopy = { copyText(context, text) }, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }

    if (pickLanguage) {
        LanguagePicker(
            installed = container.models.catalog.models.filter { modelStates[it.id] == ModelState.Installed },
            selected = null,
            onSelect = { mode ->
                pickLanguage = false
                if (mode is LanguageMode.Fixed) container.files.retranscribe(id, mode.choice)
            },
            onMore = {
                pickLanguage = false
                navigator.open(LanguagesScreen)
            },
            onDismiss = { pickLanguage = false },
        )
    }
    if (confirmDelete) {
        Alert(
            title = stringResource(R.string.delete_note_question),
            message = stringResource(R.string.delete_note_text),
            buttons = listOf(
                AlertButton(stringResource(R.string.cancel), ButtonRole.Cancel) { confirmDelete = false },
                AlertButton(stringResource(R.string.delete), ButtonRole.Destructive) {
                    confirmDelete = false
                    player?.pause()
                    navigator.back()
                    container.scope.launch { container.notes.delete(id) }
                },
            ),
            onDismiss = { confirmDelete = false },
        )
    }
}

private fun LazyListScope.transcript(words: List<Word>, player: NotePlayer?) {
    val paragraphs = words.paragraphs()
    items(paragraphs.size, key = { "p$it" }) { index ->
        val paragraph = paragraphs[index]
        val current by remember(words, player) {
            derivedStateOf {
                val position = player?.position ?: 0
                if (position == 0) null else words.lastOrNull { !it.isBreak && it.start * 1000 <= position }
            }
        }
        val highlight = current?.let { word -> paragraph.indexOfFirst { it === word } } ?: -1
        Paragraph(paragraph, highlight) { word ->
            player?.seek((word.start * 1000).toInt())
            player?.play()
        }
    }
}

@Composable
private fun Paragraph(words: List<Word>, highlight: Int, onWord: (Word) -> Unit) {
    val (text, ranges) = remember(words) {
        val builder = StringBuilder()
        val ranges = words.map { word ->
            if (!word.joined && builder.isNotEmpty()) builder.append(' ')
            val start = builder.length
            builder.append(word.text)
            start until builder.length
        }
        builder.toString() to ranges
    }
    val background = Gapir.colors.tint.copy(alpha = 0.16f)
    val color = Gapir.colors.tint
    val styled = remember(text, highlight, background) {
        buildAnnotatedString {
            append(text)
            ranges.getOrNull(highlight)?.let {
                addStyle(SpanStyle(color = color, background = background), it.first, it.last + 1)
            }
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val click by rememberUpdatedState(onWord)
    Text(
        styled,
        style = Gapir.type.reading,
        onTextLayout = { layout = it },
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp).pointerInput(words) {
            detectTapGestures { tap ->
                val offset = layout?.getOffsetForPosition(tap) ?: return@detectTapGestures
                val index = ranges.indexOfFirst { offset >= it.first && offset <= it.last + 1 }
                if (index >= 0) click(words[index])
            }
        },
    )
}
