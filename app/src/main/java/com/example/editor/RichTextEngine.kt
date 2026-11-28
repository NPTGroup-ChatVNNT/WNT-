package com.example.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.example.model.ActiveTextFormat
import com.example.model.BlockType
import com.example.model.DocFontFamily
import com.example.model.DocumentBlock
import com.example.model.DocumentStats
import com.example.model.ParagraphStyleType
import com.example.model.TextSpan
import com.example.ui.theme.ArialFontFamily
import com.example.ui.theme.CalibriFontFamily
import com.example.ui.theme.DancingScriptFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.MerriweatherFontFamily
import com.example.ui.theme.MontserratFontFamily
import com.example.ui.theme.OpenSansFontFamily
import com.example.ui.theme.OswaldFontFamily
import com.example.ui.theme.PacificoFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.RobotoFontFamily
import com.example.ui.theme.TimesNewRomanFontFamily
import kotlin.math.max
import kotlin.math.min

object RichTextEngine {

    fun toComposeFontFamily(family: DocFontFamily): FontFamily = when (family) {
        DocFontFamily.TIMES_NEW_ROMAN -> TimesNewRomanFontFamily
        DocFontFamily.CALIBRI -> CalibriFontFamily
        DocFontFamily.ARIAL -> ArialFontFamily
        DocFontFamily.SANS -> PlusJakartaSansFontFamily
        DocFontFamily.ROBOTO -> RobotoFontFamily
        DocFontFamily.OPEN_SANS -> OpenSansFontFamily
        DocFontFamily.MONTSERRAT -> MontserratFontFamily
        DocFontFamily.SERIF -> MerriweatherFontFamily
        DocFontFamily.LORA -> LoraFontFamily
        DocFontFamily.DISPLAY -> PlayfairDisplayFontFamily
        DocFontFamily.OSWALD -> OswaldFontFamily
        DocFontFamily.PACIFICO -> PacificoFontFamily
        DocFontFamily.DANCING_SCRIPT -> DancingScriptFontFamily
        DocFontFamily.MONO -> JetBrainsMonoFontFamily
    }

    fun parseHexColor(hex: String): Color? {
        if (hex.isBlank()) return null
        return try {
            val clean = hex.removePrefix("#")
            val parsed = clean.toLong(16)
            when (clean.length) {
                6 -> Color(0xFF000000L or parsed)
                8 -> Color(parsed)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun buildAnnotatedString(
        block: DocumentBlock,
        defaultTextColor: Color,
        searchQuery: String = "",
        matchCase: Boolean = false
    ): AnnotatedString {
        val text = block.text
        return buildAnnotatedString {
            append(text)
            val baseSize = block.style.defaultFontSize
            val baseWeight = when (block.style) {
                ParagraphStyleType.TITLE,
                ParagraphStyleType.HEADING_1,
                ParagraphStyleType.HEADING_2,
                ParagraphStyleType.HEADING_3 -> FontWeight.Bold
                ParagraphStyleType.HEADING_4 -> FontWeight.SemiBold
                else -> FontWeight.Normal
            }
            val baseFamily = when (block.style) {
                ParagraphStyleType.TITLE -> DocFontFamily.DISPLAY
                ParagraphStyleType.CODE -> DocFontFamily.MONO
                else -> DocFontFamily.SANS
            }
            val baseStyle = SpanStyle(
                color = defaultTextColor,
                fontSize = baseSize.sp,
                fontWeight = baseWeight,
                fontStyle = if (block.style == ParagraphStyleType.QUOTE) FontStyle.Italic else FontStyle.Normal,
                fontFamily = toComposeFontFamily(baseFamily)
            )
            addStyle(baseStyle, 0, text.length)

            for (span in block.spans) {
                val s = span.start.coerceIn(0, text.length)
                val e = span.end.coerceIn(0, text.length)
                if (s >= e) continue

                val decorations = buildList {
                    if (span.underline || span.linkUrl.isNotEmpty()) add(TextDecoration.Underline)
                    if (span.strikethrough) add(TextDecoration.LineThrough)
                }
                val combinedDecoration = when {
                    decorations.isEmpty() -> null
                    decorations.size == 1 -> decorations.first()
                    else -> TextDecoration.combine(decorations)
                }

                val shift = when {
                    span.superscript -> BaselineShift.Superscript
                    span.subscript -> BaselineShift.Subscript
                    else -> null
                }
                val effectiveSize = if (span.superscript || span.subscript) {
                    max(9, (span.fontSizeSp * 0.72f).toInt())
                } else {
                    span.fontSizeSp
                }

                val resolvedColor = parseHexColor(span.colorHex)
                    ?: if (span.linkUrl.isNotEmpty()) Color(0xFF1B56DB) else null
                val resolvedHighlight = parseHexColor(span.highlightHex)

                addStyle(
                    SpanStyle(
                        fontWeight = if (span.bold) FontWeight.Bold else null,
                        fontStyle = if (span.italic) FontStyle.Italic else null,
                        textDecoration = combinedDecoration,
                        fontFamily = toComposeFontFamily(span.fontFamily),
                        fontSize = effectiveSize.sp,
                        color = resolvedColor ?: Color.Unspecified,
                        background = resolvedHighlight ?: Color.Unspecified,
                        baselineShift = shift
                    ),
                    start = s,
                    end = e
                )
            }

            if (searchQuery.isNotEmpty() && text.isNotEmpty()) {
                var index = 0
                while (index < text.length) {
                    val found = text.indexOf(searchQuery, startIndex = index, ignoreCase = !matchCase)
                    if (found < 0) break
                    addStyle(
                        SpanStyle(
                            background = Color(0xFFFDE047),
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.SemiBold
                        ),
                        start = found,
                        end = found + searchQuery.length
                    )
                    index = found + max(1, searchQuery.length)
                }
            }
        }
    }

    /**
     * Adjusts existing TextSpans when the user edits text from oldText -> newText,
     * and applies activeFormat to any newly inserted characters.
     */
    fun updateSpansForTextEdit(
        oldText: String,
        newText: String,
        oldSpans: List<TextSpan>,
        activeFormat: ActiveTextFormat
    ): List<TextSpan> {
        if (oldText == newText) return oldSpans
        if (newText.isEmpty()) return emptyList()

        // Find common prefix and suffix to locate exact edit range
        var prefixLen = 0
        val minLen = min(oldText.length, newText.length)
        while (prefixLen < minLen && oldText[prefixLen] == newText[prefixLen]) {
            prefixLen++
        }

        var oldSuffixIdx = oldText.length
        var newSuffixIdx = newText.length
        while (oldSuffixIdx > prefixLen && newSuffixIdx > prefixLen &&
            oldText[oldSuffixIdx - 1] == newText[newSuffixIdx - 1]
        ) {
            oldSuffixIdx--
            newSuffixIdx--
        }

        val editStart = prefixLen
        val removedLen = oldSuffixIdx - prefixLen
        val insertedLen = newSuffixIdx - prefixLen
        val delta = insertedLen - removedLen

        val updated = mutableListOf<TextSpan>()
        for (span in oldSpans) {
            val s = span.start
            val e = span.end
            if (e <= s) continue

            when {
                // Entirely before edit
                e <= editStart -> updated.add(span)
                // Entirely after old edit end
                s >= oldSuffixIdx -> {
                    val ns = (s + delta).coerceIn(0, newText.length)
                    val ne = (e + delta).coerceIn(0, newText.length)
                    if (ne > ns) updated.add(span.copy(start = ns, end = ne))
                }
                // Overlaps edit
                else -> {
                    val leftEnd = min(s, editStart)
                    if (s < editStart) {
                        val ns = s
                        val ne = min(e, editStart)
                        if (ne > ns) updated.add(span.copy(start = ns, end = ne))
                    }
                    if (e > oldSuffixIdx) {
                        val ns = (editStart + insertedLen).coerceIn(0, newText.length)
                        val ne = (e + delta).coerceIn(0, newText.length)
                        if (ne > ns) updated.add(span.copy(start = ns, end = ne))
                    } else if (leftEnd < 0) {
                        // unreachable guard
                    }
                }
            }
        }

        if (insertedLen > 0 && !activeFormat.isDefault()) {
            updated.add(activeFormat.toSpan(editStart, editStart + insertedLen))
        }

        return normalizeSpans(updated, newText.length)
    }

    /**
     * Applies or toggles formatting on [selStart, selEnd).
     */
    fun applyFormatToRange(
        textLength: Int,
        existingSpans: List<TextSpan>,
        selStart: Int,
        selEnd: Int,
        transform: (TextSpan) -> TextSpan
    ): List<TextSpan> {
        val start = min(selStart, selEnd).coerceIn(0, textLength)
        val end = max(selStart, selEnd).coerceIn(0, textLength)
        if (start >= end) return existingSpans

        // Split spans at boundaries [start, end]
        val boundaries = sortedSetOf(0, start, end, textLength)
        for (sp in existingSpans) {
            boundaries.add(sp.start.coerceIn(0, textLength))
            boundaries.add(sp.end.coerceIn(0, textLength))
        }

        val points = boundaries.toList()
        val result = mutableListOf<TextSpan>()

        for (i in 0 until points.size - 1) {
            val segStart = points[i]
            val segEnd = points[i + 1]
            if (segStart >= segEnd) continue

            // Merge all spans covering this atomic segment
            var base = TextSpan(start = segStart, end = segEnd)
            for (sp in existingSpans) {
                if (sp.start <= segStart && sp.end >= segEnd) {
                    base = mergeSpanAttributes(base, sp)
                }
            }

            val updated = if (segStart >= start && segEnd <= end) {
                transform(base)
            } else {
                base
            }

            if (!updated.isDefault()) {
                result.add(updated.copy(start = segStart, end = segEnd))
            }
        }

        return normalizeSpans(result, textLength)
    }

    fun formatAtCursor(block: DocumentBlock, cursorIndex: Int): ActiveTextFormat {
        val idx = cursorIndex.coerceIn(0, block.text.length)
        val targetPos = if (idx > 0) idx - 1 else 0
        var resolved = TextSpan(
            start = 0,
            end = 0,
            fontSizeSp = block.style.defaultFontSize,
            fontFamily = when (block.style) {
                ParagraphStyleType.TITLE -> DocFontFamily.DISPLAY
                ParagraphStyleType.CODE -> DocFontFamily.MONO
                else -> DocFontFamily.SANS
            }
        )
        for (sp in block.spans) {
            if (targetPos in sp.start until sp.end) {
                resolved = mergeSpanAttributes(resolved, sp)
            }
        }
        return resolved.toFormat()
    }

    fun splitParagraphAt(
        block: DocumentBlock,
        cursorPos: Int
    ): Pair<DocumentBlock, DocumentBlock> {
        val pos = cursorPos.coerceIn(0, block.text.length)
        val leftText = block.text.substring(0, pos)
        val rightText = block.text.substring(pos)

        val leftSpans = block.spans.mapNotNull { sp ->
            val s = sp.start.coerceIn(0, pos)
            val e = sp.end.coerceIn(0, pos)
            if (e > s) sp.copy(start = s, end = e) else null
        }

        val rightSpans = block.spans.mapNotNull { sp ->
            val s = (sp.start - pos).coerceIn(0, rightText.length)
            val e = (sp.end - pos).coerceIn(0, rightText.length)
            if (e > s) sp.copy(start = s, end = e) else null
        }

        val leftBlock = block.copy(text = leftText, spans = leftSpans)
        val nextStyle = if (block.style in listOf(
                ParagraphStyleType.HEADING_1,
                ParagraphStyleType.HEADING_2,
                ParagraphStyleType.HEADING_3,
                ParagraphStyleType.HEADING_4,
                ParagraphStyleType.TITLE,
                ParagraphStyleType.SUBTITLE
            )
        ) ParagraphStyleType.NORMAL else block.style

        val rightBlock = DocumentBlock(
            style = nextStyle,
            alignment = block.alignment,
            lineSpacing = block.lineSpacing,
            indentLevel = block.indentLevel,
            listType = block.listType,
            checked = false,
            text = rightText,
            spans = rightSpans
        )
        return leftBlock to rightBlock
    }

    fun mergeParagraphs(prev: DocumentBlock, current: DocumentBlock): DocumentBlock {
        val offset = prev.text.length
        val shiftedSpans = current.spans.map {
            it.copy(start = it.start + offset, end = it.end + offset)
        }
        val combinedText = prev.text + current.text
        return prev.copy(
            text = combinedText,
            spans = normalizeSpans(prev.spans + shiftedSpans, combinedText.length)
        )
    }

    private fun mergeSpanAttributes(base: TextSpan, overlay: TextSpan): TextSpan {
        return base.copy(
            bold = base.bold || overlay.bold,
            italic = base.italic || overlay.italic,
            underline = base.underline || overlay.underline,
            strikethrough = base.strikethrough || overlay.strikethrough,
            superscript = overlay.superscript || (base.superscript && !overlay.subscript),
            subscript = overlay.subscript || (base.subscript && !overlay.superscript),
            fontFamily = if (overlay.fontFamily != DocFontFamily.SANS) overlay.fontFamily else base.fontFamily,
            fontSizeSp = if (overlay.fontSizeSp != 15) overlay.fontSizeSp else base.fontSizeSp,
            colorHex = overlay.colorHex.ifEmpty { base.colorHex },
            highlightHex = overlay.highlightHex.ifEmpty { base.highlightHex },
            linkUrl = overlay.linkUrl.ifEmpty { base.linkUrl }
        )
    }

    fun normalizeSpans(spans: List<TextSpan>, textLength: Int): List<TextSpan> {
        if (textLength <= 0) return emptyList()
        val cleaned = spans
            .mapNotNull {
                val s = it.start.coerceIn(0, textLength)
                val e = it.end.coerceIn(0, textLength)
                if (e > s && !it.isDefault()) it.copy(start = s, end = e) else null
            }
            .sortedWith(compareBy({ it.start }, { it.end }))

        if (cleaned.isEmpty()) return emptyList()
        val merged = mutableListOf<TextSpan>()
        var current = cleaned.first()
        for (i in 1 until cleaned.size) {
            val next = cleaned[i]
            val sameAttrs = current.copy(start = 0, end = 0) == next.copy(start = 0, end = 0)
            if (sameAttrs && next.start <= current.end) {
                current = current.copy(end = max(current.end, next.end))
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    fun calculateStats(blocks: List<DocumentBlock>): DocumentStats {
        var words = 0
        var charsWithSpaces = 0
        var charsWithoutSpaces = 0
        var paragraphs = 0
        var tables = 0
        var images = 0
        var explicitPageBreaks = 0

        for (block in blocks) {
            when (block.type) {
                BlockType.PARAGRAPH -> {
                    if (block.text.isNotBlank()) paragraphs++
                    charsWithSpaces += block.text.length
                    charsWithoutSpaces += block.text.count { !it.isWhitespace() }
                    val blockWords = block.text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                    words += blockWords
                }
                BlockType.TABLE -> {
                    tables++
                    for (row in block.tableRows) {
                        for (cell in row) {
                            charsWithSpaces += cell.length
                            charsWithoutSpaces += cell.count { !it.isWhitespace() }
                            words += cell.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                        }
                    }
                }
                BlockType.IMAGE -> images++
                BlockType.PAGE_BREAK -> explicitPageBreaks++
                BlockType.DIVIDER -> Unit
            }
        }

        val pagesByWord = max(1, (words + 349) / 350)
        val pages = max(pagesByWord, explicitPageBreaks + 1)
        val readingMin = max(1, (words + 199) / 200)
        return DocumentStats(
            words = words,
            charsWithSpaces = charsWithSpaces,
            charsWithoutSpaces = charsWithoutSpaces,
            paragraphs = paragraphs,
            tables = tables,
            images = images,
            estimatedPages = pages,
            readingMinutes = readingMin
        )
    }

    fun buildPreview(blocks: List<DocumentBlock>): String {
        val sb = StringBuilder()
        for (block in blocks) {
            if (block.type == BlockType.PARAGRAPH && block.text.isNotBlank()) {
                if (sb.isNotEmpty()) sb.append(" • ")
                sb.append(block.text.trim())
                if (sb.length >= 420) break
            } else if (block.type == BlockType.TABLE && block.tableRows.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append(" • ")
                sb.append("[Bảng ${block.tableRows.size}×${block.tableRows.firstOrNull()?.size ?: 0}]")
            }
        }
        return sb.toString().take(480)
    }
}
