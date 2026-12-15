package uz.gapir.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private fun model(id: String, vararg languages: String) = ModelInfo(id, languages.toList(), RemoteFile("$id.gz", "", 1, 1))

private val russian = model("en-ru-uk", "en", "ru", "uk")
private val uzbek = model("uz", "en", "uz-Latn", "uz-Latin-Russian", "uz-Cyrl")
private val kazakh = model("kk-ky", "kk", "ky")

class LanguagePolicyTest {
    @Test
    fun picksModelAndCode() {
        val both = listOf(russian, uzbek)
        assertEquals(LanguageChoice("en-ru-uk", "ru"), LanguagePolicy.choiceFor("ru", both, UzbekVariant.Latin))
        assertEquals(LanguageChoice("uz", "uz-Latn"), LanguagePolicy.choiceFor("uz", both, UzbekVariant.Latin))
        assertEquals(LanguageChoice("uz", "uz-Latin-Russian"), LanguagePolicy.choiceFor("ru", listOf(uzbek), UzbekVariant.Latin))
        assertEquals(LanguageChoice("uz", "en"), LanguagePolicy.choiceFor("en", listOf(uzbek), UzbekVariant.Latin))
        assertNull(LanguagePolicy.choiceFor("kk", both, UzbekVariant.Latin))
    }

    @Test
    fun suggestsAMissingModel() {
        val guess = LanguageGuess(3f, listOf("kk" to 0.9f))
        val result = LanguagePolicy.detect(guess, 0.6f, listOf(russian), listOf(russian, kazakh), UzbekVariant.Mixed)
        assertEquals(Detection.Missing("kk", kazakh), result)
        assertEquals(Detection.Unsure, LanguagePolicy.detect(guess, 0.95f, listOf(russian), listOf(kazakh), UzbekVariant.Mixed))
    }

    @Test
    fun offersEachLanguageOnce() {
        val offers = LanguageOffers.of(listOf(uzbek, russian, kazakh)).associate { it.language to it.model.id }
        assertEquals(mapOf("en" to "en-ru-uk", "uz" to "uz", "ru" to "en-ru-uk", "uk" to "en-ru-uk", "kk" to "kk-ky", "ky" to "kk-ky"), offers)
        assertTrue(LanguageOffers.available("en", listOf(uzbek)))
        assertTrue(!LanguageOffers.available("ru", listOf(uzbek)))
    }
}

class DictationControllerTest {
    @get:Rule val folder = TemporaryFolder()

    private val engine = FakeEngine()
    private val settings = FakeSettings(Settings())
    private val notes by lazy { FakeNotes(folder.root) }

    private fun dictate(installed: List<ModelInfo>): DictationController {
        val controller = DictationController(
            scope = kotlinx.coroutines.CoroutineScope(Dispatchers.Default),
            engine = engine,
            microphone = { FakeMicrophone() },
            models = FakeModels(folder.root, installed),
            notes = notes,
            settings = settings,
        )
        controller.start()
        return controller
    }

    @Test
    fun autoModeSwitchesToTheDetectedLanguageAndSaves() = runBlocking {
        engine.spoken = "uz"
        val controller = dictate(listOf(russian, uzbek))
        withTimeout(5_000) { controller.state.first { it.language == "uz-Latin-Russian" && !it.transcript.isEmpty } }
        controller.stop()
        val done = withTimeout(5_000) { controller.state.first { !it.active } }
        assertNull(done.error)
        val note = notes.saved.single()
        assertEquals("uz-Latin-Russian", note.language)
        assertEquals("uz", note.words.first().text.substringBefore(':'))
        assertTrue(note.durationMs > 900)
        assertEquals(LanguageChoice("uz", "uz-Latin-Russian"), settings.settings.value.lastDetected)
        assertEquals(0, engine.open)
    }

    @Test
    fun discardKeepsNothing() = runBlocking {
        val controller = dictate(listOf(russian))
        withTimeout(5_000) { controller.state.first { !it.transcript.isEmpty } }
        controller.discard()
        val done = withTimeout(5_000) { controller.state.first { !it.active } }
        assertNull(done.error)
        assertTrue(done.transcript.isEmpty)
        assertTrue(notes.saved.isEmpty())
        assertEquals(0, engine.open)
    }

    @Test
    fun reportsMissingModel() = runBlocking {
        val controller = dictate(emptyList())
        val done = withTimeout(5_000) { controller.state.first { !it.active } }
        assertEquals(DictationError.NoModel, done.error)
    }
}

private class FakeMicrophone : MicrophoneStream {
    override fun read(buffer: FloatArray): Int {
        Thread.sleep(2)
        buffer.fill(0.1f)
        return buffer.size
    }

    override fun pause() = Unit
    override fun resume() = Unit
    override fun close() = Unit
}

private class FakeEngine : SpeechEngine {
    @Volatile var spoken = "ru"
    @Volatile var open = 0
    override val hasDotProduct = true

    override suspend fun openSession(config: RecognitionConfig): LiveSession {
        open++
        return object : LiveSession {
            var samples = 0
            override suspend fun push(pcm: FloatArray): List<SpeechEvent> {
                samples += pcm.size
                if (samples < SAMPLE_RATE / 2) return emptyList()
                samples = 0
                val prefix = config.files.asr.name
                return listOf(SpeechEvent.Commit(listOf(Word("$prefix:word", 0f, 0.5f))))
            }

            override suspend fun finish() = emptyList<SpeechEvent>()
            override suspend fun close() {
                open--
            }
        }
    }

    override fun transcribe(audio: AudioRange, config: RecognitionConfig): Flow<TranscribedPiece> = emptyFlow()

    override suspend fun identifyLanguage(model: File, pcm: FloatArray, minSeconds: Float, maxSeconds: Float) =
        LanguageGuess(minSeconds, listOf(spoken to 0.99f)).takeIf { pcm.size >= minSeconds * SAMPLE_RATE }

    override suspend fun splitPoint(range: AudioRange) = range.start
    override suspend fun release() = Unit
}

private class FakeModels(private val dir: File, private val models: List<ModelInfo>) : ModelStore {
    override val catalog = Catalog("", listOf(russian, uzbek, kazakh), russian.file, russian.file, russian.file)
    override val states = MutableStateFlow<Map<String, ModelState>>(emptyMap())
    override fun installed() = models
    override fun files(modelId: String) = ModelFiles(File(dir, modelId), File(dir, "vad"), null, File(dir, "lid"))
    override fun download(modelId: String) = Unit
    override fun cancel(modelId: String) = Unit
    override fun delete(modelId: String) = Unit
}

private class FakeNotes(private val dir: File) : NotesRepository {
    val saved = mutableListOf<Note>()
    override val notes = MutableStateFlow<List<NoteSummary>>(emptyList())
    override fun newId() = "note"
    override fun audioFile(id: String) = File(dir, "$id.wav")
    override suspend fun load(id: String) = saved.firstOrNull { it.id == id }
    override suspend fun save(note: Note) {
        saved += note
    }

    override suspend fun delete(id: String) {
        audioFile(id).delete()
    }
}

private class FakeSettings(initial: Settings) : SettingsStore {
    override val settings = MutableStateFlow(initial)
    override fun update(transform: (Settings) -> Settings) {
        settings.value = transform(settings.value)
    }
}
