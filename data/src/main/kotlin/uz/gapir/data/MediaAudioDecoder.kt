package uz.gapir.data

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.File
import java.io.IOException
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import uz.gapir.core.AudioDecoder
import uz.gapir.core.Resampler
import uz.gapir.core.ResamplerFactory
import uz.gapir.core.WavWriter

/** Any audio or video file the phone can play (voice messages, mp3, m4a, mp4, ...). */
class MediaAudioDecoder(private val context: Context, private val resamplers: ResamplerFactory) : AudioDecoder {
    override suspend fun decodeToWav(uri: String, target: File, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, Uri.parse(uri), null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw IOException(context.getString(R.string.error_no_audio))
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            val duration = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                WavWriter(target).use { writer -> decode(extractor, codec, writer, duration, onProgress) }
            } finally {
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }

    private suspend fun decode(
        extractor: MediaExtractor,
        codec: MediaCodec,
        writer: WavWriter,
        duration: Long,
        onProgress: (Float) -> Unit,
    ) {
        val info = MediaCodec.BufferInfo()
        var resampler: Resampler? = null
        var channels = 1
        var float = false
        var inputDone = false
        var reported = 0f
        try {
            while (true) {
                coroutineContext.ensureActive()
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val size = extractor.readSampleData(codec.getInputBuffer(i)!!, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o < 0) continue
                if (info.size > 0) {
                    val out = resampler ?: codec.outputFormat.let { f ->
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        float = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        resamplers.create(f.getInteger(MediaFormat.KEY_SAMPLE_RATE))
                    }.also { resampler = it }
                    val buffer = codec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                    buffer.position(info.offset).limit(info.offset + info.size)
                    val mono = if (float) {
                        val samples = buffer.asFloatBuffer()
                        FloatArray(samples.remaining() / channels) { frame ->
                            var sum = 0f
                            for (c in 0 until channels) sum += samples.get(frame * channels + c)
                            sum / channels
                        }
                    } else {
                        val samples = buffer.asShortBuffer()
                        FloatArray(samples.remaining() / channels) { frame ->
                            var sum = 0f
                            for (c in 0 until channels) sum += samples.get(frame * channels + c)
                            sum / channels / 32768f
                        }
                    }
                    writer.write(out.push(mono))
                    if (duration > 0) {
                        val progress = (info.presentationTimeUs.toFloat() / duration).coerceIn(0f, 1f)
                        if (progress - reported >= 0.01f) {
                            reported = progress
                            onProgress(progress)
                        }
                    }
                }
                codec.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            resampler?.let { writer.write(it.finish()) }
        } finally {
            resampler?.close()
        }
    }
}
