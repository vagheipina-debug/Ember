package com.example.game.audio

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
 * Lightweight procedural PCM SFX synthesizer for anvil clangs, quench hiss,
 * distinct reaction bursts, salvage shatter, slashes, mining, and heals.
 */
class SynthAudioEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var enabled: Boolean = true

    fun play(name: String) {
        if (!enabled) return
        scope.launch {
            runCatching {
                val samples = when (name) {
                    "hammer_perfect" -> synthClang(baseFreq = 780.0, durMs = 175, bright = true)
                    "hammer_good" -> synthClang(baseFreq = 520.0, durMs = 140, bright = false)
                    "hammer_miss" -> synthNoiseTone(freq = 165.0, durMs = 100, noiseMix = 0.5)
                    "quench" -> synthNoiseTone(freq = 320.0, durMs = 260, noiseMix = 0.85)
                    "bellows" -> synthNoiseTone(freq = 190.0, durMs = 140, noiseMix = 0.72)
                    "slash" -> synthSweep(startFreq = 640.0, endFreq = 190.0, durMs = 95, noiseMix = 0.35)
                    "slash_heavy" -> synthSweep(startFreq = 320.0, endFreq = 95.0, durMs = 165, noiseMix = 0.45)
                    "slash_fast" -> synthSweep(startFreq = 980.0, endFreq = 340.0, durMs = 70, noiseMix = 0.25)
                    "hammer_slam" -> synthNoiseTone(freq = 110.0, durMs = 190, noiseMix = 0.65)
                    "burst" -> synthSweep(startFreq = 260.0, endFreq = 980.0, durMs = 220, noiseMix = 0.30)
                    // Distinct per-reaction SFX
                    "reaction_meltburst" -> synthArpeggio(listOf(330.0, 523.25, 783.99, 1046.5), noteMs = 55)
                    "reaction_superconduct" -> synthSweep(startFreq = 1180.0, endFreq = 420.0, durMs = 230, noiseMix = 0.28)
                    "reaction_blast_bloom" -> synthNoiseTone(freq = 150.0, durMs = 260, noiseMix = 0.72)
                    "reaction_tempest_rend" -> synthArpeggio(listOf(622.25, 880.0, 1244.5), noteMs = 50)
                    "salvage_break" -> synthShatter()
                    "mine" -> synthClang(baseFreq = 1120.0, durMs = 110, bright = true)
                    "dash" -> synthSweep(startFreq = 420.0, endFreq = 860.0, durMs = 100, noiseMix = 0.45)
                    "heal" -> synthArpeggio(listOf(523.25, 659.25, 783.99), noteMs = 70)
                    "fireball" -> synthSweep(startFreq = 320.0, endFreq = 110.0, durMs = 190, noiseMix = 0.55)
                    "hit" -> synthNoiseTone(freq = 135.0, durMs = 90, noiseMix = 0.55)
                    "enemy_down" -> synthArpeggio(listOf(392.0, 523.25, 659.25), noteMs = 60)
                    "enhance" -> synthArpeggio(listOf(440.0, 554.37, 659.25, 880.0), noteMs = 65)
                    "first_swing" -> synthArpeggio(listOf(523.25, 659.25, 987.77, 1318.5), noteMs = 58)
                    else -> synthClang(baseFreq = 600.0, durMs = 90, bright = false)
                }
                playPcm(samples)
            }
        }
    }

    private fun synthShatter(): ShortArray {
        val count = sampleRate * 260 / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 11.0)
            val metallic = sin(2.0 * PI * 920.0 * t) * 0.35 + sin(2.0 * PI * 1410.0 * t) * 0.25
            val crunch = Random.nextDouble(-1.0, 1.0) * 0.4
            out[i] = ((metallic + crunch) * env * 16500).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthClang(baseFreq: Double, durMs: Int, bright: Boolean): ShortArray {
        val count = sampleRate * durMs / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * if (bright) 18.0 else 22.0)
            val wave = sin(2.0 * PI * baseFreq * t) * 0.55 +
                sin(2.0 * PI * baseFreq * 2.01 * t) * 0.28 +
                (if (bright) sin(2.0 * PI * baseFreq * 3.12 * t) * 0.17 else 0.0)
            out[i] = (wave * env * 18000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthSweep(startFreq: Double, endFreq: Double, durMs: Int, noiseMix: Double): ShortArray {
        val count = sampleRate * durMs / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val frac = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * frac
            phase += 2.0 * PI * freq / sampleRate
            val env = (1.0 - frac) * (if (frac < 0.08) frac / 0.08 else 1.0)
            val noise = Random.nextDouble(-1.0, 1.0)
            val wave = sin(phase) * (1.0 - noiseMix) + noise * noiseMix
            out[i] = (wave * env * 14000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthNoiseTone(freq: Double, durMs: Int, noiseMix: Double): ShortArray {
        val count = sampleRate * durMs / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val frac = i.toDouble() / count
            val t = i.toDouble() / sampleRate
            val env = (1.0 - frac) * exp(-frac * 2.2)
            val noise = Random.nextDouble(-1.0, 1.0)
            val tone = sin(2.0 * PI * freq * t)
            out[i] = ((tone * (1.0 - noiseMix) + noise * noiseMix) * env * 13000)
                .toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthArpeggio(freqs: List<Double>, noteMs: Int): ShortArray {
        val perNote = sampleRate * noteMs / 1000
        val out = ShortArray(perNote * freqs.size)
        for ((idx, f) in freqs.withIndex()) {
            for (i in 0 until perNote) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 10.0)
                val v = sin(2.0 * PI * f * t) * env * 15000
                out[idx * perNote + i] = v.toInt().coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }

    private fun playPcm(samples: ShortArray) {
        val byteLen = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(byteLen.coerceAtLeast(1024))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        Thread.sleep((samples.size * 1000L / sampleRate) + 40L)
        track.release()
    }
}
