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

class NexusApiClient {
    private val base = BuildConfig.API_BASE_URL.trimEnd('/')
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun health(): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$base/api/health").get().build()
        client.newCall(req).execute().use { resp ->
            val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrDefault(JSONObject())
            resp.isSuccessful && json.optString("status") == "ok"
        }
    }

    suspend fun fetchModels(token: String, provider: String): List<ModelInfo> = withContext(Dispatchers.IO) {
        val data = get(token, "/api/models/${URLEncoder.encode(provider, "UTF-8")}")
        val arr = data.optJSONArray("models") ?: JSONArray()
        val list = mutableListOf<ModelInfo>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id.isNotBlank()) list.add(ModelInfo(id = id, name = item.optString("name", id)))
        }
        list.sortedBy { it.id.lowercase() }
    }

    suspend fun sendChat(
        token: String,
        provider: String,
        model: String,
        messages: List<ChatMessage>,
        lastMessageContent: String,
        lastMessageAttachments: List<AttachmentItem>,
        workspaceToolsEnabled: Boolean,
        clientWebGrounded: Boolean = false,
        onCallCreated: ((okhttp3.Call) -> Unit)? = null
    ): ChatReply = withContext(Dispatchers.IO) {
        val msgArray = JSONArray()
        val recent = messages.takeLast(40)
        recent.forEachIndexed { idx, msg ->
            val obj = JSONObject()
                .put("role", if (msg.role == "assistant") "assistant" else "user")
                .put("content", if (idx == recent.lastIndex) lastMessageContent else msg.content)
            if (idx == recent.lastIndex && lastMessageAttachments.isNotEmpty()) {
                val attArr = JSONArray()
                lastMessageAttachments.forEach { a ->
                    if (a.isImage && !a.dataUrl.isNullOrBlank()) {
                        attArr.put(
                            JSONObject()
                                .put("type", "image_url")
                                .put("image_url", JSONObject().put("url", a.dataUrl))
                        )
                    } else if (!a.isImage) {
                        attArr.put(
                            JSONObject()
                                .put("type", "text")
                                .put("text", "\n\n[Extracted file: ${a.name}]\n${a.extractedText.orEmpty().take(24_000)}")
                        )
                    }
                }
                if (attArr.length() > 0) obj.put("attachments", attArr)
            }
            msgArray.put(obj)
        }
        val body = JSONObject()
            .put("provider", provider)
            .put("model", model)
            .put("messages", msgArray)
            .put("workspaceToolsEnabled", workspaceToolsEnabled)
            .put("clientWebGrounded", clientWebGrounded)
        val req = Request.Builder()
            .url("$base/api/chat")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        val call = client.newCall(req)
        onCallCreated?.invoke(call)
        val data = call.execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            if (!resp.isSuccessful) {
                val msg = json.optString("error").ifBlank { "Backend request failed (${resp.code})" }
                throw IllegalStateException(msg)
            }
            json
        }
        val toolsArr = data.optJSONArray("toolsUsed") ?: JSONArray()
        val tools = (0 until toolsArr.length()).mapNotNull { toolsArr.optString(it).takeIf(String::isNotBlank) }
        ChatReply(reply = data.optString("reply"), toolsUsed = tools)
    }

    suspend fun googleStatus(token: String): GoogleWorkspaceStatus = withContext(Dispatchers.IO) {
        val data = get(token, "/api/google/status")
        val services = data.optJSONObject("services") ?: JSONObject()
        fun parse(key: String): ServiceHealth {
            val s = services.optJSONObject(key) ?: return ServiceHealth(false, "Not checked")
            return ServiceHealth(s.optBoolean("ok", false), s.optString("message", ""))
        }
        GoogleWorkspaceStatus(
            connected = data.optBoolean("connected", false),
            gmail = parse("gmail"),
            calendar = parse("calendar"),
            drive = parse("drive")
        )
    }

    suspend fun startGoogleOAuth(token: String): String = withContext(Dispatchers.IO) {
        val data = post(token, "/api/google/oauth/start", JSONObject())
        val url = data.optString("url")
        if (!url.startsWith("https://accounts.google.com/")) {
            throw IllegalStateException("Google returned an invalid authorization URL.")
        }
        url
    }

    suspend fun disconnectGoogle(token: String): Unit = withContext(Dispatchers.IO) {
        delete(token, "/api/google/disconnect")
    }

    suspend fun getWorkspacePermissions(token: String): WorkspacePermissions = withContext(Dispatchers.IO) {
        val data = get(token, "/api/google/permissions")
        val s = data.optJSONObject("services") ?: JSONObject()
        WorkspacePermissions(
            gmail = s.optBoolean("gmail", true),
            calendar = s.optBoolean("calendar", true),
            drive = s.optBoolean("drive", true)
        )
    }

    suspend fun saveWorkspacePermissions(token: String, perms: WorkspacePermissions): WorkspacePermissions = withContext(Dispatchers.IO) {
        val body = JSONObject().put(
            "services",
            JSONObject()
                .put("gmail", perms.gmail)
                .put("calendar", perms.calendar)
                .put("drive", perms.drive)
        )
        val data = put(token, "/api/google/permissions", body)
        val s = data.optJSONObject("services") ?: JSONObject()
        WorkspacePermissions(
            gmail = s.optBoolean("gmail", perms.gmail),
            calendar = s.optBoolean("calendar", perms.calendar),
            drive = s.optBoolean("drive", perms.drive)
        )
    }

    suspend fun searchGmail(token: String, query: String): List<GmailMessageItem> = withContext(Dispatchers.IO) {
        val res = executeWorkspaceTool(token, "gmail.search", JSONObject().put("query", query).put("maxResults", 8))
        val arr = res.optJSONArray("messages") ?: JSONArray()
        (0 until arr.length()).mapNotNull { idx ->
            val m = arr.optJSONObject(idx) ?: return@mapNotNull null
            GmailMessageItem(
                id = m.optString("id"),
                from = m.optString("from", "Unknown"),
                subject = m.optString("subject", "(No subject)"),
                date = m.optString("date"),
                snippet = m.optString("snippet")
            )
        }
    }

    suspend fun readGmail(token: String, messageId: String): ToolPreview = withContext(Dispatchers.IO) {
        val res = executeWorkspaceTool(token, "gmail.get", JSONObject().put("messageId", messageId))
        ToolPreview(
            title = res.optString("subject", "(No subject)"),
            meta = listOf(res.optString("from"), res.optString("date")).filter { it.isNotBlank() }.joinToString(" · "),
            body = res.optString("text").ifBlank { res.optString("snippet", "No plain-text content available.") }
        )
    }

    suspend fun listCalendar(token: String, days: Int): List<CalendarEventItem> = withContext(Dispatchers.IO) {
        val res = executeWorkspaceTool(token, "calendar.list", JSONObject().put("days", days).put("maxResults", 20))
        val arr = res.optJSONArray("events") ?: JSONArray()
        (0 until arr.length()).mapNotNull { idx ->
            val e = arr.optJSONObject(idx) ?: return@mapNotNull null
            CalendarEventItem(
                id = e.optString("id"),
                summary = e.optString("summary", "(No title)"),
                start = e.optString("start"),
                end = e.optString("end"),
                location = e.optString("location"),
                description = e.optString("description")
            )
        }
    }

    suspend fun searchDrive(token: String, query: String): List<DriveFileItem> = withContext(Dispatchers.IO) {
        val res = executeWorkspaceTool(token, "drive.search", JSONObject().put("query", query).put("maxResults", 12))
        val arr = res.optJSONArray("files") ?: JSONArray()
        (0 until arr.length()).mapNotNull { idx ->
            val f = arr.optJSONObject(idx) ?: return@mapNotNull null
            DriveFileItem(
                id = f.optString("id"),
                name = f.optString("name", "Untitled"),
                mimeType = f.optString("mimeType"),
                modifiedTime = f.optString("modifiedTime")
            )
        }
    }

    suspend fun previewDrive(token: String, fileId: String): ToolPreview = withContext(Dispatchers.IO) {
        val res = executeWorkspaceTool(token, "drive.preview", JSONObject().put("fileId", fileId))
        val file = res.optJSONObject("file") ?: JSONObject()
        ToolPreview(
            title = file.optString("name", "Preview"),
            meta = file.optString("mimeType"),
            body = res.optString("text", "No plain-text content available.")
        )
    }

    suspend fun listMcpServers(token: String): List<McpServerItem> = withContext(Dispatchers.IO) {
        val data = get(token, "/api/mcp/servers")
        val arr = data.optJSONArray("servers") ?: JSONArray()
        (0 until arr.length()).mapNotNull { idx ->
            val s = arr.optJSONObject(idx) ?: return@mapNotNull null
            val tArr = s.optJSONArray("tools") ?: JSONArray()
            val tools = (0 until tArr.length()).mapNotNull { tIdx ->
                val t = tArr.optJSONObject(tIdx) ?: return@mapNotNull null
                McpToolItem(
                    name = t.optString("name"),
                    description = t.optString("description", "No description provided"),
                    readOnly = t.optBoolean("readOnly", false),
                    aiEnabled = t.optBoolean("aiEnabled", false)
                )
            }
            McpServerItem(
                id = s.optString("id"),
                name = s.optString("name"),
                url = s.optString("url"),
                connected = s.optBoolean("connected", false),
                tools = tools
            )
        }
    }

    suspend fun connectMcpServer(token: String, name: String, url: String, bearerToken: String): Int = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("name", name.trim())
            .put("url", url.trim())
            .put("token", bearerToken)
        val data = post(token, "/api/mcp/servers", body)
        data.optJSONArray("tools")?.length() ?: 0
    }

    suspend fun refreshMcpServer(token: String, serverId: String): Unit = withContext(Dispatchers.IO) {
        post(token, "/api/mcp/servers/${URLEncoder.encode(serverId, "UTF-8")}/refresh", JSONObject())
    }

    suspend fun updateMcpTool(token: String, serverId: String, toolName: String, readOnly: Boolean, aiEnabled: Boolean): Unit =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("name", toolName)
                .put("readOnly", readOnly)
                .put("aiEnabled", aiEnabled && readOnly)
            patch(token, "/api/mcp/servers/${URLEncoder.encode(serverId, "UTF-8")}/tools", body)
        }

    suspend fun callMcpTool(token: String, serverId: String, toolName: String, argsJson: JSONObject): String =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("name", toolName)
                .put("arguments", argsJson)
                .put("confirm", true)
            val data = post(token, "/api/mcp/servers/${URLEncoder.encode(serverId, "UTF-8")}/call", body)
            val result = data.opt("result")
            when (result) {
                is JSONObject -> result.toString(2)
                is JSONArray -> result.toString(2)
                else -> result?.toString().orEmpty()
            }
        }

    suspend fun deleteMcpServer(token: String, serverId: String): Unit = withContext(Dispatchers.IO) {
        delete(token, "/api/mcp/servers/${URLEncoder.encode(serverId, "UTF-8")}")
    }

    private fun executeWorkspaceTool(token: String, tool: String, args: JSONObject): JSONObject {
        val body = JSONObject().put("tool", tool).put("arguments", args)
        val data = post(token, "/api/workspace/execute", body)
        return data.optJSONObject("result") ?: JSONObject()
    }

    private fun get(token: String, path: String): JSONObject {
        val req = Request.Builder()
            .url(base + path)
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return execute(req)
    }

    private fun post(token: String, path: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(base + path)
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        return execute(req)
    }

    private fun put(token: String, path: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(base + path)
            .header("Authorization", "Bearer $token")
            .put(body.toString().toRequestBody(jsonMedia))
            .build()
        return execute(req)
    }

    private fun patch(token: String, path: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(base + path)
            .header("Authorization", "Bearer $token")
            .patch(body.toString().toRequestBody(jsonMedia))
            .build()
        return execute(req)
    }

    private fun delete(token: String, path: String): JSONObject {
        val req = Request.Builder()
            .url(base + path)
            .header("Authorization", "Bearer $token")
            .delete()
            .build()
        return execute(req)
    }

    private fun execute(req: Request): JSONObject {
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            if (!resp.isSuccessful) {
                val msg = json.optString("error").ifBlank { "Backend request failed (${resp.code})" }
                throw IllegalStateException(msg)
            }
            return json
        }
    }
}
