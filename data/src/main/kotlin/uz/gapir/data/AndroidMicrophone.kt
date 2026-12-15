package uz.gapir.data

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.IOException
import uz.gapir.core.Microphone
import uz.gapir.core.MicrophoneStream
import uz.gapir.core.SAMPLE_RATE

/** 16 kHz mono from the voice recognition source, without the phone's noise processing. */
class AndroidMicrophone(private val context: Context) : Microphone {
    // RECORD_AUDIO is granted before a dictation starts
    @SuppressLint("MissingPermission")
    override fun open(): MicrophoneStream {
        val min = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(min * 4, SAMPLE_RATE * 2),
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IOException(context.getString(R.string.error_microphone))
        }
        record.startRecording()
        return object : MicrophoneStream {
            private var shorts = ShortArray(0)

            override fun read(buffer: FloatArray): Int {
                if (shorts.size != buffer.size) shorts = ShortArray(buffer.size)
                val n = record.read(shorts, 0, shorts.size)
                for (i in 0 until n) buffer[i] = shorts[i] / 32768f
                return n
            }

            override fun pause() = record.stop()

            override fun resume() = record.startRecording()

            override fun close() {
                runCatching { record.stop() }
                record.release()
            }
        }
    }
}
