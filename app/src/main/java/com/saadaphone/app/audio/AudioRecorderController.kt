package com.saadaphone.app.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import kotlin.math.sqrt

sealed interface RecordingResult {
    data class Success(val pcm16: ShortArray, val durationMs: Int) : RecordingResult
    data object PermissionDenied : RecordingResult
    data class Failed(val message: String) : RecordingResult
}

/**
 * Offline AudioRecord wrapper capturing 16kHz 16-bit mono PCM audio with live amplitude
 * metering and optional automatic end-of-speech detection.
 */
class AudioRecorderController(
    private val context: Context
) {
    companion object {
        const val SAMPLE_RATE_HZ = 16_000
    }

    private val _amplitudeLevel = MutableStateFlow(0f)
    val amplitudeLevel: StateFlow<Float> = _amplitudeLevel.asStateFlow()

    private val stopRequested = AtomicBoolean(false)

    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun requestStop() {
        stopRequested.set(true)
    }

    suspend fun recordCommand(
        maxDurationMs: Int = 3_800,
        autoStopOnSilence: Boolean = true
    ): RecordingResult = withContext(Dispatchers.IO) {
        if (!hasRecordPermission()) {
            return@withContext RecordingResult.PermissionDenied
        }

        stopRequested.set(false)
        _amplitudeLevel.value = 0f

        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            return@withContext RecordingResult.Failed("Microphone hardware buffer unavailable.")
        }

        val bufferSizeBytes = maxOf(minBufBytes * 2, SAMPLE_RATE_HZ * 2 / 4)
        val audioRecord = createAudioRecord(bufferSizeBytes)
            ?: return@withContext RecordingResult.Failed("Could not initialize microphone.")

        val maxSamples = (SAMPLE_RATE_HZ.toLong() * maxDurationMs / 1000L).toInt()
        val captured = ShortArray(maxSamples)
        var totalSamples = 0

        val chunkSize = 320 // 20ms chunks
        val chunk = ShortArray(chunkSize)

        var speechStarted = false
        var trailingSilenceChunks = 0
        val silenceChunksToStop = 38 // ~760ms of silence after speech
        val minSamplesBeforeAutoStop = (SAMPLE_RATE_HZ * 0.85f).toInt()

        try {
            audioRecord.startRecording()
            if (audioRecord.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return@withContext RecordingResult.Failed("Microphone failed to start recording.")
            }

            while (currentCoroutineContext().isActive &&
                !stopRequested.get() &&
                totalSamples < maxSamples
            ) {
                val readCount = audioRecord.read(
                    chunk,
                    0,
                    min(chunkSize, maxSamples - totalSamples)
                )
                if (readCount < 0) {
                    return@withContext RecordingResult.Failed("Microphone read error ($readCount).")
                }
                if (readCount == 0) continue

                chunk.copyInto(captured, destinationOffset = totalSamples, endIndex = readCount)
                totalSamples += readCount

                var sumSq = 0.0
                for (i in 0 until readCount) {
                    val v = chunk[i] / 32768.0
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / readCount).toFloat()
                _amplitudeLevel.value = (rms * 5.5f).coerceIn(0f, 1f)

                if (autoStopOnSilence) {
                    if (rms > 0.025f) {
                        speechStarted = true
                        trailingSilenceChunks = 0
                    } else if (speechStarted && rms < 0.015f) {
                        trailingSilenceChunks++
                        if (totalSamples >= minSamplesBeforeAutoStop &&
                            trailingSilenceChunks >= silenceChunksToStop
                        ) {
                            break
                        }
                    }
                }
            }

            val finalPcm = captured.copyOf(totalSamples)
            val durationMs = (finalPcm.size * 1000) / SAMPLE_RATE_HZ
            RecordingResult.Success(finalPcm, durationMs)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: SecurityException) {
            RecordingResult.PermissionDenied
        } catch (t: Throwable) {
            RecordingResult.Failed(t.message ?: "Recording failed.")
        } finally {
            _amplitudeLevel.value = 0f
            runCatching {
                if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop()
                }
            }
            runCatching { audioRecord.release() }
        }
    }

    private fun createAudioRecord(bufferSizeBytes: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            try {
                val recorder = AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes
                )
                if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                    return recorder
                }
                recorder.release()
            } catch (_: SecurityException) {
                return null
            } catch (_: Throwable) {
                // Try fallback AudioSource
            }
        }
        return null
    }
}
