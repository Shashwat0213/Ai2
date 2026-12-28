package com.nexusai.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusai.app.ui.theme.Nexus

private sealed class MdSegment {
    data class TextBlock(val text: String) : MdSegment()
    data class CodeBlock(val language: String, val code: String) : MdSegment()
}

@Composable
fun FormattedMessageText(
    text: String,
    textColor: Color,
    isUserBubble: Boolean = false,
    onCopied: (String) -> Unit = {}
) {
    val colors = Nexus.colors
    val context = LocalContext.current
    val segments = remember(text) { parseMarkdownSegments(text) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { seg ->
            when (seg) {
                is MdSegment.TextBlock -> {
                    val annotated = remember(seg.text, textColor, isUserBubble) {
                        formatInlineMarkdown(
                            seg.text,
                            strongColor = if (isUserBubble) Color.White else colors.text,
                            codeColor = if (isUserBubble) Color(0xFFD2F5FF) else colors.cyan,
                            codeBg = if (isUserBubble) Color(0x33000000) else colors.codeBg
                        )
                    }
                    Text(
                        text = annotated,
                        color = textColor,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                }
                is MdSegment.CodeBlock -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.codeBg)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0x18FFFFFF))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = seg.language.ifBlank { "code" },
                                color = colors.muted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, seg.code)
                                    onCopied("Code copied")
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy code",
                                    tint = colors.cyan,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = seg.code,
                                color = colors.codeText,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdownSegments(input: String): List<MdSegment> {
    val result = mutableListOf<MdSegment>()
    val regex = Regex("```([a-zA-Z0-9_+-]*\\r?\\n)?([\\s\\S]*?)```")
    var lastEnd = 0
    regex.findAll(input).forEach { match ->
        if (match.range.first > lastEnd) {
            val before = input.substring(lastEnd, match.range.first).trim('\n')
            if (before.isNotEmpty()) result.add(MdSegment.TextBlock(before))
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2].trim()
        result.add(MdSegment.CodeBlock(lang, code))
        lastEnd = match.range.last + 1
    }
    if (lastEnd < input.length) {
        val rest = input.substring(lastEnd).trim('\n')
        if (rest.isNotEmpty()) result.add(MdSegment.TextBlock(rest))
    }
    if (result.isEmpty()) result.add(MdSegment.TextBlock(input))
    return result
}

private fun formatInlineMarkdown(
    text: String,
    strongColor: Color,
    codeColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    val regex = Regex("(`[^`]+`|\\*\\*[^*]+\\*\\*)")
    var cursor = 0
    regex.findAll(text).forEach { match ->
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        if (token.startsWith("`") && token.endsWith("`")) {
            val start = length
            append(token.substring(1, token.length - 1))
            addStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    color = codeColor,
                    background = codeBg,
                    fontSize = 13.sp
                ),
                start,
                length
            )
        } else if (token.startsWith("**") && token.endsWith("**")) {
            val start = length
            append(token.substring(2, token.length - 2))
            addStyle(
                SpanStyle(fontWeight = FontWeight.Bold, color = strongColor),
                start,
                length
            )
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) append(text.substring(cursor))
}

fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("NEXUS AI", text))
}
