package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.BlockType
import com.example.model.CloudDocument
import com.example.model.DocFontFamily
import com.example.model.DocumentBlock
import com.example.model.ListType
import com.example.model.PageColor
import com.example.model.PageMargins
import com.example.model.PageOrientation
import com.example.model.PageSize
import com.example.model.ParagraphStyleType
import com.example.model.TextAlignType
import com.example.model.TextSpan
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

object DocumentExporter {

    fun toPlainText(doc: CloudDocument): String {
        val sb = StringBuilder()
        sb.appendLine(doc.title)
        sb.appendLine("=".repeat(min(40, max(10, doc.title.length))))
        sb.appendLine()
        var numberedIdx = 1
        for (block in doc.blocks) {
            when (block.type) {
                BlockType.PARAGRAPH -> {
                    val prefix = when (block.listType) {
                        ListType.BULLET -> "• "
                        ListType.NUMBERED -> "${numberedIdx++}. "
                        ListType.CHECKLIST -> if (block.checked) "[x] " else "[ ] "
                        ListType.NONE -> {
                            numberedIdx = 1
                            ""
                        }
                    }
                    sb.appendLine("$prefix${block.text}")
                }
                BlockType.TABLE -> {
                    numberedIdx = 1
                    for (row in block.tableRows) {
                        sb.appendLine(row.joinToString(" | "))
                    }
                    sb.appendLine()
                }
                BlockType.IMAGE -> {
                    numberedIdx = 1
                    sb.appendLine("[Hình ảnh: ${block.imageCaption.ifBlank { "Ảnh đính kèm" }}]")
                }
                BlockType.DIVIDER -> {
                    numberedIdx = 1
                    sb.appendLine("----------------------------------------")
                }
                BlockType.PAGE_BREAK -> {
                    numberedIdx = 1
                    sb.appendLine("\n--- NGẮT TRANG ---\n")
                }
            }
        }
        return sb.toString()
    }

    fun toMarkdown(doc: CloudDocument): String {
        val sb = StringBuilder()
        sb.appendLine("# ${doc.title}")
        sb.appendLine()
        var numberedIdx = 1
        for (block in doc.blocks) {
            when (block.type) {
                BlockType.PARAGRAPH -> {
                    val content = block.text
                    when {
                        block.listType == ListType.BULLET -> sb.appendLine("- $content")
                        block.listType == ListType.NUMBERED -> sb.appendLine("${numberedIdx++}. $content")
                        block.listType == ListType.CHECKLIST -> {
                            val mark = if (block.checked) "x" else " "
                            sb.appendLine("- [$mark] $content")
                        }
                        else -> {
                            numberedIdx = 1
                            when (block.style) {
                                ParagraphStyleType.TITLE -> sb.appendLine("# $content")
                                ParagraphStyleType.SUBTITLE, ParagraphStyleType.HEADING_1 -> sb.appendLine("## $content")
                                ParagraphStyleType.HEADING_2 -> sb.appendLine("### $content")
                                ParagraphStyleType.HEADING_3 -> sb.appendLine("#### $content")
                                ParagraphStyleType.HEADING_4 -> sb.appendLine("##### $content")
                                ParagraphStyleType.QUOTE -> sb.appendLine("> $content")
                                ParagraphStyleType.CODE -> sb.appendLine("```\n$content\n```")
                                ParagraphStyleType.NORMAL -> sb.appendLine(content)
                            }
                        }
                    }
                    sb.appendLine()
                }
                BlockType.TABLE -> {
                    numberedIdx = 1
                    if (block.tableRows.isNotEmpty()) {
                        block.tableRows.forEachIndexed { rIdx, row ->
                            sb.appendLine("| ${row.joinToString(" | ")} |")
                            if (rIdx == 0) {
                                sb.appendLine("| ${row.joinToString(" | ") { "---" }} |")
                            }
                        }
                        sb.appendLine()
                    }
                }
                BlockType.IMAGE -> {
                    sb.appendLine("![${block.imageCaption.ifBlank { "Image" }}]()")
                    sb.appendLine()
                }
                BlockType.DIVIDER -> sb.appendLine("---\n")
                BlockType.PAGE_BREAK -> sb.appendLine("\n<div style=\"page-break-after: always;\"></div>\n")
            }
        }
        return sb.toString()
    }

    fun toHtml(doc: CloudDocument): String {
        val bgHex = when (doc.pageColor) {
            PageColor.WHITE -> "#FFFFFF"
            PageColor.CREAM -> "#FAF6EC"
            PageColor.SLATE -> "#F1F5F9"
            PageColor.DARK -> "#1E2530"
        }
        val fgHex = if (doc.pageColor == PageColor.DARK) "#F1F5F9" else "#0F172A"
        val marginMm = when (doc.margins) {
            PageMargins.NORMAL -> "24mm"
            PageMargins.NARROW -> "12mm"
            PageMargins.WIDE -> "34mm"
        }
        val pageSizeCss = when (doc.pageSize) {
            PageSize.A4 -> "A4"
            PageSize.LETTER -> "letter"
        }
        val orientCss = if (doc.orientation == PageOrientation.LANDSCAPE) "landscape" else "portrait"

        val body = StringBuilder()
        if (doc.headerText.isNotBlank()) {
            body.append("<header style=\"font-size:11px;color:#64748B;border-bottom:1px solid #CBD5E1;padding-bottom:6px;margin-bottom:16px;\">${escapeHtml(doc.headerText)}</header>")
        }

        var numberedIdx = 1
        for (block in doc.blocks) {
            when (block.type) {
                BlockType.PARAGRAPH -> {
                    val alignCss = when (block.alignment) {
                        TextAlignType.LEFT -> "left"
                        TextAlignType.CENTER -> "center"
                        TextAlignType.RIGHT -> "right"
                        TextAlignType.JUSTIFY -> "justify"
                    }
                    val indentPx = block.indentLevel * 24
                    val baseStyle = "text-align:$alignCss;line-height:${block.lineSpacing};margin-left:${indentPx}px;margin-bottom:8px;"
                    val richContent = renderSpansToHtml(block.text, block.spans)
                    val prefix = when (block.listType) {
                        ListType.BULLET -> "• "
                        ListType.NUMBERED -> "${numberedIdx++}. "
                        ListType.CHECKLIST -> if (block.checked) "☑ " else "☐ "
                        ListType.NONE -> {
                            numberedIdx = 1
                            ""
                        }
                    }

                    val tag = when (block.style) {
                        ParagraphStyleType.TITLE -> "h1 style=\"$baseStyle;font-size:28px;font-weight:700;\""
                        ParagraphStyleType.SUBTITLE -> "p style=\"$baseStyle;font-size:18px;color:#475569;\""
                        ParagraphStyleType.HEADING_1 -> "h1 style=\"$baseStyle;font-size:22px;font-weight:700;\""
                        ParagraphStyleType.HEADING_2 -> "h2 style=\"$baseStyle;font-size:19px;font-weight:700;\""
                        ParagraphStyleType.HEADING_3 -> "h3 style=\"$baseStyle;font-size:17px;font-weight:600;\""
                        ParagraphStyleType.HEADING_4 -> "h4 style=\"$baseStyle;font-size:15px;font-weight:600;\""
                        ParagraphStyleType.QUOTE -> "blockquote style=\"$baseStyle;border-left:4px solid #1B56DB;padding-left:12px;font-style:italic;\""
                        ParagraphStyleType.CODE -> "pre style=\"$baseStyle;font-family:monospace;background:#0F172A11;padding:10px;border-radius:6px;\""
                        ParagraphStyleType.NORMAL -> "p style=\"$baseStyle;font-size:15px;\""
                    }
                    val closeTag = tag.substringBefore(" ")
                    body.append("<$tag>$prefix$richContent</$closeTag>")
                }
                BlockType.TABLE -> {
                    numberedIdx = 1
                    body.append("<table style=\"width:100%;border-collapse:collapse;margin:12px 0;\">")
                    block.tableRows.forEachIndexed { rIdx, row ->
                        val isHeader = block.tableHeaderRow && rIdx == 0
                        body.append("<tr>")
                        for (cell in row) {
                            val cellTag = if (isHeader) "th" else "td"
                            val cellBg = if (isHeader) "background:#1B56DB1A;font-weight:600;" else ""
                            body.append("<$cellTag style=\"border:1px solid #94A3B8;padding:8px;text-align:left;$cellBg\">${escapeHtml(cell)}</$cellTag>")
                        }
                        body.append("</tr>")
                    }
                    body.append("</table>")
                }
                BlockType.IMAGE -> {
                    numberedIdx = 1
                    if (block.imageDataBase64.isNotBlank()) {
                        val alignCss = when (block.alignment) {
                            TextAlignType.CENTER -> "center"
                            TextAlignType.RIGHT -> "right"
                            else -> "left"
                        }
                        val widthPct = (block.imageWidthFraction * 100).toInt()
                        body.append("<figure style=\"text-align:$alignCss;margin:12px 0;\">")
                        body.append("<img src=\"data:image/jpeg;base64,${block.imageDataBase64}\" style=\"max-width:${widthPct}%;border-radius:6px;\" />")
                        if (block.imageCaption.isNotBlank()) {
                            body.append("<figcaption style=\"font-size:12px;color:#64748B;margin-top:4px;\">${escapeHtml(block.imageCaption)}</figcaption>")
                        }
                        body.append("</figure>")
                    }
                }
                BlockType.DIVIDER -> {
                    numberedIdx = 1
                    body.append("<hr style=\"border:none;border-top:1px solid #CBD5E1;margin:16px 0;\" />")
                }
                BlockType.PAGE_BREAK -> {
                    numberedIdx = 1
                    body.append("<div style=\"page-break-after:always;border-top:1px dashed #94A3B8;margin:20px 0;\"></div>")
                }
            }
        }

        if (doc.footerText.isNotBlank() || doc.showPageNumbers) {
            body.append("<footer style=\"font-size:11px;color:#64748B;border-top:1px solid #CBD5E1;padding-top:6px;margin-top:24px;display:flex;justify-content:space-between;\">")
            body.append("<span>${escapeHtml(doc.footerText)}</span>")
            if (doc.showPageNumbers) body.append("<span>CloudWord</span>")
            body.append("</footer>")
        }

        return """
            <!DOCTYPE html>
            <html lang="vi">
            <head>
              <meta charset="UTF-8" />
              <title>${escapeHtml(doc.title)}</title>
              <style>
                @page { size: $pageSizeCss $orientCss; margin: $marginMm; }
                body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: $bgHex; color: $fgHex; padding: 16px; }
              </style>
            </head>
            <body>
              $body
            </body>
            </html>
        """.trimIndent()
    }

    private fun renderSpansToHtml(text: String, spans: List<TextSpan>): String {
        if (text.isEmpty()) return "&nbsp;"
        if (spans.isEmpty()) return escapeHtml(text).replace("\n", "<br/>")

        val points = sortedSetOf(0, text.length)
        for (sp in spans) {
            points.add(sp.start.coerceIn(0, text.length))
            points.add(sp.end.coerceIn(0, text.length))
        }
        val pts = points.toList()
        val out = StringBuilder()
        for (i in 0 until pts.size - 1) {
            val s = pts[i]
            val e = pts[i + 1]
            if (s >= e) continue
            val chunk = escapeHtml(text.substring(s, e)).replace("\n", "<br/>")
            val active = spans.filter { it.start <= s && it.end >= e }
            if (active.isEmpty()) {
                out.append(chunk)
            } else {
                val styles = mutableListOf<String>()
                var bold = false
                var italic = false
                var underline = false
                var strike = false
                var sup = false
                var sub = false
                for (sp in active) {
                    if (sp.bold) bold = true
                    if (sp.italic) italic = true
                    if (sp.underline) underline = true
                    if (sp.strikethrough) strike = true
                    if (sp.superscript) sup = true
                    if (sp.subscript) sub = true
                    if (sp.colorHex.isNotBlank()) styles.add("color:${sp.colorHex}")
                    if (sp.highlightHex.isNotBlank()) styles.add("background-color:${sp.highlightHex}")
                    if (sp.fontSizeSp != 15) styles.add("font-size:${sp.fontSizeSp}px")
                    when (sp.fontFamily) {
                        DocFontFamily.TIMES_NEW_ROMAN -> styles.add("font-family:'Times New Roman',Tinos,serif")
                        DocFontFamily.CALIBRI -> styles.add("font-family:Calibri,Carlito,sans-serif")
                        DocFontFamily.ARIAL -> styles.add("font-family:Arial,Arimo,sans-serif")
                        DocFontFamily.ROBOTO -> styles.add("font-family:Roboto,sans-serif")
                        DocFontFamily.OPEN_SANS -> styles.add("font-family:'Open Sans',sans-serif")
                        DocFontFamily.MONTSERRAT -> styles.add("font-family:Montserrat,sans-serif")
                        DocFontFamily.SERIF -> styles.add("font-family:Merriweather,Georgia,serif")
                        DocFontFamily.LORA -> styles.add("font-family:Lora,Georgia,serif")
                        DocFontFamily.DISPLAY -> styles.add("font-family:'Playfair Display',Georgia,serif")
                        DocFontFamily.OSWALD -> styles.add("font-family:Oswald,sans-serif")
                        DocFontFamily.PACIFICO -> styles.add("font-family:Pacifico,cursive")
                        DocFontFamily.DANCING_SCRIPT -> styles.add("font-family:'Dancing Script',cursive")
                        DocFontFamily.MONO -> styles.add("font-family:'JetBrains Mono',monospace")
                        DocFontFamily.SANS -> Unit
                    }
                }
                if (bold) styles.add("font-weight:bold")
                if (italic) styles.add("font-style:italic")
                val dec = buildList {
                    if (underline) add("underline")
                    if (strike) add("line-through")
                }
                if (dec.isNotEmpty()) styles.add("text-decoration:${dec.joinToString(" ")}")

                var wrapped = "<span style=\"${styles.joinToString(";")}\">$chunk</span>"
                if (sup) wrapped = "<sup>$wrapped</sup>"
                if (sub) wrapped = "<sub>$wrapped</sub>"
                val link = active.lastOrNull { it.linkUrl.isNotBlank() }?.linkUrl
                if (!link.isNullOrBlank()) {
                    wrapped = "<a href=\"${escapeHtml(link)}\">$wrapped</a>"
                }
                out.append(wrapped)
            }
        }
        return out.toString()
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    fun printOrSavePdf(context: Context, doc: CloudDocument) {
        val html = toHtml(doc)
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val jobName = doc.title.ifBlank { "CloudWord" }
                val adapter = view.createPrintDocumentAdapter(jobName)
                val mediaSize = when (doc.pageSize) {
                    PageSize.A4 -> PrintAttributes.MediaSize.ISO_A4
                    PageSize.LETTER -> PrintAttributes.MediaSize.NA_LETTER
                }
                val oriented = if (doc.orientation == PageOrientation.LANDSCAPE) {
                    mediaSize.asLandscape()
                } else {
                    mediaSize.asPortrait()
                }
                printManager.print(
                    jobName,
                    adapter,
                    PrintAttributes.Builder().setMediaSize(oriented).build()
                )
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun sharePlainText(context: Context, doc: CloudDocument) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, doc.title)
            putExtra(Intent.EXTRA_TEXT, toPlainText(doc))
        }
        context.startActivity(Intent.createChooser(intent, "Chia sẻ tài liệu"))
    }

    fun parseImportedText(rawContent: String, fileName: String): List<DocumentBlock> {
        val cleaned = if (fileName.endsWith(".html", ignoreCase = true) ||
            fileName.endsWith(".htm", ignoreCase = true)
        ) {
            rawContent
                .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
                .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
                .replace(Regex("</(p|div|h1|h2|h3|h4|li|tr|br\\s*/?)>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
        } else {
            rawContent
        }

        val lines = cleaned.lines()
        val blocks = mutableListOf<DocumentBlock>()
        for (line in lines) {
            val trimmed = line.trimEnd()
            if (trimmed.isEmpty() && blocks.lastOrNull()?.text?.isEmpty() == true) continue
            val block = when {
                trimmed.startsWith("# ") -> DocumentBlock(
                    style = ParagraphStyleType.HEADING_1,
                    text = trimmed.removePrefix("# ").trim()
                )
                trimmed.startsWith("## ") -> DocumentBlock(
                    style = ParagraphStyleType.HEADING_2,
                    text = trimmed.removePrefix("## ").trim()
                )
                trimmed.startsWith("### ") -> DocumentBlock(
                    style = ParagraphStyleType.HEADING_3,
                    text = trimmed.removePrefix("### ").trim()
                )
                trimmed.startsWith("- [x] ") -> DocumentBlock(
                    listType = ListType.CHECKLIST,
                    checked = true,
                    text = trimmed.removePrefix("- [x] ")
                )
                trimmed.startsWith("- [ ] ") -> DocumentBlock(
                    listType = ListType.CHECKLIST,
                    checked = false,
                    text = trimmed.removePrefix("- [ ] ")
                )
                trimmed.startsWith("- ") || trimmed.startsWith("• ") -> DocumentBlock(
                    listType = ListType.BULLET,
                    text = trimmed.drop(2)
                )
                trimmed == "---" -> DocumentBlock(type = BlockType.DIVIDER)
                else -> DocumentBlock(text = trimmed)
            }
            blocks.add(block)
            if (blocks.size >= 450) break
        }
        return blocks.ifEmpty { listOf(DocumentBlock()) }
    }

    fun compressImageToBase64(context: Context, uri: Uri): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val maxDim = 720
            val scale = min(1.0f, maxDim.toFloat() / max(original.width, original.height).toFloat())
            val targetW = max(1, (original.width * scale).toInt())
            val targetH = max(1, (original.height * scale).toInt())
            val resized = if (scale < 1.0f) {
                Bitmap.createScaledBitmap(original, targetW, targetH, true)
            } else {
                original
            }
            var quality = 75
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 15
            } while (bytes.size > 95_000 && quality >= 30)

            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }
}
