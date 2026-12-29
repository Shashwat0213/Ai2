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
    private val onWakeWordDetected: (String) -> Unit,
    private val onWakeWordFatalError: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var wakeRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var wakeActive = false
    private var wakeWanted = false
    private var appVisible = true
    private var wakeLanguage = "en-IN"
    private var wakeErrors = 0
    private var currentAutoSend = true
    private var restartWakeRunnable: Runnable? = null

    private val WAKE_PHRASE = Regex(
        "(?:\\b(?:hey|hi|hello|ok|okay|yo|wake up)\\s+)?\\b(?:nexus|nexas|nexis|naxus|next us)\\b|(?:हे|हाय|हेलो|ओके)?\\s*(?:नेक्सस|नैक्सस)",
        RegexOption.IGNORE_CASE
    )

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

    fun setAppVisible(visible: Boolean, inAppWakeEnabled: Boolean, languageTag: String = "en-IN") {
        appVisible = visible
        wakeWanted = inAppWakeEnabled
        wakeLanguage = languageTag
        if (!visible) {
            stopWakeWord(keepWanted = true)
            stopListening(showStatus = false)
        } else if (inAppWakeEnabled && recognizer == null && !wakeActive) {
            startWakeWord(languageTag)
        } else if (!inAppWakeEnabled) {
            stopWakeWord(keepWanted = false)
        }
    }

    fun startListening(languageTag: String, autoSend: Boolean = true) {
        mainHandler.post {
            currentAutoSend = autoSend
            stopWakeWord(keepWanted = wakeWanted)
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
                    maybeResumeWakeLater(1200L)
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
                    maybeResumeWakeLater(1500L)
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
            maybeResumeWakeLater(1200L)
        }
    }

    private fun cleanupRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    private fun maybeResumeWakeLater(delayMs: Long) {
        restartWakeRunnable?.let { mainHandler.removeCallbacks(it) }
        if (!wakeWanted || !appVisible) return
        val task = Runnable {
            if (wakeWanted && appVisible && recognizer == null && !wakeActive) {
                startWakeWord(wakeLanguage)
            }
        }
        restartWakeRunnable = task
        mainHandler.postDelayed(task, delayMs)
    }

    fun startWakeWord(languageTag: String = wakeLanguage) {
        wakeLanguage = languageTag
        wakeWanted = true
        mainHandler.post {
            if (!appVisible || recognizer != null) return@post
            if (!isSpeechAvailable()) {
                wakeWanted = false
                wakeActive = false
                onWakeWordFatalError("Speech recognition service not available on this phone.")
                return@post
            }
            cleanupWakeRecognizer()
            val sr = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            if (sr == null) {
                wakeWanted = false
                wakeActive = false
                onWakeWordFatalError("Could not start Hey Nexus listener on this phone.")
                return@post
            }
            wakeRecognizer = sr
            wakeActive = true
            var triggered = false

            fun checkAndTrigger(raw: String, isFinal: Boolean) {
                if (triggered) return
                val match = WAKE_PHRASE.find(raw) ?: return
                val trailing = raw.substring(match.range.last + 1)
                    .trim(' ', ',', '.', '!', '?', ':', '-')
                // Trigger immediately on partial if user only says "Hey Nexus", or wait briefly for final if they kept speaking
                if (!isFinal && trailing.isNotEmpty() && trailing.split(Regex("\\s+")).size < 3) {
                    return
                }
                triggered = true
                wakeErrors = 0
                wakeActive = false
                cleanupWakeRecognizer()
                onStatus(if (trailing.isNotBlank()) "Heard: \"$trailing\"" else "Hey Nexus! Listening…")
                onWakeWordDetected(trailing)
            }

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    wakeErrors = 0
                    onStatus("Say \"Hey Nexus\" anytime while app is open")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    wakeActive = false
                    cleanupWakeRecognizer()
                    if (!wakeWanted || !appVisible || triggered) return
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        wakeWanted = false
                        onWakeWordFatalError("Allow Microphone permission to use Hey Nexus wake word.")
                        return
                    }
                    wakeErrors++
                    if (wakeErrors >= 6 && error in listOf(
                            SpeechRecognizer.ERROR_CLIENT,
                            SpeechRecognizer.ERROR_SERVER,
                            SpeechRecognizer.ERROR_AUDIO
                        )
                    ) {
                        wakeWanted = false
                        onWakeWordFatalError("In-app Hey Nexus paused due to phone mic restriction. Tap the mic anytime.")
                        return
                    }
                    val delay = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 500L
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1500L
                        else -> 1200L
                    }
                    maybeResumeWakeLater(delay)
                }

                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    wakeActive = false
                    cleanupWakeRecognizer()
                    if (text.isNotEmpty()) checkAndTrigger(text, isFinal = true)
                    if (!triggered && wakeWanted && appVisible) {
                        maybeResumeWakeLater(500L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotEmpty()) checkAndTrigger(partial, isFinal = false)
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
            runCatching { sr.startListening(intent) }.onFailure {
                wakeActive = false
                cleanupWakeRecognizer()
                maybeResumeWakeLater(1500L)
            }
        }
    }

    fun stopWakeWord(keepWanted: Boolean = false) {
        if (!keepWanted) wakeWanted = false
        wakeActive = false
        restartWakeRunnable?.let { mainHandler.removeCallbacks(it) }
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
