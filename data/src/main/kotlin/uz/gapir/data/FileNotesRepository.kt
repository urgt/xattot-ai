package uz.gapir.data

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uz.gapir.core.Note
import uz.gapir.core.NoteSource
import uz.gapir.core.NoteSummary
import uz.gapir.core.NotesRepository
import uz.gapir.core.SAMPLE_RATE
import uz.gapir.core.Wav
import uz.gapir.core.Word
import uz.gapir.core.plainText

/** One folder per note: note.json and audio.wav. */
class FileNotesRepository(private val dir: File, scope: CoroutineScope) : NotesRepository {
    private val mutableNotes = MutableStateFlow<List<NoteSummary>>(emptyList())
    override val notes: StateFlow<List<NoteSummary>> = mutableNotes.asStateFlow()

    init {
        val startedAt = System.currentTimeMillis()
        scope.launch(Dispatchers.IO) {
            val folders = dir.listFiles().orEmpty().filter { it.isDirectory }
            val loaded = folders.mapNotNull { folder ->
                runCatching { read(folder.name) ?: recover(folder, startedAt) }.getOrNull()
            }
            mutableNotes.update { current ->
                (current + loaded.map(::summary)).distinctBy { it.id }.sortedByDescending { it.createdAt }
            }
        }
    }

    override fun newId(): String = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())

    override fun audioFile(id: String): File = File(dir, id).apply { mkdirs() }.resolve("audio.wav")

    override suspend fun load(id: String): Note? = withContext(Dispatchers.IO) { read(id) }

    override suspend fun save(note: Note) = withContext(Dispatchers.IO) {
        write(note)
        mutableNotes.update { list ->
            (list.filterNot { it.id == note.id } + summary(note)).sortedByDescending { it.createdAt }
        }
    }

    override suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        File(dir, id).deleteRecursively()
        mutableNotes.update { list -> list.filterNot { it.id == id } }
    }

    /** A recording that was interrupted (the app was killed) keeps its audio and can be transcribed again. */
    private fun recover(folder: File, startedAt: Long): Note? {
        val audio = folder.resolve("audio.wav")
        if (audio.lastModified() >= startedAt || Wav.samples(audio) < SAMPLE_RATE) return null
        return Note(
            id = folder.name,
            createdAt = audio.lastModified(),
            durationMs = Wav.samples(audio) * 1000 / SAMPLE_RATE,
            language = "",
            source = NoteSource.Microphone,
            words = emptyList(),
        ).also(::write)
    }

    private fun summary(note: Note) = NoteSummary(
        id = note.id,
        createdAt = note.createdAt,
        durationMs = note.durationMs,
        language = note.language,
        source = note.source,
        sourceName = note.sourceName,
        text = note.editedText ?: note.words.plainText(),
    )

    private fun read(id: String): Note? {
        val file = File(dir, "$id/note.json")
        if (!file.exists()) return null
        val json = JSONObject(file.readText())
        val words = json.getJSONArray("words")
        return Note(
            id = id,
            createdAt = json.getLong("createdAt"),
            durationMs = json.getLong("durationMs"),
            language = json.getString("language"),
            source = NoteSource.valueOf(json.getString("source")),
            sourceName = json.optString("sourceName").ifEmpty { null },
            editedText = if (json.has("editedText")) json.getString("editedText") else null,
            words = List(words.length()) { i ->
                val w = words.getJSONArray(i)
                Word(w.getString(0), w.getDouble(1).toFloat(), w.getDouble(2).toFloat(), w.getInt(3) == 1)
            },
        )
    }

    private fun write(note: Note) {
        val json = JSONObject()
            .put("createdAt", note.createdAt)
            .put("durationMs", note.durationMs)
            .put("language", note.language)
            .put("source", note.source.name)
            .putOpt("sourceName", note.sourceName)
            .putOpt("editedText", note.editedText)
        val words = JSONArray()
        for (w in note.words) {
            words.put(JSONArray().put(w.text).put(w.start.toDouble()).put(w.end.toDouble()).put(if (w.joined) 1 else 0))
        }
        json.put("words", words)
        val folder = File(dir, note.id).apply { mkdirs() }
        val temp = folder.resolve("note.json.tmp")
        temp.writeText(json.toString())
        temp.renameTo(folder.resolve("note.json"))
    }
}
