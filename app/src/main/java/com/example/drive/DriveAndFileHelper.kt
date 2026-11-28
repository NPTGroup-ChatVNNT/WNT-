package com.example.drive

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.util.Xml
import com.example.export.DocumentExporter
import com.example.model.BlockType
import com.example.model.CloudDocument
import com.example.model.DocFontFamily
import com.example.model.DocumentBlock
import com.example.model.ListType
import com.example.model.PageColor
import com.example.model.PageOrientation
import com.example.model.PageSize
import com.example.model.ParagraphStyleType
import com.example.model.PresentationDeck
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min

sealed interface ImportedDriveFile {
    data class WordDocument(val title: String, val blocks: List<DocumentBlock>) : ImportedDriveFile
    data class PowerPointDeck(val title: String, val slides: List<SlideItem>) : ImportedDriveFile
    data class PdfFile(val title: String, val uri: Uri) : ImportedDriveFile
}

object DriveAndFileHelper {

    fun queryDisplayName(context: Context, uri: Uri): String {
        var name = "Tài liệu"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(idx) ?: name
                }
            }
        } catch (_: Exception) {
        }
        return name
    }

    fun openGoogleDriveApp(context: Context): Boolean {
        val driveIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.docs")
        return try {
            if (driveIntent != null) {
                driveIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(driveIntent)
            } else {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun copyUriToUri(context: Context, sourceUri: Uri, targetUri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(targetUri)?.use { output ->
                    input.copyTo(output)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun readImportedDriveFile(context: Context, uri: Uri): ImportedDriveFile? {
        val fileName = queryDisplayName(context, uri)
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val lowerName = fileName.lowercase()

        if (lowerName.endsWith(".pdf") || mime == "application/pdf") {
            return ImportedDriveFile.PdfFile(
                title = fileName.substringBeforeLast(".").ifBlank { "Tài liệu PDF" },
                uri = uri
            )
        }

        if (lowerName.endsWith(".pptx") ||
            mime.contains("presentationml") ||
            mime.contains("ms-powerpoint")
        ) {
            val slides = context.contentResolver.openInputStream(uri)?.use { parsePptxToSlides(it) }
            if (!slides.isNullOrEmpty()) {
                return ImportedDriveFile.PowerPointDeck(
                    title = fileName.substringBeforeLast(".").ifBlank { "Bài thuyết trình" },
                    slides = slides
                )
            }
        }

        if (lowerName.endsWith(".docx") ||
            mime.contains("wordprocessingml") ||
            mime.contains("msword")
        ) {
            val blocks = context.contentResolver.openInputStream(uri)?.use { parseDocxToBlocks(it) }
            if (!blocks.isNullOrEmpty()) {
                return ImportedDriveFile.WordDocument(
                    title = fileName.substringBeforeLast(".").ifBlank { "Tài liệu Word" },
                    blocks = blocks
                )
            }
        }

        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return null
        val blocks = DocumentExporter.parseImportedText(text, fileName)
        return ImportedDriveFile.WordDocument(
            title = fileName.substringBeforeLast(".").ifBlank { "Tài liệu nhập" },
            blocks = blocks
        )
    }

    fun parseDocxToBlocks(inputStream: InputStream): List<DocumentBlock> {
        val blocks = mutableListOf<DocumentBlock>()
        try {
            ZipInputStream(inputStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                        val bytes = zip.readBytes()
                        val parser = Xml.newPullParser()
                        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
                        var event = parser.eventType
                        var inParagraph = false
                        var inText = false
                        val currentPara = StringBuilder()

                        while (event != XmlPullParser.END_DOCUMENT) {
                            when (event) {
                                XmlPullParser.START_TAG -> {
                                    when (parser.name) {
                                        "p", "w:p" -> {
                                            inParagraph = true
                                            currentPara.clear()
                                        }
                                        "t", "w:t" -> inText = true
                                        "br", "w:br" -> if (inParagraph) currentPara.append("\n")
                                    }
                                }
                                XmlPullParser.TEXT -> {
                                    if (inParagraph && inText) {
                                        currentPara.append(parser.text)
                                    }
                                }
                                XmlPullParser.END_TAG -> {
                                    when (parser.name) {
                                        "t", "w:t" -> inText = false
                                        "p", "w:p" -> {
                                            inParagraph = false
                                            val line = currentPara.toString().trimEnd()
                                            if (line.isNotEmpty() || blocks.lastOrNull()?.text?.isNotEmpty() == true) {
                                                blocks.add(DocumentBlock(text = line))
                                            }
                                            if (blocks.size >= 450) break
                                        }
                                    }
                                }
                            }
                            event = parser.next()
                        }
                        break
                    }
                    entry = zip.nextEntry
                }
            }
        } catch (_: Exception) {
        }
        return blocks.ifEmpty { listOf(DocumentBlock()) }
    }

    fun parsePptxToSlides(inputStream: InputStream): List<SlideItem> {
        val slideXmlMap = mutableMapOf<Int, ByteArray>()
        try {
            ZipInputStream(inputStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val match = Regex("^ppt/slides/slide(\\d+)\\.xml$", RegexOption.IGNORE_CASE)
                        .matchEntire(entry.name)
                    if (match != null) {
                        val slideNum = match.groupValues[1].toIntOrNull() ?: 0
                        slideXmlMap[slideNum] = zip.readBytes()
                    }
                    entry = zip.nextEntry
                }
            }
        } catch (_: Exception) {
        }

        if (slideXmlMap.isEmpty()) return emptyList()

        return slideXmlMap.entries.sortedBy { it.key }.mapIndexed { idx, (_, bytes) ->
            val paragraphs = mutableListOf<String>()
            try {
                val parser = Xml.newPullParser()
                parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
                var event = parser.eventType
                var inPara = false
                var inText = false
                val sb = StringBuilder()
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name) {
                                "p", "a:p" -> {
                                    inPara = true
                                    sb.clear()
                                }
                                "t", "a:t" -> inText = true
                            }
                        }
                        XmlPullParser.TEXT -> {
                            if (inPara && inText) sb.append(parser.text)
                        }
                        XmlPullParser.END_TAG -> {
                            when (parser.name) {
                                "t", "a:t" -> inText = false
                                "p", "a:p" -> {
                                    inPara = false
                                    val t = sb.toString().trim()
                                    if (t.isNotEmpty()) paragraphs.add(t)
                                }
                            }
                        }
                    }
                    event = parser.next()
                }
            } catch (_: Exception) {
            }

            val title = paragraphs.firstOrNull() ?: "Trang ${idx + 1}"
            val body = paragraphs.drop(1).joinToString("\n")
            SlideItem(
                layout = if (idx == 0) SlideLayoutType.TITLE_SLIDE else SlideLayoutType.TITLE_AND_CONTENT,
                title = title,
                body = body,
                fontFamily = DocFontFamily.TIMES_NEW_ROMAN
            )
        }
    }

    /**
     * Generates a real PDF file directly into the provided Uri (works seamlessly with Google Drive SAF CreateDocument).
     */
    fun writeDocumentPdfToUri(context: Context, doc: CloudDocument, targetUri: Uri): Boolean {
        val pdf = PdfDocument()
        return try {
            val baseW = if (doc.pageSize == PageSize.A4) 595 else 612
            val baseH = if (doc.pageSize == PageSize.A4) 842 else 792
            val pageW = if (doc.orientation == PageOrientation.LANDSCAPE) baseH else baseW
            val pageH = if (doc.orientation == PageOrientation.LANDSCAPE) baseW else baseH
            val margin = 48f
            val contentW = (pageW - margin * 2).toInt()

            val bgColor = when (doc.pageColor) {
                PageColor.WHITE -> Color.WHITE
                PageColor.CREAM -> Color.rgb(250, 246, 236)
                PageColor.SLATE -> Color.rgb(241, 245, 249)
                PageColor.DARK -> Color.rgb(30, 37, 48)
            }
            val fgColor = if (doc.pageColor == PageColor.DARK) Color.rgb(241, 245, 249) else Color.rgb(15, 23, 42)

            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
            var page = pdf.startPage(pageInfo)
            var canvas = page.canvas
            canvas.drawColor(bgColor)
            var y = margin

            fun drawHeaderFooter() {
                val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.GRAY
                    textSize = 10f
                }
                if (doc.headerText.isNotBlank()) {
                    canvas.drawText(doc.headerText, margin, 28f, metaPaint)
                }
                if (doc.footerText.isNotBlank() || doc.showPageNumbers) {
                    val footerLine = buildString {
                        if (doc.footerText.isNotBlank()) append(doc.footerText)
                        if (doc.footerText.isNotBlank() && doc.showPageNumbers) append("   •   ")
                        if (doc.showPageNumbers) append("Trang $pageNum")
                    }
                    canvas.drawText(footerLine, margin, pageH - 24f, metaPaint)
                }
            }

            fun startNewPage() {
                drawHeaderFooter()
                pdf.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                canvas.drawColor(bgColor)
                y = margin
            }

            // Document Title Banner
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgColor
                textSize = 20f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder.obtain(
                doc.title.ifBlank { "Tài liệu WNT" },
                0,
                doc.title.ifBlank { "Tài liệu WNT" }.length,
                titlePaint,
                contentW
            ).build()
            canvas.save()
            canvas.translate(margin, y)
            titleLayout.draw(canvas)
            canvas.restore()
            y += titleLayout.height + 16f

            var numberedIdx = 1
            for (block in doc.blocks) {
                when (block.type) {
                    BlockType.PAGE_BREAK -> {
                        numberedIdx = 1
                        startNewPage()
                    }
                    BlockType.DIVIDER -> {
                        numberedIdx = 1
                        if (y + 20f > pageH - margin) startNewPage()
                        val linePaint = Paint().apply {
                            color = Color.LTGRAY
                            strokeWidth = 1.5f
                        }
                        canvas.drawLine(margin, y + 6f, pageW - margin, y + 6f, linePaint)
                        y += 18f
                    }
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
                        val fullText = prefix + block.text
                        if (fullText.isBlank()) {
                            y += 14f
                            continue
                        }
                        val textSize = when (block.style) {
                            ParagraphStyleType.TITLE -> 22f
                            ParagraphStyleType.SUBTITLE -> 16f
                            ParagraphStyleType.HEADING_1 -> 18f
                            ParagraphStyleType.HEADING_2 -> 15.5f
                            ParagraphStyleType.HEADING_3 -> 14f
                            else -> (block.spans.firstOrNull()?.fontSizeSp?.toFloat() ?: 12.5f)
                        }
                        val isBold = block.style in listOf(
                            ParagraphStyleType.TITLE,
                            ParagraphStyleType.HEADING_1,
                            ParagraphStyleType.HEADING_2,
                            ParagraphStyleType.HEADING_3
                        ) || block.spans.any { it.bold }
                        val firstFamily = block.spans.firstOrNull()?.fontFamily ?: DocFontFamily.SANS
                        val baseTypeface = when (firstFamily) {
                            DocFontFamily.TIMES_NEW_ROMAN, DocFontFamily.SERIF, DocFontFamily.LORA, DocFontFamily.DISPLAY -> Typeface.SERIF
                            DocFontFamily.MONO -> Typeface.MONOSPACE
                            else -> Typeface.SANS_SERIF
                        }

                        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = fgColor
                            this.textSize = textSize
                            typeface = Typeface.create(baseTypeface, if (isBold) Typeface.BOLD else Typeface.NORMAL)
                        }
                        val indentPx = block.indentLevel * 18
                        val availW = max(120, contentW - indentPx)
                        val align = when (block.alignment) {
                            com.example.model.TextAlignType.CENTER -> Layout.Alignment.ALIGN_CENTER
                            com.example.model.TextAlignType.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                            else -> Layout.Alignment.ALIGN_NORMAL
                        }
                        val layout = StaticLayout.Builder.obtain(fullText, 0, fullText.length, paint, availW)
                            .setAlignment(align)
                            .setLineSpacing(0f, block.lineSpacing)
                            .build()

                        if (y + layout.height > pageH - margin) {
                            startNewPage()
                        }
                        canvas.save()
                        canvas.translate(margin + indentPx, y)
                        layout.draw(canvas)
                        canvas.restore()
                        y += layout.height + 10f
                    }
                    BlockType.TABLE -> {
                        numberedIdx = 1
                        val rows = block.tableRows
                        if (rows.isEmpty()) continue
                        val cols = max(1, rows.maxOf { it.size })
                        val colW = contentW.toFloat() / cols
                        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = fgColor
                            textSize = 11f
                        }
                        val borderPaint = Paint().apply {
                            color = Color.GRAY
                            style = Paint.Style.STROKE
                            strokeWidth = 1f
                        }
                        for ((rIdx, row) in rows.withIndex()) {
                            val rowH = 26f
                            if (y + rowH > pageH - margin) startNewPage()
                            for (c in 0 until cols) {
                                val x = margin + c * colW
                                canvas.drawRect(x, y, x + colW, y + rowH, borderPaint)
                                val cellText = row.getOrNull(c) ?: ""
                                cellPaint.isFakeBoldText = block.tableHeaderRow && rIdx == 0
                                canvas.drawText(cellText.take(28), x + 6f, y + 17f, cellPaint)
                            }
                            y += rowH
                        }
                        y += 12f
                    }
                    BlockType.IMAGE -> {
                        numberedIdx = 1
                        if (block.imageDataBase64.isNotBlank()) {
                            val bytes = Base64.decode(block.imageDataBase64, Base64.DEFAULT)
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
                            val maxImgW = contentW * block.imageWidthFraction
                            val scale = min(maxImgW / bmp.width, 220f / bmp.height)
                            val drawW = (bmp.width * scale).toInt()
                            val drawH = (bmp.height * scale).toInt()
                            if (y + drawH > pageH - margin) startNewPage()
                            val left = margin + (contentW - drawW) / 2f
                            canvas.drawBitmap(
                                bmp,
                                null,
                                Rect(left.toInt(), y.toInt(), (left + drawW).toInt(), (y + drawH).toInt()),
                                null
                            )
                            y += drawH + 12f
                            bmp.recycle()
                        }
                    }
                }
            }

            drawHeaderFooter()
            pdf.finishPage(page)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                pdf.writeTo(out)
            } ?: return false
            true
        } catch (_: Exception) {
            false
        } finally {
            pdf.close()
        }
    }

    private fun safeParseColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }
    }

    private fun toAndroidLayoutAlign(align: com.example.model.TextAlignType): Layout.Alignment = when (align) {
        com.example.model.TextAlignType.CENTER -> Layout.Alignment.ALIGN_CENTER
        com.example.model.TextAlignType.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        else -> Layout.Alignment.ALIGN_NORMAL
    }

    fun writeDeckPdfToUri(context: Context, deck: PresentationDeck, targetUri: Uri): Boolean {
        val pdf = PdfDocument()
        return try {
            val pageW = 960
            val pageH = 540
            val themeBg = Color.parseColor(deck.theme.backgroundHex)
            val themeTitle = Color.parseColor(deck.theme.titleHex)
            val themeBody = Color.parseColor(deck.theme.bodyHex)
            val accentColor = Color.parseColor(deck.theme.accentHex)

            deck.slides.forEachIndexed { idx, slide ->
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = pdf.startPage(info)
                val canvas = page.canvas
                val bgColor = safeParseColor(slide.customBgHex, themeBg)
                val titleColor = safeParseColor(slide.titleColorHex, themeTitle)
                val bodyColor = safeParseColor(slide.bodyColorHex, themeBody)
                canvas.drawColor(bgColor)

                if (deck.showHeaderBar) {
                    val accentPaint = Paint().apply { color = accentColor }
                    canvas.drawRect(0f, 0f, pageW.toFloat(), 12f, accentPaint)
                }

                val tf = when (slide.fontFamily) {
                    DocFontFamily.TIMES_NEW_ROMAN, DocFontFamily.SERIF, DocFontFamily.LORA, DocFontFamily.DISPLAY -> Typeface.SERIF
                    DocFontFamily.MONO -> Typeface.MONOSPACE
                    else -> Typeface.SANS_SERIF
                }
                val titleStyle = when {
                    slide.titleBold && slide.titleItalic -> Typeface.BOLD_ITALIC
                    slide.titleBold -> Typeface.BOLD
                    slide.titleItalic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                val bodyStyle = when {
                    slide.bodyBold && slide.bodyItalic -> Typeface.BOLD_ITALIC
                    slide.bodyBold -> Typeface.BOLD
                    slide.bodyItalic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (slide.layout == SlideLayoutType.QUOTE_SLIDE && slide.titleColorHex.isBlank()) accentColor else titleColor
                    textSize = (slide.titleSizeSp * 1.35f).coerceIn(20f, 48f)
                    typeface = Typeface.create(tf, titleStyle)
                    isUnderlineText = slide.titleUnderline
                }
                val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = bodyColor
                    textSize = (slide.bodySizeSp * 1.25f).coerceIn(13f, 32f)
                    typeface = Typeface.create(tf, bodyStyle)
                    isUnderlineText = slide.bodyUnderline
                }

                val margin = 56f
                val availW = (pageW - margin * 2).toInt()
                val titleAlign = if (slide.layout == SlideLayoutType.TITLE_SLIDE || slide.layout == SlideLayoutType.QUOTE_SLIDE || slide.layout == SlideLayoutType.SECTION_HEADER) {
                    if (slide.titleAlign == com.example.model.TextAlignType.LEFT) Layout.Alignment.ALIGN_CENTER else toAndroidLayoutAlign(slide.titleAlign)
                } else {
                    toAndroidLayoutAlign(slide.titleAlign)
                }
                val bodyAlign = if (slide.layout == SlideLayoutType.TITLE_SLIDE || slide.layout == SlideLayoutType.QUOTE_SLIDE || slide.layout == SlideLayoutType.SECTION_HEADER) {
                    if (slide.bodyAlign == com.example.model.TextAlignType.LEFT) Layout.Alignment.ALIGN_CENTER else toAndroidLayoutAlign(slide.bodyAlign)
                } else {
                    toAndroidLayoutAlign(slide.bodyAlign)
                }

                val titleLayout = StaticLayout.Builder.obtain(slide.title, 0, slide.title.length, titlePaint, availW)
                    .setAlignment(titleAlign)
                    .build()

                val titleY = when (slide.layout) {
                    SlideLayoutType.TITLE_SLIDE, SlideLayoutType.SECTION_HEADER -> 150f
                    SlideLayoutType.QUOTE_SLIDE -> 130f
                    else -> 58f
                }
                if (slide.title.isNotBlank()) {
                    canvas.save()
                    canvas.translate(margin, titleY)
                    titleLayout.draw(canvas)
                    canvas.restore()
                }

                val bodyY = titleY + (if (slide.title.isNotBlank()) titleLayout.height + 24f else 0f)
                when (slide.layout) {
                    SlideLayoutType.TWO_COLUMNS -> {
                        val colW = (availW - 36) / 2
                        val leftLayout = StaticLayout.Builder.obtain(slide.body, 0, slide.body.length, bodyPaint, colW).setAlignment(bodyAlign).build()
                        val rightLayout = StaticLayout.Builder.obtain(slide.secondaryBody, 0, slide.secondaryBody.length, bodyPaint, colW).setAlignment(bodyAlign).build()
                        canvas.save()
                        canvas.translate(margin, bodyY)
                        leftLayout.draw(canvas)
                        canvas.restore()
                        canvas.save()
                        canvas.translate(margin + colW + 36f, bodyY)
                        rightLayout.draw(canvas)
                        canvas.restore()
                    }
                    SlideLayoutType.KEY_METRICS -> {
                        val metricCardW = 280
                        val accentFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = accentColor
                            alpha = 26
                        }
                        canvas.drawRoundRect(margin, bodyY, margin + metricCardW, bodyY + 230f, 18f, 18f, accentFill)
                        val metricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = accentColor
                            textSize = 54f
                            typeface = Typeface.create(tf, Typeface.BOLD)
                        }
                        val metricText = slide.highlightMetric.ifBlank { "100%" }
                        val metricLayout = StaticLayout.Builder.obtain(metricText, 0, metricText.length, metricPaint, metricCardW - 32)
                            .setAlignment(Layout.Alignment.ALIGN_CENTER)
                            .build()
                        canvas.save()
                        canvas.translate(margin + 16f, bodyY + 42f)
                        metricLayout.draw(canvas)
                        canvas.restore()

                        val capText = slide.highlightCaption.ifBlank { "Chỉ số trọng tâm" }
                        val capLayout = StaticLayout.Builder.obtain(capText, 0, capText.length, bodyPaint, metricCardW - 32)
                            .setAlignment(Layout.Alignment.ALIGN_CENTER)
                            .build()
                        canvas.save()
                        canvas.translate(margin + 16f, bodyY + 128f)
                        capLayout.draw(canvas)
                        canvas.restore()

                        val rightX = margin + metricCardW + 36f
                        val rightW = (availW - metricCardW - 36).coerceAtLeast(180)
                        val bodyLayout = StaticLayout.Builder.obtain(slide.body, 0, slide.body.length, bodyPaint, rightW)
                            .setAlignment(bodyAlign)
                            .build()
                        canvas.save()
                        canvas.translate(rightX, bodyY + 12f)
                        bodyLayout.draw(canvas)
                        canvas.restore()
                    }
                    SlideLayoutType.IMAGE_AND_TEXT -> {
                        val textW = (availW * 0.54f).toInt()
                        val imgLeft = margin + textW + 28f
                        val imgW = availW - textW - 28f
                        val imgH = (pageH - bodyY - 56f).coerceAtLeast(140f)
                        val bodyLayout = StaticLayout.Builder.obtain(slide.body, 0, slide.body.length, bodyPaint, textW)
                            .setAlignment(bodyAlign)
                            .build()
                        canvas.save()
                        canvas.translate(margin, bodyY)
                        bodyLayout.draw(canvas)
                        canvas.restore()

                        if (slide.imageDataBase64.isNotBlank()) {
                            try {
                                val bytes = Base64.decode(slide.imageDataBase64, Base64.DEFAULT)
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                if (bmp != null) {
                                    val scale = min(imgW / bmp.width, imgH / bmp.height)
                                    val drawW = (bmp.width * scale).toInt()
                                    val drawH = (bmp.height * scale).toInt()
                                    val left = (imgLeft + (imgW - drawW) / 2f).toInt()
                                    val top = (bodyY + (imgH - drawH) / 2f).toInt()
                                    canvas.drawBitmap(bmp, null, Rect(left, top, left + drawW, top + drawH), null)
                                    bmp.recycle()
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                    else -> {
                        val bodyLayout = StaticLayout.Builder.obtain(slide.body, 0, slide.body.length, bodyPaint, availW)
                            .setAlignment(bodyAlign)
                            .build()
                        canvas.save()
                        canvas.translate(margin, bodyY)
                        bodyLayout.draw(canvas)
                        canvas.restore()
                    }
                }

                if (deck.showSlideNumbers || deck.showHeaderBar) {
                    val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentColor
                        textSize = 13f
                    }
                    val footer = buildString {
                        if (deck.showHeaderBar) append(deck.title)
                        if (deck.showHeaderBar && deck.showSlideNumbers) append(" • ")
                        if (deck.showSlideNumbers) append("Trang ${idx + 1}/${deck.slides.size}")
                    }
                    canvas.drawText(footer, margin, pageH - 24f, footerPaint)
                }
                pdf.finishPage(page)
            }

            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                pdf.writeTo(out)
            } ?: return false
            true
        } catch (_: Exception) {
            false
        } finally {
            pdf.close()
        }
    }
}
