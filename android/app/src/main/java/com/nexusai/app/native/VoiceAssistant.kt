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
    private val onErrorToast: (String) -> Unit,
    private val onPartialTranscript: (String) -> Unit,
    private val onFinalTranscript: (String, Boolean) -> Unit,
    private val onFallbackToSystemVoice: (Boolean) -> Unit,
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
    private var currentAutoSend = true

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext, this)
        }
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
    }

    fun isSpeechAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    fun setAppVisible(visible: Boolean, wakeEnabled: Boolean) {
        appVisible = visible
        if (!visible) {
            stopWakeWord()
            stopListening(showStatus = false)
        } else if (wakeEnabled && !wakeActive) {
            startWakeWord()
        }
    }

    fun startListening(languageTag: String, autoSend: Boolean = true) {
        mainHandler.post {
            currentAutoSend = autoSend
            stopWakeWord()
            stopSpeaking()
            cleanupRecognizer()

            if (!isSpeechAvailable()) {
                onListeningChanged(false)
                onStatus("Opening phone voice input…")
                onFallbackToSystemVoice(autoSend)
                return@post
            }

            val sr = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            if (sr == null) {
                onListeningChanged(false)
                onStatus("Opening phone voice input…")
                onFallbackToSystemVoice(autoSend)
                return@post
            }

            recognizer = sr
            var submitted = false

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListeningChanged(true)
                    onStatus(if (autoSend) "Listening… speak now." else "Listening… speak your message.")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    onStatus("Processing speech…")
                }

                override fun onError(error: Int) {
                    cleanupRecognizer()
                    onListeningChanged(false)
                    // On ColorOS/Realme/MIUI/Samsung/Pixel, inline SpeechRecognizer can fail with CLIENT/BUSY/SERVER/AUDIO.
                    // Automatically fall back to Android's native system voice dialog so voice always works!
                    val shouldFallback = error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_SERVER ||
                        error == SpeechRecognizer.ERROR_AUDIO ||
                        error == 11 || // ERROR_SERVER_DISCONNECTED
                        error == 12 || // ERROR_LANGUAGE_NOT_SUPPORTED
                        error == 13 || // ERROR_LANGUAGE_UNAVAILABLE
                        error == 14    // ERROR_CANNOT_CHECK_SUPPORT
                    if (shouldFallback && !submitted) {
                        onStatus("Switching to phone voice input…")
                        onFallbackToSystemVoice(autoSend)
                        return
                    }
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Allow Microphone permission in App Info."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech network error. Check your internet connection."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Didn't catch that. Tap mic and try again."
                        else -> "Voice input error ($error). Try again."
                    }
                    onStatus(msg)
                    onErrorToast(msg)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    cleanupRecognizer()
                    onListeningChanged(false)
                    if (text.isNotEmpty() && !submitted) {
                        submitted = true
                        onStatus(if (autoSend) "Sending voice message…" else "Added to message box.")
                        onFinalTranscript(text, autoSend)
                    } else {
                        val msg = "No speech detected. Try again."
                        onStatus(msg)
                        onErrorToast(msg)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotEmpty()) {
                        onStatus("Hearing: $partial")
                        onPartialTranscript(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }

            // Show listening state immediately so the user knows the tap worked even before onReadyForSpeech fires.
            onListeningChanged(true)
            onStatus("Starting mic…")
            runCatching { sr.startListening(intent) }
                .onFailure {
                    cleanupRecognizer()
                    onListeningChanged(false)
                    onStatus("Opening phone voice input…")
                    onFallbackToSystemVoice(autoSend)
                }
        }
    }

    fun stopListening(showStatus: Boolean = true) {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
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
        // Kept as a no-op since v3.6.0 removed always-on background mic loops.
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

    fun speak(text: String, languageTag: String): Boolean {
        if (text.isBlank()) return false
        if (!ttsReady || tts == null) {
            onErrorToast("Voice engine is still starting — tap Listen again in a moment.")
            return false
        }
        val locale = Locale.forLanguageTag(languageTag)
        val result = runCatching { tts?.setLanguage(locale) }.getOrNull()
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            runCatching { tts?.language = Locale("en", "IN") }
        }
        val cleaned = text
            .replace(Regex("```[\\s\\S]*?```"), " Code block omitted. ")
            .replace(Regex("[*`#]+"), "")
            .take(3500)
        val status = runCatching {
            tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "nexus_reply")
        }.getOrNull()
        return status == TextToSpeech.SUCCESS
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
