package com.example.linkpad.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.example.linkpad.data.preferences.SaveSoundPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

class SaveSoundPlayer(private val context: Context) {

    suspend fun play(preset: SaveSoundPreset) = withContext(Dispatchers.Default) {
        if (preset == SaveSoundPreset.OFF) return@withContext
        if (!isRingerNormal()) return@withContext

        val samples = when (preset) {
            SaveSoundPreset.SOFT_POP -> synthesizeSoftPop()
            SaveSoundPreset.CRYSTAL_CHIME -> synthesizeCrystalChime()
            SaveSoundPreset.SUBTLE_CLICK -> synthesizeSubtleClick()
            SaveSoundPreset.OFF -> return@withContext
        }

        playPcm(samples)
    }

    suspend fun playVaultAction(userPreset: SaveSoundPreset) {
        if (userPreset == SaveSoundPreset.OFF) return
        play(SaveSoundPreset.SUBTLE_CLICK)
    }

    private fun isRingerNormal(): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        return audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun playPcm(samples: ShortArray) {
        val byteSize = samples.size * 2
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteSize)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            val durationMs = (samples.size * 1000L) / SAMPLE_RATE
            Thread.sleep(durationMs + 25L)
        } catch (_: Exception) {
            // Audio unavailable or interrupted; ignore gracefully
        } finally {
            runCatching {
                track?.stop()
                track?.release()
            }
        }
    }

    /**
     * Pleasant two-note rising harmonic chime (~140 ms) with cosine fade-in/out.
     */
    private fun synthesizeSoftPop(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.14).toInt()
        val split = (totalSamples * 0.44).toInt()
        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = if (i < split) 587.33 else 880.0 // D5 -> A5
            val localT = if (i < split) t else (i - split).toDouble() / SAMPLE_RATE
            val localEnv = exp(-localT * 18.0)
            val wave = 0.72 * sin(2.0 * PI * freq * t) + 0.28 * sin(2.0 * PI * (freq * 2.0) * t)
            val fade = cosineEdgeEnvelope(i, totalSamples, fadeSamples = 180)
            out[i] = (wave * localEnv * fade * 0.36 * Short.MAX_VALUE).toInt().coerceIn(
                Short.MIN_VALUE.toInt(),
                Short.MAX_VALUE.toInt()
            ).toShort()
        }
        return out
    }

    /**
     * Bright airy bell chime (~180 ms) with soft overtones.
     */
    private fun synthesizeCrystalChime(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.18).toInt()
        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 14.0)
            val fundamental = sin(2.0 * PI * 1046.5 * t) // C6
            val fifth = 0.35 * sin(2.0 * PI * 1567.98 * t) // G6
            val sparkle = 0.18 * sin(2.0 * PI * 2093.0 * t) // C7
            val fade = cosineEdgeEnvelope(i, totalSamples, fadeSamples = 160)
            val sample = (fundamental + fifth + sparkle) / 1.53
            out[i] = (sample * env * fade * 0.34 * Short.MAX_VALUE).toInt().coerceIn(
                Short.MIN_VALUE.toInt(),
                Short.MAX_VALUE.toInt()
            ).toShort()
        }
        return out
    }

    /**
     * Soft tactile mechanical click (~80 ms).
     */
    private fun synthesizeSubtleClick(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.08).toInt()
        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val clickEnv = exp(-t * 72.0)
            val body = 0.65 * sin(2.0 * PI * 320.0 * t) + 0.35 * sin(2.0 * PI * 980.0 * t)
            val fade = cosineEdgeEnvelope(i, totalSamples, fadeSamples = 80)
            out[i] = (body * clickEnv * fade * 0.42 * Short.MAX_VALUE).toInt().coerceIn(
                Short.MIN_VALUE.toInt(),
                Short.MAX_VALUE.toInt()
            ).toShort()
        }
        return out
    }

    private fun cosineEdgeEnvelope(index: Int, total: Int, fadeSamples: Int): Double {
        return when {
            index < fadeSamples -> 0.5 * (1.0 - cos(PI * index / fadeSamples))
            index > total - fadeSamples -> 0.5 * (1.0 - cos(PI * (total - index) / fadeSamples))
            else -> 1.0
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
    }
}
