package com.nexusai.app.data

import com.nexusai.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class FirebaseClient {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val formMedia = "application/x-www-form-urlencoded".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val apiKey = BuildConfig.FIREBASE_API_KEY
    private val projectId = BuildConfig.FIREBASE_PROJECT_ID
    private val authBase = "https://identitytoolkit.googleapis.com/v1"
    private val firestoreBase = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents"

    suspend fun signInWithEmail(email: String, password: String): UserSession = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("email", email.trim())
            .put("password", password)
            .put("returnSecureToken", true)
        val data = postJson("$authBase/accounts:signInWithPassword?key=$apiKey", body)
        parseAuthSession(data)
    }

    suspend fun signUpWithEmail(name: String, email: String, password: String): UserSession = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("email", email.trim())
            .put("password", password)
            .put("returnSecureToken", true)
        val data = postJson("$authBase/accounts:signUp?key=$apiKey", body)
        var session = parseAuthSession(data)
        if (name.isNotBlank()) {
            val update = JSONObject()
                .put("idToken", session.idToken)
                .put("displayName", name.trim())
                .put("returnSecureToken", true)
            val updated = postJson("$authBase/accounts:update?key=$apiKey", update)
            session = session.copy(
                displayName = updated.optString("displayName", name.trim()),
                idToken = updated.optString("idToken", session.idToken),
                refreshToken = updated.optString("refreshToken", session.refreshToken)
            )
        }
        session
    }

    suspend fun signInWithGoogleIdToken(googleIdToken: String): UserSession = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("postBody", "id_token=${URLEncoder.encode(googleIdToken, "UTF-8")}&providerId=google.com")
            .put("requestUri", "https://workflow-709b0.firebaseapp.com")
            .put("returnIdpCredential", true)
            .put("returnSecureToken", true)
        val data = postJson("$authBase/accounts:signInWithIdp?key=$apiKey", body)
        parseAuthSession(data)
    }

    suspend fun sendPasswordReset(email: String): Unit = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("requestType", "PASSWORD_RESET")
            .put("email", email.trim())
        postJson("$authBase/accounts:sendOobCode?key=$apiKey", body)
    }

    suspend fun refreshSession(session: UserSession): UserSession = withContext(Dispatchers.IO) {
        val form = "grant_type=refresh_token&refresh_token=${URLEncoder.encode(session.refreshToken, "UTF-8")}"
        val req = Request.Builder()
            .url("https://securetoken.googleapis.com/v1/token?key=$apiKey")
            .post(form.toRequestBody(formMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            if (!resp.isSuccessful) {
                throw IllegalStateException("Session expired. Please sign in again.")
            }
            val expiresIn = json.optString("expires_in", "3600").toLongOrNull() ?: 3600L
            session.copy(
                idToken = json.getString("id_token"),
                refreshToken = json.optString("refresh_token", session.refreshToken),
                expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L
            )
        }
    }

    // Firestore REST API matching firestore.rules: /users/{uid}/chats/{chatId}
    suspend fun listChats(session: UserSession): List<ChatSummary> = withContext(Dispatchers.IO) {
        val query = JSONObject().put(
            "structuredQuery",
            JSONObject()
                .put("from", JSONArray().put(JSONObject().put("collectionId", "chats")))
                .put(
                    "orderBy",
                    JSONArray().put(
                        JSONObject()
                            .put("field", JSONObject().put("fieldPath", "updatedAt"))
                            .put("direction", "DESCENDING")
                    )
                )
                .put("limit", 50)
        )
        val url = "$firestoreBase/users/${session.uid}:runQuery"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${session.idToken}")
            .post(query.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseFirestoreError(raw, resp.code))
            }
            val array = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
            val out = mutableListOf<ChatSummary>()
            for (i in 0 until array.length()) {
                val doc = array.optJSONObject(i)?.optJSONObject("document") ?: continue
                val name = doc.optString("name")
                val id = name.substringAfterLast("/")
                val fields = doc.optJSONObject("fields") ?: continue
                out.add(
                    ChatSummary(
                        id = id,
                        title = fields.optJSONObject("title")?.optString("stringValue").orEmpty().ifBlank { "New conversation" },
                        provider = fields.optJSONObject("provider")?.optString("stringValue").orEmpty().ifBlank { "groq" },
                        model = fields.optJSONObject("model")?.optString("stringValue").orEmpty(),
                        updatedAt = fields.optJSONObject("updatedAt")?.optString("timestampValue").orEmpty()
                    )
                )
            }
            out
        }
    }

    suspend fun getChat(session: UserSession, chatId: String): ChatDocument = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$firestoreBase/users/${session.uid}/chats/${URLEncoder.encode(chatId, "UTF-8")}")
            .header("Authorization", "Bearer ${session.idToken}")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseFirestoreError(raw, resp.code))
            }
            val doc = JSONObject(raw)
            val fields = doc.optJSONObject("fields") ?: JSONObject()
            val msgValues = fields.optJSONObject("messages")?.optJSONObject("arrayValue")?.optJSONArray("values") ?: JSONArray()
            val messages = mutableListOf<ChatMessage>()
            for (i in 0 until msgValues.length()) {
                val mf = msgValues.optJSONObject(i)?.optJSONObject("mapValue")?.optJSONObject("fields") ?: continue
                val role = mf.optJSONObject("role")?.optString("stringValue").orEmpty().ifBlank { "user" }
                val content = mf.optJSONObject("content")?.optString("stringValue").orEmpty()
                messages.add(ChatMessage(role = role, content = content))
            }
            ChatDocument(
                id = chatId,
                title = fields.optJSONObject("title")?.optString("stringValue").orEmpty().ifBlank { "New conversation" },
                provider = fields.optJSONObject("provider")?.optString("stringValue").orEmpty().ifBlank { "groq" },
                model = fields.optJSONObject("model")?.optString("stringValue").orEmpty(),
                messages = messages,
                createdAt = fields.optJSONObject("createdAt")?.optString("timestampValue")
            )
        }
    }

    suspend fun saveChat(
        session: UserSession,
        chatId: String,
        title: String,
        provider: String,
        model: String,
        messages: List<ChatMessage>,
        existingCreatedAt: String?
    ): String = withContext(Dispatchers.IO) {
        val nowIso = formatIsoNow()
        val createdAt = existingCreatedAt ?: nowIso
        val safeTitle = title.replace(Regex("\\s+"), " ").trim().take(58).ifBlank { "New conversation" }
        val msgArray = JSONArray()
        messages.takeLast(80).forEach { m ->
            msgArray.put(
                JSONObject().put(
                    "mapValue",
                    JSONObject().put(
                        "fields",
                        JSONObject()
                            .put("role", JSONObject().put("stringValue", if (m.role == "assistant") "assistant" else "user"))
                            .put("content", JSONObject().put("stringValue", m.content))
                    )
                )
            )
        }
        val fields = JSONObject()
            .put("title", JSONObject().put("stringValue", safeTitle))
            .put("messages", JSONObject().put("arrayValue", JSONObject().put("values", msgArray)))
            .put("provider", JSONObject().put("stringValue", provider))
            .put("model", JSONObject().put("stringValue", model))
            .put("createdAt", JSONObject().put("timestampValue", createdAt))
            .put("updatedAt", JSONObject().put("timestampValue", nowIso))
        val body = JSONObject().put("fields", fields)
        val req = Request.Builder()
            .url("$firestoreBase/users/${session.uid}/chats/${URLEncoder.encode(chatId, "UTF-8")}")
            .header("Authorization", "Bearer ${session.idToken}")
            .patch(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(parseFirestoreError(raw, resp.code))
            }
        }
        createdAt
    }

    suspend fun deleteChat(session: UserSession, chatId: String): Unit = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$firestoreBase/users/${session.uid}/chats/${URLEncoder.encode(chatId, "UTF-8")}")
            .header("Authorization", "Bearer ${session.idToken}")
            .delete()
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful && resp.code != 404) {
                throw IllegalStateException(parseFirestoreError(raw, resp.code))
            }
        }
    }

    private fun postJson(url: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            if (!resp.isSuccessful) {
                val code = json.optJSONObject("error")?.optString("message").orEmpty()
                throw IllegalStateException(mapAuthError(code, resp.code))
            }
            return json
        }
    }

    private fun parseAuthSession(json: JSONObject): UserSession {
        val expiresIn = json.optString("expiresIn", "3600").toLongOrNull() ?: 3600L
        val email = json.optString("email", "")
        val display = json.optString("displayName", "").ifBlank { email.substringBefore("@") }
        return UserSession(
            uid = json.getString("localId"),
            email = email,
            displayName = display,
            photoUrl = json.optString("photoUrl").takeIf { it.isNotBlank() },
            idToken = json.getString("idToken"),
            refreshToken = json.getString("refreshToken"),
            expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L
        )
    }

    private fun mapAuthError(raw: String, httpCode: Int): String = when {
        raw.startsWith("EMAIL_EXISTS") -> "This email is already registered."
        raw.startsWith("INVALID_EMAIL") -> "Enter a valid email address."
        raw.startsWith("WEAK_PASSWORD") -> "Use a password with at least 6 characters."
        raw.startsWith("INVALID_LOGIN_CREDENTIALS") || raw.startsWith("INVALID_PASSWORD") || raw.startsWith("EMAIL_NOT_FOUND") ->
            "Email or password is incorrect."
        raw.startsWith("TOO_MANY_ATTEMPTS_TRY_LATER") -> "Too many attempts. Please wait and try again."
        raw.startsWith("USER_DISABLED") -> "This account has been disabled."
        raw.startsWith("OPERATION_NOT_ALLOWED") -> "Enable this sign-in method in Firebase Authentication."
        raw.isNotBlank() -> raw
        else -> "Authentication failed (HTTP $httpCode)."
    }

    private fun parseFirestoreError(raw: String, code: Int): String {
        val msg = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
        return msg?.takeIf { it.isNotBlank() } ?: "Cloud history error (HTTP $code)."
    }

    private fun formatIsoNow(): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(java.util.Date())
    }
}
