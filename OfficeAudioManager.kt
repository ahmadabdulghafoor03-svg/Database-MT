package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.ToneGenerator
import android.media.AudioManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates soft ambient harmonic chords offline via AudioTrack (zero bundled media bloat)
 * and optional crisp button click sound effects. Always OFF by default.
 */
class OfficeAudioManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var musicJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var clickSfxEnabled: Boolean = false
    private var toneGenerator: ToneGenerator? = null

    fun setClickSfxEnabled(enabled: Boolean) {
        clickSfxEnabled = enabled
        if (enabled && toneGenerator == null) {
            runCatching {
                toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 28)
            }.onFailure {
                Log.w("OfficeAudio", "ToneGenerator unavailable: ${it.message}")
            }
        }
    }

    fun playClick() {
        if (!clickSfxEnabled) return
        scope.launch {
            runCatching {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 22)
            }
        }
    }

    fun setMusicEnabled(enabled: Boolean) {
        if (enabled) {
            startAmbientMusic()
        } else {
            stopAmbientMusic()
        }
    }

    private fun startAmbientMusic() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            val sampleRate = 22050
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuffer)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            audioTrack = track
            // Soft calm ambient corporate chords (Cmaj7 -> Am7 -> Fmaj7 -> G6)
            val chords = arrayOf(
                doubleArrayOf(261.63, 329.63, 392.00, 493.88),
                doubleArrayOf(220.00, 261.63, 329.63, 392.00),
                doubleArrayOf(174.61, 220.00, 261.63, 329.63),
                doubleArrayOf(196.00, 246.94, 293.66, 329.63)
            )
            val chunkSamples = 2048
            val buffer = ShortArray(chunkSamples)
            val chordSamples = sampleRate * 4
            var totalSample = 0L

            try {
                track.play()
                while (isActive) {
                    for (i in 0 until chunkSamples) {
                        val pos = totalSample + i
                        val chordIndex = ((pos / chordSamples) % chords.size).toInt()
                        val localPos = (pos % chordSamples).toDouble() / chordSamples
                        val envelope = when {
                            localPos < 0.12 -> localPos / 0.12
                            localPos > 0.88 -> (1.0 - localPos) / 0.12
                            else -> 1.0
                        }
                        val chord = chords[chordIndex]
                        var sample = 0.0
                        for (freq in chord) {
                            sample += sin(2.0 * PI * freq * pos / sampleRate)
                        }
                        // Soft volume so it feels pleasant & non-intrusive
                        val normalized = (sample / chord.size) * envelope * 0.14
                        buffer[i] = (normalized * Short.MAX_VALUE).toInt().toShort()
                    }
                    totalSample += chunkSamples
                    track.write(buffer, 0, buffer.size)
                }
            } catch (e: Exception) {
                Log.w("OfficeAudio", "Ambient playback stopped: ${e.message}")
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
                if (audioTrack === track) audioTrack = null
            }
        }
    }

    private fun stopAmbientMusic() {
        musicJob?.cancel()
        musicJob = null
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
    }

    fun release() {
        stopAmbientMusic()
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
