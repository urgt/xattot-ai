package uz.gapir.engine

import uz.gapir.core.Resampler
import uz.gapir.core.ResamplerFactory
import uz.gapir.core.SAMPLE_RATE

object NativeResamplers : ResamplerFactory {
    override fun create(fromRate: Int): Resampler = object : Resampler {
        private var handle = Native.resamplerNew(fromRate, SAMPLE_RATE)

        override fun push(pcm: FloatArray) = Native.resamplerPush(handle, pcm, pcm.size)

        override fun finish() = Native.resamplerFinish(handle)

        override fun close() {
            if (handle != 0L) Native.resamplerFree(handle)
            handle = 0
        }
    }
}
