package com.nexusai.app.native

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.nexusai.app.data.ExportedFile
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportIntentRequest(
    val wantPdf: Boolean,
    val wantExcel: Boolean
)

/**
 * On-device PDF & Excel (.csv UTF-8 BOM) generator — works 100% free & offline,
 * including Devanagari/Hindi Unicode text via Android StaticLayout.
 */
object DocumentExportHelper {
    private val PDF_CUE = Regex(
        "(\\bpdf\\b|पीडीएफ|पी\\.?डी\\.?एफ)",
        RegexOption.IGNORE_CASE
    )
    private val EXCEL_CUE = Regex(
        "(\\bexcel\\b|\\bcsv\\b|\\bxlsx?\\b|spreadsheet|एक्सेल|एक्सल|शीट)",
        RegexOption.IGNORE_CASE
    )
    private val ACTION_CUE = Regex(
        "(\\b(make|create|convert|export|generate|save|download|banao|bana|banado|bana do|bna|do|chahiye|turn|nikal|nikalo)\\b|बना|कर|पीडीएफ|एक्सेल|एक्सल)",
        RegexOption.IGNORE_CASE
    )
    private val THIS_REF_CUE = Regex(
        "(\\b(this|it|that|above|previous|last|list|slip|estimate|bill|table|isko|ise|isay|ye|yeh|iska|upar)\\b|इसको|इसे|ये|यह|इसका|ऊपर)",
        RegexOption.IGNORE_CASE
    )

    fun detectExportRequest(prompt: String, hasPreviousReply: Boolean): ExportIntentRequest? {
        if (!hasPreviousReply) return null
        val t = prompt.trim()
        if (t.isEmpty() || t.length > 140) return null
        val wantPdf = PDF_CUE.containsMatchIn(t)
        val wantExcel = EXCEL_CUE.containsMatchIn(t)
        if (!wantPdf && !wantExcel) return null
        if (!ACTION_CUE.containsMatchIn(t) && !THIS_REF_CUE.containsMatchIn(t)) return null
        return ExportIntentRequest(wantPdf = wantPdf, wantExcel = wantExcel)
    }

    private fun exportsDir(context: Context): File =
        File(context.filesDir, "exports").apply { mkdirs() }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun niceDate(): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN")).format(Date())

    fun exportPdf(context: Context, rawContent: String, title: String = "NEXUS AI Document"): Result<ExportedFile> =
        runCatching {
            val file = File(exportsDir(context), "NEXUS_${stamp()}.pdf")
            val pageW = 595 // A4 width (pt)
            val pageH = 842 // A4 height (pt)
            val margin = 40f
            val contentW = (pageW - margin * 2).toInt()

            val headerBgPaint = Paint().apply { color = Color.rgb(10, 22, 46) }
            val accentPaint = Paint().apply { color = Color.rgb(6, 182, 212) }
            val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(186, 230, 253)
                textSize = 9.5f
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(20, 28, 42)
                textSize = 11f
            }
            val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(10, 22, 46)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8.5f
            }
            val rulePaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }

            val cleanLines = rawContent.replace("\r\n", "\n").split("\n").map { raw ->
                raw
                    .replace(Regex("^#{1,6}\\s*"), "")
                    .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
                    .replace(Regex("`([^`]+)`"), "$1")
            }

            val doc = PdfDocument()
            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
            var page = doc.startPage(pageInfo)
            var canvas = page.canvas

            fun drawHeader(isFirst: Boolean) {
                canvas.drawRect(0f, 0f, pageW.toFloat(), if (isFirst) 68f else 40f, headerBgPaint)
                canvas.drawRect(0f, if (isFirst) 66f else 38f, pageW.toFloat(), if (isFirst) 69f else 41f, accentPaint)
                canvas.drawText(if (isFirst) title.take(52) else "NEXUS AI", margin, if (isFirst) 30f else 25f, brandPaint)
                if (isFirst) {
                    canvas.drawText("Generated by NEXUS AI  ·  ${niceDate()}", margin, 50f, subPaint)
                }
            }

            fun drawFooter(num: Int) {
                canvas.drawLine(margin, pageH - 36f, pageW - margin, pageH - 36f, rulePaint)
                canvas.drawText("NEXUS AI Export", margin, pageH - 20f, footerPaint)
                canvas.drawText("Page $num", pageW - margin - 40f, pageH - 20f, footerPaint)
            }

            drawHeader(true)
            var y = 90f
            val maxY = pageH - 54f

            for (rawLine in cleanLines) {
                val line = rawLine.trimEnd()
                if (line.isBlank()) {
                    y += 8f
                    if (y > maxY) {
                        drawFooter(pageNum)
                        doc.finishPage(page)
                        pageNum++
                        pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                        page = doc.startPage(pageInfo)
                        canvas = page.canvas
                        drawHeader(false)
                        y = 58f
                    }
                    continue
                }
                val isEmphasis = rawLine.trimStart().startsWith("Grand Total", ignoreCase = true) ||
                    rawLine.trimStart().startsWith("Total", ignoreCase = true) ||
                    rawLine.trimStart().startsWith("#") ||
                    (rawLine.contains("**") && rawLine.length < 70)
                val paint = if (isEmphasis) boldPaint else bodyPaint
                val layout = StaticLayout.Builder
                    .obtain(line, 0, line.length, paint, contentW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2.5f, 1.0f)
                    .setIncludePad(false)
                    .build()

                if (y + layout.height > maxY) {
                    drawFooter(pageNum)
                    doc.finishPage(page)
                    pageNum++
                    pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                    page = doc.startPage(pageInfo)
                    canvas = page.canvas
                    drawHeader(false)
                    y = 58f
                }
                canvas.save()
                canvas.translate(margin, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 5f
            }

            drawFooter(pageNum)
            doc.finishPage(page)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()

            ExportedFile(
                path = file.absolutePath,
                name = file.name,
                mimeType = "application/pdf",
                label = "PDF"
            )
        }

    /**
     * Generates a universally compatible UTF-8 BOM CSV spreadsheet (opens cleanly in Excel & Google Sheets).
     * Smartly parses:
     * 1) Markdown tables (`| A | B |`)
     * 2) Estimate/pipe lines (`1. 320: Rate: 60 | Qty: 3 | Amount: 180`)
     * 3) Key-value lines (`Grand Total: 1665`) & plain lines
     */
    fun exportExcelCsv(context: Context, rawContent: String): Result<ExportedFile> =
        runCatching {
            val file = File(exportsDir(context), "NEXUS_${stamp()}.csv")
            val lines = rawContent.replace("\r\n", "\n").split("\n")
                .map { it.replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1").replace(Regex("`([^`]+)`"), "$1").trim() }
                .filter { it.isNotBlank() && !Regex("^\\|?[-: ]+(\\|[-: ]+)*\\|?$").matches(it) }

            val rows = mutableListOf<List<String>>()
            // Detect pipe-separated itemized format like "1. 320: Rate: 60 | Qty: 3 | Amount: 180"
            val hasKvPipe = lines.any { it.contains("|") && it.contains(":") && !it.startsWith("|") }
            val hasMdTable = lines.count { it.startsWith("|") && it.endsWith("|") } >= 2

            when {
                hasMdTable -> {
                    for (line in lines) {
                        if (line.startsWith("|")) {
                            val cols = line.trim('|').split("|").map { it.trim() }
                            rows.add(cols)
                        } else {
                            rows.add(listOf(line))
                        }
                    }
                }
                hasKvPipe -> {
                    val headers = linkedSetOf("S.No", "Item")
                    val parsedItems = mutableListOf<Map<String, String>>()
                    val trailing = mutableListOf<List<String>>()
                    for (line in lines) {
                        if (line.contains("|")) {
                            val parts = line.split("|").map { it.trim() }
                            val first = parts[0]
                            val numMatch = Regex("^(\\d+)[.)]\\s*(.*)$").find(first)
                            val row = linkedMapOf<String, String>()
                            val rest = if (numMatch != null) {
                                row["S.No"] = numMatch.groupValues[1]
                                numMatch.groupValues[2].trim()
                            } else {
                                first
                            }
                            val colonIdx = rest.indexOf(":")
                            if (colonIdx > 0) {
                                row["Item"] = rest.substring(0, colonIdx).trim()
                                val kvPart = rest.substring(colonIdx + 1).trim()
                                val subIdx = kvPart.indexOf(":")
                                if (subIdx > 0) {
                                    val k = kvPart.substring(0, subIdx).trim()
                                    val v = kvPart.substring(subIdx + 1).trim()
                                    headers.add(k)
                                    row[k] = v
                                } else if (kvPart.isNotEmpty()) {
                                    headers.add("Detail")
                                    row["Detail"] = kvPart
                                }
                            } else {
                                row["Item"] = rest
                            }
                            for (p in parts.drop(1)) {
                                val ci = p.indexOf(":")
                                if (ci > 0) {
                                    val k = p.substring(0, ci).trim()
                                    val v = p.substring(ci + 1).trim()
                                    headers.add(k)
                                    row[k] = v
                                } else if (p.isNotEmpty()) {
                                    val colName = "Col ${row.size + 1}"
                                    headers.add(colName)
                                    row[colName] = p
                                }
                            }
                            parsedItems.add(row)
                        } else if (line.contains(":")) {
                            val ci = line.indexOf(":")
                            trailing.add(listOf(line.substring(0, ci).trim(), line.substring(ci + 1).trim()))
                        }
                    }
                    if (parsedItems.isNotEmpty()) {
                        rows.add(headers.toList())
                        for (item in parsedItems) {
                            rows.add(headers.map { item[it].orEmpty() })
                        }
                        if (trailing.isNotEmpty()) {
                            rows.add(emptyList())
                            rows.addAll(trailing)
                        }
                    } else {
                        lines.forEach { rows.add(listOf(it)) }
                    }
                }
                else -> {
                    for (line in lines) {
                        val cleaned = line.replace(Regex("^#{1,6}\\s*"), "")
                        val ci = cleaned.indexOf(":")
                        if (ci in 2..40 && cleaned.substring(ci + 1).isNotBlank()) {
                            rows.add(listOf(cleaned.substring(0, ci).trim(), cleaned.substring(ci + 1).trim()))
                        } else {
                            rows.add(listOf(cleaned))
                        }
                    }
                }
            }

            fun esc(cell: String): String {
                val safe = cell.replace("\"", "\"\"")
                return if (safe.contains(",") || safe.contains("\"") || safe.contains("\n")) "\"$safe\"" else safe
            }

            val csv = buildString {
                append("\uFEFF") // UTF-8 BOM so Excel opens Hindi/Devanagari cleanly
                for (r in rows) {
                    append(r.joinToString(",") { esc(it) })
                    append("\r\n")
                }
            }
            file.writeText(csv, Charsets.UTF_8)

            ExportedFile(
                path = file.absolutePath,
                name = file.name,
                mimeType = "text/csv",
                label = "Excel"
            )
        }

    fun openFile(context: Context, exported: ExportedFile): Result<Unit> = runCatching {
        val file = File(exported.path)
        require(file.exists()) { "File no longer exists. Tap PDF/Excel to regenerate." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, exported.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open ${exported.label}"))
    }

    fun shareFile(context: Context, exported: ExportedFile): Result<Unit> = runCatching {
        val file = File(exported.path)
        require(file.exists()) { "File no longer exists. Tap PDF/Excel to regenerate." }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = exported.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share ${exported.label}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun saveToDownloads(context: Context, exported: ExportedFile): Result<String> = runCatching {
        val src = File(exported.path)
        require(src.exists()) { "File not found." }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, exported.name)
                put(MediaStore.Downloads.MIME_TYPE, exported.mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NEXUS_AI")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create file in Downloads.")
            resolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Could not write to Downloads.")
            "Saved to Downloads/NEXUS_AI/${exported.name}"
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "NEXUS_AI"
            ).apply { mkdirs() }
            val dst = File(dir, exported.name)
            src.copyTo(dst, overwrite = true)
            "Saved to Downloads/NEXUS_AI/${exported.name}"
        }
    }
}
