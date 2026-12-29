package com.nexusai.app.native

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nexusai.app.MainActivity
import com.nexusai.app.R
import java.util.Locale

/**
 * Foreground microphone service enabling background "Hey NEXUS" wake-word listening
 * and direct hands-free phone control commands even when using other apps.
 */
class NexusVoiceService : Service(), TextToSpeech.OnInitListener {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var running = false
    private var awaitingCommand = false
    private var langTag = "en-IN"

    companion object {
        const val CHANNEL_ID = "nexus_wake_service"
        const val NOTIFICATION_ID = 2001
        const val ACTION_START = "com.nexusai.app.action.START_WAKE"
        const val ACTION_STOP = "com.nexusai.app.action.STOP_WAKE"
        const val EXTRA_LANG = "extra_lang"
        const val EXTRA_VOICE_COMMAND = "extra_voice_command"
        const val EXTRA_FROM_WAKE_SERVICE = "extra_from_wake_service"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, languageTag: String) {
            val intent = Intent(context, NexusVoiceService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LANG, languageTag)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, NexusVoiceService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        tts = TextToSpeech(applicationContext, this)
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }
        intent?.getStringExtra(EXTRA_LANG)?.takeIf { it.isNotBlank() }?.let { langTag = it }

        if (!running) {
            val notification = buildNotification("Listening in background for \"Hey NEXUS\"")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            running = true
            isRunning = true
            startListenCycle()
        }
        return START_STICKY
    }

    private fun startListenCycle() {
        handler.post {
            if (!running) return@post
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                stopSelfCleanly()
                return@post
            }
            cleanupRecognizer()
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer = sr
            val wakeRegex = Regex("\\bhey\\s+nexus\\b", RegexOption.IGNORE_CASE)
            var handled = false

            fun retry(delayMs: Long) {
                cleanupRecognizer()
                if (running && !handled) {
                    handler.postDelayed({ startListenCycle() }, delayMs)
                }
            }

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        stopSelfCleanly()
                        return
                    }
                    if (awaitingCommand) {
                        awaitingCommand = false
                        updateNotification("Listening in background for \"Hey NEXUS\"")
                    }
                    retry(if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) 450L else 1800L)
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                    if (handled || spoken.isEmpty()) {
                        retry(400L)
                        return
                    }
                    if (awaitingCommand) {
                        handled = true
                        awaitingCommand = false
                        handleSpokenCommand(spoken)
                        handler.postDelayed({ startListenCycle() }, 900L)
                        return
                    }
                    if (wakeRegex.containsMatchIn(spoken)) {
                        val afterWake = spoken.replace(Regex(".*\\bhey\\s+nexus[,\\s]*", RegexOption.IGNORE_CASE), "").trim()
                        if (afterWake.isNotEmpty()) {
                            handled = true
                            handleSpokenCommand(afterWake)
                            handler.postDelayed({ startListenCycle() }, 900L)
                        } else {
                            handled = true
                            awaitingCommand = true
                            updateNotification("Listening for your command…")
                            speak("Yes, how can I help?")
                            handler.postDelayed({ startListenCycle() }, 700L)
                        }
                    } else {
                        retry(350L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (awaitingCommand) return
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.joinToString(" ").orEmpty()
                    if (!handled && wakeRegex.containsMatchIn(partial)) {
                        val afterWake = partial.replace(Regex(".*\\bhey\\s+nexus[,\\s]*", RegexOption.IGNORE_CASE), "").trim()
                        if (afterWake.isEmpty()) {
                            updateNotification("Heard \"Hey NEXUS\"… keep speaking")
                        }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (awaitingCommand) langTag else "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            runCatching { sr.startListening(intent) }.onFailure { retry(1800L) }
        }
    }

    private fun handleSpokenCommand(command: String) {
        val actionResult = PhoneActionHelper.tryExecute(this, command)
        if (actionResult != null) {
            updateNotification(actionResult.message)
            speak(actionResult.speakText)
            return
        }
        // Not a direct phone command: bring NEXUS AI to front and send to Smart Auto AI!
        updateNotification("Opening NEXUS AI: \"$command\"")
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_VOICE_COMMAND, command)
            putExtra(EXTRA_FROM_WAKE_SERVICE, true)
        }
        startActivity(openIntent)
    }

    private fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        val locale = Locale.forLanguageTag(langTag)
        val res = tts?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale("en", "IN")
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nexus_bg")
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Hey NEXUS Background Listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Hey NEXUS wake-word listening active in the background."
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(content: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(this, 10, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val stopIntent = Intent(this, NexusVoiceService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(this, 11, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_nexus)
            .setColor(0xFF42DFF1.toInt())
            .setContentTitle("NEXUS AI · Background Voice")
            .setContentText(content)
            .setOngoing(true)
            .setContentIntent(openPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }

    private fun cleanupRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    private fun stopSelfCleanly() {
        running = false
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        cleanupRecognizer()
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        cleanupRecognizer()
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
