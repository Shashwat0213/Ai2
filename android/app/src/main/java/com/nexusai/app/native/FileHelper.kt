package com.nexusai.app.native

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.nexusai.app.data.AttachmentItem
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

object FileHelper {
    private const val MAX_FILE_BYTES = 3L * 1024L * 1024L
    private const val TARGET_IMAGE_BYTES = 2L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 6L * 1024L * 1024L
    private val ALLOWED_IMAGES = setOf("image/png", "image/jpeg", "image/webp", "image/gif")
    private val TEXT_EXT_REGEX = Regex("\\.(txt|md|csv)$", RegexOption.IGNORE_CASE)
    private val PDF_EXT_REGEX = Regex("\\.pdf$", RegexOption.IGNORE_CASE)

    fun createCameraImageUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "nexus_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file
    }

    suspend fun readAttachment(
        context: Context,
        uri: Uri,
        existingTotalBytes: Long
    ): Result<AttachmentItem> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val name = queryDisplayName(context, uri) ?: "attachment"
            val mime = resolver.getType(uri) ?: inferMime(name)
            var bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Could not open $name")
            var finalMime = mime

            if (mime.startsWith("image/")) {
                if (mime !in ALLOWED_IMAGES) {
                    throw IllegalStateException("Unsupported image format for $name. Use PNG, JPEG, WebP, or GIF.")
                }
                if (bytes.size.toLong() > TARGET_IMAGE_BYTES && mime != "image/gif") {
                    compressImage(bytes)?.let {
                        bytes = it
                        finalMime = "image/jpeg"
                    }
                }
            }

            val size = bytes.size.toLong()
            if (size > MAX_FILE_BYTES) {
                throw IllegalStateException("$name is over the 3 MB per-file limit.")
            }
            if (existingTotalBytes + size > MAX_TOTAL_BYTES) {
                throw IllegalStateException("Keep total attachments under 6 MB per message.")
            }

            when {
                finalMime.startsWith("image/") -> {
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    AttachmentItem(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        isImage = true,
                        mimeType = finalMime,
                        sizeBytes = size,
                        dataUrl = "data:$finalMime;base64,$b64",
                        previewUri = uri.toString()
                    )
                }
                finalMime == "application/pdf" || PDF_EXT_REGEX.containsMatchIn(name) -> {
                    val text = extractPdfText(bytes)
                    AttachmentItem(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        isImage = false,
                        mimeType = "application/pdf",
                        sizeBytes = size,
                        extractedText = text.take(24_000)
                    )
                }
                TEXT_EXT_REGEX.containsMatchIn(name) || finalMime.startsWith("text/") -> {
                    val text = bytes.toString(Charsets.UTF_8)
                    AttachmentItem(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        isImage = false,
                        mimeType = finalMime.ifBlank { "text/plain" },
                        sizeBytes = size,
                        extractedText = text.take(24_000)
                    )
                }
                else -> throw IllegalStateException("Unsupported file: $name")
            }
        }
    }

    private fun compressImage(raw: ByteArray): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size, opts) ?: return null
        return try {
            val out = ByteArrayOutputStream()
            var quality = 85
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
            while (out.size() > TARGET_IMAGE_BYTES && quality > 45) {
                out.reset()
                quality -= 10
                bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            out.toByteArray()
        } finally {
            bmp.recycle()
        }
    }

    private fun extractPdfText(bytes: ByteArray): String {
        return PDDocument.load(bytes.inputStream()).use { doc ->
            val stripper = PDFTextStripper().apply {
                startPage = 1
                endPage = minOf(doc.numberOfPages, 20)
            }
            stripper.getText(doc).orEmpty()
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    private fun inferMime(name: String): String = when {
        name.endsWith(".png", true) -> "image/png"
        name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) -> "image/jpeg"
        name.endsWith(".webp", true) -> "image/webp"
        name.endsWith(".gif", true) -> "image/gif"
        name.endsWith(".pdf", true) -> "application/pdf"
        name.endsWith(".md", true) -> "text/markdown"
        name.endsWith(".csv", true) -> "text/csv"
        name.endsWith(".txt", true) -> "text/plain"
        else -> "application/octet-stream"
    }
}
