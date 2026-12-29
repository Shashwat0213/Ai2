package com.nexusai.app.native

import com.nexusai.app.data.ModelInfo

enum class TaskCategory(val badge: String) {
    VISION("Vision"),
    DOCUMENT("Docs"),
    CODING("Code"),
    REASONING("Reasoning"),
    WRITING("Writing"),
    FAST("Fast"),
    GENERAL("Smart")
}

data class ModelRoute(
    val provider: String,
    val modelId: String,
    val category: TaskCategory,
    val switchedProvider: Boolean
)

object LanguageHelper {
    private val LATIN_HINDI = Regex(
        "\\b(haan|hai|hain|kya|kaise|ka|ki|ke|mera|meri|mujhe|aap|tum|kar|karo|chahiye|nahi|nahin|bhejo|dikhao|batao|wala|wali|samjhao|likho|banao)\\b",
        RegexOption.IGNORE_CASE
    )
    private val DEVANAGARI = Regex("[\\u0900-\\u097F]")
    private val CODING = Regex(
        "\\b(code|coding|program|debug|bug|error|exception|stacktrace|crash|javascript|typescript|python|html|css|kotlin|java|swift|flutter|react|node|sql|database|api|json|regex|git|script|function|class|build|compile)\\b",
        RegexOption.IGNORE_CASE
    )
    private val REASONING = Regex(
        "\\b(reason|reasoning|think|math|maths|ganit|hisab|calculate|equation|prove|proof|logic|logical|complex|compare|fark|difference|analyze|analyse|analysis|strategy|architecture|step by step|deep dive|algorithm)\\b",
        RegexOption.IGNORE_CASE
    )
    private val WRITING = Regex(
        "\\b(email|mail|letter|draft|essay|story|poem|caption|resume|cv|cover letter|bio|speech|summary|summarize|summarise|translate|anuvad|rewrite|improve grammar|polish|post|tweet|linkedin)\\b",
        RegexOption.IGNORE_CASE
    )
    private val FAST_GREETING = Regex(
        "^(hi|hii+|hello|hey|namaste|good morning|good night|good evening|kya haal|kaise ho|thanks|thank you|shukriya|ok|okay|bye|haan|yes|no|nahi)[!.? ]*$",
        RegexOption.IGNORE_CASE
    )

    private val VISION_PATTERNS = listOf(
        Regex("gemini-2\\.5-flash", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.0-flash", RegexOption.IGNORE_CASE),
        Regex("gemini.*flash", RegexOption.IGNORE_CASE),
        Regex("llama-4", RegexOption.IGNORE_CASE),
        Regex("pixtral", RegexOption.IGNORE_CASE),
        Regex("qwen.*vl", RegexOption.IGNORE_CASE),
        Regex("vision|molmo|internvl|gpt-4o|claude.*sonnet", RegexOption.IGNORE_CASE),
        Regex("gemini", RegexOption.IGNORE_CASE)
    )
    private val CODING_PATTERNS = listOf(
        Regex("qwen.*coder|codestral|deepseek-coder", RegexOption.IGNORE_CASE),
        Regex("deepseek.*r1|deepseek.*v3|deepseek", RegexOption.IGNORE_CASE),
        Regex("claude.*sonnet|gpt-oss|llama-3\\.3-70b", RegexOption.IGNORE_CASE),
        Regex("qwen.*2\\.5|qwen.*3|gemini-2\\.5-(pro|flash)", RegexOption.IGNORE_CASE),
        Regex("coder|code", RegexOption.IGNORE_CASE)
    )
    private val REASONING_PATTERNS = listOf(
        Regex("deepseek-r1|qwq|o3|o1|thinking", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-pro|reason", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b|qwen.*3|deepseek", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash|gemini-2\\.0-flash", RegexOption.IGNORE_CASE)
    )
    private val DOCUMENT_PATTERNS = listOf(
        Regex("gemini-2\\.5-flash|gemini-2\\.5-pro|gemini-2\\.0-flash", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b|qwen.*(2\\.5|3)|mistral", RegexOption.IGNORE_CASE),
        Regex("gemini", RegexOption.IGNORE_CASE)
    )
    private val WRITING_PATTERNS = listOf(
        Regex("llama-3\\.3-70b|versatile|gemini-2\\.5-flash", RegexOption.IGNORE_CASE),
        Regex("mistral|claude|gpt-4o|qwen", RegexOption.IGNORE_CASE)
    )
    private val FAST_PATTERNS = listOf(
        Regex("llama-3\\.1-8b-instant|8b.*instant|flash-lite", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.0-flash|gemini-2\\.5-flash|gemma|mini|haiku|8b|fast", RegexOption.IGNORE_CASE)
    )

    fun detectReplyLanguage(text: String, autoEnabled: Boolean): String {
        if (!autoEnabled) return ""
        return when {
            DEVANAGARI.containsMatchIn(text) -> "Reply in natural Hindi using Devanagari script."
            LATIN_HINDI.containsMatchIn(text) -> "Reply in natural Hinglish (Hindi mixed with English, written in Latin script)."
            else -> "Reply in Indian English."
        }
    }

    fun detectCategory(text: String, hasImage: Boolean, hasDocument: Boolean): TaskCategory {
        val trimmed = text.trim()
        return when {
            hasImage -> TaskCategory.VISION
            hasDocument -> TaskCategory.DOCUMENT
            CODING.containsMatchIn(trimmed) -> TaskCategory.CODING
            REASONING.containsMatchIn(trimmed) -> TaskCategory.REASONING
            WRITING.containsMatchIn(trimmed) -> TaskCategory.WRITING
            trimmed.isNotEmpty() && (FAST_GREETING.matches(trimmed) || trimmed.split(Regex("\\s+")).size <= 4) -> TaskCategory.FAST
            else -> TaskCategory.GENERAL
        }
    }

    private fun pickBest(models: List<ModelInfo>, patterns: List<Regex>, avoidVisionMismatch: Boolean = false): String? {
        if (models.isEmpty()) return null
        val usable = if (avoidVisionMismatch) models.filterNot { it.id.contains("embed", true) || it.id.contains("tts", true) || it.id.contains("imagen", true) } else models
        for (p in patterns) {
            val found = usable.firstOrNull { p.containsMatchIn(it.id) }
            if (found != null) return found.id
        }
        return null
    }

    private fun patternsFor(category: TaskCategory): List<Regex> = when (category) {
        TaskCategory.VISION -> VISION_PATTERNS
        TaskCategory.DOCUMENT -> DOCUMENT_PATTERNS
        TaskCategory.CODING -> CODING_PATTERNS
        TaskCategory.REASONING -> REASONING_PATTERNS
        TaskCategory.WRITING -> WRITING_PATTERNS
        TaskCategory.FAST -> FAST_PATTERNS
        TaskCategory.GENERAL -> WRITING_PATTERNS
    }

    /**
     * Picks the best (provider, model) for the user's task.
     * Always checks the current provider first; for Vision/Docs/Coding/Reasoning,
     * if the current provider has no matching model, automatically falls back
     * to another cached provider (preferring gemini -> openrouter -> groq).
     */
    fun chooseBestRoute(
        currentProvider: String,
        currentModelId: String,
        providerModels: Map<String, List<ModelInfo>>,
        text: String,
        hasImage: Boolean,
        hasDocument: Boolean
    ): ModelRoute? {
        val category = detectCategory(text, hasImage, hasDocument)
        val patterns = patternsFor(category)

        // Filter out non-chat utility models
        fun chatModels(list: List<ModelInfo>) = list.filterNot {
            it.id.contains("embed", true) || it.id.contains("tts", true) ||
                it.id.contains("whisper", true) || it.id.contains("guard", true) ||
                it.id.contains("imagen", true) || it.id.contains("veo", true) ||
                it.id.contains("aqa", true)
        }

        val currentList = chatModels(providerModels[currentProvider].orEmpty())
        val sameProviderMatch = pickBest(currentList, patterns)
        if (sameProviderMatch != null) {
            return ModelRoute(
                provider = currentProvider,
                modelId = sameProviderMatch,
                category = category,
                switchedProvider = false
            )
        }

        // Cross-provider auto-switch when attaching an image (or specialized task with no local match)
        if (category == TaskCategory.VISION || category == TaskCategory.CODING || category == TaskCategory.REASONING || category == TaskCategory.DOCUMENT) {
            val priority = listOf("gemini", "openrouter", "groq").filter { it != currentProvider }
            for (other in priority) {
                val otherList = chatModels(providerModels[other].orEmpty())
                val otherMatch = pickBest(otherList, patterns)
                if (otherMatch != null) {
                    return ModelRoute(
                        provider = other,
                        modelId = otherMatch,
                        category = category,
                        switchedProvider = true
                    )
                }
            }
        }

        return if (currentModelId.isNotBlank() && !hasImage) {
            ModelRoute(currentProvider, currentModelId, category, switchedProvider = false)
        } else null
    }
}
