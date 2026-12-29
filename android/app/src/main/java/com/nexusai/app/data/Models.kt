package com.nexusai.app.data

data class UserSession(
    val uid: String,
    val email: String,
    val displayName: String,
    val photoUrl: String?,
    val idToken: String,
    val refreshToken: String,
    val expiresAtMs: Long
) {
    val firstName: String
        get() = displayName.ifBlank { email.substringBefore("@").ifBlank { "there" } }
            .trim().split(Regex("\\s+")).firstOrNull().orEmpty().ifBlank { "there" }

    val initial: String
        get() = displayName.ifBlank { email }.trim().firstOrNull()?.uppercase() ?: "N"

    val isExpired: Boolean
        get() = System.currentTimeMillis() >= (expiresAtMs - 60_000L)
}

data class ModelInfo(
    val id: String,
    val name: String
) {
    val isFeatured: Boolean
        get() = Regex("(llama|gemma|qwen|deepseek|nemotron|mistral|gemini|gpt-oss)", RegexOption.IGNORE_CASE)
            .containsMatchIn(id)

    val isVision: Boolean
        get() = Regex("(vision|llama-4|pixtral|gemini|qwen.*vl|molmo|internvl)", RegexOption.IGNORE_CASE)
            .containsMatchIn(id)

    val isFree: Boolean
        get() = Regex("(:free|free)", RegexOption.IGNORE_CASE).containsMatchIn(id)

    val label: String
        get() = buildString {
            if (isFeatured) append("★ ")
            if (isVision) append("◉ Vision · ")
            append(name.ifBlank { id })
        }
}

data class AttachmentItem(
    val id: String,
    val name: String,
    val isImage: Boolean,
    val mimeType: String,
    val sizeBytes: Long,
    val dataUrl: String? = null,
    val extractedText: String? = null,
    val previewUri: String? = null
)

data class ExportedFile(
    val path: String,
    val name: String,
    val mimeType: String,
    val label: String // "PDF" or "Excel"
)

data class ChatMessage(
    val role: String, // "user" or "assistant"
    val content: String,
    val meta: String = "",
    val attachments: List<AttachmentItem> = emptyList(),
    val generatedImagePath: String? = null,
    val imagePrompt: String? = null,
    val exportedFiles: List<ExportedFile> = emptyList()
)

data class ChatSummary(
    val id: String,
    val title: String,
    val provider: String,
    val model: String,
    val updatedAt: String
)

data class ChatDocument(
    val id: String,
    val title: String,
    val provider: String,
    val model: String,
    val messages: List<ChatMessage>,
    val createdAt: String?
)

data class ServiceHealth(
    val ok: Boolean,
    val message: String
)

data class GoogleWorkspaceStatus(
    val connected: Boolean,
    val gmail: ServiceHealth,
    val calendar: ServiceHealth,
    val drive: ServiceHealth
) {
    val healthyCount: Int
        get() = listOf(gmail, calendar, drive).count { it.ok }
}

data class WorkspacePermissions(
    val gmail: Boolean = true,
    val calendar: Boolean = true,
    val drive: Boolean = true
)

data class GmailMessageItem(
    val id: String,
    val from: String,
    val subject: String,
    val date: String,
    val snippet: String
)

data class CalendarEventItem(
    val id: String,
    val summary: String,
    val start: String,
    val end: String,
    val location: String,
    val description: String
)

data class DriveFileItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val modifiedTime: String
)

data class ToolPreview(
    val title: String,
    val meta: String,
    val body: String
)

data class McpToolItem(
    val name: String,
    val description: String,
    val readOnly: Boolean,
    val aiEnabled: Boolean
)

data class McpServerItem(
    val id: String,
    val name: String,
    val url: String,
    val connected: Boolean,
    val tools: List<McpToolItem>
)

data class ChatReply(
    val reply: String,
    val toolsUsed: List<String>
)

data class AppPreferences(
    val provider: String = "groq",
    val selectedModels: Map<String, String> = emptyMap(),
    val modelMode: String = "auto",   // auto | manual
    val modelGroup: String = "all",   // all | featured | free | vision
    val themeMode: String = "dark",   // dark | light | system
    val autoLanguage: Boolean = true,
    val notifyDone: Boolean = false,
    val voiceLanguage: String = "en-IN",
    val voiceOutput: Boolean = false,
    val liveWebEnabled: Boolean = true,
    val inAppWakeWord: Boolean = false
)

enum class AppPage(val label: String) {
    CHAT("Chat"),
    CONNECTIONS("Plugins"),
    VOICE("Voice"),
    MORE("More")
}
