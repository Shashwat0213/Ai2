package com.nexusai.app.native

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceAssistant(
    private val context: Context,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onFinalTranscript: (String) -> Unit,
    private val onWakeWordDetected: () -> Unit,
    private val onWakeWordFatalError: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var wakeRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeActive = false
    private var appVisible = true

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
    }

    fun isSpeechAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun setAppVisible(visible: Boolean, wakeEnabled: Boolean) {
        appVisible = visible
        if (!visible) {
            stopWakeWord()
            stopListening(showStatus = false)
        } else if (wakeEnabled && !wakeActive) {
            startWakeWord()
        }
    }

    fun startListening(languageTag: String) {
        mainHandler.post {
            if (!isSpeechAvailable()) {
                onStatus("Voice input is not supported on this device.")
                return@post
            }
            stopWakeWord()
            stopSpeaking()
            stopListening(showStatus = false)

            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            var submitted = false

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListeningChanged(true)
                    onStatus("Listening… speak now.")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    onStatus("Recognizing speech…")
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio capture error. Check your microphone."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Allow microphone permission in Settings."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech recognition network error. Check your connection."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "No speech detected. Tap Start listening and try again."
                        else -> "Voice input error ($error)."
                    }
                    cleanupRecognizer()
                    onListeningChanged(false)
                    onStatus(msg)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    cleanupRecognizer()
                    onListeningChanged(false)
                    if (text.isNotEmpty() && !submitted) {
                        submitted = true
                        onStatus("Sending your voice message…")
                        onFinalTranscript(text)
                    } else {
                        onStatus("No speech detected. Try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotEmpty()) onStatus("Hearing: $partial")
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            runCatching { sr.startListening(intent) }
                .onFailure {
                    cleanupRecognizer()
                    onListeningChanged(false)
                    onStatus("Could not start microphone: ${it.message}")
                }
        }
    }

    fun stopListening(showStatus: Boolean = true) {
        mainHandler.post {
            cleanupRecognizer()
            onListeningChanged(false)
            if (showStatus) onStatus("Listening stopped.")
        }
    }

    private fun cleanupRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    fun startWakeWord() {
        mainHandler.post {
            if (!appVisible || wakeActive || recognizer != null) return@post
            if (!isSpeechAvailable()) {
                onWakeWordFatalError("Wake-word listening is unavailable on this device.")
                return@post
            }
            wakeActive = true
            listenForWakeWordCycle()
        }
    }

    private fun listenForWakeWordCycle() {
        if (!wakeActive || !appVisible || recognizer != null) return
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        wakeRecognizer = sr
        val wakeRegex = Regex("\\bhey\\s+nexus\\b", RegexOption.IGNORE_CASE)
        var triggered = false

        fun scheduleRetry(delayMs: Long) {
            cleanupWakeRecognizer()
            if (wakeActive && appVisible && !triggered) {
                mainHandler.postDelayed({ listenForWakeWordCycle() }, delayMs)
            }
        }

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || error == SpeechRecognizer.ERROR_AUDIO) {
                    wakeActive = false
                    cleanupWakeRecognizer()
                    onWakeWordFatalError("Wake-word stopped: microphone unavailable or blocked.")
                    return
                }
                scheduleRetry(1500L)
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.joinToString(" ").orEmpty()
                if (!triggered && wakeRegex.containsMatchIn(text)) {
                    triggered = true
                    wakeActive = false
                    cleanupWakeRecognizer()
                    onWakeWordDetected()
                } else {
                    scheduleRetry(400L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.joinToString(" ").orEmpty()
                if (!triggered && wakeRegex.containsMatchIn(text)) {
                    triggered = true
                    wakeActive = false
                    cleanupWakeRecognizer()
                    onWakeWordDetected()
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { sr.startListening(intent) }
            .onFailure {
                wakeActive = false
                cleanupWakeRecognizer()
                onWakeWordFatalError("Could not start wake-word listening.")
            }
    }

    fun stopWakeWord() {
        wakeActive = false
        mainHandler.post { cleanupWakeRecognizer() }
    }

    private fun cleanupWakeRecognizer() {
        runCatching {
            wakeRecognizer?.cancel()
            wakeRecognizer?.destroy()
        }
        wakeRecognizer = null
    }

    fun speak(text: String, languageTag: String) {
        if (!ttsReady || text.isBlank()) return
        val locale = Locale.forLanguageTag(languageTag)
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale("en", "IN")
        }
        val cleaned = text
            .replace(Regex("```[\\s\\S]*?```"), " Code block omitted. ")
            .replace(Regex("[*`#]+"), "")
            .take(3500)
        tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "nexus_reply")
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    fun release() {
        stopWakeWord()
        stopListening(showStatus = false)
        stopSpeaking()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
