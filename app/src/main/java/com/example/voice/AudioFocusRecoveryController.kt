package com.example.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioRecoveryState {
    READY,
    PAUSED_TRANSIENT_FOCUS,
    PAUSED_INCOMING_CALL,
    RECOVERING
}

/**
 * Prevents Bug #6 (background listening dying permanently after calls or mic interruptions)
 * by tracking AudioFocus & Telephony state and triggering deterministic recovery callbacks.
 */
class AudioFocusRecoveryController(
    private val context: Context,
    private val onInterruptionPause: () -> Unit,
    private val onRecoveryReady: () -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private val _state = MutableStateFlow(AudioRecoveryState.READY)
    val state: StateFlow<AudioRecoveryState> = _state.asStateFlow()

    private var focusRequest: AudioFocusRequest? = null
    private var wasListeningBeforeInterruption = false
    private var telephonyCallback: Any? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (_state.value == AudioRecoveryState.READY) {
                    wasListeningBeforeInterruption = true
                    _state.value = AudioRecoveryState.PAUSED_TRANSIENT_FOCUS
                    onInterruptionPause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                wasListeningBeforeInterruption = true
                _state.value = AudioRecoveryState.PAUSED_TRANSIENT_FOCUS
                onInterruptionPause()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (wasListeningBeforeInterruption && _state.value != AudioRecoveryState.PAUSED_INCOMING_CALL) {
                    wasListeningBeforeInterruption = false
                    _state.value = AudioRecoveryState.RECOVERING
                    onRecoveryReady()
                    _state.value = AudioRecoveryState.READY
                }
            }
        }
    }

    fun requestVoiceFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }

    fun registerTelephonyObserver() {
        val tm = telephonyManager ?: return
        val hasPhonePerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhonePerm) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) = handleCallState(state)
            }
            telephonyCallback = cb
            runCatching { tm.registerTelephonyCallback(context.mainExecutor, cb) }
        } else {
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) = handleCallState(state)
            }
            telephonyCallback = listener
            @Suppress("DEPRECATION")
            runCatching { tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE) }
        }
    }

    fun unregisterTelephonyObserver() {
        val tm = telephonyManager ?: return
        val cb = telephonyCallback ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { tm.unregisterTelephonyCallback(cb as TelephonyCallback) }
        } else {
            @Suppress("DEPRECATION")
            runCatching { tm.listen(cb as PhoneStateListener, PhoneStateListener.LISTEN_NONE) }
        }
        telephonyCallback = null
    }

    internal fun handleCallState(callState: Int) {
        when (callState) {
            TelephonyManager.CALL_STATE_RINGING,
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                wasListeningBeforeInterruption = true
                _state.value = AudioRecoveryState.PAUSED_INCOMING_CALL
                onInterruptionPause()
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                if (wasListeningBeforeInterruption && _state.value == AudioRecoveryState.PAUSED_INCOMING_CALL) {
                    wasListeningBeforeInterruption = false
                    _state.value = AudioRecoveryState.RECOVERING
                    onRecoveryReady()
                    _state.value = AudioRecoveryState.READY
                }
            }
        }
    }
}
