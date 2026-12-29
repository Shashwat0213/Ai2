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
        "(gemini-2\\.5-flash-lite|gemini-1\\.5|gemini-1\\.0|gemini-pro-vision|embed|tts|whisper|guard|imagen|veo|aqa|learnlm|robotics|computer-use|audio)",
        RegexOption.IGNORE_CASE
    )

    private val VISION_PATTERNS = listOf(
        Regex("gemini-3.*flash", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.0-flash$", RegexOption.IGNORE_CASE),
        Regex("llama-4.*scout|llama-4.*maverick|llama-4", RegexOption.IGNORE_CASE),
        Regex("qwen.*vl.*:free|pixtral.*:free|gemma-3.*:free|vision.*:free", RegexOption.IGNORE_CASE),
        Regex("qwen.*vl|pixtral|vision|molmo|internvl", RegexOption.IGNORE_CASE)
    )
    private val SEARCH_PATTERNS = listOf(
        Regex("llama-3\\.3-70b-versatile", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.1-8b-instant", RegexOption.IGNORE_CASE),
        Regex("gemini-3\\.5-flash-lite", RegexOption.IGNORE_CASE),
        Regex("gemini-3.*flash", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3.*:free|qwen.*:free|mistral.*:free|gemini.*:free|:free", RegexOption.IGNORE_CASE)
    )
    private val CODING_PATTERNS = listOf(
        Regex("qwen.*coder.*:free|deepseek.*coder.*:free|codestral.*:free", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b-versatile|llama-3\\.3-70b", RegexOption.IGNORE_CASE),
        Regex("qwen.*coder|codestral|deepseek-coder", RegexOption.IGNORE_CASE),
        Regex("gemini-3.*flash|gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("deepseek.*:free|qwen.*3.*:free|gpt-oss|:free", RegexOption.IGNORE_CASE)
    )
    private val REASONING_PATTERNS = listOf(
        Regex("deepseek-r1.*:free|qwq.*:free|thinking.*:free", RegexOption.IGNORE_CASE),
        Regex("deepseek-r1|qwq|thinking", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-pro|gemini-3.*pro|gemini-3.*flash|gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b-versatile|qwen.*3|deepseek", RegexOption.IGNORE_CASE)
    )
    private val DOCUMENT_PATTERNS = listOf(
        Regex("gemini-3.*flash|gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-pro|gemini-2\\.0-flash$", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b-versatile|llama-3\\.3-70b", RegexOption.IGNORE_CASE),
        Regex("qwen.*:free|mistral.*:free|llama.*:free|:free", RegexOption.IGNORE_CASE)
    )
    private val WRITING_PATTERNS = listOf(
        Regex("llama-3\\.3-70b-versatile|llama-3\\.3-70b", RegexOption.IGNORE_CASE),
        Regex("gemini-3\\.5-flash-lite|gemini-3.*flash|gemini-2\\.5-flash$", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.1-8b-instant", RegexOption.IGNORE_CASE),
        Regex("mistral.*:free|qwen.*:free|gemma.*:free|:free", RegexOption.IGNORE_CASE)
    )
    private val FAST_PATTERNS = listOf(
        Regex("llama-3\\.1-8b-instant|8b.*instant", RegexOption.IGNORE_CASE),
        Regex("gemini-3\\.5-flash-lite|gemini-3.*flash-lite", RegexOption.IGNORE_CASE),
        Regex("llama-3\\.3-70b-versatile", RegexOption.IGNORE_CASE),
        Regex("gemini-2\\.5-flash$|gemini-2\\.0-flash$", RegexOption.IGNORE_CASE),
        Regex("gemma.*:free|llama.*:free|:free", RegexOption.IGNORE_CASE)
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

    /**
     * Strictly keeps ONLY non-deprecated, free-tier chat models in Smart Auto mode:
     * - OpenRouter: ONLY `:free` models (never accidentally hits paid 402 models)
     * - Groq & Gemini: all non-blocked chat models (already free-tier APIs)
     * - When attaching an image (`visionOnly = true`), strictly keeps vision-capable models.
     */
    private fun smartFreePool(provider: String, list: List<ModelInfo>, visionOnly: Boolean): List<ModelInfo> {
        return list.filter { m ->
            if (BLOCKED_MODEL_RE.containsMatchIn(m.id)) return@filter false
            if (provider == "openrouter" &&
                !m.id.endsWith(":free", ignoreCase = true) &&
                !m.id.equals("openrouter/free", ignoreCase = true)
            ) return@filter false
            if (visionOnly) {
                val okVision = m.isVision ||
                    (provider == "gemini" && Regex("gemini-(2|3).*flash|gemini-2\\.5-pro", RegexOption.IGNORE_CASE).containsMatchIn(m.id))
                if (!okVision) return@filter false
            }
            true
        }
    }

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

    /**
     * Provider-neutral Smart Auto priority across ALL 3 providers (Groq, Gemini, OpenRouter :free).
     * Never biased to the user's manual default provider!
     */
    private fun providerOrderFor(category: TaskCategory): List<String> = when (category) {
        TaskCategory.VISION -> listOf("gemini", "openrouter", "groq")
        TaskCategory.DOCUMENT -> listOf("gemini", "groq", "openrouter")
        TaskCategory.CODING -> listOf("groq", "openrouter", "gemini")
        TaskCategory.REASONING -> listOf("openrouter", "gemini", "groq")
        TaskCategory.SEARCH -> listOf("groq", "gemini", "openrouter")
        TaskCategory.FAST -> listOf("groq", "gemini", "openrouter")
        TaskCategory.WRITING, TaskCategory.GENERAL -> listOf("groq", "gemini", "openrouter")
    }

    /**
     * Picks the single best FREE (provider, model) across all 3 providers for the task.
     */
    fun chooseBestRoute(
        currentProvider: String,
        providerModels: Map<String, List<ModelInfo>>,
        text: String,
        hasImage: Boolean,
        hasDocument: Boolean,
        wantsSearch: Boolean = false
    ): ModelRoute? {
        val category = detectCategory(text, hasImage, hasDocument, wantsSearch)
        val candidates = buildCandidateQueue(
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
     * Builds a ranked list of up to 8 FREE, best, non-deprecated fallback models across
     * ALL 3 providers (Groq, Gemini, OpenRouter :free) so Smart Auto always succeeds.
     */
    fun buildCandidateQueue(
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

        val order = providerOrderFor(category)
        // Pass 1: top match from each provider in task-optimal order
        for (prov in order) {
            val pool = smartFreePool(prov, providerModels[prov].orEmpty(), visionOnly = hasImage)
            pickBest(pool, patterns)?.let { addUnique(prov, it) }
        }
        // Pass 2: strong free backup models from each provider
        for (prov in order) {
            val pool = smartFreePool(prov, providerModels[prov].orEmpty(), visionOnly = hasImage)
            when (prov) {
                "groq" -> {
                    pool.firstOrNull { it.id.contains("llama-3.3-70b-versatile", true) }?.let { addUnique(prov, it.id) }
                    pool.firstOrNull { it.id.contains("llama-3.1-8b-instant", true) }?.let { addUnique(prov, it.id) }
                    pool.firstOrNull { !hasImage || it.isVision }?.let { addUnique(prov, it.id) }
                }
                "gemini" -> {
                    pool.firstOrNull { it.id.contains("gemini-3.5-flash-lite", true) && !hasImage }?.let { addUnique(prov, it.id) }
                    pool.firstOrNull { it.id.equals("gemini-2.5-flash", true) }?.let { addUnique(prov, it.id) }
                    pool.firstOrNull { it.id.contains("gemini-3", true) && it.id.contains("flash", true) }?.let { addUnique(prov, it.id) }
                    pool.firstOrNull { it.id.equals("gemini-2.0-flash", true) }?.let { addUnique(prov, it.id) }
                }
                "openrouter" -> {
                    pool.filter { it.isFeatured || it.id.contains("llama", true) || it.id.contains("qwen", true) || it.id.contains("deepseek", true) || it.id.contains("mistral", true) }
                        .take(2)
                        .forEach { addUnique(prov, it.id) }
                    pool.firstOrNull()?.let { addUnique(prov, it.id) }
                }
            }
        }
        return queue.take(8)
    }
}
