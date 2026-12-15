package uz.gapir.engine

/** Bindings to engine/rust (tinyasr and tinylid). Handles are pointers owned by Rust. */
internal object Native {
    init {
        System.loadLibrary("gapir_asr")
    }

    /** Pins the calling thread to the big cores; returns how many threads to use. */
    @JvmStatic external fun prepareThread(): Int
    @JvmStatic external fun hasDotProduct(): Boolean

    @JvmStatic external fun modelLoad(asr: ByteArray, vad: ByteArray, para: ByteArray?, threads: Int): Long
    @JvmStatic external fun modelFree(model: Long)

    @JvmStatic external fun sessionNew(model: Long, languages: String, startLanguage: String, beam: Int, lowCpu: Boolean): Long
    @JvmStatic external fun sessionPush(session: Long, pcm: FloatArray, length: Int): String?
    @JvmStatic external fun sessionFinish(session: Long): String?
    @JvmStatic external fun sessionLanguage(session: Long): String
    @JvmStatic external fun sessionFree(session: Long)

    @JvmStatic external fun fileNew(model: Long, path: String, start: Long, count: Long, languages: String, beam: Int): Long
    @JvmStatic external fun fileNext(job: Long): String?
    @JvmStatic external fun filePosition(job: Long): Float
    @JvmStatic external fun fileFree(job: Long)
    @JvmStatic external fun splitPoint(path: String, start: Long, count: Long): Long

    @JvmStatic external fun lidLoad(model: ByteArray): Long
    @JvmStatic external fun lidFree(lid: Long)
    @JvmStatic external fun lidDetect(lid: Long, pcm: FloatArray, length: Int, minSeconds: Float, maxSeconds: Float): String?

    @JvmStatic external fun resamplerNew(from: Int, to: Int): Long
    @JvmStatic external fun resamplerPush(resampler: Long, pcm: FloatArray, length: Int): FloatArray
    @JvmStatic external fun resamplerFinish(resampler: Long): FloatArray
    @JvmStatic external fun resamplerFree(resampler: Long)
}
