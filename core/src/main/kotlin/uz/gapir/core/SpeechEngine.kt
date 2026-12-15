package uz.gapir.core

import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * The recognizer behind the app. tinyasr is the implementation in `:engine`; another one
 * (a different library or a server) only has to implement this interface.
 */
interface SpeechEngine {
    val hasDotProduct: Boolean

    suspend fun openSession(config: RecognitionConfig): LiveSession

    /** Final words of a recording, piece by piece, with times from the start of [audio]. */
    fun transcribe(audio: AudioRange, config: RecognitionConfig): Flow<TranscribedPiece>

    suspend fun identifyLanguage(model: File, pcm: FloatArray, minSeconds: Float, maxSeconds: Float): LanguageGuess?

    /** The quietest sample inside [range], a safe place to cut a long recording. */
    suspend fun splitPoint(range: AudioRange): Long

    /** Frees loaded models; they load again on the next call. */
    suspend fun release()
}

interface LiveSession {
    suspend fun push(pcm: FloatArray): List<SpeechEvent>
    suspend fun finish(): List<SpeechEvent>
    suspend fun close()
}

data class RecognitionConfig(
    val files: ModelFiles,
    val languages: List<String>,
    val beam: Int = 4,
    val lowPower: Boolean = false,
)

/** Samples of a 16 kHz mono 16-bit WAV. */
data class AudioRange(val file: File, val start: Long, val count: Long)

data class TranscribedPiece(val words: List<Word>, val position: Float)

sealed interface SpeechEvent {
    data class Commit(val words: List<Word>) : SpeechEvent
    data class Replace(val words: List<Word>) : SpeechEvent
    data class Partial(val open: List<Word>, val tail: List<Word>) : SpeechEvent
    data class Language(val code: String) : SpeechEvent
}
