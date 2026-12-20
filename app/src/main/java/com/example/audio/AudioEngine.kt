package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

enum class Waveform { SINE, TRIANGLE, SQUARE, SAWTOOTH }

/**
 * Real-time PCM synthesizer faithfully reproducing the original Web Audio API sound effects
 * without external audio assets or permissions.
 */
class AudioEngine {
    private val sampleRate = 44100
    private val masterGain = 0.5
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun ui() = playTone(freq = 880.0, type = Waveform.SINE, durationSec = 0.08, vol = 0.1, slide = -400.0)

    fun move() = playTone(freq = 220.0, type = Waveform.TRIANGLE, durationSec = 0.15, vol = 0.2, slide = 110.0)

    fun capture() {
        playTone(freq = 80.0, type = Waveform.SQUARE, durationSec = 0.25, vol = 0.15, slide = 40.0)
        scope.launch {
            delay(50L)
            playTone(freq = 120.0, type = Waveform.SQUARE, durationSec = 0.15, vol = 0.1, slide = -20.0)
        }
    }

    fun start() = playTone(freq = 100.0, type = Waveform.SAWTOOTH, durationSec = 0.8, vol = 0.2, slide = 800.0)

    fun win() {
        val notes = listOf(523.0, 659.0, 783.0, 1046.0)
        notes.forEachIndexed { index, note ->
            scope.launch {
                delay(index * 120L)
                playTone(freq = note, type = Waveform.SINE, durationSec = 0.4, vol = 0.15, slide = 50.0)
            }
        }
    }

    fun lose() {
        val notes = listOf(200.0, 150.0, 100.0)
        notes.forEachIndexed { index, note ->
            scope.launch {
                delay(index * 200L)
                playTone(freq = note, type = Waveform.SAWTOOTH, durationSec = 0.6, vol = 0.15, slide = -40.0)
            }
        }
    }

    private fun playTone(
        freq: Double,
        type: Waveform,
        durationSec: Double,
        vol: Double,
        slide: Double
    ) {
        scope.launch {
            try {
                val totalSamples = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val samples = ShortArray(totalSamples)
                val startFreq = max(1.0, freq)
                val endFreq = max(1.0, freq + slide)
                var phase = 0.0
                val attackSamples = (sampleRate * 0.004).toInt().coerceAtLeast(1)

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / totalSamples
                    val curFreq = if (slide != 0.0) {
                        startFreq * (endFreq / startFreq).pow(t)
                    } else {
                        startFreq
                    }
                    phase += 2.0 * PI * curFreq / sampleRate
                    val normPhase = ((phase / (2.0 * PI)) % 1.0 + 1.0) % 1.0

                    val raw = when (type) {
                        Waveform.SINE -> sin(phase)
                        Waveform.TRIANGLE -> 2.0 * kotlin.math.abs(2.0 * normPhase - 1.0) - 1.0
                        Waveform.SQUARE -> if (normPhase < 0.5) 1.0 else -1.0
                        Waveform.SAWTOOTH -> 2.0 * normPhase - 1.0
                    }

                    // Match exponentialRampToValueAtTime decay with tiny click-free attack
                    val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
                    val decay = exp(-t * 7.5)
                    val sample = raw * vol * masterGain * attack * decay
                    samples[i] = (sample * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val byteSize = samples.size * 2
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
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteSize)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                delay((durationSec * 1000).toLong() + 60L)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Gracefully ignore audio failures on headless test environments
            }
        }
    }

    fun release() {
        scope.cancel()
    }
}
