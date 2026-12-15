package uz.gapir.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.log10
import kotlin.math.sqrt

enum class DictationPhase { Idle, Preparing, Recording, Paused, Finishing }

sealed interface DictationError {
    data object NoModel : DictationError
    data object NothingHeard : DictationError
    data class Failed(val message: String) : DictationError
}

data class LiveTranscript(
    val committed: List<Word> = emptyList(),
    val open: List<Word> = emptyList(),
    val tail: List<Word> = emptyList(),
) {
    val isEmpty: Boolean get() = committed.isEmpty() && open.isEmpty() && tail.isEmpty()

    fun apply(event: SpeechEvent): LiveTranscript = when (event) {
        is SpeechEvent.Commit -> LiveTranscript(committed + event.words)
        is SpeechEvent.Replace -> LiveTranscript(event.words)
        is SpeechEvent.Partial -> copy(open = event.open, tail = event.tail)
        is SpeechEvent.Language -> this
    }
}

data class DictationState(
    val phase: DictationPhase = DictationPhase.Idle,
    val transcript: LiveTranscript = LiveTranscript(),
    val language: String? = null,
    val detecting: Boolean = false,
    val suggestion: ModelInfo? = null,
    val noteId: String? = null,
    val error: DictationError? = null,
) {
    val active: Boolean get() = phase != DictationPhase.Idle
}

/** Microphone level 0..1; [sample] makes every reading a new value. */
data class Meter(val level: Float = 0f, val sample: Long = 0)

/** A live dictation: records, recognizes as you speak, and saves a note when stopped. */
class DictationController(
    private val scope: CoroutineScope,
    private val engine: SpeechEngine,
    private val microphone: Microphone,
    private val models: ModelStore,
    private val notes: NotesRepository,
    private val settings: SettingsStore,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutableState = MutableStateFlow(DictationState())
    val state: StateFlow<DictationState> = mutableState.asStateFlow()
    private val mutableMeter = MutableStateFlow(Meter())
    val meter: StateFlow<Meter> = mutableMeter.asStateFlow()
    private val mutableElapsed = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = mutableElapsed.asStateFlow()

    private var job: Job? = null

    @Volatile private var stopRequested = false
    @Volatile private var pauseRequested = false
    @Volatile private var discardRequested = false

    fun start() {
        if (state.value.active) return
        stopRequested = false
        pauseRequested = false
        discardRequested = false
        mutableElapsed.value = 0
        mutableState.value = DictationState(DictationPhase.Preparing)
        job = scope.launch {
            try {
                run()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                finish(DictationError.Failed(e.message ?: e.javaClass.simpleName))
            }
        }
    }

    fun pause() {
        if (state.value.phase != DictationPhase.Recording) return
        pauseRequested = true
        mutableState.update { it.copy(phase = DictationPhase.Paused) }
    }

    fun resume() {
        if (state.value.phase != DictationPhase.Paused) return
        pauseRequested = false
        mutableState.update { it.copy(phase = DictationPhase.Recording) }
    }

    fun stop() {
        if (!state.value.active) return
        stopRequested = true
        mutableState.update { it.copy(phase = DictationPhase.Finishing) }
    }

    fun discard() {
        discardRequested = true
        stop()
    }

    /** Back to a blank screen after a finished dictation. */
    fun reset() {
        if (!state.value.active) mutableState.value = DictationState()
    }

    private fun finish(error: DictationError? = null, noteId: String? = null) {
        mutableMeter.value = Meter()
        mutableState.update {
            it.copy(phase = DictationPhase.Idle, detecting = false, error = error, noteId = noteId)
        }
    }

    private suspend fun run() {
        val preferences = settings.settings.value
        val installed = models.installed()
        val auto = preferences.languageMode == LanguageMode.Auto
        var choice = initialChoice(preferences, installed) ?: return finish(DictationError.NoModel)
        val id = notes.newId()
        val audio = notes.audioFile(id)
        var samples = 0L
        var saved = false
        val chunks = Channel<FloatArray>(Channel.UNLIMITED)
        try {
            coroutineScope {
                launch(io) {
                    microphone.open().use { stream ->
                        WavWriter(audio).use { writer ->
                            record(stream, writer, chunks)
                            samples = writer.samples
                        }
                    }
                    chunks.close()
                }
                choice = recognize(choice, auto, installed, chunks)
            }
            val transcript = state.value.transcript
            when {
                discardRequested -> {
                    mutableState.value = DictationState(DictationPhase.Finishing)
                    finish()
                }
                transcript.committed.isEmpty() -> finish(DictationError.NothingHeard)
                else -> {
                    notes.save(
                        Note(
                            id = id,
                            createdAt = clock(),
                            durationMs = samples * 1000 / SAMPLE_RATE,
                            language = choice.code,
                            source = NoteSource.Microphone,
                            words = transcript.committed,
                        ),
                    )
                    saved = true
                    finish(noteId = id)
                }
            }
        } finally {
            if (!saved) withContext(NonCancellable) { notes.delete(id) }
        }
    }

    private fun initialChoice(preferences: Settings, installed: List<ModelInfo>): LanguageChoice? {
        fun usable(choice: LanguageChoice?) = choice?.takeIf { c -> installed.any { it.id == c.modelId } }
        val wanted = when (val mode = preferences.languageMode) {
            is LanguageMode.Fixed -> usable(mode.choice)
            LanguageMode.Auto -> usable(preferences.lastDetected)
        }
        return wanted ?: LanguagePolicy.defaultChoice(installed, preferences.uzbekVariant)
    }

    private suspend fun recording(choice: LanguageChoice): LiveSession {
        val preferences = settings.settings.value
        val files = models.files(choice.modelId) ?: throw IOException("model ${choice.modelId} is missing")
        val config = RecognitionConfig(files, listOf(choice.code), preferences.beam, preferences.lowPower)
        return engine.openSession(config)
    }

    private suspend fun recognize(
        initial: LanguageChoice,
        auto: Boolean,
        installed: List<ModelInfo>,
        chunks: Channel<FloatArray>,
    ): LanguageChoice {
        var choice = initial
        var session = recording(choice)
        try {
            val lid = models.files(choice.modelId)?.languageId
            var probe = lid?.takeIf { auto && canSwitch(installed) }?.let { LanguageProbe(engine, it) }
            mutableState.update {
                val phase = if (it.phase == DictationPhase.Preparing) DictationPhase.Recording else it.phase
                it.copy(phase = phase, language = choice.code, detecting = probe != null)
            }

            suspend fun switch(detection: Detection, recorded: FloatArray) {
                when (detection) {
                    is Detection.Use -> {
                        settings.update { it.copy(lastDetected = detection.choice) }
                        mutableState.update { it.copy(suggestion = null) }
                        if (detection.choice == choice) return
                        val next = recording(detection.choice)
                        session.close()
                        session = next
                        choice = detection.choice
                        mutableState.update { it.copy(language = choice.code, transcript = LiveTranscript()) }
                        for (start in recorded.indices step SAMPLE_RATE) {
                            apply(session.push(recorded.copyOfRange(start, minOf(start + SAMPLE_RATE, recorded.size))))
                        }
                    }
                    is Detection.Missing -> mutableState.update { it.copy(suggestion = detection.model) }
                    Detection.Unsure -> Unit
                }
            }

            fun decide(confirmed: Boolean): (LanguageGuess, Float) -> Detection = { guess, minProbability ->
                LanguagePolicy.detect(
                    guess,
                    if (confirmed) maxOf(minProbability, 0.8f) else minProbability,
                    installed,
                    models.catalog.models,
                    settings.settings.value.uzbekVariant,
                )
            }

            for (first in chunks) {
                val batch = drain(first, chunks)
                apply(session.push(batch))
                probe?.let { p ->
                    p.add(batch)
                    p.check(decide(p.confirmed))?.let { switch(it, p.recorded()) }
                    if (p.done) {
                        probe = null
                        mutableState.update { it.copy(detecting = false) }
                    } else if (p.confirmed) {
                        mutableState.update { it.copy(detecting = false) }
                    }
                }
            }
            if (!discardRequested) {
                probe?.let { p -> p.finalCheck(decide(p.confirmed))?.let { switch(it, p.recorded()) } }
                apply(session.finish())
            }
        } finally {
            session.close()
        }
        return choice
    }

    private fun canSwitch(installed: List<ModelInfo>): Boolean =
        installed.flatMap { it.baseLanguages }.distinct().size > 1

    /** Joins the chunks that arrived while the recognizer was busy, so it can catch up. */
    private fun drain(first: FloatArray, chunks: Channel<FloatArray>): FloatArray {
        val parts = mutableListOf(first)
        var size = first.size
        while (size < SAMPLE_RATE * 2) {
            val next = chunks.tryReceive().getOrNull() ?: break
            parts += next
            size += next.size
        }
        if (parts.size == 1) return first
        val batch = FloatArray(size)
        var offset = 0
        for (part in parts) {
            part.copyInto(batch, offset)
            offset += part.size
        }
        return batch
    }

    private fun apply(events: List<SpeechEvent>) {
        if (events.isEmpty()) return
        mutableState.update { state ->
            val language = events.filterIsInstance<SpeechEvent.Language>().lastOrNull()?.code
            state.copy(transcript = events.fold(state.transcript) { t, e -> t.apply(e) }, language = language ?: state.language)
        }
    }

    private suspend fun CoroutineScope.record(stream: MicrophoneStream, writer: WavWriter, chunks: SendChannel<FloatArray>) {
        val buffer = FloatArray(SAMPLE_RATE / 25)
        var paused = false
        var readings = 0L
        while (isActive && !stopRequested) {
            if (pauseRequested != paused) {
                paused = pauseRequested
                if (paused) {
                    stream.pause()
                    mutableMeter.value = Meter(0f, ++readings)
                    // a second of silence closes the current sentence
                    val silence = FloatArray(SAMPLE_RATE)
                    writer.write(silence)
                    chunks.send(silence)
                } else {
                    stream.resume()
                }
            }
            if (paused) {
                delay(50)
                continue
            }
            val read = stream.read(buffer)
            if (read < 0) throw IOException("microphone error $read")
            if (read == 0) continue
            val chunk = buffer.copyOf(read)
            writer.write(chunk)
            chunks.send(chunk)
            mutableMeter.value = Meter(level(chunk), ++readings)
            mutableElapsed.value = writer.samples * 1000 / SAMPLE_RATE
        }
    }

    private fun level(chunk: FloatArray): Float {
        var sum = 0f
        for (v in chunk) sum += v * v
        val db = 20 * log10(sqrt(sum / chunk.size) + 1e-7f)
        return ((db + 55f) / 45f).coerceIn(0f, 1f)
    }
}
