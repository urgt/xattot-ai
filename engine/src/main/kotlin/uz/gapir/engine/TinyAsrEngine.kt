package uz.gapir.engine

import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uz.gapir.core.AudioRange
import uz.gapir.core.LanguageGuess
import uz.gapir.core.LiveSession
import uz.gapir.core.ModelFiles
import uz.gapir.core.RecognitionConfig
import uz.gapir.core.SpeechEngine
import uz.gapir.core.SpeechEvent
import uz.gapir.core.TranscribedPiece
import uz.gapir.core.Word

/**
 * tinyasr on one dedicated thread pinned to the big cores (tinyasr's extra threads inherit the
 * affinity). Only one recognition model is kept loaded to save memory.
 */
class TinyAsrEngine : SpeechEngine {
    private val dispatcher = Executors.newSingleThreadExecutor { task ->
        Thread(task, "tinyasr").apply { priority = Thread.MAX_PRIORITY }
    }.asCoroutineDispatcher()

    private var threads = 0
    private var model: Pair<File, Long>? = null
    private var lid: Pair<File, Long>? = null

    override val hasDotProduct: Boolean by lazy { Native.hasDotProduct() }

    private suspend fun <T> onEngine(block: () -> T): T = withContext(dispatcher) {
        if (threads == 0) threads = Native.prepareThread()
        block()
    }

    private fun load(files: ModelFiles): Long {
        model?.let { (path, handle) ->
            if (path == files.asr) return handle
            Native.modelFree(handle)
            model = null
        }
        val handle = Native.modelLoad(files.asr.readBytes(), files.vad.readBytes(), files.paragraphs?.readBytes(), threads)
        model = files.asr to handle
        return handle
    }

    override suspend fun openSession(config: RecognitionConfig): LiveSession = onEngine {
        val handle = Native.sessionNew(
            load(config.files),
            config.languages.joinToString(","),
            config.languages.firstOrNull().orEmpty(),
            config.beam,
            config.lowPower,
        )
        Session(handle)
    }

    private inner class Session(private var handle: Long) : LiveSession {
        override suspend fun push(pcm: FloatArray) = onEngine { events(Native.sessionPush(handle, pcm, pcm.size)) }

        override suspend fun finish() = onEngine { events(Native.sessionFinish(handle)) }

        override suspend fun close() = withContext(NonCancellable) {
            onEngine {
                if (handle != 0L) Native.sessionFree(handle)
                handle = 0
            }
        }
    }

    override fun transcribe(audio: AudioRange, config: RecognitionConfig): Flow<TranscribedPiece> = flow {
        val job = onEngine {
            Native.fileNew(load(config.files), audio.file.path, audio.start, audio.count, config.languages.joinToString(","), config.beam)
        }
        try {
            while (true) {
                val piece = onEngine {
                    Native.fileNext(job)?.let { TranscribedPiece(words(JSONArray(it)), Native.filePosition(job)) }
                } ?: break
                emit(piece)
            }
        } finally {
            withContext(NonCancellable) { onEngine { Native.fileFree(job) } }
        }
    }

    override suspend fun identifyLanguage(model: File, pcm: FloatArray, minSeconds: Float, maxSeconds: Float): LanguageGuess? =
        onEngine {
            if (lid?.first != model) {
                lid?.let { Native.lidFree(it.second) }
                lid = null
                lid = model to Native.lidLoad(model.readBytes())
            }
            Native.lidDetect(lid!!.second, pcm, pcm.size, minSeconds, maxSeconds)?.let { json ->
                val result = JSONObject(json)
                val top = result.getJSONArray("p")
                LanguageGuess(
                    result.getDouble("s").toFloat(),
                    List(top.length()) { i ->
                        val entry = top.getJSONArray(i)
                        entry.getString(0) to entry.getDouble(1).toFloat()
                    },
                )
            }
        }

    override suspend fun splitPoint(range: AudioRange): Long = onEngine {
        Native.splitPoint(range.file.path, range.start, range.count)
    }

    override suspend fun release() = onEngine {
        model?.let { Native.modelFree(it.second) }
        model = null
        lid?.let { Native.lidFree(it.second) }
        lid = null
    }

    private fun events(json: String?): List<SpeechEvent> {
        if (json == null) return emptyList()
        val array = JSONArray(json)
        return List(array.length()) { i ->
            val event = array.getJSONObject(i)
            when {
                event.has("c") -> SpeechEvent.Commit(words(event.getJSONArray("c")))
                event.has("r") -> SpeechEvent.Replace(words(event.getJSONArray("r")))
                event.has("o") -> SpeechEvent.Partial(words(event.getJSONArray("o")), words(event.getJSONArray("t")))
                else -> SpeechEvent.Language(event.getString("l"))
            }
        }
    }

    private fun words(array: JSONArray): List<Word> = List(array.length()) { i ->
        val w = array.getJSONArray(i)
        Word(w.getString(0), w.getDouble(1).toFloat(), w.getDouble(2).toFloat(), w.getInt(3) == 1)
    }
}
