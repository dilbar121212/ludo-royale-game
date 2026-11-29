package com.ludoroyale.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.*
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% Copyright-Free Procedural Sound Effects & Ambient Royal Background Music Engine.
 * Generates crisp wooden pawn taps, dice rattles, 6-roll chimes, capture impacts,
 * victory fanfare, and soft slow background music without external MP3 files.
 */
object LudoSoundEngine {
    val isSfxEnabled = mutableStateOf(true)
    val isMusicEnabled = mutableStateOf(true)

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var bgmJob: Job? = null

    private const val SAMPLE_RATE = 22050

    fun playDiceRoll() {
        if (!isSfxEnabled.value) return
        scope.launch {
            // 6 rapid wooden rattle clicks
            repeat(6) { i ->
                val freq = 320.0 + Random.nextInt(180)
                playToneBurst(freq = freq, durationMs = 28, volume = 0.35f, decay = 18.0)
                delay(38L + i * 4L)
            }
        }
    }

    fun playSixFanfare() {
        if (!isSfxEnabled.value) return
        scope.launch {
            // Bright ascending royal chime (C5 -> E5 -> G5 -> C6)
            val notes = listOf(523.25, 659.25, 783.99, 1046.50)
            for (note in notes) {
                playToneBurst(freq = note, durationMs = 95, volume = 0.45f, decay = 8.0)
                delay(75)
            }
        }
    }

    fun playTokenExitYard() {
        if (!isSfxEnabled.value) return
        scope.launch {
            // Cheerful rising pop
            playToneBurst(freq = 440.0, durationMs = 70, volume = 0.4f, decay = 10.0)
            delay(55)
            playToneBurst(freq = 880.0, durationMs = 110, volume = 0.45f, decay = 9.0)
        }
    }

    fun playPawnStep() {
        if (!isSfxEnabled.value) return
        scope.launch {
            // Crisp wooden board tap
            playToneBurst(freq = 580.0, durationMs = 45, volume = 0.38f, decay = 22.0)
        }
    }

    fun playCaptureOpponent() {
        if (!isSfxEnabled.value) return
        scope.launch {
            // Dramatic downward strike + boom
            val freqs = listOf(620.0, 460.0, 310.0, 160.0)
            for (f in freqs) {
                playToneBurst(freq = f, durationMs = 65, volume = 0.55f, decay = 10.0)
                delay(45)
            }
        }
    }

    fun playTokenHome() {
        if (!isSfxEnabled.value) return
        scope.launch {
            // Warm triumphant chord arpeggio
            val notes = listOf(587.33, 739.99, 880.00, 1174.66)
            for (n in notes) {
                playToneBurst(freq = n, durationMs = 110, volume = 0.48f, decay = 7.0)
                delay(85)
            }
        }
    }

    fun playVictoryFanfare() {
        if (!isSfxEnabled.value) return
        scope.launch {
            val melody = listOf(
                523.25 to 120,
                659.25 to 120,
                783.99 to 120,
                1046.50 to 260,
                783.99 to 120,
                1046.50 to 400
            )
            for ((freq, dur) in melody) {
                playToneBurst(freq = freq, durationMs = dur, volume = 0.52f, decay = 5.0)
                delay((dur * 0.85).toLong())
            }
        }
    }

    fun startBackgroundMusic() {
        if (bgmJob?.isActive == true) return
        bgmJob = scope.launch {
            // Slow, relaxing royal ambient chord progression (Am - F - C - G)
            val calmNotes = listOf(
                220.00, 261.63, 329.63, 261.63, // A minor gentle arpeggio
                174.61, 220.00, 261.63, 220.00, // F major gentle arpeggio
                261.63, 329.63, 392.00, 329.63, // C major gentle arpeggio
                196.00, 246.94, 293.66, 246.94  // G major gentle arpeggio
            )
            var idx = 0
            while (isActive) {
                if (isMusicEnabled.value) {
                    val freq = calmNotes[idx % calmNotes.size]
                    playToneBurst(freq = freq, durationMs = 520, volume = 0.11f, decay = 3.2)
                    idx++
                }
                delay(560)
            }
        }
    }

    fun stopBackgroundMusic() {
        bgmJob?.cancel()
        bgmJob = null
    }

    private fun playToneBurst(freq: Double, durationMs: Int, volume: Float, decay: Double) {
        try {
            val numSamples = (SAMPLE_RATE * durationMs) / 1000
            val samples = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val envelope = exp(-decay * t)
                // Soft sine + subtle harmonic for warm acoustic feel
                val wave = 0.8 * sin(2.0 * PI * freq * t) + 0.2 * sin(4.0 * PI * freq * t)
                val sampleVal = (wave * envelope * volume * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                samples[i] = sampleVal.toShort()
            }

            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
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
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 15L)
            track.stop()
            track.release()
        } catch (_: Exception) {
        }
    }
}
