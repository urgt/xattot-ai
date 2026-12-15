package uz.gapir.core

import java.io.File

/**
 * Language auto-detection over the beginning of a recording: checks after 1, 2, 5, 10 and 20 s of
 * speech (pauses do not count), asking for more certainty when less was heard.
 */
class LanguageProbe(private val engine: SpeechEngine, private val model: File) {
    private val checks = listOf(1f to 0.85f, 2f to 0.75f, 5f to 0.6f, 10f to 0.6f, 20f to 0.6f)
    private var step = 0
    private var audio = FloatArray(SAMPLE_RATE * 8)
    private var size = 0
    private var checked = 0
    var confirmed = false
        private set

    val done: Boolean get() = step >= checks.size || size >= SAMPLE_RATE * 90

    fun add(pcm: FloatArray) {
        if (size + pcm.size > audio.size) audio = audio.copyOf((size + pcm.size) * 2)
        pcm.copyInto(audio, size)
        size += pcm.size
    }

    fun recorded(): FloatArray = audio.copyOf(size)

    /** The next scheduled check, or null when there is not yet enough speech for it. */
    suspend fun check(decide: (LanguageGuess, Float) -> Detection): Detection? {
        if (done) return null
        val (seconds, minProbability) = checks[step]
        if (size < seconds * SAMPLE_RATE || size - checked < SAMPLE_RATE / 2) return null
        checked = size
        val guess = engine.identifyLanguage(model, recorded(), seconds, seconds) ?: return null
        step++
        return decide(guess, minProbability).also { accept(it) }
    }

    /** A last check over everything, for recordings too short to be confirmed. */
    suspend fun finalCheck(decide: (LanguageGuess, Float) -> Detection): Detection? {
        if (confirmed || size == 0) return null
        val guess = engine.identifyLanguage(model, recorded(), 0.5f, 30f) ?: return null
        return decide(guess, 0.6f).also { accept(it) }
    }

    private fun accept(detection: Detection) {
        if (detection is Detection.Use) confirmed = true
    }
}
