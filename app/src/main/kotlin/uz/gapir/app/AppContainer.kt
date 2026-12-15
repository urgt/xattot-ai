package uz.gapir.app

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uz.gapir.core.DictationController
import uz.gapir.core.FileTranscriber
import uz.gapir.core.ModelStore
import uz.gapir.core.NotesRepository
import uz.gapir.core.Settings
import uz.gapir.core.SettingsStore
import uz.gapir.core.SpeechEngine
import uz.gapir.data.AndroidMicrophone
import uz.gapir.data.CatalogAssets
import uz.gapir.data.FileModelStore
import uz.gapir.data.FileNotesRepository
import uz.gapir.data.MediaAudioDecoder
import uz.gapir.data.PrefsSettingsStore
import uz.gapir.engine.NativeResamplers
import uz.gapir.engine.TinyAsrEngine

/** The app's object graph. Screens and services take everything from here. */
class AppContainer(private val app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val engine: SpeechEngine = TinyAsrEngine()
    val models: ModelStore = FileModelStore(File(app.noBackupFilesDir, "models"), CatalogAssets.load(app), scope)
    val notes: NotesRepository = FileNotesRepository(File(app.filesDir, "notes"), scope)
    val settings: SettingsStore = PrefsSettingsStore(app, Settings(lowPower = !engine.hasDotProduct))
    val dictation = DictationController(scope, engine, AndroidMicrophone(app), models, notes, settings)
    val files = FileTranscriber(scope, engine, MediaAudioDecoder(app, NativeResamplers), models, notes, settings)

    val work: Flow<Work?> = combine(dictation.state, files.state, models.states, Work::of).distinctUntilChanged()

    init {
        scope.launch(Dispatchers.Main) {
            work.map { it != null }.distinctUntilChanged().filter { it }.collect { WorkService.start(app) }
        }
    }

    fun currentWork(): Work? = Work.of(dictation.state.value, files.state.value, models.states.value)

    /** False if another file is being transcribed. */
    fun openFile(uri: Uri): Boolean {
        if (files.state.value.active) return false
        files.transcribe(uri.toString(), displayName(uri))
        return true
    }

    private fun displayName(uri: Uri): String = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment.orEmpty()
}
