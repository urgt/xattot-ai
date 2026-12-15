package uz.gapir.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class FilePhase { Idle, Decoding, Detecting, Transcribing }

data class FileState(
    val phase: FilePhase = FilePhase.Idle,
    val name: String = "",
    val progress: Float = 0f,
    val words: List<Word> = emptyList(),
    val language: String? = null,
    val suggestion: ModelInfo? = null,
    val noteId: String? = null,
    val error: DictationError? = null,
) {
    val active: Boolean get() = phase != FilePhase.Idle
}

/** Transcribes a recording: an imported file, or a saved note again in another language. */
class FileTranscriber(
    private val scope: CoroutineScope,
    private val engine: SpeechEngine,
    private val decoder: AudioDecoder,
    private val models: ModelStore,
    private val notes: NotesRepository,
    private val settings: SettingsStore,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutableState = MutableStateFlow(FileState())
    val state: StateFlow<FileState> = mutableState.asStateFlow()
    private var job: Job? = null

    fun transcribe(uri: String, name: String) = launch(name) {
        val id = notes.newId()
        val audio = notes.audioFile(id)
        var saved = false
        try {
            mutableState.update { it.copy(phase = FilePhase.Decoding) }
            decoder.decodeToWav(uri, audio) { p -> mutableState.update { it.copy(progress = p) } }
            val (language, words) = recognize(audio.let { AudioRange(it, 0, Wav.samples(it)) }, null)
            if (words.isEmpty()) return@launch finish(DictationError.NothingHeard)
            notes.save(
                Note(
                    id = id,
                    createdAt = clock(),
                    durationMs = Wav.samples(audio) * 1000 / SAMPLE_RATE,
                    language = language,
                    source = NoteSource.File,
                    sourceName = name,
                    words = words,
                ),
            )
            saved = true
            finish(noteId = id)
        } finally {
            if (!saved) withContext(NonCancellable) { notes.delete(id) }
        }
    }

    fun retranscribe(noteId: String, choice: LanguageChoice) = launch("") {
        val note = notes.load(noteId) ?: return@launch finish()
        val audio = notes.audioFile(noteId)
        val (language, words) = recognize(AudioRange(audio, 0, Wav.samples(audio)), choice)
        if (words.isEmpty()) return@launch finish(DictationError.NothingHeard)
        notes.save(note.copy(language = language, words = words, editedText = null))
        finish(noteId = noteId)
    }

    fun cancel() {
        job?.cancel()
        mutableState.value = FileState()
    }

    fun reset() {
        if (!state.value.active) mutableState.value = FileState()
    }

    private fun launch(name: String, block: suspend CoroutineScope.() -> Unit) {
        if (state.value.active) return
        mutableState.value = FileState(phase = FilePhase.Detecting, name = name)
        job = scope.launch(io) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                finish(DictationError.Failed(e.message ?: e.javaClass.simpleName))
            }
        }
    }

    private fun finish(error: DictationError? = null, noteId: String? = null) {
        mutableState.update { it.copy(phase = FilePhase.Idle, error = error, noteId = noteId) }
    }

    private suspend fun recognize(audio: AudioRange, forced: LanguageChoice?): Pair<String, List<Word>> {
        val preferences = settings.settings.value
        val choice = forced ?: choose(audio, preferences)
        val files = models.files(choice.modelId) ?: error("model ${choice.modelId} is missing")
        val config = RecognitionConfig(files, listOf(choice.code), preferences.beam, preferences.lowPower)
        mutableState.update { it.copy(phase = FilePhase.Transcribing, progress = 0f, language = choice.code) }
        val words = mutableListOf<Word>()
        var start = 0L
        while (start < audio.count) {
            var end = audio.count
            if (audio.count - start > SEGMENT + SEARCH) {
                end = engine.splitPoint(AudioRange(audio.file, audio.start + start + SEGMENT - SEARCH, 2L * SEARCH)) - audio.start
            }
            val offset = start.toFloat() / SAMPLE_RATE
            engine.transcribe(AudioRange(audio.file, audio.start + start, end - start), config).collect { piece ->
                words += piece.words.shifted(offset)
                val done = (offset + piece.position) * SAMPLE_RATE / audio.count
                mutableState.update {
                    if (it.active) it.copy(words = words.toList(), progress = done.coerceIn(0f, 1f)) else it
                }
            }
            start = end
        }
        return choice.code to words
    }

    private suspend fun choose(audio: AudioRange, preferences: Settings): LanguageChoice {
        val installed = models.installed()
        fun usable(choice: LanguageChoice?) = choice?.takeIf { c -> installed.any { it.id == c.modelId } }
        (preferences.languageMode as? LanguageMode.Fixed)?.let { mode -> usable(mode.choice)?.let { return it } }
        val fallback = usable(preferences.lastDetected)
            ?: LanguagePolicy.defaultChoice(installed, preferences.uzbekVariant)
            ?: error("no model installed")
        if (preferences.languageMode != LanguageMode.Auto) return fallback
        val lid = models.files(fallback.modelId)?.languageId ?: return fallback
        mutableState.update { it.copy(phase = FilePhase.Detecting) }
        val head = Wav.read(audio.file, audio.start, minOf(audio.count, SAMPLE_RATE * 90L).toInt())
        val guess = engine.identifyLanguage(lid, head, 0.5f, 30f) ?: return fallback
        return when (val d = LanguagePolicy.detect(guess, 0.5f, installed, models.catalog.models, preferences.uzbekVariant)) {
            is Detection.Use -> d.choice
            is Detection.Missing -> fallback.also { mutableState.update { it.copy(suggestion = d.model) } }
            Detection.Unsure -> fallback
        }
    }

    private companion object {
        const val SEGMENT = SAMPLE_RATE * 600L
        const val SEARCH = SAMPLE_RATE * 15
    }
}
