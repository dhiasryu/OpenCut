package id.iasryu.editor.media

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/** Mengalikan sampel PCM 16-bit dengan volume yang bisa berubah menurut waktu. */
@OptIn(UnstableApi::class)
class GainProcessor(private val gainAt: (Long) -> Float) : BaseAudioProcessor() {
    private var frames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)
        val channels = inputAudioFormat.channelCount
        while (inputBuffer.remaining() >= 2 * channels) {
            val gain = gainAt(frames * 1000 / inputAudioFormat.sampleRate)
            repeat(channels) {
                val sample = (inputBuffer.short * gain).toInt().coerceIn(-32768, 32767)
                output.putShort(sample.toShort())
            }
            frames++
        }
        output.flip()
    }

    override fun onReset() {
        frames = 0L
    }
}
