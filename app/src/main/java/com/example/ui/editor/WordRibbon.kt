package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.rounded.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignJustify
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatClear
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatLineSpacing
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertPageBreak
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Subscript
import androidx.compose.material.icons.rounded.Superscript
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.editor.RichTextEngine
import com.example.model.BlockType
import com.example.model.DocFontFamily
import com.example.model.ListType
import com.example.model.PageColor
import com.example.model.PageMargins
import com.example.model.PageOrientation
import com.example.model.PageSize
import com.example.model.ParagraphStyleType
import com.example.model.TextAlignType
import com.example.ui.components.NptAiActionPill
import com.example.ui.components.NptAiLogoPill

@Composable
fun WordRibbon(
    selectedTab: RibbonTab,
    onSelectTab: (RibbonTab) -> Unit,
    uiState: EditorUiState,
    viewModel: EditorViewModel,
    onOpenTableDialog: () -> Unit,
    onPickImage: () -> Unit,
    onOpenLinkDialog: () -> Unit,
    onOpenSymbolDialog: () -> Unit,
    onOpenTextColorDialog: () -> Unit,
    onOpenHighlightDialog: () -> Unit,
    onOpenHeaderFooterDialog: () -> Unit,
    onOpenStatsDialog: () -> Unit,
    onOpenCommentsPanel: () -> Unit,
    onOpenHistoryPanel: () -> Unit,
    onSaveSnapshotDialog: () -> Unit,
    onPrintPdf: () -> Unit,
    onExportHtml: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportTxt: () -> Unit,
    onShare: () -> Unit,
    onOpenNptAiDraft: () -> Unit,
    onOpenNptAiSpellCheck: () -> Unit,
    onQuickNptAiSummarize: () -> Unit,
    onOpenNptSearch: () -> Unit = {},
    isVoiceActive: Boolean,
    onToggleVoiceDictation: () -> Unit,
    isFloatingToolbarVisible: Boolean = true,
    onToggleFloatingToolbar: () -> Unit = {},
    onSavePdfToDrive: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val doc = uiState.document
    val focusedBlock = uiState.blocks.firstOrNull { it.blockId == uiState.focusedBlockId }
        ?: uiState.blocks.firstOrNull { it.type == BlockType.PARAGRAPH }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            // Ribbon Tab Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RibbonTab.entries.forEach { tab ->
                    val active = selectedTab == tab
                    if (tab == RibbonTab.NPT_AI) {
                        NptAiLogoPill(
                            height = 30.dp,
                            selected = active,
                            onClick = { onSelectTab(tab) },
                            contentDescription = "NPTAi",
                            modifier = Modifier.testTag("ribbon_tab_${tab.name}")
                        )
                    } else {
                        Surface(
                            onClick = { onSelectTab(tab) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier.testTag("ribbon_tab_${tab.name}")
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Ribbon Tool Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (selectedTab) {
                    RibbonTab.HOME -> {
                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Hoàn tác",
                            enabled = uiState.canUndo,
                            onClick = { viewModel.undo() },
                            tag = "ribbon_undo"
                        )
                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "Làm lại",
                            enabled = uiState.canRedo,
                            onClick = { viewModel.redo() },
                            tag = "ribbon_redo"
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.ContentCut,
                            contentDescription = "Cắt",
                            onClick = {
                                viewModel.cutSelectedOrFocusedText()?.let {
                                    clipboardManager.setText(AnnotatedString(it))
                                }
                            },
                            tag = "ribbon_cut"
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = "Sao chép",
                            onClick = {
                                val text = viewModel.getSelectedOrFocusedText()
                                if (text.isNotEmpty()) {
                                    clipboardManager.setText(AnnotatedString(text))
                                }
                            },
                            tag = "ribbon_copy"
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.ContentPaste,
                            contentDescription = "Dán",
                            onClick = {
                                val pasted = clipboardManager.getText()?.text
                                if (!pasted.isNullOrEmpty()) {
                                    viewModel.insertTextAtCursor(pasted)
                                }
                            },
                            tag = "ribbon_paste"
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.SelectAll,
                            contentDescription = "Chọn tất cả đoạn",
                            onClick = { viewModel.selectAllInFocusedBlock() },
                            tag = "ribbon_select_all"
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatPaint,
                            contentDescription = "Sao chép định dạng",
                            selected = uiState.formatPainter != null,
                            onClick = { viewModel.toggleFormatPainter() }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.Mic,
                            contentDescription = "Soạn thảo giọng nói",
                            selected = isVoiceActive,
                            onClick = onToggleVoiceDictation,
                            tag = "ribbon_voice_mic"
                        )
                        RibbonDivider()

                        // Font Family Dropdown
                        var fontMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonPillDropdown(
                                label = uiState.activeFormat.fontFamily.displayName,
                                onClick = { fontMenuOpen = true }
                            )
                            DropdownMenu(
                                expanded = fontMenuOpen,
                                onDismissRequest = { fontMenuOpen = false }
                            ) {
                                DocFontFamily.entries.forEach { family ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = family.displayName,
                                                fontFamily = RichTextEngine.toComposeFontFamily(family)
                                            )
                                        },
                                        onClick = {
                                            fontMenuOpen = false
                                            viewModel.setFontFamily(family)
                                        }
                                    )
                                }
                            }
                        }

                        // Font Size Dropdown
                        var sizeMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonPillDropdown(
                                label = "${uiState.activeFormat.fontSizeSp}",
                                onClick = { sizeMenuOpen = true }
                            )
                            DropdownMenu(
                                expanded = sizeMenuOpen,
                                onDismissRequest = { sizeMenuOpen = false }
                            ) {
                                listOf(10, 11, 12, 13, 14, 15, 16, 18, 20, 22, 24, 28, 32, 36, 48).forEach { sz ->
                                    DropdownMenuItem(
                                        text = { Text("${sz}pt") },
                                        onClick = {
                                            sizeMenuOpen = false
                                            viewModel.setFontSize(sz)
                                        }
                                    )
                                }
                            }
                        }

                        RibbonIconButton(
                            icon = Icons.Rounded.TextIncrease,
                            contentDescription = "Tăng cỡ chữ",
                            onClick = { viewModel.increaseFontSize() }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.TextDecrease,
                            contentDescription = "Giảm cỡ chữ",
                            onClick = { viewModel.decreaseFontSize() }
                        )
                        RibbonDivider()

                        // Inline styles
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatBold,
                            contentDescription = "In đậm",
                            selected = uiState.activeFormat.bold,
                            onClick = { viewModel.toggleBold() },
                            tag = "ribbon_bold"
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatItalic,
                            contentDescription = "In nghiêng",
                            selected = uiState.activeFormat.italic,
                            onClick = { viewModel.toggleItalic() },
                            tag = "ribbon_italic"
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatUnderlined,
                            contentDescription = "Gạch chân",
                            selected = uiState.activeFormat.underline,
                            onClick = { viewModel.toggleUnderline() },
                            tag = "ribbon_underline"
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatStrikethrough,
                            contentDescription = "Gạch ngang",
                            selected = uiState.activeFormat.strikethrough,
                            onClick = { viewModel.toggleStrikethrough() }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.Subscript,
                            contentDescription = "Chỉ số dưới",
                            selected = uiState.activeFormat.subscript,
                            onClick = { viewModel.toggleSubscript() }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.Superscript,
                            contentDescription = "Chỉ số trên",
                            selected = uiState.activeFormat.superscript,
                            onClick = { viewModel.toggleSuperscript() }
                        )
                        RibbonColorButton(
                            icon = Icons.Rounded.FormatColorText,
                            contentDescription = "Màu chữ",
                            indicatorColor = RichTextEngine.parseHexColor(uiState.activeFormat.colorHex)
                                ?: MaterialTheme.colorScheme.onSurface,
                            onClick = onOpenTextColorDialog
                        )
                        RibbonColorButton(
                            icon = Icons.Rounded.FormatColorFill,
                            contentDescription = "Màu tô sáng",
                            indicatorColor = RichTextEngine.parseHexColor(uiState.activeFormat.highlightHex)
                                ?: Color.Transparent,
                            onClick = onOpenHighlightDialog
                        )
                        // Change Case (Aa)
                        var caseMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonPillDropdown(
                                label = "Aa",
                                icon = Icons.Rounded.TextFields,
                                onClick = { caseMenuOpen = true }
                            )
                            DropdownMenu(
                                expanded = caseMenuOpen,
                                onDismissRequest = { caseMenuOpen = false }
                            ) {
                                TextCaseOption.entries.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt.label) },
                                        onClick = {
                                            caseMenuOpen = false
                                            viewModel.changeTextCase(opt)
                                        }
                                    )
                                }
                            }
                        }

                        RibbonIconButton(
                            icon = Icons.Rounded.FormatClear,
                            contentDescription = "Xóa định dạng",
                            onClick = { viewModel.clearFormatting() }
                        )
                        RibbonDivider()

                        // Paragraph Style Picker
                        var styleMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonPillDropdown(
                                label = focusedBlock?.style?.label ?: "Văn bản",
                                icon = Icons.Rounded.Title,
                                onClick = { styleMenuOpen = true }
                            )
                            DropdownMenu(
                                expanded = styleMenuOpen,
                                onDismissRequest = { styleMenuOpen = false }
                            ) {
                                ParagraphStyleType.entries.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text(st.label) },
                                        onClick = {
                                            styleMenuOpen = false
                                            viewModel.setParagraphStyle(st)
                                        }
                                    )
                                }
                            }
                        }

                        // Lists
                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = "Danh sách chấm",
                            selected = focusedBlock?.listType == ListType.BULLET,
                            onClick = { viewModel.toggleList(ListType.BULLET) }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatListNumbered,
                            contentDescription = "Danh sách đánh số",
                            selected = focusedBlock?.listType == ListType.NUMBERED,
                            onClick = { viewModel.toggleList(ListType.NUMBERED) }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.CheckBox,
                            contentDescription = "Danh sách kiểm tra",
                            selected = focusedBlock?.listType == ListType.CHECKLIST,
                            onClick = { viewModel.toggleList(ListType.CHECKLIST) }
                        )
                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.FormatIndentDecrease,
                            contentDescription = "Giảm thụt lề",
                            onClick = { viewModel.changeIndent(-1) }
                        )
                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.FormatIndentIncrease,
                            contentDescription = "Tăng thụt lề",
                            onClick = { viewModel.changeIndent(1) }
                        )
                        RibbonDivider()

                        // Alignment
                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.FormatAlignLeft,
                            contentDescription = "Căn trái",
                            selected = focusedBlock?.alignment == TextAlignType.LEFT,
                            onClick = { viewModel.setAlignment(TextAlignType.LEFT) }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatAlignCenter,
                            contentDescription = "Căn giữa",
                            selected = focusedBlock?.alignment == TextAlignType.CENTER,
                            onClick = { viewModel.setAlignment(TextAlignType.CENTER) }
                        )
                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.FormatAlignRight,
                            contentDescription = "Căn phải",
                            selected = focusedBlock?.alignment == TextAlignType.RIGHT,
                            onClick = { viewModel.setAlignment(TextAlignType.RIGHT) }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatAlignJustify,
                            contentDescription = "Căn đều hai bên",
                            selected = focusedBlock?.alignment == TextAlignType.JUSTIFY,
                            onClick = { viewModel.setAlignment(TextAlignType.JUSTIFY) }
                        )

                        // Line Spacing
                        var spacingMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonIconButton(
                                icon = Icons.Rounded.FormatLineSpacing,
                                contentDescription = "Giãn dòng",
                                onClick = { spacingMenuOpen = true }
                            )
                            DropdownMenu(
                                expanded = spacingMenuOpen,
                                onDismissRequest = { spacingMenuOpen = false }
                            ) {
                                listOf(1.0f to "1.0 (Đơn)", 1.15f to "1.15 (Mặc định)", 1.5f to "1.5", 2.0f to "2.0 (Đôi)").forEach { (valSp, lbl) ->
                                    DropdownMenuItem(
                                        text = { Text("Giãn dòng $lbl") },
                                        onClick = {
                                            spacingMenuOpen = false
                                            viewModel.setLineSpacing(valSp)
                                        }
                                    )
                                }
                            }
                        }

                        RibbonDivider()
                        RibbonIconButton(
                            icon = Icons.Rounded.ArrowUpward,
                            contentDescription = "Đưa đoạn lên trên",
                            onClick = { viewModel.moveFocusedBlock(-1) }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.ArrowDownward,
                            contentDescription = "Đưa đoạn xuống dưới",
                            onClick = { viewModel.moveFocusedBlock(1) }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = "Nhân bản đoạn",
                            onClick = { viewModel.duplicateFocusedBlock() }
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Xóa đoạn hiện tại",
                            onClick = { viewModel.deleteFocusedBlock() }
                        )
                        RibbonDivider()
                        RibbonActionChip(
                            icon = Icons.Rounded.FindReplace,
                            label = "Tìm & Thay thế",
                            selected = uiState.showFindBar,
                            onClick = { viewModel.toggleFindBar() }
                        )
                    }

                    RibbonTab.INSERT -> {
                        RibbonActionChip(
                            icon = Icons.Rounded.TableChart,
                            label = "Bảng",
                            onClick = onOpenTableDialog
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.Image,
                            label = "Hình ảnh",
                            onClick = onPickImage
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.Link,
                            label = "Liên kết",
                            onClick = onOpenLinkDialog
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.FormatQuote,
                            label = "Trích dẫn",
                            onClick = { viewModel.insertCalloutQuoteBlock() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.CheckBox,
                            label = "Checklist",
                            onClick = { viewModel.insertChecklistBlock() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.MenuBook,
                            label = "Mục lục",
                            onClick = { viewModel.insertTableOfContents() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.HorizontalRule,
                            label = "Đường kẻ",
                            onClick = { viewModel.insertDivider() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.InsertPageBreak,
                            label = "Ngắt trang",
                            onClick = { viewModel.insertPageBreak() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.CalendarToday,
                            label = "Ngày & Giờ",
                            onClick = { viewModel.insertCurrentDateTime() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.BorderColor,
                            label = "Đầu/Chân trang",
                            onClick = onOpenHeaderFooterDialog
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.Add,
                            label = "Ký tự đặc biệt",
                            onClick = onOpenSymbolDialog
                        )
                    }

                    RibbonTab.LAYOUT -> {
                        RibbonActionChip(
                            icon = Icons.Rounded.ScreenRotation,
                            label = if (doc?.orientation == PageOrientation.LANDSCAPE) "Khổ ngang (Chuyển dọc)" else "A4 Dọc (Chuyển ngang)",
                            selected = doc?.orientation == PageOrientation.LANDSCAPE,
                            onClick = { viewModel.togglePageOrientation() }
                        )

                        var sizeOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonPillDropdown(
                                label = "Khổ: ${doc?.pageSize?.name ?: "A4"}",
                                icon = Icons.Rounded.Description,
                                onClick = { sizeOpen = true }
                            )
                            DropdownMenu(expanded = sizeOpen, onDismissRequest = { sizeOpen = false }) {
                                PageSize.entries.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(s.label) },
                                        onClick = { sizeOpen = false; viewModel.updateLayout(pageSize = s) }
                                    )
                                }
                            }
                        }

                        var marginOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonPillDropdown(
                                label = "Lề: ${doc?.margins?.label?.substringBefore(" ") ?: "Thường"}",
                                onClick = { marginOpen = true }
                            )
                            DropdownMenu(expanded = marginOpen, onDismissRequest = { marginOpen = false }) {
                                PageMargins.entries.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.label) },
                                        onClick = { marginOpen = false; viewModel.updateLayout(margins = m) }
                                    )
                                }
                            }
                        }

                        var colorOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonPillDropdown(
                                label = "Màu trang",
                                icon = Icons.Rounded.Palette,
                                onClick = { colorOpen = true }
                            )
                            DropdownMenu(expanded = colorOpen, onDismissRequest = { colorOpen = false }) {
                                PageColor.entries.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c.label) },
                                        onClick = { colorOpen = false; viewModel.updateLayout(pageColor = c) }
                                    )
                                }
                            }
                        }

                        var spacingLayoutOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonPillDropdown(
                                label = "Giãn dòng",
                                icon = Icons.Rounded.FormatLineSpacing,
                                onClick = { spacingLayoutOpen = true }
                            )
                            DropdownMenu(expanded = spacingLayoutOpen, onDismissRequest = { spacingLayoutOpen = false }) {
                                listOf(1.0f to "1.0 (Đơn)", 1.15f to "1.15 (Mặc định)", 1.5f to "1.5", 2.0f to "2.0 (Đôi)").forEach { (valSp, lbl) ->
                                    DropdownMenuItem(
                                        text = { Text("Giãn dòng $lbl") },
                                        onClick = {
                                            spacingLayoutOpen = false
                                            viewModel.setLineSpacing(valSp)
                                        }
                                    )
                                }
                            }
                        }

                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.FormatIndentDecrease,
                            contentDescription = "Giảm thụt lề",
                            onClick = { viewModel.changeIndent(-1) }
                        )
                        RibbonIconButton(
                            icon = Icons.AutoMirrored.Rounded.FormatIndentIncrease,
                            contentDescription = "Tăng thụt lề",
                            onClick = { viewModel.changeIndent(1) }
                        )

                        RibbonActionChip(
                            icon = Icons.Rounded.BorderColor,
                            label = "Đầu/Chân trang",
                            onClick = onOpenHeaderFooterDialog
                        )

                        RibbonActionChip(
                            icon = Icons.Rounded.Straighten,
                            label = "Thước kẻ",
                            selected = doc?.showRuler == true,
                            onClick = { viewModel.updateLayout(showRuler = !(doc?.showRuler ?: true)) }
                        )
                    }

                    RibbonTab.REVIEW -> {
                        NptAiActionPill(
                            label = "Sửa chính tả",
                            onClick = onOpenNptAiSpellCheck
                        )
                        NptAiActionPill(
                            label = "Soạn thảo AI",
                            onClick = onOpenNptAiDraft
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.TravelExplore,
                            label = "NPT Search",
                            onClick = onOpenNptSearch
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.FindReplace,
                            label = "Tìm & Thay",
                            selected = uiState.showFindBar,
                            onClick = { viewModel.toggleFindBar() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.Analytics,
                            label = "Đếm từ (${uiState.stats.words})",
                            onClick = onOpenStatsDialog
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.Comment,
                            label = "Nhận xét",
                            onClick = onOpenCommentsPanel
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.Save,
                            label = "Lưu bản ghi",
                            onClick = onSaveSnapshotDialog
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.History,
                            label = "Lịch sử phiên bản",
                            onClick = onOpenHistoryPanel
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.ChromeReaderMode,
                            label = if (uiState.readingMode) "Thoát chế độ đọc" else "Chế độ đọc",
                            selected = uiState.readingMode,
                            onClick = { viewModel.toggleReadingMode() }
                        )
                    }

                    RibbonTab.VIEW -> {
                        RibbonActionChip(
                            icon = Icons.Rounded.ViewSidebar,
                            label = "Ngăn điều hướng",
                            selected = uiState.showOutlinePane,
                            onClick = { viewModel.toggleOutlinePane() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.CenterFocusStrong,
                            label = "Tập trung",
                            selected = uiState.focusMode,
                            onClick = { viewModel.toggleFocusMode() }
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.Tune,
                            label = "Thanh nổi",
                            selected = isFloatingToolbarVisible,
                            onClick = onToggleFloatingToolbar
                        )
                        RibbonIconButton(
                            icon = Icons.Rounded.ZoomOut,
                            contentDescription = "Thu nhỏ",
                            onClick = { viewModel.setZoomScale(uiState.zoomScale - 0.1f) }
                        )
                        Surface(
                            onClick = { viewModel.setZoomScale(1.0f) },
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Transparent
                        ) {
                            Text(
                                text = "${(uiState.zoomScale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        RibbonIconButton(
                            icon = Icons.Rounded.ZoomIn,
                            contentDescription = "Phóng to",
                            onClick = { viewModel.setZoomScale(uiState.zoomScale + 0.1f) }
                        )
                        RibbonDivider()
                        RibbonActionChip(
                            icon = Icons.Rounded.Print,
                            label = "Xuất PDF / In",
                            onClick = onPrintPdf
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.AddToDrive,
                            label = "Lưu PDF lên Drive",
                            onClick = onSavePdfToDrive
                        )
                        var exportOpen by remember { mutableStateOf(false) }
                        Box {
                            RibbonActionChip(
                                icon = Icons.Rounded.Download,
                                label = "Xuất tệp",
                                onClick = { exportOpen = true }
                            )
                            DropdownMenu(expanded = exportOpen, onDismissRequest = { exportOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Xuất HTML (Mở bằng Word)") },
                                    leadingIcon = { Icon(Icons.Rounded.ListAlt, null) },
                                    onClick = { exportOpen = false; onExportHtml() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Xuất Markdown (.md)") },
                                    onClick = { exportOpen = false; onExportMarkdown() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Xuất Văn bản thuần (.txt)") },
                                    onClick = { exportOpen = false; onExportTxt() }
                                )
                            }
                        }
                        RibbonActionChip(
                            icon = Icons.Rounded.Share,
                            label = "Chia sẻ",
                            onClick = onShare
                        )
                    }

                    RibbonTab.NPT_AI -> {
                        NptAiActionPill(
                            label = "Soạn thảo nhanh",
                            selected = true,
                            onClick = onOpenNptAiDraft
                        )
                        NptAiActionPill(
                            label = "Sửa chính tả",
                            onClick = onOpenNptAiSpellCheck
                        )
                        NptAiActionPill(
                            label = "Tóm tắt văn bản",
                            onClick = onQuickNptAiSummarize
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.TravelExplore,
                            label = "NPT Search (Tham khảo)",
                            selected = true,
                            onClick = onOpenNptSearch
                        )
                        RibbonActionChip(
                            icon = Icons.Rounded.Mic,
                            label = "Soạn thảo giọng nói",
                            selected = isVoiceActive,
                            onClick = onToggleVoiceDictation
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RibbonIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    tag: String? = null
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier
            .size(38.dp)
            .let { if (tag != null) it.testTag(tag) else it }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun RibbonColorButton(
    icon: ImageVector,
    contentDescription: String,
    indicatorColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        modifier = Modifier.size(38.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(3.dp)
                    .background(
                        if (indicatorColor == Color.Transparent) Color.LightGray else indicatorColor,
                        RoundedCornerShape(2.dp)
                    )
            )
        }
    }
}

@Composable
private fun RibbonPillDropdown(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.height(36.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Icon(Icons.Rounded.KeyboardArrowDown, null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun RibbonActionChip(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier.height(36.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RibbonDivider() {
    VerticalDivider(
        modifier = Modifier
            .height(24.dp)
            .padding(horizontal = 2.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    )
}
