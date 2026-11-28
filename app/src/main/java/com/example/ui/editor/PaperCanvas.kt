package com.example.ui.editor

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.editor.RichTextEngine
import com.example.model.BlockType
import com.example.model.CloudDocument
import com.example.model.DocumentBlock
import com.example.model.ListType
import com.example.model.PageColor
import com.example.model.PageOrientation
import com.example.model.PageSize
import com.example.model.ParagraphStyleType
import com.example.model.TextAlignType
import com.example.ui.theme.PaperCreamColor
import com.example.ui.theme.PaperDarkColor
import com.example.ui.theme.PaperSlateColor
import com.example.ui.theme.PaperWhiteColor

@Composable
fun PaperCanvas(
    doc: CloudDocument,
    blocks: List<DocumentBlock>,
    focusedBlockId: String?,
    selectionStart: Int = 0,
    selectionEnd: Int = 0,
    selectionVersion: Int = 0,
    zoomScale: Float,
    readingMode: Boolean,
    findQuery: String,
    matchCase: Boolean,
    viewModel: EditorViewModel,
    onEditImage: (DocumentBlock) -> Unit,
    modifier: Modifier = Modifier
) {
    val paperBg = when (doc.pageColor) {
        PageColor.WHITE -> PaperWhiteColor
        PageColor.CREAM -> PaperCreamColor
        PageColor.SLATE -> PaperSlateColor
        PageColor.DARK -> PaperDarkColor
    }
    val paperFg = if (doc.pageColor == PageColor.DARK) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val subtleColor = if (doc.pageColor == PageColor.DARK) Color(0xFF94A3B8) else Color(0xFF64748B)

    val aspectRatio = if (doc.pageSize == PageSize.LETTER) 1.294f else 1.414f
    val hPadding = (doc.margins.horizontalDp * zoomScale).dp
    val vPadding = (doc.margins.verticalDp * zoomScale).dp

    BoxWithConstraints(modifier = modifier) {
        val availableWidth = (maxWidth - 24.dp).coerceAtLeast(260.dp)
        val sheetWidth = if (doc.orientation == PageOrientation.LANDSCAPE) {
            maxOf(availableWidth, (760f * zoomScale).dp).coerceAtMost((1020f * zoomScale).dp)
        } else {
            availableWidth.coerceAtMost((670f * zoomScale).dp)
        }
        val minSheetHeight = if (doc.orientation == PageOrientation.LANDSCAPE) {
            sheetWidth / aspectRatio
        } else {
            sheetWidth * aspectRatio
        }
        val needsHScroll = sheetWidth > availableWidth
        val vScrollState = rememberScrollState()
        val hScrollState = rememberScrollState()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(vScrollState)
                .let { if (needsHScroll) it.horizontalScroll(hScrollState) else it }
                .padding(horizontal = 12.dp, vertical = 16.dp),
            contentAlignment = if (needsHScroll) Alignment.TopStart else Alignment.TopCenter
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(sheetWidth)
            ) {
                if (doc.showRuler && !readingMode) {
                    WordRuler(
                        marginDp = doc.margins.horizontalDp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    )
                }

                Surface(
                    color = paperBg,
                    shape = RoundedCornerShape(4.dp),
                    shadowElevation = 5.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minSheetHeight)
                        .testTag("paper_sheet_canvas")
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPadding, vertical = vPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header
                    if (doc.headerText.isNotBlank()) {
                        Text(
                            text = doc.headerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = subtleColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                        )
                        HorizontalDivider(color = subtleColor.copy(alpha = 0.2f))
                    }

                    // Numbering counter for numbered lists
                    var numberedCounter = 1

                    blocks.forEachIndexed { index, block ->
                        if (block.type != BlockType.PARAGRAPH || block.listType != ListType.NUMBERED) {
                            numberedCounter = 1
                        }

                        when (block.type) {
                            BlockType.PARAGRAPH -> {
                                val numLabel = if (block.listType == ListType.NUMBERED) "${numberedCounter++}." else ""
                                val blockFocused = focusedBlockId == block.blockId
                                ParagraphBlockEditor(
                                    block = block,
                                    numberPrefix = numLabel,
                                    isFocused = blockFocused,
                                    selectionStart = if (blockFocused) selectionStart else 0,
                                    selectionEnd = if (blockFocused) selectionEnd else 0,
                                    selectionVersion = if (blockFocused) selectionVersion else 0,
                                    defaultTextColor = paperFg,
                                    subtleColor = subtleColor,
                                    readingMode = readingMode,
                                    zoomScale = zoomScale,
                                    findQuery = findQuery,
                                    matchCase = matchCase,
                                    isFirstBlock = index == 0,
                                    onFocusOrSelection = { s, e ->
                                        viewModel.onBlockFocused(block.blockId, s, e)
                                    },
                                    onTextChange = { newText, s, e ->
                                        viewModel.onBlockTextChanged(block.blockId, newText, s, e)
                                    },
                                    onSplitEnter = { cursor ->
                                        viewModel.splitBlockOnEnter(block.blockId, cursor)
                                    },
                                    onMergeBackspace = {
                                        viewModel.mergeWithPreviousOnBackspace(block.blockId)
                                    },
                                    onToggleChecklist = {
                                        viewModel.toggleChecklistItem(block.blockId)
                                    }
                                )
                            }

                            BlockType.TABLE -> {
                                TableBlockEditor(
                                    block = block,
                                    textColor = paperFg,
                                    readingMode = readingMode,
                                    onCellChange = { r, c, value ->
                                        viewModel.updateTableCell(block.blockId, r, c, value)
                                    },
                                    onAddRow = { viewModel.addTableRow(block.blockId) },
                                    onAddCol = { viewModel.addTableColumn(block.blockId) },
                                    onRemoveRow = { viewModel.removeTableRow(block.blockId) },
                                    onDeleteTable = { viewModel.deleteBlock(block.blockId) }
                                )
                            }

                            BlockType.IMAGE -> {
                                ImageBlockView(
                                    block = block,
                                    subtleColor = subtleColor,
                                    readingMode = readingMode,
                                    onClick = { if (!readingMode) onEditImage(block) }
                                )
                            }

                            BlockType.DIVIDER -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !readingMode) { viewModel.deleteBlock(block.blockId) }
                                        .padding(vertical = 8.dp)
                                ) {
                                    HorizontalDivider(
                                        thickness = 1.5.dp,
                                        color = subtleColor.copy(alpha = 0.4f)
                                    )
                                }
                            }

                            BlockType.PAGE_BREAK -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !readingMode) { viewModel.deleteBlock(block.blockId) }
                                        .padding(vertical = 12.dp)
                                ) {
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    )
                                    Text(
                                        text = "  NGẮT TRANG  ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(48.dp))

                    // Footer
                    if (doc.footerText.isNotBlank() || doc.showPageNumbers) {
                        HorizontalDivider(color = subtleColor.copy(alpha = 0.2f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = doc.footerText,
                                style = MaterialTheme.typography.labelSmall,
                                color = subtleColor
                            )
                            if (doc.showPageNumbers) {
                                Text(
                                    text = "Trang 1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subtleColor
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(96.dp))
        }
    }
    }
}

@Composable
private fun WordRuler(
    marginDp: Int,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val marginColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = modifier.height(22.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val marginPx = marginDp.dp.toPx().coerceAtMost(size.width * 0.2f)
                    drawRect(marginColor, size = size.copy(width = marginPx))
                    drawRect(
                        marginColor,
                        topLeft = Offset(size.width - marginPx, 0f),
                        size = size.copy(width = marginPx)
                    )
                    val step = 12.dp.toPx()
                    var x = step
                    var idx = 1
                    while (x < size.width) {
                        val tickH = if (idx % 4 == 0) size.height * 0.55f else size.height * 0.28f
                        drawLine(
                            color = tickColor,
                            start = Offset(x, size.height),
                            end = Offset(x, size.height - tickH),
                            strokeWidth = 1.dp.toPx()
                        )
                        x += step
                        idx++
                    }
                }
        )
    }
}

@Composable
private fun ParagraphBlockEditor(
    block: DocumentBlock,
    numberPrefix: String,
    isFocused: Boolean,
    selectionStart: Int,
    selectionEnd: Int,
    selectionVersion: Int,
    defaultTextColor: Color,
    subtleColor: Color,
    readingMode: Boolean,
    zoomScale: Float,
    findQuery: String,
    matchCase: Boolean,
    isFirstBlock: Boolean,
    onFocusOrSelection: (Int, Int) -> Unit,
    onTextChange: (String, Int, Int) -> Unit,
    onSplitEnter: (Int) -> Unit,
    onMergeBackspace: () -> Unit,
    onToggleChecklist: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val annotated = remember(block.text, block.spans, block.style, defaultTextColor, findQuery, matchCase) {
        RichTextEngine.buildAnnotatedString(
            block = block,
            defaultTextColor = defaultTextColor,
            searchQuery = findQuery,
            matchCase = matchCase
        )
    }

    var fieldValue by remember(block.blockId) {
        mutableStateOf(TextFieldValue(annotatedString = annotated, selection = TextRange(block.text.length)))
    }
    var lastSelectionVersion by remember(block.blockId) { mutableIntStateOf(selectionVersion) }

    LaunchedEffect(annotated, selectionVersion) {
        val currentText = fieldValue.text
        val clampedSel = if (isFocused && selectionVersion != lastSelectionVersion) {
            lastSelectionVersion = selectionVersion
            TextRange(
                selectionStart.coerceIn(0, annotated.length),
                selectionEnd.coerceIn(0, annotated.length)
            )
        } else {
            TextRange(
                fieldValue.selection.start.coerceIn(0, annotated.length),
                fieldValue.selection.end.coerceIn(0, annotated.length)
            )
        }
        fieldValue = if (currentText == annotated.text) {
            fieldValue.copy(annotatedString = annotated, selection = clampedSel)
        } else {
            TextFieldValue(annotatedString = annotated, selection = clampedSel)
        }
    }

    LaunchedEffect(isFocused) {
        if (isFocused && !readingMode) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    val textAlign = when (block.alignment) {
        TextAlignType.LEFT -> TextAlign.Start
        TextAlignType.CENTER -> TextAlign.Center
        TextAlignType.RIGHT -> TextAlign.End
        TextAlignType.JUSTIFY -> TextAlign.Justify
    }

    val indentPadding = (block.indentLevel * 20).dp
    val quoteModifier = if (block.style == ParagraphStyleType.QUOTE) {
        Modifier
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f), RoundedCornerShape(4.dp))
            .drawBehind {
                drawLine(
                    color = Color(0xFF1B56DB),
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height),
                    strokeWidth = 3.5.dp.toPx()
                )
            }
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 8.dp)
    } else if (block.style == ParagraphStyleType.CODE) {
        Modifier
            .background(subtleColor.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
            .padding(10.dp)
    } else {
        Modifier
    }

    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentPadding)
            .then(quoteModifier)
    ) {
        when (block.listType) {
            ListType.BULLET -> {
                Text(
                    text = "•",
                    color = defaultTextColor,
                    fontSize = (block.style.defaultFontSize * zoomScale).sp,
                    modifier = Modifier.padding(end = 10.dp, top = 1.dp)
                )
            }
            ListType.NUMBERED -> {
                Text(
                    text = numberPrefix,
                    color = defaultTextColor,
                    fontWeight = FontWeight.Medium,
                    fontSize = (block.style.defaultFontSize * zoomScale).sp,
                    modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                )
            }
            ListType.CHECKLIST -> {
                Checkbox(
                    checked = block.checked,
                    onCheckedChange = { if (!readingMode) onToggleChecklist() },
                    modifier = Modifier
                        .size(24.dp)
                        .padding(end = 8.dp)
                )
            }
            ListType.NONE -> Unit
        }

        val lineHeightSp = (block.style.defaultFontSize * block.lineSpacing * zoomScale).sp
        val baseTextStyle = TextStyle(
            color = defaultTextColor,
            fontSize = (block.style.defaultFontSize * zoomScale).sp,
            lineHeight = lineHeightSp,
            textAlign = textAlign
        )

        if (readingMode) {
            Text(
                text = annotated,
                style = baseTextStyle,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(modifier = Modifier.weight(1f)) {
                if (block.text.isEmpty() && isFirstBlock) {
                    Text(
                        text = "Bắt đầu soạn thảo văn bản của bạn tại đây...",
                        style = baseTextStyle.copy(color = subtleColor.copy(alpha = 0.55f))
                    )
                }
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { incoming ->
                        val oldText = fieldValue.text
                        val newText = incoming.text
                        // Detect single newline Enter key from IME/soft keyboard
                        if (newText.length == oldText.length + 1 &&
                            incoming.selection.collapsed &&
                            incoming.selection.start > 0 &&
                            newText[incoming.selection.start - 1] == '\n'
                        ) {
                            onSplitEnter(incoming.selection.start - 1)
                            return@BasicTextField
                        }

                        fieldValue = incoming
                        if (newText != oldText) {
                            onTextChange(newText, incoming.selection.start, incoming.selection.end)
                        } else {
                            onFocusOrSelection(incoming.selection.start, incoming.selection.end)
                        }
                    },
                    textStyle = baseTextStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                onFocusOrSelection(fieldValue.selection.start, fieldValue.selection.end)
                            }
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown &&
                                keyEvent.key == Key.Backspace &&
                                fieldValue.selection.collapsed &&
                                fieldValue.selection.start == 0 &&
                                !isFirstBlock
                            ) {
                                onMergeBackspace()
                                true
                            } else {
                                false
                            }
                        }
                        .testTag("paragraph_editor_${block.blockId}")
                )
            }
        }
    }
}

@Composable
private fun TableBlockEditor(
    block: DocumentBlock,
    textColor: Color,
    readingMode: Boolean,
    onCellChange: (Int, Int, String) -> Unit,
    onAddRow: () -> Unit,
    onAddCol: () -> Unit,
    onRemoveRow: () -> Unit,
    onDeleteTable: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (!readingMode) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bảng biểu",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onAddRow) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(14.dp))
                    Text("Hàng", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onAddCol) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(14.dp))
                    Text("Cột", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onRemoveRow) {
                    Icon(Icons.Rounded.Remove, null, Modifier.size(14.dp))
                    Text("Hàng", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onDeleteTable, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Delete, "Xóa bảng", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .border(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            block.tableRows.forEachIndexed { rIdx, row ->
                val isHeader = block.tableHeaderRow && rIdx == 0
                Row(
                    modifier = Modifier.background(
                        if (isHeader) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else Color.Transparent
                    )
                ) {
                    row.forEachIndexed { cIdx, cellValue ->
                        Box(
                            modifier = Modifier
                                .width(132.dp)
                                .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                                .padding(8.dp)
                        ) {
                            if (readingMode) {
                                Text(
                                    text = cellValue,
                                    color = textColor,
                                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            } else {
                                BasicTextField(
                                    value = cellValue,
                                    onValueChange = { onCellChange(rIdx, cIdx, it) },
                                    textStyle = TextStyle(
                                        color = textColor,
                                        fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageBlockView(
    block: DocumentBlock,
    subtleColor: Color,
    readingMode: Boolean,
    onClick: () -> Unit
) {
    val bitmap = remember(block.imageDataBase64) {
        try {
            val bytes = Base64.decode(block.imageDataBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    val alignment = when (block.alignment) {
        TextAlignType.CENTER -> Alignment.CenterHorizontally
        TextAlignType.RIGHT -> Alignment.End
        else -> Alignment.Start
    }

    Column(
        horizontalAlignment = alignment,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !readingMode, onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = block.imageCaption.ifBlank { "Hình ảnh trong tài liệu" },
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth(block.imageWidthFraction)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        width = if (readingMode) 0.dp else 1.dp,
                        color = subtleColor.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(8.dp)
                    )
            )
            if (block.imageCaption.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = block.imageCaption,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtleColor
                )
            }
        }
    }
}
