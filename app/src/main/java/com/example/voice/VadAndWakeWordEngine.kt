package com.example.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

data class VadTelemetry(
    val isCapturing: Boolean = false,
    val rmsAmplitude: Float = 0f,
    val speechActive: Boolean = false,
    val noiseSuppressorActive: Boolean = false,
    val echoCancelerActive: Boolean = false,
    val wakeDetectedCount: Int = 0
)

/**
 * Pure-Kotlin evaluator that prevents Bug #1 (rejecting valid short commands after wake word)
 * by preserving a 1.8s post-wake grace window and accepting >=180ms speech bursts without
 * speaker-mismatch rejection on ordinary commands.
 */
object WakeWindowEvaluator {
    const val POST_WAKE_GRACE_MS = 1800L
    const val MIN_COMMAND_SPEECH_MS = 180L
    const val END_OF_TURN_SILENCE_MS = 1150L

    fun shouldAcceptPostWakeUtterance(
        speechDurationMs: Long,
        transcript: String,
        requiresSensitiveAuth: Boolean,
        biometricOrUiConfirmed: Boolean
    ): Boolean {
        if (requiresSensitiveAuth && !biometricOrUiConfirmed) return false
        val cleaned = transcript.trim()
        if (cleaned.isNotEmpty() && cleaned.length >= 2) return true
        return speechDurationMs >= MIN_COMMAND_SPEECH_MS
    }

    fun containsWakeWord(transcript: String): Boolean {
        val low = transcript.lowercase().trim()
        return low.contains("chanakya") ||
            low.contains("chanak") ||
            low.contains("चाणक्य")
    }

    fun stripWakeWord(transcript: String): String {
        return transcript
            .replace(Regex("(?i)^(hey\\s+|ok\\s+|hello\\s+)?chanakya[,:\\s]*"), "")
            .replace("चाणक्य", "")
            .trim()
    }
}

/**
 * Streams in-memory PCM 16kHz audio solely for real-time RMS waveform, VAD, and hardware NS/AEC.
 * Never persists raw microphone recordings to disk.
 */
class VadAndWakeWordEngine {

    private val _telemetry = MutableStateFlow(VadTelemetry())
    val telemetry: StateFlow<VadTelemetry> = _telemetry.asStateFlow()

    private var recordJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var echoCanceler: AcousticEchoCanceler? = null

    @SuppressLint("MissingPermission")
    fun startEnergyMonitor(scope: CoroutineScope) {
        if (recordJob?.isActive == true) return
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (_: Throwable) {
            null
        }

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            return
        }

        audioRecord = recorder
        val sessionId = recorder.audioSessionId
        val nsOk = runCatching {
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                noiseSuppressor?.enabled == true
            } else false
        }.getOrDefault(false)

        val aecOk = runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                echoCanceler?.enabled == true
            } else false
        }.getOrDefault(false)

        recordJob = scope.launch(Dispatchers.IO) {
            val buffer = ShortArray(1024)
            runCatching { recorder.startRecording() }
            _telemetry.value = _telemetry.value.copy(
                isCapturing = true,
                noiseSuppressorActive = nsOk,
                echoCancelerActive = aecOk
            )

            while (isActive) {
                val read = runCatching { recorder.read(buffer, 0, buffer.size) }.getOrDefault(-1)
                if (read > 0) {
                    val rms = computeNormalizedRms(buffer, read)
                    _telemetry.value = _telemetry.value.copy(
                        rmsAmplitude = rms,
                        speechActive = rms > 0.08f
                    )
                } else {
                    break
                }
            }
        }
    }

    fun stopEnergyMonitor() {
        recordJob?.cancel()
        recordJob = null
        runCatching { noiseSuppressor?.release() }
        runCatching { echoCanceler?.release() }
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        noiseSuppressor = null
        echoCanceler = null
        audioRecord = null
        _telemetry.value = _telemetry.value.copy(
            isCapturing = false,
            rmsAmplitude = 0f,
            speechActive = false
        )
    }

    fun notifyWakeHit() {
        _telemetry.value = _telemetry.value.copy(wakeDetectedCount = _telemetry.value.wakeDetectedCount + 1)
    }

    companion object {
        fun computeNormalizedRms(samples: ShortArray, count: Int): Float {
            if (count <= 0) return 0f
            var sum = 0.0
            for (i in 0 until count) {
                val norm = samples[i] / 32768.0
                sum += norm * norm
            }
            return (sqrt(sum / count) * 4.5).toFloat().coerceIn(0f, 1f)
        }
    }
}
