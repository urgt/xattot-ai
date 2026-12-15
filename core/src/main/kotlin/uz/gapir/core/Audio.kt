package uz.gapir.core

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

const val SAMPLE_RATE = 16_000

fun interface Microphone {
    fun open(): MicrophoneStream
}

interface MicrophoneStream : Closeable {
    /** Blocks until audio is available; returns the number of samples, or a negative error code. */
    fun read(buffer: FloatArray): Int
    fun pause()
    fun resume()
}

interface Resampler : Closeable {
    fun push(pcm: FloatArray): FloatArray
    fun finish(): FloatArray
}

/** Creates a resampler from [fromRate] to [SAMPLE_RATE]. */
fun interface ResamplerFactory {
    fun create(fromRate: Int): Resampler
}

fun interface AudioDecoder {
    /** Decodes any audio or video source to a 16 kHz mono 16-bit WAV. */
    suspend fun decodeToWav(uri: String, target: File, onProgress: (Float) -> Unit)
}

private const val HEADER = 44

class WavWriter(file: File) : Closeable {
    private val out = RandomAccessFile(file, "rw").apply {
        setLength(0)
        write(header(0))
    }
    var samples = 0L
        private set

    fun write(pcm: FloatArray, length: Int = pcm.size) {
        val bytes = ByteBuffer.allocate(length * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until length) bytes.putShort((pcm[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort())
        out.write(bytes.array())
        samples += length
    }

    override fun close() {
        out.seek(0)
        out.write(header(samples))
        out.close()
    }

    private fun header(samples: Long): ByteArray {
        val data = (samples * 2).toInt()
        return ByteBuffer.allocate(HEADER).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(36 + data).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 2)
            .putShort(2).putShort(16).put("data".toByteArray()).putInt(data)
            .array()
    }
}

/** Reading the WAVs that [WavWriter] writes. */
object Wav {
    fun samples(file: File): Long = ((file.length() - HEADER) / 2).coerceAtLeast(0)

    fun read(file: File, start: Long, count: Int): FloatArray {
        val available = (samples(file) - start).coerceIn(0, count.toLong()).toInt()
        val bytes = ByteArray(available * 2)
        RandomAccessFile(file, "r").use {
            it.seek(HEADER + start * 2)
            it.readFully(bytes)
        }
        val shorts = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return FloatArray(available) { shorts.get(it) / 32768f }
    }
}
