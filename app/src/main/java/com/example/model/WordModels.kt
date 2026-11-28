package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.UUID

enum class BlockType {
    PARAGRAPH, TABLE, IMAGE, DIVIDER, PAGE_BREAK;
    companion object {
        fun safeValueOf(raw: String?): BlockType =
            entries.firstOrNull { it.name == raw } ?: PARAGRAPH
    }
}

enum class ParagraphStyleType(val label: String, val defaultFontSize: Int) {
    NORMAL("Văn bản thường", 15),
    TITLE("Tiêu đề lớn", 28),
    SUBTITLE("Phụ đề", 18),
    HEADING_1("Tiêu đề 1", 22),
    HEADING_2("Tiêu đề 2", 19),
    HEADING_3("Tiêu đề 3", 17),
    HEADING_4("Tiêu đề 4", 15),
    QUOTE("Trích dẫn", 15),
    CODE("Mã nguồn", 13);

    companion object {
        fun safeValueOf(raw: String?): ParagraphStyleType =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class TextAlignType(val label: String) {
    LEFT("Căn trái"),
    CENTER("Căn giữa"),
    RIGHT("Căn phải"),
    JUSTIFY("Căn đều");

    companion object {
        fun safeValueOf(raw: String?): TextAlignType =
            entries.firstOrNull { it.name == raw } ?: LEFT
    }
}

enum class ListType {
    NONE, BULLET, NUMBERED, CHECKLIST;
    companion object {
        fun safeValueOf(raw: String?): ListType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class DocFontFamily(val displayName: String) {
    TIMES_NEW_ROMAN("Times New Roman"),
    CALIBRI("Calibri"),
    ARIAL("Arial"),
    SANS("Plus Jakarta Sans"),
    ROBOTO("Roboto"),
    OPEN_SANS("Open Sans"),
    MONTSERRAT("Montserrat"),
    SERIF("Merriweather Serif"),
    LORA("Lora Serif"),
    DISPLAY("Playfair Display"),
    OSWALD("Oswald"),
    PACIFICO("Pacifico"),
    DANCING_SCRIPT("Dancing Script"),
    MONO("JetBrains Mono");

    companion object {
        fun safeValueOf(raw: String?): DocFontFamily =
            entries.firstOrNull { it.name == raw } ?: SANS
    }
}

enum class PageSize(val label: String) {
    A4("A4 (210 × 297 mm)"),
    LETTER("Letter (216 × 279 mm)");
    companion object {
        fun safeValueOf(raw: String?): PageSize =
            entries.firstOrNull { it.name == raw } ?: A4
    }
}

enum class PageMargins(val label: String, val horizontalDp: Int, val verticalDp: Int) {
    NORMAL("Thường (2.5 cm)", 28, 28),
    NARROW("Hẹp (1.2 cm)", 14, 16),
    WIDE("Rộng (3.8 cm)", 42, 34);
    companion object {
        fun safeValueOf(raw: String?): PageMargins =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class PageOrientation(val label: String) {
    PORTRAIT("Khổ dọc"),
    LANDSCAPE("Khổ ngang");
    companion object {
        fun safeValueOf(raw: String?): PageOrientation =
            entries.firstOrNull { it.name == raw } ?: PORTRAIT
    }
}

enum class PageColor(val label: String) {
    WHITE("Trắng chuẩn"),
    CREAM("Kem dịu mắt"),
    SLATE("Xám nhạt"),
    DARK("Nền tối");
    companion object {
        fun safeValueOf(raw: String?): PageColor =
            entries.firstOrNull { it.name == raw } ?: WHITE
    }
}

@Keep
data class TextSpan(
    val start: Int = 0,
    val end: Int = 0,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val fontFamily: DocFontFamily = DocFontFamily.SANS,
    val fontSizeSp: Int = 15,
    val colorHex: String = "",
    val highlightHex: String = "",
    val linkUrl: String = ""
) {
    fun isDefault(): Boolean =
        !bold && !italic && !underline && !strikethrough && !superscript && !subscript &&
            fontFamily == DocFontFamily.SANS && fontSizeSp == 15 &&
            colorHex.isEmpty() && highlightHex.isEmpty() && linkUrl.isEmpty()

    fun toFormat(): ActiveTextFormat = ActiveTextFormat(
        bold = bold,
        italic = italic,
        underline = underline,
        strikethrough = strikethrough,
        superscript = superscript,
        subscript = subscript,
        fontFamily = fontFamily,
        fontSizeSp = fontSizeSp,
        colorHex = colorHex,
        highlightHex = highlightHex,
        linkUrl = linkUrl
    )

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "start" to start,
        "end" to end,
        "bold" to bold,
        "italic" to italic,
        "underline" to underline,
        "strikethrough" to strikethrough,
        "superscript" to superscript,
        "subscript" to subscript,
        "fontFamily" to fontFamily.name,
        "fontSizeSp" to fontSizeSp,
        "colorHex" to colorHex.take(16),
        "highlightHex" to highlightHex.take(16),
        "linkUrl" to linkUrl.take(500)
    )

    companion object {
        fun fromMap(map: Map<*, *>): TextSpan = TextSpan(
            start = (map["start"] as? Number)?.toInt() ?: 0,
            end = (map["end"] as? Number)?.toInt() ?: 0,
            bold = map["bold"] as? Boolean ?: false,
            italic = map["italic"] as? Boolean ?: false,
            underline = map["underline"] as? Boolean ?: false,
            strikethrough = map["strikethrough"] as? Boolean ?: false,
            superscript = map["superscript"] as? Boolean ?: false,
            subscript = map["subscript"] as? Boolean ?: false,
            fontFamily = DocFontFamily.safeValueOf(map["fontFamily"] as? String),
            fontSizeSp = ((map["fontSizeSp"] as? Number)?.toInt() ?: 15).coerceIn(8, 72),
            colorHex = map["colorHex"] as? String ?: "",
            highlightHex = map["highlightHex"] as? String ?: "",
            linkUrl = map["linkUrl"] as? String ?: ""
        )
    }
}

data class ActiveTextFormat(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val fontFamily: DocFontFamily = DocFontFamily.SANS,
    val fontSizeSp: Int = 15,
    val colorHex: String = "",
    val highlightHex: String = "",
    val linkUrl: String = ""
) {
    fun toSpan(start: Int, end: Int): TextSpan = TextSpan(
        start = start,
        end = end,
        bold = bold,
        italic = italic,
        underline = underline,
        strikethrough = strikethrough,
        superscript = superscript,
        subscript = subscript,
        fontFamily = fontFamily,
        fontSizeSp = fontSizeSp,
        colorHex = colorHex,
        highlightHex = highlightHex,
        linkUrl = linkUrl
    )

    fun isDefault(): Boolean =
        !bold && !italic && !underline && !strikethrough && !superscript && !subscript &&
            fontFamily == DocFontFamily.SANS && fontSizeSp == 15 &&
            colorHex.isEmpty() && highlightHex.isEmpty() && linkUrl.isEmpty()
}

@Keep
data class DocumentBlock(
    val blockId: String = UUID.randomUUID().toString().take(12),
    val type: BlockType = BlockType.PARAGRAPH,
    val style: ParagraphStyleType = ParagraphStyleType.NORMAL,
    val alignment: TextAlignType = TextAlignType.LEFT,
    val lineSpacing: Float = 1.15f,
    val indentLevel: Int = 0,
    val listType: ListType = ListType.NONE,
    val checked: Boolean = false,
    val text: String = "",
    val spans: List<TextSpan> = emptyList(),
    // Table fields (stored in Firestore as list of { "cells": [...] } maps to avoid nested arrays)
    val tableRows: List<List<String>> = emptyList(),
    val tableHeaderRow: Boolean = true,
    // Image fields
    val imageDataBase64: String = "",
    val imageCaption: String = "",
    val imageWidthFraction: Float = 0.85f
) {
    fun toFirestoreMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any>(
            "blockId" to blockId,
            "type" to type.name
        )
        when (type) {
            BlockType.PARAGRAPH -> {
                base["style"] = style.name
                base["alignment"] = alignment.name
                base["lineSpacing"] = lineSpacing.toDouble()
                base["indentLevel"] = indentLevel.coerceIn(0, 6)
                base["listType"] = listType.name
                base["checked"] = checked
                base["text"] = text
                base["spans"] = spans.take(200).map { it.toFirestoreMap() }
            }
            BlockType.TABLE -> {
                base["tableHeaderRow"] = tableHeaderRow
                base["tableRows"] = tableRows.take(30).map { row ->
                    mapOf("cells" to row.take(12))
                }
            }
            BlockType.IMAGE -> {
                base["alignment"] = alignment.name
                base["imageDataBase64"] = imageDataBase64
                base["imageCaption"] = imageCaption.take(200)
                base["imageWidthFraction"] = imageWidthFraction.coerceIn(0.25f, 1.0f).toDouble()
            }
            BlockType.DIVIDER, BlockType.PAGE_BREAK -> {
                // No extra fields needed
            }
        }
        return base
    }

    companion object {
        fun fromMap(map: Map<*, *>): DocumentBlock {
            val type = BlockType.safeValueOf(map["type"] as? String)
            val blockId = (map["blockId"] as? String)?.takeIf { it.isNotBlank() }
                ?: UUID.randomUUID().toString().take(12)

            val rawSpans = (map["spans"] as? List<*>)
                ?.mapNotNull { item -> (item as? Map<*, *>)?.let { TextSpan.fromMap(it) } }
                ?: emptyList()

            val rawRows = (map["tableRows"] as? List<*>)
                ?.mapNotNull { rowObj ->
                    val rowMap = rowObj as? Map<*, *>
                    val cells = (rowMap?.get("cells") as? List<*>)?.map { it?.toString() ?: "" }
                    cells
                }
                ?: emptyList()

            return DocumentBlock(
                blockId = blockId,
                type = type,
                style = ParagraphStyleType.safeValueOf(map["style"] as? String),
                alignment = TextAlignType.safeValueOf(map["alignment"] as? String),
                lineSpacing = ((map["lineSpacing"] as? Number)?.toFloat() ?: 1.15f).coerceIn(1.0f, 3.0f),
                indentLevel = ((map["indentLevel"] as? Number)?.toInt() ?: 0).coerceIn(0, 6),
                listType = ListType.safeValueOf(map["listType"] as? String),
                checked = map["checked"] as? Boolean ?: false,
                text = map["text"] as? String ?: "",
                spans = rawSpans,
                tableRows = rawRows,
                tableHeaderRow = map["tableHeaderRow"] as? Boolean ?: true,
                imageDataBase64 = map["imageDataBase64"] as? String ?: "",
                imageCaption = map["imageCaption"] as? String ?: "",
                imageWidthFraction = ((map["imageWidthFraction"] as? Number)?.toFloat() ?: 0.85f)
                    .coerceIn(0.25f, 1.0f)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Tài liệu mới",
    val folder: String = "Chung",
    val starred: Boolean = false,
    val trashed: Boolean = false,
    val blocks: List<DocumentBlock> = listOf(DocumentBlock()),
    val plainTextPreview: String = "",
    val wordCount: Int = 0,
    val pageSize: PageSize = PageSize.A4,
    val margins: PageMargins = PageMargins.NORMAL,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val pageColor: PageColor = PageColor.WHITE,
    val headerText: String = "",
    val footerText: String = "",
    val showPageNumbers: Boolean = true,
    val showRuler: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): CloudDocument? {
            if (!doc.exists()) return null
            val rawBlocks = (doc.get("blocks") as? List<*>)
                ?.mapNotNull { item -> (item as? Map<*, *>)?.let { DocumentBlock.fromMap(it) } }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(DocumentBlock())

            return CloudDocument(
                id = doc.id,
                userId = doc.getString("userId") ?: "",
                title = doc.getString("title") ?: "Tài liệu mới",
                folder = doc.getString("folder") ?: "Chung",
                starred = doc.getBoolean("starred") ?: false,
                trashed = doc.getBoolean("trashed") ?: false,
                blocks = rawBlocks,
                plainTextPreview = doc.getString("plainTextPreview") ?: "",
                wordCount = (doc.getLong("wordCount") ?: 0L).toInt(),
                pageSize = PageSize.safeValueOf(doc.getString("pageSize")),
                margins = PageMargins.safeValueOf(doc.getString("margins")),
                orientation = PageOrientation.safeValueOf(doc.getString("orientation")),
                pageColor = PageColor.safeValueOf(doc.getString("pageColor")),
                headerText = doc.getString("headerText") ?: "",
                footerText = doc.getString("footerText") ?: "",
                showPageNumbers = doc.getBoolean("showPageNumbers") ?: true,
                showRuler = doc.getBoolean("showRuler") ?: true,
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DocumentComment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val content: String = "",
    val resolved: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): DocumentComment? {
            if (!doc.exists()) return null
            return DocumentComment(
                id = doc.id,
                userId = doc.getString("userId") ?: "",
                authorName = doc.getString("authorName") ?: "Người dùng",
                content = doc.getString("content") ?: "",
                resolved = doc.getBoolean("resolved") ?: false,
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DocumentRevision(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val wordCount: Int = 0,
    val blocks: List<DocumentBlock> = emptyList(),
    val createdAt: Timestamp? = null
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): DocumentRevision? {
            if (!doc.exists()) return null
            val rawBlocks = (doc.get("blocks") as? List<*>)
                ?.mapNotNull { item -> (item as? Map<*, *>)?.let { DocumentBlock.fromMap(it) } }
                ?: emptyList()
            return DocumentRevision(
                id = doc.id,
                userId = doc.getString("userId") ?: "",
                label = doc.getString("label") ?: "Bản lưu",
                wordCount = (doc.getLong("wordCount") ?: 0L).toInt(),
                blocks = rawBlocks,
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}

data class DocumentStats(
    val words: Int,
    val charsWithSpaces: Int,
    val charsWithoutSpaces: Int,
    val paragraphs: Int,
    val tables: Int,
    val images: Int,
    val estimatedPages: Int,
    val readingMinutes: Int
)
