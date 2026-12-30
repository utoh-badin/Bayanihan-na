package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-dependency procedural synthesizer recreating Isla Bayanihan's cozy Web Audio cues.
 */
class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050
    @Volatile
    var muted: Boolean = false

    fun toggleMute(): Boolean {
        muted = !muted
        return muted
    }

    fun click() = playSequence(listOf(Tone(540f, 660f, 0.06f, 0.14f, Wave.TRIANGLE, 0f)))

    fun pickup() = playSequence(
        listOf(
            Tone(523.25f, 523.25f, 0.11f, 0.16f, Wave.TRIANGLE, 0f),
            Tone(659.25f, 659.25f, 0.12f, 0.16f, Wave.TRIANGLE, 0.055f),
            Tone(783.99f, 783.99f, 0.16f, 0.15f, Wave.SINE, 0.11f),
        )
    )

    fun bayanihanUp() = playSequence(
        listOf(
            Tone(523.25f, 523.25f, 0.14f, 0.16f, Wave.TRIANGLE, 0f),
            Tone(659.25f, 659.25f, 0.14f, 0.16f, Wave.TRIANGLE, 0.07f),
            Tone(783.99f, 783.99f, 0.16f, 0.16f, Wave.TRIANGLE, 0.14f),
            Tone(1046.5f, 1046.5f, 0.28f, 0.18f, Wave.SINE, 0.21f),
        )
    )

    fun selfishDown() = playSequence(
        listOf(
            Tone(290f, 230f, 0.18f, 0.10f, Wave.SAWTOOTH, 0f),
            Tone(220f, 155f, 0.28f, 0.11f, Wave.SAWTOOTH, 0.14f),
        )
    )

    fun horn() = playSequence(
        listOf(
            Tone(349.2f, 349.2f, 0.12f, 0.08f, Wave.SQUARE, 0f),
            Tone(440.0f, 440.0f, 0.12f, 0.06f, Wave.SQUARE, 0f),
            Tone(349.2f, 349.2f, 0.14f, 0.08f, Wave.SQUARE, 0.18f),
            Tone(440.0f, 440.0f, 0.14f, 0.06f, Wave.SQUARE, 0.18f),
        )
    )

    fun fiesta() {
        val notes = listOf(523.25f, 659.25f, 783.99f, 987.77f, 1046.5f)
        playSequence(notes.mapIndexed { i, n -> Tone(n, n, 0.22f, 0.14f, Wave.TRIANGLE, i * 0.065f) })
    }

    fun step() {
        val f = 175f + Random.nextFloat() * 25f
        playSequence(listOf(Tone(f, 120f, 0.045f, 0.05f, Wave.SINE, 0f)))
    }

    fun splash() = playSequence(
        listOf(
            Tone(280f, 560f, 0.09f, 0.13f, Wave.SINE, 0f),
            Tone(420f, 190f, 0.12f, 0.11f, Wave.TRIANGLE, 0.06f),
            Tone(220f, 140f, 0.14f, 0.09f, Wave.SINE, 0.11f),
        )
    )

    fun bite() = playSequence(
        listOf(
            Tone(660f, 880f, 0.075f, 0.18f, Wave.TRIANGLE, 0f),
            Tone(880f, 1046.5f, 0.095f, 0.19f, Wave.TRIANGLE, 0.09f),
        )
    )

    fun phoneRing() = playSequence(
        listOf(
            Tone(784f, 784f, 0.10f, 0.18f, Wave.TRIANGLE, 0f),
            Tone(1046.5f, 1046.5f, 0.11f, 0.18f, Wave.SINE, 0.08f),
            Tone(1318.5f, 1318.5f, 0.14f, 0.17f, Wave.SINE, 0.16f),
            Tone(784f, 784f, 0.10f, 0.16f, Wave.TRIANGLE, 0.42f),
            Tone(1046.5f, 1046.5f, 0.11f, 0.17f, Wave.SINE, 0.50f),
            Tone(1318.5f, 1318.5f, 0.16f, 0.18f, Wave.SINE, 0.58f),
        )
    )

    fun chatPing() = playSequence(
        listOf(
            Tone(880f, 1046.5f, 0.07f, 0.14f, Wave.SINE, 0f),
            Tone(1174.7f, 1318.5f, 0.11f, 0.15f, Wave.TRIANGLE, 0.06f),
        )
    )

    private enum class Wave { SINE, TRIANGLE, SQUARE, SAWTOOTH }

    private data class Tone(
        val startFreq: Float,
        val endFreq: Float,
        val durationSec: Float,
        val volume: Float,
        val wave: Wave,
        val delaySec: Float,
    )

    private fun playSequence(tones: List<Tone>) {
        if (muted || tones.isEmpty()) return
        scope.launch {
            runCatching {
                val totalSec = tones.maxOf { it.delaySec + it.durationSec } + 0.03f
                val totalSamples = (totalSec * sampleRate).toInt().coerceAtLeast(1)
                val mix = FloatArray(totalSamples)

                for (tone in tones) {
                    val startIdx = (tone.delaySec * sampleRate).toInt()
                    val len = (tone.durationSec * sampleRate).toInt().coerceAtLeast(1)
                    var phase = 0.0
                    for (i in 0 until len) {
                        val idx = startIdx + i
                        if (idx >= totalSamples) break
                        val progress = i.toFloat() / len
                        val freq = tone.startFreq + (tone.endFreq - tone.startFreq) * progress
                        phase += 2.0 * PI * freq / sampleRate
                        val raw = when (tone.wave) {
                            Wave.SINE -> sin(phase).toFloat()
                            Wave.TRIANGLE -> {
                                val t = ((phase / (2.0 * PI)) % 1.0 + 1.0) % 1.0
                                (if (t < 0.5) 4.0 * t - 1.0 else 3.0 - 4.0 * t).toFloat()
                            }
                            Wave.SQUARE -> if (sin(phase) >= 0) 1f else -1f
                            Wave.SAWTOOTH -> {
                                val t = ((phase / (2.0 * PI)) % 1.0 + 1.0) % 1.0
                                (2.0 * t - 1.0).toFloat()
                            }
                        }
                        val attack = (i / (sampleRate * 0.01f)).coerceIn(0f, 1f)
                        val decay = exp((-4.5f * progress).toDouble()).toFloat()
                        mix[idx] += raw * tone.volume * attack * decay
                    }
                }

                val pcm = ShortArray(totalSamples) { i ->
                    (mix[i].coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val waitMs = (totalSec * 1000).toLong() + 120L
                Thread.sleep(waitMs)
                track.release()
            }
        }
    }
}
