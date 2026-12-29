package com.nexusai.app.native

import com.nexusai.app.data.ModelInfo

enum class TaskCategory(val badge: String) {
    VISION("Vision"),
    DOCUMENT("Docs"),
    CODING("Code"),
    REASONING("Reasoning"),
    SEARCH("Web Search"),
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

data class ModelCandidate(
    val provider: String,
    val modelId: String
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

    // Exclude deprecated, non-chat, or unavailable models so auto-routing never hits dead endpoints.
    private val BLOCKED_MODEL_RE = Regex(
        "(gemini-2\\.5-flash-lite|gemini-1\\.5|gemini-1\\.0|gemini-pro-vision|embed|tts|whisper|guard|imagen|veo|aqa|learnlm)",
        RegexOption.IGNORE_CASE
    )

    private val VISION_PATTERNS = listOf(
        Regex("gemini-3.*flash", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.0-flash", RegexOption.IGNORE_CASE),
        Regex("gemini.*flash", RegexOption.IGNORE_CASE),
        Regex("llama-4", RegexOption.IGNORE_CASE),
        Regex("pixtral", RegexOption.IGNORE_CASE),
        Regex("qwen.*vl", RegexOption.IGNORE_CASE),
        Regex("vision|molmo|internvl", RegexOption.IGNORE_CASE)
    )
    private val SEARCH_PATTERNS = listOf(
        Regex("llama-3\\.3-70b-versatile", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.1-8b-instant", RegexOption.IGNORE_CASE),
        Regex("gemini-3\\.5-flash-lite", RegexOption.IGNORE_CASE),
        Regex("gemini-3.*flash", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.0-flash", RegexOption.IGNORE_CASE),
        Regex(":free", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b|qwen|mistral", RegexOption.IGNORE_CASE)
    )
    private val CODING_PATTERNS = listOf(
        Regex("qwen.*coder|codestral|deepseek-coder", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b-versatile|llama-3\\.3-70b", RegexOption.IGNORE_CASE),
        Regex("gemini-3.*flash|gemini-2\\.5-(pro|flash)", RegexOption.IGNORE_CASE),
        Regex("deepseek.*r1|deepseek.*v3|deepseek", RegexOption.IGNORE_CASE),
        Regex("gpt-oss|qwen.*3|qwen.*2\\.5|coder|code", RegexOption.IGNORE_CASE)
    )
    private val REASONING_PATTERNS = listOf(
        Regex("deepseek-r1|qwq|thinking", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-pro|gemini-3.*pro|gemini-3.*flash", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b|qwen.*3|deepseek", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash$", RegexOption.IGNORE_CASE)
    )
    private val DOCUMENT_PATTERNS = listOf(
        Regex("gemini-3.*flash|gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-pro|gemini-2\\.0-flash", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b|qwen.*(2\\.5|3)|mistral", RegexOption.IGNORE_CASE)
    )
    private val WRITING_PATTERNS = listOf(
        Regex("llama-3\\.3-70b-versatile|llama-3\\.3-70b", RegexOption.IGNORE_CASE),
        Regex("gemini-3\\.5-flash-lite|gemini-3.*flash|gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.1-8b-instant", RegexOption.IGNORE_CASE),
        Regex("mistral|qwen|gemma", RegexOption.IGNORE_CASE)
    )
    private val FAST_PATTERNS = listOf(
        Regex("llama-3\\.1-8b-instant|8b.*instant", RegexOption.IGNORE_CASE),
        Regex("gemini-3\\.5-flash-lite|gemini-3.*flash-lite", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b-versatile", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash$|gemini-2\\.0-flash$", RegexOption.IGNORE_CASE),
        Regex("gemma.*:free|llama.*:free|fast|mini", RegexOption.IGNORE_CASE)
    )

    fun detectReplyLanguage(text: String, autoEnabled: Boolean): String {
        if (!autoEnabled) return ""
        return when {
            DEVANAGARI.containsMatchIn(text) -> "Reply in natural Hindi using Devanagari script."
            LATIN_HINDI.containsMatchIn(text) -> "Reply in natural Hinglish (Hindi mixed with English, written in Latin script)."
            else -> "Reply in Indian English."
        }
    }

    fun detectCategory(text: String, hasImage: Boolean, hasDocument: Boolean, wantsSearch: Boolean = false): TaskCategory {
        val trimmed = text.trim()
        return when {
            hasImage -> TaskCategory.VISION
            hasDocument -> TaskCategory.DOCUMENT
            wantsSearch || LiveWebHelper.shouldSearchWeb(trimmed) -> TaskCategory.SEARCH
            CODING.containsMatchIn(trimmed) -> TaskCategory.CODING
            REASONING.containsMatchIn(trimmed) -> TaskCategory.REASONING
            WRITING.containsMatchIn(trimmed) -> TaskCategory.WRITING
            trimmed.isNotEmpty() && (FAST_GREETING.matches(trimmed) || trimmed.split(Regex("\\s+")).size <= 4) -> TaskCategory.FAST
            else -> TaskCategory.GENERAL
        }
    }

    private fun usableModels(list: List<ModelInfo>): List<ModelInfo> =
        list.filterNot { BLOCKED_MODEL_RE.containsMatchIn(it.id) }

    private fun pickBest(models: List<ModelInfo>, patterns: List<Regex>): String? {
        if (models.isEmpty()) return null
        for (p in patterns) {
            val found = models.firstOrNull { p.containsMatchIn(it.id) }
            if (found != null) return found.id
        }
        return null
    }

    private fun patternsFor(category: TaskCategory): List<Regex> = when (category) {
        TaskCategory.VISION -> VISION_PATTERNS
        TaskCategory.DOCUMENT -> DOCUMENT_PATTERNS
        TaskCategory.CODING -> CODING_PATTERNS
        TaskCategory.REASONING -> REASONING_PATTERNS
        TaskCategory.SEARCH -> SEARCH_PATTERNS
        TaskCategory.WRITING -> WRITING_PATTERNS
        TaskCategory.FAST -> FAST_PATTERNS
        TaskCategory.GENERAL -> WRITING_PATTERNS
    }

    private fun providerOrderFor(category: TaskCategory, currentProvider: String): List<String> {
        val base = when (category) {
            // Fast + free + reliable order for web search & everyday speed
            TaskCategory.SEARCH, TaskCategory.FAST -> listOf("groq", "gemini", "openrouter")
            TaskCategory.VISION, TaskCategory.DOCUMENT -> listOf("gemini", "openrouter", "groq")
            TaskCategory.CODING, TaskCategory.REASONING, TaskCategory.WRITING, TaskCategory.GENERAL -> listOf(currentProvider, "groq", "gemini", "openrouter")
        }
        return base.distinct()
    }

    /**
     * Picks the best available, non-deprecated (provider, model) for the task.
     */
    fun chooseBestRoute(
        currentProvider: String,
        currentModelId: String,
        providerModels: Map<String, List<ModelInfo>>,
        text: String,
        hasImage: Boolean,
        hasDocument: Boolean,
        wantsSearch: Boolean = false
    ): ModelRoute? {
        val category = detectCategory(text, hasImage, hasDocument, wantsSearch)
        val candidates = buildCandidateQueue(
            currentProvider = currentProvider,
            currentModelId = currentModelId,
            providerModels = providerModels,
            text = text,
            hasImage = hasImage,
            hasDocument = hasDocument,
            wantsSearch = wantsSearch
        )
        val first = candidates.firstOrNull() ?: return null
        return ModelRoute(
            provider = first.provider,
            modelId = first.modelId,
            category = category,
            switchedProvider = first.provider != currentProvider
        )
    }

    /**
     * Builds a ranked list of up to 5 fast, available, free, non-deprecated fallback models
     * across providers so requests automatically recover from deprecated/rate-limited models.
     */
    fun buildCandidateQueue(
        currentProvider: String,
        currentModelId: String,
        providerModels: Map<String, List<ModelInfo>>,
        text: String,
        hasImage: Boolean,
        hasDocument: Boolean,
        wantsSearch: Boolean = false
    ): List<ModelCandidate> {
        val category = detectCategory(text, hasImage, hasDocument, wantsSearch)
        val patterns = patternsFor(category)
        val queue = mutableListOf<ModelCandidate>()
        fun addUnique(provider: String, modelId: String) {
            if (modelId.isBlank() || BLOCKED_MODEL_RE.containsMatchIn(modelId)) return
            val c = ModelCandidate(provider, modelId)
            if (c !in queue) queue.add(c)
        }

        val order = providerOrderFor(category, currentProvider)
        for (prov in order) {
            val pool = usableModels(providerModels[prov].orEmpty())
            val best = pickBest(pool, patterns)
            if (best != null) addUnique(prov, best)

            // For OpenRouter, prefer :free models before paid ones
            if (prov == "openrouter") {
                pool.firstOrNull { it.isFree && (it.isFeatured || it.id.contains("llama", true) || it.id.contains("qwen", true) || it.id.contains("mistral", true)) }
                    ?.let { addUnique(prov, it.id) }
            }
            // Add a secondary reliable model per provider if not image-only
            if (!hasImage && prov == "groq") {
                pool.firstOrNull { it.id.contains("llama-3.1-8b-instant", true) }?.let { addUnique(prov, it.id) }
                pool.firstOrNull { it.id.contains("llama-3.3-70b", true) }?.let { addUnique(prov, it.id) }
            }
            if (!hasImage && prov == "gemini") {
                pool.firstOrNull { it.id.contains("gemini-3.5-flash-lite", true) }?.let { addUnique(prov, it.id) }
                pool.firstOrNull { it.id.equals("gemini-2.5-flash", true) }?.let { addUnique(prov, it.id) }
            }
        }

        if (!hasImage && currentModelId.isNotBlank()) {
            addUnique(currentProvider, currentModelId)
        }
        return queue.take(5)
    }
}
