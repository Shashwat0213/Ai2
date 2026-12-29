package com.nexusai.app.native

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.nexusai.app.MainActivity
import com.nexusai.app.R

/**
 * Zero-mic Quick Voice Bar notification.
 *
 * Unlike an always-on SpeechRecognizer loop (which keeps Android's green microphone
 * privacy indicator active 24/7 and drains battery), this posts a lightweight silent
 * notification with 0% background microphone usage. Tapping "Speak" launches NEXUS AI
 * and activates the microphone strictly on demand, turning it off automatically after
 * the utterance completes.
 */
object NexusVoiceService {
    const val CHANNEL_ID = "nexus_quick_voice"
    const val NOTIFICATION_ID = 2001
    const val ACTION_START_VOICE = "com.nexusai.app.action.START_VOICE_ON_DEMAND"
    const val ACTION_SCAN_PHOTO = "com.nexusai.app.action.SCAN_PHOTO"
    const val ACTION_NEW_CHAT = "com.nexusai.app.action.NEW_CHAT"
    const val ACTION_OPEN_PLUGINS = "com.nexusai.app.action.OPEN_PLUGINS"
    const val ACTION_HIDE_BAR = "com.nexusai.app.action.HIDE_QUICK_BAR"
    const val EXTRA_VOICE_COMMAND = "extra_voice_command"
    const val EXTRA_FROM_WAKE_SERVICE = "extra_from_wake_service"

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(context: Context, @Suppress("UNUSED_PARAMETER") languageTag: String = "en-IN") {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(nm)

        val speakIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_START_VOICE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val speakPending = PendingIntent.getActivity(
            context, 10, speakIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val scanIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_SCAN_PHOTO
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val scanPending = PendingIntent.getActivity(
            context, 11, scanIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hideIntent = Intent(context, NexusQuickDismissReceiver::class.java).apply {
            action = ACTION_HIDE_BAR
        }
        val hidePending = PendingIntent.getBroadcast(
            context, 12, hideIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_nexus)
            .setContentTitle("NEXUS AI · Ready")
            .setContentText("Tap to speak or scan — mic stays OFF while idle")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(speakPending)
            .addAction(0, "Speak", speakPending)
            .addAction(0, "Scan", scanPending)
            .addAction(0, "Hide", hidePending)
            .build()

        nm.notify(NOTIFICATION_ID, notification)
        isRunning = true
    }

    fun stop(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIFICATION_ID)
        isRunning = false
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NEXUS Quick Voice Bar",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silent quick-launch shortcut to start voice on demand (no background mic)."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }
}

class NexusQuickDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == NexusVoiceService.ACTION_HIDE_BAR) {
            NexusVoiceService.stop(context)
        }
    }
}
