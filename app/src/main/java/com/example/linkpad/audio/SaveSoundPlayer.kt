package com.example.linkpad.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.example.linkpad.data.preferences.SaveSoundPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Clean static-buffer AudioTrack sound engine:
 *  - Pre-synthesizes tiny 16-bit PCM ShortArrays once in memory (zero temp files, zero MediaCodec).
 *  - Writes PCM via WRITE_BLOCKING, rewinds playback head cleanly, and calls play().
 *  - Automatically releases all AudioTrack handles when muted or app goes to background.
 */
class SaveSoundPlayer(private val context: Context) {

    private val mutex = Mutex()
    private val pcmCache = HashMap<SaveSoundPreset, ShortArray>(3)
    private val trackCache = HashMap<SaveSoundPreset, AudioTrack>(3)

    suspend fun play(preset: SaveSoundPreset) = withContext(Dispatchers.IO) {
        if (preset == SaveSoundPreset.OFF) {
            release()
            return@withContext
        }
        if (!isRingerNormal()) return@withContext

        mutex.withLock {
            try {
                val samples = getSamples(preset)
                if (samples.isEmpty()) return@withLock

                val track = getOrCreateTrack(preset, samples) ?: return@withLock
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.setPlaybackHeadPosition(0)
                track.reloadStaticData()
                track.play()
            } catch (_: Exception) {
                releaseLocked()
            }
        }
    }

    suspend fun playVaultAction(userPreset: SaveSoundPreset) {
        if (userPreset == SaveSoundPreset.OFF) {
            release()
            return
        }
        play(SaveSoundPreset.SUBTLE_CLICK)
    }

    fun release() {
        synchronized(this) {
            releaseLocked()
        }
    }

    private fun releaseLocked() {
        trackCache.values.forEach { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track.release()
            }
        }
        trackCache.clear()
    }

    private fun getSamples(preset: SaveSoundPreset): ShortArray = pcmCache.getOrPut(preset) {
        when (preset) {
            SaveSoundPreset.SOFT_POP -> synthesizeSoftPop()
            SaveSoundPreset.CRYSTAL_CHIME -> synthesizeCrystalChime()
            SaveSoundPreset.SUBTLE_CLICK -> synthesizeSubtleClick()
            SaveSoundPreset.OFF -> ShortArray(0)
        }
    }

    private fun getOrCreateTrack(preset: SaveSoundPreset, samples: ShortArray): AudioTrack? {
        trackCache[preset]?.let { existing ->
            if (existing.state == AudioTrack.STATE_INITIALIZED) return existing
            runCatching { existing.release() }
            trackCache.remove(preset)
        }

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            return null
        }

        val written = track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
        if (written <= 0) {
            runCatching { track.release() }
            return null
        }
        trackCache[preset] = track
        return track
    }

    private fun isRingerNormal(): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        return audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun synthesizeSoftPop(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.11).toInt()
        val split = (totalSamples * 0.44).toInt()
        return ShortArray(totalSamples) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val freq = if (i < split) 587.33 else 880.0
            val localT = if (i < split) t else (i - split).toDouble() / SAMPLE_RATE
            val env = exp(-localT * 21.0)
            val wave = 0.72 * sin(2.0 * PI * freq * t) + 0.28 * sin(2.0 * PI * (freq * 2.0) * t)
            val fade = cosineEdgeEnvelope(i, totalSamples, 140)
            (wave * env * fade * 0.36 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeCrystalChime(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.14).toInt()
        return ShortArray(totalSamples) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 16.0)
            val fundamental = sin(2.0 * PI * 1046.5 * t)
            val fifth = 0.35 * sin(2.0 * PI * 1567.98 * t)
            val sparkle = 0.18 * sin(2.0 * PI * 2093.0 * t)
            val fade = cosineEdgeEnvelope(i, totalSamples, 140)
            val sample = (fundamental + fifth + sparkle) / 1.53
            (sample * env * fade * 0.34 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeSubtleClick(): ShortArray {
        val totalSamples = (SAMPLE_RATE * 0.065).toInt()
        return ShortArray(totalSamples) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 82.0)
            val body = 0.65 * sin(2.0 * PI * 320.0 * t) + 0.35 * sin(2.0 * PI * 980.0 * t)
            val fade = cosineEdgeEnvelope(i, totalSamples, 70)
            (body * env * fade * 0.40 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun cosineEdgeEnvelope(index: Int, total: Int, fadeSamples: Int): Double = when {
        index < fadeSamples -> 0.5 * (1.0 - cos(PI * index / fadeSamples))
        index > total - fadeSamples -> 0.5 * (1.0 - cos(PI * (total - index) / fadeSamples))
        else -> 1.0
    }

    companion object {
        private const val SAMPLE_RATE = 44100
    }
}
