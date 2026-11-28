package com.example.data.cache

import com.example.model.BlockType
import com.example.model.DocFontFamily
import com.example.model.DocumentBlock
import com.example.model.ListType
import com.example.model.ParagraphStyleType
import com.example.model.TextAlignType
import com.example.model.TextSpan
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object DocumentBlockCodec {

    fun encodeBlocks(blocks: List<DocumentBlock>): String {
        val arr = JSONArray()
        blocks.forEach { arr.put(blockToJson(it)) }
        return arr.toString()
    }

    fun decodeBlocks(rawJson: String): List<DocumentBlock> {
        if (rawJson.isBlank()) return listOf(DocumentBlock())
        return try {
            val arr = JSONArray(rawJson)
            val result = mutableListOf<DocumentBlock>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                result.add(jsonToBlock(obj))
            }
            result.ifEmpty { listOf(DocumentBlock()) }
        } catch (_: Exception) {
            listOf(DocumentBlock())
        }
    }

    fun blockToJson(block: DocumentBlock): JSONObject {
        val obj = JSONObject()
        obj.put("blockId", block.blockId)
        obj.put("type", block.type.name)
        obj.put("style", block.style.name)
        obj.put("alignment", block.alignment.name)
        obj.put("lineSpacing", block.lineSpacing.toDouble())
        obj.put("indentLevel", block.indentLevel)
        obj.put("listType", block.listType.name)
        obj.put("checked", block.checked)
        obj.put("text", block.text)

        val spansArr = JSONArray()
        block.spans.forEach { sp ->
            val spObj = JSONObject()
            spObj.put("start", sp.start)
            spObj.put("end", sp.end)
            spObj.put("bold", sp.bold)
            spObj.put("italic", sp.italic)
            spObj.put("underline", sp.underline)
            spObj.put("strikethrough", sp.strikethrough)
            spObj.put("superscript", sp.superscript)
            spObj.put("subscript", sp.subscript)
            spObj.put("fontFamily", sp.fontFamily.name)
            spObj.put("fontSizeSp", sp.fontSizeSp)
            spObj.put("colorHex", sp.colorHex)
            spObj.put("highlightHex", sp.highlightHex)
            spObj.put("linkUrl", sp.linkUrl)
            spansArr.put(spObj)
        }
        obj.put("spans", spansArr)

        val rowsArr = JSONArray()
        block.tableRows.forEach { row ->
            val cellsArr = JSONArray()
            row.forEach { cellsArr.put(it) }
            rowsArr.put(cellsArr)
        }
        obj.put("tableRows", rowsArr)
        obj.put("tableHeaderRow", block.tableHeaderRow)
        obj.put("imageDataBase64", block.imageDataBase64)
        obj.put("imageCaption", block.imageCaption)
        obj.put("imageWidthFraction", block.imageWidthFraction.toDouble())
        return obj
    }

    fun jsonToBlock(obj: JSONObject): DocumentBlock {
        val spansArr = obj.optJSONArray("spans")
        val spans = mutableListOf<TextSpan>()
        if (spansArr != null) {
            for (i in 0 until spansArr.length()) {
                val spObj = spansArr.optJSONObject(i) ?: continue
                spans.add(
                    TextSpan(
                        start = spObj.optInt("start", 0),
                        end = spObj.optInt("end", 0),
                        bold = spObj.optBoolean("bold", false),
                        italic = spObj.optBoolean("italic", false),
                        underline = spObj.optBoolean("underline", false),
                        strikethrough = spObj.optBoolean("strikethrough", false),
                        superscript = spObj.optBoolean("superscript", false),
                        subscript = spObj.optBoolean("subscript", false),
                        fontFamily = DocFontFamily.safeValueOf(spObj.optString("fontFamily")),
                        fontSizeSp = spObj.optInt("fontSizeSp", 15).coerceIn(8, 72),
                        colorHex = spObj.optString("colorHex", ""),
                        highlightHex = spObj.optString("highlightHex", ""),
                        linkUrl = spObj.optString("linkUrl", "")
                    )
                )
            }
        }

        val rowsArr = obj.optJSONArray("tableRows")
        val tableRows = mutableListOf<List<String>>()
        if (rowsArr != null) {
            for (r in 0 until rowsArr.length()) {
                val cellsArr = rowsArr.optJSONArray(r) ?: continue
                val row = mutableListOf<String>()
                for (c in 0 until cellsArr.length()) {
                    row.add(cellsArr.optString(c, ""))
                }
                tableRows.add(row)
            }
        }

        return DocumentBlock(
            blockId = obj.optString("blockId").ifBlank { UUID.randomUUID().toString().take(12) },
            type = BlockType.safeValueOf(obj.optString("type")),
            style = ParagraphStyleType.safeValueOf(obj.optString("style")),
            alignment = TextAlignType.safeValueOf(obj.optString("alignment")),
            lineSpacing = obj.optDouble("lineSpacing", 1.15).toFloat().coerceIn(1.0f, 3.0f),
            indentLevel = obj.optInt("indentLevel", 0).coerceIn(0, 6),
            listType = ListType.safeValueOf(obj.optString("listType")),
            checked = obj.optBoolean("checked", false),
            text = obj.optString("text", ""),
            spans = spans,
            tableRows = tableRows,
            tableHeaderRow = obj.optBoolean("tableHeaderRow", true),
            imageDataBase64 = obj.optString("imageDataBase64", ""),
            imageCaption = obj.optString("imageCaption", ""),
            imageWidthFraction = obj.optDouble("imageWidthFraction", 0.85).toFloat().coerceIn(0.25f, 1.0f)
        )
    }
}
