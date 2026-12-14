package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Normalizes Hinglish/English technical tokens so Indian TTS pronounces them naturally
 * without robotic letter-by-letter spelling errors (Fixes Bug #4).
 */
object HinglishPronunciationNormalizer {
    private val replacements = linkedMapOf(
        "Wi-Fi" to "Why Fy",
        "wi-fi" to "why fy",
        "WiFi" to "Why Fy",
        "JEE" to "J E E",
        "XTRAY" to "X Tray",
        "Chanakya" to "Chaa-nak-ya",
        "Termux" to "Ter-mux",
        "APK" to "A P K",
        "OCR" to "O C R",
        "RAM" to "Ram",
        "CPU" to "C P U",
        "YouTube" to "You-Tube",
        "WhatsApp" to "Whats-App",
        "kr" to "kar",
        "plz" to "please"
    )

    fun prepareForIndianTts(text: String): String {
        var out = text.trim()
        for ((src, target) in replacements) {
            out = out.replace(Regex("\\b${Regex.escape(src)}\\b", RegexOption.IGNORE_CASE), target)
        }
        return out
    }
}

class SpeechAndTtsController(
    private val context: Context,
    private val onPartialTranscript: (String) -> Unit,
    private val onFinalTranscript: (String) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit,
    private val onSpeechError: (String) -> Unit,
    private val onSpeakingDone: () -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _selectedVoiceInfo = MutableStateFlow("System Indian Offline TTS")
    val selectedVoiceInfo: StateFlow<String> = _selectedVoiceInfo.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    fun initTts() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val indianEnglish = Locale("en", "IN")
                val hindiIndia = Locale("hi", "IN")
                val res = engine.setLanguage(indianEnglish)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(hindiIndia)
                }
                // Prefer natural Indian male or local offline voice if present
                runCatching {
                    val voices = engine.voices.orEmpty()
                    val best = voices
                        .filter { it.locale.country.equals("IN", ignoreCase = true) }
                        .sortedByDescending { v ->
                            var score = 0
                            if (!v.isNetworkConnectionRequired) score += 10
                            if (v.name.contains("male", true) || v.name.contains("-in-x-ind", true) || v.name.contains("hid", true)) score += 5
                            score
                        }
                        .firstOrNull()
                    if (best != null) {
                        engine.voice = best
                        _selectedVoiceInfo.value = "${best.name} (${best.locale.toLanguageTag()})"
                    }
                }
                engine.setPitch(0.95f)
                engine.setSpeechRate(1.03f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        onSpeakingDone()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        onSpeakingDone()
                    }
                })
                ttsReady = true
            }
        }
    }

    fun speak(rawText: String) {
        if (!ttsReady) {
            onSpeakingDone()
            return
        }
        val polished = HinglishPronunciationNormalizer.prepareForIndianTts(rawText)
        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(polished, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        _isSpeaking.value = false
        runCatching { tts?.stop() }
    }

    fun startListening(languageMode: String = "HINGLISH_AUTO") {
        // Barge-in: stop TTS immediately when user invokes listening
        stopSpeaking()

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onSpeechError("On-device SpeechRecognizer service unavailable on this device. Use quick text/voice chips.")
            return
        }

        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = onListeningStateChanged(true)
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() = onListeningStateChanged(false)
                    override fun onError(error: Int) {
                        onListeningStateChanged(false)
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Samajh nahi aaya — dubara bolein ya type karein."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Awaaz detect nahi hui."
                            SpeechRecognizer.ERROR_AUDIO -> "Microphone busy — audio recovery triggered."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            else -> "Speech recognizer code $error"
                        }
                        onSpeechError(msg)
                    }

                    override fun onResults(results: Bundle?) {
                        onListeningStateChanged(false)
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (text.isNotBlank()) onFinalTranscript(text)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) onPartialTranscript(partial)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }

        val langTag = when (languageMode) {
            "HI_IN" -> "hi-IN"
            "EN_IN" -> "en-IN"
            else -> "en-IN"
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1150L)
        }
        runCatching { speechRecognizer?.startListening(intent) }
            .onFailure { onSpeechError(it.localizedMessage ?: "Unable to start speech recognition") }
    }

    fun stopListening() {
        onListeningStateChanged(false)
        runCatching { speechRecognizer?.stopListening() }
    }

    fun release() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
    }
}
