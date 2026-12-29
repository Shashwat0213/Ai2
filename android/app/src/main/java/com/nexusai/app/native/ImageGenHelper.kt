package com.nexusai.app.native

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Free, zero-API-key image generation via Pollinations.ai called directly from the device
 * (uses the user's own network IP instead of Render's shared cloud IP).
 */
object ImageGenHelper {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val IMAGE_GEN_EN = Regex(
        "\\b(generate|create|make|draw|paint|design|render|sketch)\\s+(?:me\\s+)?(?:an?\\s+|the\\s+)?(?:ai\\s+)?(image|photo|picture|pic|illustration|artwork|art|logo|poster|wallpaper|avatar|portrait|drawing)\\b(?:\\s+(?:of|for|showing|with))?\\s*(.*)",
        RegexOption.IGNORE_CASE
    )
    private val IMAGE_GEN_HINGLISH = Regex(
        "(?:ek\\s+)?(image|photo|pic|tasveer|picture|logo|poster|wallpaper|chitra|art)\\s+(?:banao|bana do|bana|generate karo|create karo|draw karo)\\s*(.*)",
        RegexOption.IGNORE_CASE
    )
    private val IMAGE_GEN_HI = Regex(
        "(.*?)\\s*(?:की|का|के)?\\s*(इमेज|फोटो|फ़ोटो|तस्वीर|चित्र|लोगो|पोस्टर|वॉलपेपर)\\s*(?:बनाओ|बना दो|बनाइए|जनरेट करो|क्रिएट करो)",
        RegexOption.IGNORE_CASE
    )
    private val IMAGE_PREFIX_HI = Regex(
        "^(?:इमेज|फोटो|फ़ोटो|तस्वीर|चित्र)\\s*(?:बनाओ|बना दो|जनरेट करो)[:\\s-]*(.+)",
        RegexOption.IGNORE_CASE
    )
    private val VIDEO_GEN_CUE = Regex(
        "(\\b(generate|create|make)\\s+(?:me\\s+)?(?:an?\\s+)?video\\b|\\bvideo\\s+banao\\b|वीडियो\\s*बनाओ|वीडियो\\s*जनरेट)",
        RegexOption.IGNORE_CASE
    )

    fun isVideoGenerationRequest(text: String): Boolean =
        VIDEO_GEN_CUE.containsMatchIn(text.trim())

    /**
     * Returns cleaned image prompt if the user asked to generate an image/photo, else null.
     */
    fun extractImagePrompt(text: String): String? {
        val t = text.trim()
        if (t.length < 6) return null
        // Avoid matching "is photo mein kya hai" / analysis queries
        if (Regex("\\b(read|scan|analy[sz]e|explain|describe|edit this|kya hai|batao)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t)) {
            return null
        }

        IMAGE_PREFIX_HI.find(t)?.let { m ->
            val p = m.groupValues[1].trim()
            if (p.length >= 3) return p
        }
        IMAGE_GEN_EN.find(t)?.let { m ->
            val subject = m.groupValues[3].trim()
            val kind = m.groupValues[2].trim()
            return if (subject.isNotBlank()) {
                if (kind.lowercase() in listOf("logo", "poster", "wallpaper", "sketch", "painting", "portrait", "avatar")) {
                    "$kind of $subject"
                } else subject
            } else null
        }
        IMAGE_GEN_HINGLISH.find(t)?.let { m ->
            val before = t.substring(0, m.range.first).trim()
                .replace(Regex("\\b(ek|ka|ki|ke|mujhe|mere liye|please|plz)\\b", RegexOption.IGNORE_CASE), "")
                .trim()
            val after = m.groupValues[2].trim()
            val kind = m.groupValues[1].trim()
            val subject = listOf(before, after).filter { it.isNotBlank() }.joinToString(" ").trim()
            return if (subject.isNotBlank()) "$kind: $subject" else null
        }
        IMAGE_GEN_HI.find(t)?.let { m ->
            val subject = m.groupValues[1].trim()
            val kind = m.groupValues[2].trim()
            if (subject.isNotBlank()) return "$kind: $subject"
        }
        return null
    }

    private fun imagesDir(context: Context): File =
        File(context.filesDir, "generated").apply { mkdirs() }

    suspend fun generateImage(context: Context, prompt: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPrompt = prompt.trim().take(500)
            require(cleanPrompt.isNotBlank()) { "Describe the image you want to create." }
            val enc = URLEncoder.encode(cleanPrompt, "UTF-8")
            val seed = Random.nextInt(1, 999_999)
            val url = "https://image.pollinations.ai/prompt/$enc?width=768&height=768&nologo=true&seed=$seed"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "NEXUS-AI-Android/3.10")
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyBytes = resp.body?.bytes() ?: ByteArray(0)
                if (!resp.isSuccessful) {
                    val raw = runCatching { String(bodyBytes, Charsets.UTF_8) }.getOrDefault("")
                    val jsonMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    if (resp.code == 402 || resp.code == 429) {
                        val hint = jsonMsg.ifBlank { "Free image limit reached (1 every ~45s). Please wait a moment and retry." }
                        throw IllegalStateException(hint)
                    }
                    throw IllegalStateException(jsonMsg.ifBlank { "Image generator returned HTTP ${resp.code}. Try again." })
                }
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (!contentType.startsWith("image/") || bodyBytes.size < 1000) {
                    throw IllegalStateException("Image service returned an invalid file. Please retry.")
                }
                val ext = if (contentType.contains("png")) "png" else "jpg"
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val file = File(imagesDir(context), "NEXUS_IMG_${stamp}_$seed.$ext")
                file.writeBytes(bodyBytes)
                file
            }
        }
    }

    fun shareImage(context: Context, path: String): Result<Unit> = runCatching {
        val file = File(path)
        require(file.exists()) { "Generated image not found." }
        val mime = if (file.extension.equals("png", true)) "image/png" else "image/jpeg"
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share generated image").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun saveToGallery(context: Context, path: String): Result<String> = runCatching {
        val src = File(path)
        require(src.exists()) { "Generated image not found." }
        val mime = if (src.extension.equals("png", true)) "image/png" else "image/jpeg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, src.name)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NEXUS_AI")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not save image to Gallery.")
            resolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Could not write image to Gallery.")
            "Saved to Pictures/NEXUS_AI/${src.name}"
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "NEXUS_AI"
            ).apply { mkdirs() }
            val dst = File(dir, src.name)
            src.copyTo(dst, overwrite = true)
            "Saved to Pictures/NEXUS_AI/${src.name}"
        }
    }
}
