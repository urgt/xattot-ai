package uz.gapir.app.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.gapir.app.R
import uz.gapir.app.ui.AppIcons
import uz.gapir.app.ui.LanguagesScreen
import uz.gapir.app.ui.LocalContainer
import uz.gapir.app.ui.Navigator
import uz.gapir.app.ui.common.LanguagePicker
import uz.gapir.app.ui.common.duration
import uz.gapir.app.ui.common.errorText
import uz.gapir.app.ui.common.languageLabel
import uz.gapir.app.ui.common.processedText
import uz.gapir.app.ui.common.shortDate
import uz.gapir.app.ui.kit.Alert
import uz.gapir.app.ui.kit.AlertButton
import uz.gapir.app.ui.kit.ButtonRole
import uz.gapir.app.ui.kit.EmptyState
import uz.gapir.app.ui.kit.IconAction
import uz.gapir.app.ui.kit.LargeTitleScreen
import uz.gapir.app.ui.kit.Menu
import uz.gapir.app.ui.kit.MenuItem
import uz.gapir.app.ui.kit.SearchField
import uz.gapir.app.ui.kit.group
import uz.gapir.app.ui.kit.pressable
import uz.gapir.app.ui.screens
import uz.gapir.app.ui.theme.Gapir
import uz.gapir.core.DictationError
import uz.gapir.core.DictationPhase
import uz.gapir.core.LanguageMode
import uz.gapir.core.ModelState
import uz.gapir.core.NoteSource
import uz.gapir.core.NoteSummary
import uz.gapir.core.Settings

@Composable
fun Home(navigator: Navigator) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val dictation = container.dictation
    val state by dictation.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val modelStates by container.models.states.collectAsStateWithLifecycle()
    val notes by container.notes.notes.collectAsStateWithLifecycle()
    val installed = container.models.catalog.models.filter { modelStates[it.id] == ModelState.Installed }
    var pickLanguage by rememberSaveable { mutableStateOf(false) }
    var microphoneDenied by rememberSaveable { mutableStateOf(false) }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.granted(Manifest.permission.RECORD_AUDIO)) dictation.start() else microphoneDenied = true
    }
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) container.openFile(uri)
    }

    fun record() {
        if (installed.isEmpty()) return navigator.open(LanguagesScreen)
        if (context.granted(Manifest.permission.RECORD_AUDIO)) {
            dictation.start()
        } else {
            val wanted = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissions.launch(wanted.toTypedArray())
        }
    }

    LaunchedEffect(state.phase, state.noteId) {
        val id = state.noteId ?: return@LaunchedEffect
        if (state.phase == DictationPhase.Idle) {
            dictation.reset()
            navigator.openNote(id)
        }
    }
    KeepScreenOn(state.active)

    if (installed.isEmpty() && notes.isEmpty()) {
        Welcome(navigator, modelStates)
        return
    }

    Box(Modifier.fillMaxSize()) {
        Recordings(
            navigator,
            notes,
            settings,
            bottomBar = {
                RecordBar(
                    language = languageText(settings),
                    onLanguage = { pickLanguage = true },
                    onFile = { openDocument.launch(arrayOf("audio/*", "video/*", "application/ogg")) },
                    onRecord = ::record,
                )
            },
        )
        AnimatedVisibility(
            state.active,
            enter = fadeIn(),
            exit = fadeOut(),
        ) { Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) }
        AnimatedVisibility(
            state.active,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) { RecordSheet(state, settings, modelStates) }
    }

    if (pickLanguage) {
        LanguagePicker(
            installed = installed,
            selected = settings.languageMode,
            onSelect = { mode ->
                container.settings.update { it.copy(languageMode = mode) }
                pickLanguage = false
            },
            onMore = {
                pickLanguage = false
                navigator.open(LanguagesScreen)
            },
            onDismiss = { pickLanguage = false },
        )
    }
    val error = state.error.takeIf { !state.active && state.noteId == null }
    if (error != null || microphoneDenied) {
        val dismiss = {
            microphoneDenied = false
            dictation.reset()
        }
        Alert(
            title = when {
                microphoneDenied -> stringResource(R.string.microphone_title)
                error == DictationError.NothingHeard -> stringResource(R.string.error_nothing_heard)
                else -> stringResource(R.string.recording_failed)
            },
            message = when {
                microphoneDenied -> stringResource(R.string.microphone_denied)
                error == DictationError.NothingHeard -> stringResource(R.string.nothing_heard_text)
                else -> errorText(error!!)
            },
            buttons = listOf(AlertButton(stringResource(R.string.ok), ButtonRole.Cancel, dismiss)),
            onDismiss = dismiss,
        )
    }
}

@Composable
private fun languageText(settings: Settings): String = when (val mode = settings.languageMode) {
    is LanguageMode.Fixed -> languageLabel(mode.choice.code)
    LanguageMode.Auto -> stringResource(R.string.auto_language)
}

@Composable
private fun Recordings(navigator: Navigator, notes: List<NoteSummary>, settings: Settings, bottomBar: @Composable () -> Unit) {
    val container = LocalContainer.current
    var query by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf<NoteSummary?>(null) }
    val shown = notes.map { it to processedText(it.text, it.language, settings.textProcessors) }
        .filter { (note, text) ->
            query.isBlank() || text.contains(query.trim(), ignoreCase = true) ||
                note.sourceName?.contains(query.trim(), ignoreCase = true) == true
        }

    LargeTitleScreen(
        title = stringResource(R.string.recordings),
        actions = {
            for (screen in screens) {
                val icon = screen.icon ?: continue
                IconAction(icon, stringResource(screen.title), { navigator.open(screen) })
            }
        },
        bottomPadding = 120.dp,
        overlay = { Box(Modifier.align(Alignment.BottomCenter)) { bottomBar() } },
    ) {
        if (notes.isEmpty()) {
            item(key = "empty") {
                EmptyState(AppIcons.Waveform, stringResource(R.string.no_notes), stringResource(R.string.no_notes_text))
            }
            return@LargeTitleScreen
        }
        item(key = "search") {
            SearchField(query, { query = it }, stringResource(R.string.search), Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp))
        }
        group(shown, key = { it.first.id }) { (note, text) ->
            NoteRow(note, text, onClick = { navigator.openNote(note.id) }, onDelete = { deleting = note })
        }
    }

    deleting?.let { note ->
        Alert(
            title = stringResource(R.string.delete_note_question),
            message = stringResource(R.string.delete_note_text),
            buttons = listOf(
                AlertButton(stringResource(R.string.cancel), ButtonRole.Cancel) { deleting = null },
                AlertButton(stringResource(R.string.delete), ButtonRole.Destructive) {
                    deleting = null
                    container.scope.launch { container.notes.delete(note.id) }
                },
            ),
            onDismiss = { deleting = null },
        )
    }
}

private val sentenceEnd = Regex("(?<=[.!?…])\\s+")

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteRow(note: NoteSummary, text: String, onClick: () -> Unit, onDelete: () -> Unit) {
    val colors = Gapir.colors
    var menu by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val title = note.sourceName ?: text.split(sentenceEnd, limit = 2).first().take(80)
    val preview = if (note.sourceName != null) text else text.drop(title.length).trim()
    Box {
        Column(
            Modifier
                .fillMaxWidth()
                .background(if (pressed) colors.fill else Color.Transparent)
                .combinedClickable(source, null, onLongClick = { menu = true }, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 11.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title.ifEmpty { stringResource(R.string.not_transcribed) },
                    style = Gapir.type.headline,
                    maxLines = 1,
                    overflow = if (note.sourceName != null) TextOverflow.MiddleEllipsis else TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (note.source == NoteSource.File) {
                    Icon(AppIcons.Folder, null, Modifier.padding(start = 8.dp).size(16.dp), tint = colors.secondaryLabel)
                }
            }
            Row(Modifier.padding(top = 2.dp)) {
                Text(shortDate(note.createdAt), style = Gapir.type.subheadline, color = colors.label.copy(alpha = 0.7f))
                Text(
                    preview.ifEmpty { languageLabel(note.language).takeIf { note.language.isNotEmpty() }.orEmpty() },
                    style = Gapir.type.subheadline,
                    color = colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                Text(duration(note.durationMs), style = Gapir.type.subheadline, color = colors.secondaryLabel, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Menu(
            menu,
            onDismiss = { menu = false },
            items = listOf(MenuItem(stringResource(R.string.delete), AppIcons.Trash, destructive = true, onClick = onDelete)),
        )
    }
}

@Composable
private fun RecordBar(language: String, onLanguage: () -> Unit, onFile: () -> Unit, onRecord: () -> Unit) {
    val colors = Gapir.colors
    val separator = colors.separator
    Box(
        Modifier
            .fillMaxWidth()
            .background(colors.bar)
            .drawBehind { drawLine(separator, Offset(0f, 0f), Offset(size.width, 0f), 0.5.dp.toPx()) }
            .navigationBarsPadding()
            .height(108.dp),
    ) {
        BarAction(AppIcons.Folder, stringResource(R.string.file), onFile, Modifier.align(Alignment.CenterStart).padding(start = 20.dp))
        RecordButton(recording = false, onClick = onRecord, modifier = Modifier.align(Alignment.Center))
        BarAction(AppIcons.Globe, language, onLanguage, Modifier.align(Alignment.CenterEnd).padding(end = 20.dp))
    }
}

@Composable
private fun BarAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier.widthIn(min = 72.dp, max = 104.dp).pressable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, null, Modifier.size(26.dp), tint = Gapir.colors.tint)
        Text(
            label,
            style = Gapir.type.caption,
            fontWeight = FontWeight.Medium,
            color = Gapir.colors.tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun Context.granted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}
