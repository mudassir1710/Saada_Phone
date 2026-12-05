package com.saadaphone.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Plays locally recorded family confirmation WAV files and gentle offline audio cues.
 */
class AudioPlayerController(
    private val scope: CoroutineScope
) {
    private var mediaPlayer: MediaPlayer? = null
    private var toneJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    fun playLocalAudio(filePath: String?, fallbackToneOnMissing: Boolean = true) {
        stop()
        if (filePath.isNullOrBlank()) {
            if (fallbackToneOnMissing) playGentlePromptTone()
            return
        }
        val file = File(filePath)
        if (!file.exists() || file.length() <= 44L) {
            if (fallbackToneOnMissing) playGentlePromptTone()
            return
        }

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                FileInputStream(file).use { fis ->
                    setDataSource(fis.fd)
                }
                setOnCompletionListener {
                    _isPlaying.value = false
                    stop()
                }
                setOnErrorListener { _, _, _ ->
                    _isPlaying.value = false
                    stop()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _isPlaying.value = true
        } catch (_: Throwable) {
            _isPlaying.value = false
            stop()
            if (fallbackToneOnMissing) playGentlePromptTone()
        }
    }

    fun playGentlePromptTone() {
        playDualTone(freq1Hz = 523.25, freq2Hz = 659.25, durationMs = 260)
    }

    fun playRetryTone() {
        playDualTone(freq1Hz = 440.0, freq2Hz = 349.23, durationMs = 280)
    }

    private fun playDualTone(freq1Hz: Double, freq2Hz: Double, durationMs: Int) {
        toneJob?.cancel()
        toneJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 16_000
            val halfSamples = (sampleRate * (durationMs / 2)) / 1000
            val totalSamples = halfSamples * 2
            val pcm = ShortArray(totalSamples)

            for (i in 0 until totalSamples) {
                val freq = if (i < halfSamples) freq1Hz else freq2Hz
                val localIdx = if (i < halfSamples) i else i - halfSamples
                val env = min(1.0, localIdx / 200.0) * min(1.0, (halfSamples - localIdx) / 200.0)
                val sample = sin(2.0 * PI * freq * localIdx / sampleRate) * 0.25 * env
                pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
            }

            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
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
                    .setBufferSizeInBytes(maxOf(minBuf, totalSamples * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                kotlinx.coroutines.delay(durationMs.toLong() + 60L)
                track.stop()
                track.release()
            }
        }
    }

    fun stop() {
        toneJob?.cancel()
        toneJob = null
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.reset()
                player.release()
            }
        }
        mediaPlayer = null
        _isPlaying.value = false
    }
}
