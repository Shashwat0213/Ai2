package com.nexusai.app.data

import android.content.Context
import org.json.JSONObject

class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("nexus_ai_prefs", Context.MODE_PRIVATE)

    fun loadSession(): UserSession? {
        val uid = prefs.getString("uid", null) ?: return null
        val idToken = prefs.getString("idToken", null) ?: return null
        val refreshToken = prefs.getString("refreshToken", null) ?: return null
        return UserSession(
            uid = uid,
            email = prefs.getString("email", "").orEmpty(),
            displayName = prefs.getString("displayName", "").orEmpty(),
            photoUrl = prefs.getString("photoUrl", null),
            idToken = idToken,
            refreshToken = refreshToken,
            expiresAtMs = prefs.getLong("expiresAtMs", 0L)
        )
    }

    fun saveSession(session: UserSession) {
        prefs.edit()
            .putString("uid", session.uid)
            .putString("email", session.email)
            .putString("displayName", session.displayName)
            .putString("photoUrl", session.photoUrl)
            .putString("idToken", session.idToken)
            .putString("refreshToken", session.refreshToken)
            .putLong("expiresAtMs", session.expiresAtMs)
            .apply()
    }

    fun clearSession() {
        prefs.edit()
            .remove("uid")
            .remove("email")
            .remove("displayName")
            .remove("photoUrl")
            .remove("idToken")
            .remove("refreshToken")
            .remove("expiresAtMs")
            .apply()
    }

    fun loadPreferences(): AppPreferences {
        val rawModels = prefs.getString("selectedModels", "{}").orEmpty()
        val modelMap = mutableMapOf<String, String>()
        runCatching {
            val json = JSONObject(rawModels)
            json.keys().forEach { key -> modelMap[key] = json.optString(key) }
        }
        return AppPreferences(
            provider = prefs.getString("provider", "groq") ?: "groq",
            selectedModels = modelMap,
            modelMode = prefs.getString("modelMode", "auto") ?: "auto",
            modelGroup = prefs.getString("modelGroup", "all") ?: "all",
            themeMode = prefs.getString("themeMode", "dark") ?: "dark",
            autoLanguage = prefs.getBoolean("autoLanguage", true),
            notifyDone = prefs.getBoolean("notifyDone", false),
            voiceLanguage = prefs.getString("voiceLanguage", "en-IN") ?: "en-IN",
            voiceOutput = prefs.getBoolean("voiceOutput", false),
            liveWebEnabled = prefs.getBoolean("liveWebEnabled", true),
            inAppWakeWord = prefs.getBoolean("inAppWakeWord", false)
        )
    }

    fun savePreferences(p: AppPreferences) {
        val json = JSONObject()
        p.selectedModels.forEach { (k, v) -> json.put(k, v) }
        prefs.edit()
            .putString("provider", p.provider)
            .putString("selectedModels", json.toString())
            .putString("modelMode", p.modelMode)
            .putString("modelGroup", p.modelGroup)
            .putString("themeMode", p.themeMode)
            .putBoolean("autoLanguage", p.autoLanguage)
            .putBoolean("notifyDone", p.notifyDone)
            .putString("voiceLanguage", p.voiceLanguage)
            .putBoolean("voiceOutput", p.voiceOutput)
            .putBoolean("liveWebEnabled", p.liveWebEnabled)
            .putBoolean("inAppWakeWord", p.inAppWakeWord)
            .apply()
    }
}
