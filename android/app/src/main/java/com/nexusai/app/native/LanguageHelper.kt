package com.nexusai.app.native

import com.nexusai.app.data.ModelInfo

object LanguageHelper {
    private val LATIN_HINDI = Regex(
        "\\b(haan|hai|hain|kya|kaise|ka|ki|ke|mera|meri|mujhe|aap|tum|kar|karo|chahiye|nahi|nahin|bhejo|dikhao|batao|wala|wali)\\b",
        RegexOption.IGNORE_CASE
    )
    private val DEVANAGARI = Regex("[\\u0900-\\u097F]")
    private val CODING = Regex(
        "\\b(code|coding|program|debug|javascript|python|html|css|typescript|kotlin|java)\\b",
        RegexOption.IGNORE_CASE
    )
    private val REASONING = Regex(
        "\\b(reason|reasoning|think|math|prove|logic|complex)\\b",
        RegexOption.IGNORE_CASE
    )

    fun detectReplyLanguage(text: String, autoEnabled: Boolean): String {
        if (!autoEnabled) return ""
        return when {
            DEVANAGARI.containsMatchIn(text) -> "Reply in natural Hindi using Devanagari script."
            LATIN_HINDI.containsMatchIn(text) -> "Reply in natural Hinglish (Hindi mixed with English, written in Latin script)."
            else -> "Reply in Indian English."
        }
    }

    fun chooseTaskModel(models: List<ModelInfo>, text: String, hasImage: Boolean): String? {
        val pattern = when {
            hasImage -> Regex("(vision|llama-4|pixtral|gemini|qwen.*vl|molmo|internvl)", RegexOption.IGNORE_CASE)
            CODING.containsMatchIn(text) -> Regex("(coder|code|codestral|deepseek-coder|qwen.*coder)", RegexOption.IGNORE_CASE)
            REASONING.containsMatchIn(text) -> Regex("(reason|thinking|r1|o1|o3|qwq)", RegexOption.IGNORE_CASE)
            else -> return null
        }
        return models.firstOrNull { pattern.containsMatchIn(it.id) }?.id
    }
}
