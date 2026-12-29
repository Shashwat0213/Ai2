package com.nexusai.app.native

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PhoneActionResult(
    val handled: Boolean,
    val message: String,
    val speakText: String = message
)

/**
 * Executes safe on-device Android phone control commands spoken/typed in English or Hinglish.
 * Returns null if the input is a normal AI query.
 */
object PhoneActionHelper {
    private val APP_ALIASES = mapOf(
        "whatsapp" to "com.whatsapp",
        "youtube" to "com.google.android.youtube",
        "chrome" to "com.android.chrome",
        "instagram" to "com.instagram.android",
        "telegram" to "org.telegram.messenger",
        "spotify" to "com.spotify.music",
        "gmail" to "com.google.android.gm",
        "maps" to "com.google.android.apps.maps",
        "google maps" to "com.google.android.apps.maps",
        "play store" to "com.android.vending",
        "facebook" to "com.facebook.katana",
        "snapchat" to "com.snapchat.android",
        "twitter" to "com.twitter.android",
        "x" to "com.twitter.android",
        "netflix" to "com.netflix.mediaclient",
        "paytm" to "net.one97.paytm",
        "phonepe" to "com.phonepe.app",
        "gpay" to "com.google.android.apps.nbu.paisa.user",
        "google pay" to "com.google.android.apps.nbu.paisa.user",
        "यूट्यूब" to "com.google.android.youtube",
        "युटुब" to "com.google.android.youtube",
        "व्हाट्सएप" to "com.whatsapp",
        "इंस्टाग्राम" to "com.instagram.android",
        "क्रोम" to "com.android.chrome",
        "स्पॉटिफाई" to "com.spotify.music",
        "जीमेल" to "com.google.android.gm",
        "मैप्स" to "com.google.android.apps.maps",
        "टेलीग्राम" to "org.telegram.messenger"
    )

    fun tryExecute(context: Context, rawInput: String): PhoneActionResult? {
        val text = rawInput.trim()
            .replace(Regex("^hey\\s+nexus[,\\s]*", RegexOption.IGNORE_CASE), "")
            .trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase(Locale.US)

        // 1. Flashlight / Torch (English + Hinglish + Devanagari)
        if (Regex("\\b(torch|flashlight|flash light|light)\\b|(टॉर्च|फ्लैशलाइट|लाइट)").containsMatchIn(lower)) {
            if (Regex("\\b(on|chalu|jalao|start|enable)\\b|(ऑन|चालू|जलाओ)").containsMatchIn(lower)) {
                return setTorch(context, true)
            }
            if (Regex("\\b(off|band|bujhao|stop|disable)\\b|(ऑफ|बंद|बुझाओ)").containsMatchIn(lower)) {
                return setTorch(context, false)
            }
        }

        // 2. Volume controls
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Regex("\\b(volume up|increase volume|awaaz badhao|awaz badhao|sound up|louder)\\b|(आवाज़ बढ़ाओ|वॉल्यूम बढ़ाओ)").containsMatchIn(lower)) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            return PhoneActionResult(true, "🔊 Volume increased.", "Volume increased.")
        }
        if (Regex("\\b(volume down|decrease volume|awaaz kam|awaz kam|sound down|quieter)\\b|(आवाज़ कम|वॉल्यूम कम)").containsMatchIn(lower)) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            return PhoneActionResult(true, "🔉 Volume decreased.", "Volume decreased.")
        }
        if (Regex("\\b(mute|silent|awaaz band|awaz band|unmute)\\b|(म्यूट|साइलेंट)").containsMatchIn(lower)) {
            val isUnmute = lower.contains("unmute")
            val dir = if (isUnmute) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
            val msg = if (isUnmute) "🔊 Audio unmuted." else "🔇 Audio muted."
            return PhoneActionResult(true, msg, msg)
        }

        // 3. Battery & Time/Date (English + Hinglish + Devanagari)
        if (Regex("\\b(battery|charging|charge)\\b|(बैटरी|चार्ज)").containsMatchIn(lower) &&
            Regex("\\b(level|percent|percentage|status|kitni|kitna|how much|check|batao)\\b|(कितनी|कितना|बताओ|चेक|परसेंट)").containsMatchIn(lower)
        ) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val charging = if (bm.isCharging) " and charging" else ""
            val msg = "🔋 Battery is at $pct%$charging."
            return PhoneActionResult(true, msg, "Battery is at $pct percent$charging.")
        }
        if (Regex("\\b(what time|time kya|current time|samay kya|kitne baje)\\b|(समय क्या|टाइम क्या|कितने बजे)").containsMatchIn(lower)) {
            val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val msg = "🕒 Current time is $now."
            return PhoneActionResult(true, msg, "It is $now.")
        }
        if (Regex("\\b(what date|today'?s date|aaj ki date|aaj kya tarikh|which day)\\b|(आज की तारीख|आज क्या तारीख)").containsMatchIn(lower)) {
            val today = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
            val msg = "📅 Today is $today."
            return PhoneActionResult(true, msg, "Today is $today.")
        }

        // 4. Settings shortcuts
        if (Regex("\\b(wifi|wi-fi)\\s*(settings?|on|off|kholo|open)\\b").containsMatchIn(lower) || lower == "open wifi") {
            return launchIntent(context, Intent(Settings.ACTION_WIFI_SETTINGS), "Opening Wi-Fi settings.")
        }
        if (Regex("\\bbluetooth\\s*(settings?|on|off|kholo|open)\\b").containsMatchIn(lower)) {
            return launchIntent(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Opening Bluetooth settings.")
        }
        if (Regex("\\b(open settings|settings kholo|settings open)\\b|(सेटिंग्स खोलो|सेटिंग खोलो)").containsMatchIn(lower)) {
            return launchIntent(context, Intent(Settings.ACTION_SETTINGS), "Opening Settings.")
        }

        // 5. Alarm & Timer
        Regex("\\b(?:set\\s+)?alarm\\s+(?:for|at|lagao)?\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\b")
            .find(lower)?.let { m ->
                var hour = m.groupValues[1].toIntOrNull() ?: return@let null
                val minute = m.groupValues[2].toIntOrNull() ?: 0
                val ampm = m.groupValues[3]
                if (ampm == "pm" && hour in 1..11) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                if (hour in 0..23 && minute in 0..59) {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, minute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, "NEXUS Alarm")
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    }
                    return launchIntent(context, intent, String.format(Locale.US, "⏰ Setting alarm for %02d:%02d.", hour, minute))
                }
            }

        (Regex("\\b(\\d{1,3})\\s*(minute|minutes|min|second|seconds|sec|hour|hours)\\s*(?:ka\\s+)?timer\\b")
            .find(lower) ?: Regex("\\btimer\\s+(?:for|lagao)?\\s*(\\d{1,3})\\s*(minute|minutes|min|second|seconds|sec|hour|hours)\\b").find(lower))
            ?.let { m ->
                val amount = m.groupValues[1].toIntOrNull() ?: return@let null
                val unit = m.groupValues[2]
                val seconds = when {
                    unit.startsWith("hour") -> amount * 3600
                    unit.startsWith("min") -> amount * 60
                    else -> amount
                }
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    putExtra(AlarmClock.EXTRA_MESSAGE, "NEXUS Timer")
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                }
                return launchIntent(context, intent, "⏱️ Starting a $amount $unit timer.")
            }

        // 6. Dial a phone number
        Regex("\\b(?:call|dial|phone lagao)\\s+([+]?[0-9][0-9\\s-]{5,})\\b").find(lower)?.let { m ->
            val num = m.groupValues[1].replace(Regex("\\s+"), "")
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num"))
            return launchIntent(context, intent, "📞 Opening dialer for $num.")
        }

        // 7. YouTube Play / Search (English + Hinglish + Devanagari Hindi)
        val ytQuery = listOf(
            Regex("^(?:play|watch)\\s+(.+?)\\s+(?:on\\s+)?(?:youtube|yt)$", RegexOption.IGNORE_CASE),
            Regex("^(?:youtube\\s+(?:par|pe|on)\\s+search(?:\\s+karo)?|search\\s+youtube\\s+for|play\\s+on\\s+youtube|youtube\\s+play)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:youtube|yt)\\s+(?:par|pe)\\s+(?:play|chalao|dikhao|search)(?:\\s+karo)?$", RegexOption.IGNORE_CASE),
            Regex("^(?:प्ले|चलाओ)\\s+(.+?)\\s+(?:ऑन\\s+)?(?:यूट्यूब|युटुब|youtube)(?:\\s+पर)?$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:यूट्यूब|युटुब)\\s+(?:पर\\s+)?(?:प्ले|चलाओ|दिखाओ|खोलो|सर्च)$", RegexOption.IGNORE_CASE)
        ).firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1)?.trim() }
        if (!ytQuery.isNullOrBlank()) {
            return openYouTubeSearch(context, ytQuery)
        }

        Regex("^(?:navigate\\s+to|directions?\\s+to|rasta\\s+dikhao)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(text)?.let { m ->
                val place = m.groupValues[1].trim()
                val uri = Uri.parse("google.navigation:q=${URLEncoder.encode(place, "UTF-8")}")
                return launchIntent(
                    context,
                    Intent(Intent.ACTION_VIEW, uri),
                    "🗺️ Navigating to $place."
                )
            }

        Regex("^(?:google\\s+(?:search|par\\s+search\\s+karo)|search\\s+google\\s+for)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(text)?.let { m ->
                val q = m.groupValues[1].trim()
                val uri = Uri.parse("https://www.google.com/search?q=${URLEncoder.encode(q, "UTF-8")}")
                return launchIntent(context, Intent(Intent.ACTION_VIEW, uri), "🔍 Searching Google for \"$q\".")
            }

        // 8. Open camera
        if (Regex("\\b(open camera|camera kholo|camera open)\\b|(कैमरा खोलो|कैमरा ओपन)").containsMatchIn(lower)) {
            return launchIntent(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "📷 Opening Camera.")
        }

        // 9. Open installed app ("open WhatsApp", "YouTube kholo", "यूट्यूब खोलो")
        val openTarget = Regex("^open\\s+(.+)$", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trim()
            ?: Regex("^(.+?)\\s+(?:kholo|open\\s+karo|chalao|launch\\s+karo|खोलो|चलाओ)$", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trim()
        if (!openTarget.isNullOrBlank() && openTarget.split(Regex("\\s+")).size <= 3) {
            return openApp(context, openTarget)
        }

        return null
    }

    private fun openYouTubeSearch(context: Context, query: String): PhoneActionResult {
        val uri = Uri.parse("https://www.youtube.com/results?search_query=${URLEncoder.encode(query, "UTF-8")}")
        val appIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedApp = runCatching {
            context.startActivity(appIntent)
            true
        }.getOrDefault(false)
        if (launchedApp) {
            return PhoneActionResult(true, "▶️ Opening YouTube for \"$query\".", "Opening YouTube for $query.")
        }
        return launchIntent(context, Intent(Intent.ACTION_VIEW, uri), "▶️ Opening YouTube for \"$query\".")
    }

    private fun setTorch(context: Context, enabled: Boolean): PhoneActionResult {
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return PhoneActionResult(false, "No flashlight found on this device.")
            cm.setTorchMode(cameraId, enabled)
            val msg = if (enabled) "🔦 Flashlight turned ON." else "Flashlight turned OFF."
            PhoneActionResult(true, msg, msg)
        }.getOrElse {
            PhoneActionResult(false, "Could not toggle flashlight: ${it.message}")
        }
    }

    private fun openApp(context: Context, target: String): PhoneActionResult? {
        val pm = context.packageManager
        val key = target.lowercase(Locale.US).trim()
        // Known popular apps first
        APP_ALIASES[key]?.let { pkg ->
            pm.getLaunchIntentForPackage(pkg)?.let { intent ->
                return launchIntent(context, intent, "🚀 Opening $target.")
            }
        }
        // Fallback: search installed launchable apps by label
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = runCatching { pm.queryIntentActivities(query, PackageManager.MATCH_DEFAULT_ONLY) }.getOrDefault(emptyList())
        val match = apps.firstOrNull { it.loadLabel(pm).toString().equals(target, ignoreCase = true) }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().contains(target, ignoreCase = true) }
        if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            if (launch != null) {
                val appName = match.loadLabel(pm).toString()
                return launchIntent(context, launch, "🚀 Opening $appName.")
            }
        }
        return null // Not an app name — let AI handle it normally!
    }

    private fun launchIntent(context: Context, intent: Intent, successMessage: String): PhoneActionResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            PhoneActionResult(true, successMessage, successMessage.replace(Regex("[^\\p{L}\\p{N}\\s.,:!?'\"()-]"), "").trim())
        }.getOrElse {
            PhoneActionResult(false, "Could not open requested app or action: ${it.message}")
        }
    }
}
