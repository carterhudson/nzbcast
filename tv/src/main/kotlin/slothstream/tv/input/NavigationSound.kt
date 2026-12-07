package slothstream.tv.input

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val SAMPLE_RATE = 48_000f

/**
 * A short, soft tick played when focus moves. Synthesized here, so the app ships no audio files. Plays through
 * ALSA's default device, which pipewire-alsa routes into PipeWire alongside everything else.
 */
object NavigationSound {
    // ponytail: one Clip restarted per tick; rapid repeats cut the previous tick short, which sounds fine at 110 ms.
    private val clip: Clip? by lazy {
        try {
            AudioSystem.getClip().apply {
                val samples = tickSamples()
                open(AudioFormat(SAMPLE_RATE, 16, 1, true, false), samples, 0, samples.size)
            }
        } catch (_: Exception) {
            null // no audio device: navigation stays silent
        }
    }

    /** Opens the audio device ahead of the first tick, so that tick is not late. */
    fun warmUp() {
        clip
    }

    fun tick() {
        val clip = clip ?: return
        clip.stop()
        clip.framePosition = 0
        clip.start()
    }
}

/** 30 ms of a 1.4 kHz sine with a fast exponential decay, as 16-bit little-endian mono PCM. */
internal fun tickSamples(): ByteArray {
    val count = (SAMPLE_RATE * 0.030f).toInt()
    val bytes = ByteArray(count * 2)
    for (index in 0 until count) {
        val seconds = index / SAMPLE_RATE
        val amplitude = 0.25 * exp(-seconds * 160.0)
        val value = (amplitude * sin(2 * PI * 1_400 * seconds) * Short.MAX_VALUE).toInt()
        bytes[index * 2] = value.toByte()
        bytes[index * 2 + 1] = (value shr 8).toByte()
    }
    return bytes
}
