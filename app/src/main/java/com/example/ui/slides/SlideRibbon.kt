package com.example.ui.slides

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
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.editor.RichTextEngine
import com.example.model.DocFontFamily
import com.example.model.PresentationDeck
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.SlideThemePreset
import com.example.model.SlideTransitionType
import com.example.model.TextAlignType
import com.example.ui.components.NptAiActionPill
import com.example.ui.components.NptAiLogoPill

enum class PowerPointRibbonTab(val label: String) {
    HOME("Trang đầu"),
    INSERT("Chèn"),
    DESIGN("Thiết kế"),
    TRANSITIONS("Chuyển tiếp"),
    SLIDESHOW("Trình chiếu"),
    NPT_AI("NPTAi ✨")
}

private val slideTextPalette = listOf(
    "" to "Mặc định",
    "#0F172A" to "Đen than",
    "#FFFFFF" to "Trắng",
    "#1B56DB" to "Xanh WNT",
    "#DC2626" to "Đỏ nhấn",
    "#059669" to "Xanh lá",
    "#D97706" to "Vàng cam",
    "#7C3AED" to "Tím"
)

private val slideBgPalette = listOf(
    "" to "Theo chủ đề",
    "#FFFFFF" to "Trắng tinh",
    "#FAF6EC" to "Kem dịu",
    "#EFF6FF" to "Xanh nhạt",
    "#F0FDF4" to "Ngọc nhạt",
    "#FFF7ED" to "San hô nhạt",
    "#0F172A" to "Nền tối",
    "#1E1B4B" to "Chàm đậm"
)

@Composable
fun SlideRibbon(
    activeTab: PowerPointRibbonTab,
    onSelectTab: (PowerPointRibbonTab) -> Unit,
    deck: PresentationDeck,
    activeSlide: SlideItem,
    focusedField: String,
    onAddSlideWithLayout: (SlideLayoutType) -> Unit,
    onDuplicateSlide: () -> Unit,
    onDeleteSlide: () -> Unit,
    onUpdateSlide: (SlideItem) -> Unit,
    onChangeTheme: (SlideThemePreset) -> Unit,
    onToggleSlideNumbers: () -> Unit,
    onApplyTransitionAll: (SlideTransitionType) -> Unit,
    onPickImage: () -> Unit,
    onToggleVoice: () -> Unit,
    onPresentFromStart: () -> Unit,
    onPresentFromCurrent: () -> Unit,
    onExportPdfToDrive: () -> Unit,
    onOpenAiGenerator: () -> Unit
) {
    var addLayoutMenu by remember { mutableStateOf(false) }
    var fontMenu by remember { mutableStateOf(false) }
    var textColorMenu by remember { mutableStateOf(false) }
    var bgColorMenu by remember { mutableStateOf(false) }
    var layoutMenu by remember { mutableStateOf(false) }
    var themeMenu by remember { mutableStateOf(false) }

    val isTitleTarget = focusedField == "title"
    val curBold = if (isTitleTarget) activeSlide.titleBold else activeSlide.bodyBold
    val curItalic = if (isTitleTarget) activeSlide.titleItalic else activeSlide.bodyItalic
    val curUnderline = if (isTitleTarget) activeSlide.titleUnderline else activeSlide.bodyUnderline
    val curAlign = if (isTitleTarget) activeSlide.titleAlign else activeSlide.bodyAlign
    val curSize = if (isTitleTarget) activeSlide.titleSizeSp else activeSlide.bodySizeSp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Tab strip like Microsoft PowerPoint
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PowerPointRibbonTab.entries.forEach { tab ->
                val selected = tab == activeTab
                if (tab == PowerPointRibbonTab.NPT_AI) {
                    NptAiLogoPill(
                        height = 30.dp,
                        selected = selected,
                        onClick = onOpenAiGenerator,
                        contentDescription = "NPTAi PowerPoint",
                        modifier = Modifier.testTag("ppt_ribbon_tab_${tab.name.lowercase()}")
                    )
                } else {
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        label = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("ppt_ribbon_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        // Active Tab Command Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (activeTab) {
                PowerPointRibbonTab.HOME -> {
                    Box {
                        RibbonActionChip(
                            icon = Icons.Rounded.Add,
                            label = "Slide mới",
                            highlighted = true,
                            onClick = { addLayoutMenu = true },
                            testTag = "ppt_add_slide_btn"
                        )
                        DropdownMenu(expanded = addLayoutMenu, onDismissRequest = { addLayoutMenu = false }) {
                            SlideLayoutType.entries.forEach { layout ->
                                DropdownMenuItem(
                                    text = { Text("Thêm: ${layout.label}") },
                                    onClick = {
                                        addLayoutMenu = false
                                        onAddSlideWithLayout(layout)
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        RibbonActionChip(
                            icon = Icons.Rounded.FontDownload,
                            label = activeSlide.fontFamily.displayName,
                            onClick = { fontMenu = true },
                            testTag = "ppt_font_btn"
                        )
                        DropdownMenu(expanded = fontMenu, onDismissRequest = { fontMenu = false }) {
                            DocFontFamily.entries.forEach { family ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = family.displayName,
                                            fontFamily = RichTextEngine.toComposeFontFamily(family)
                                        )
                                    },
                                    onClick = {
                                        fontMenu = false
                                        onUpdateSlide(activeSlide.copy(fontFamily = family))
                                    }
                                )
                            }
                        }
                    }

                    // Font Size Stepper
                    RibbonIconButton(
                        icon = Icons.Rounded.TextDecrease,
                        description = "Giảm cỡ chữ",
                        onClick = {
                            if (isTitleTarget) {
                                onUpdateSlide(activeSlide.copy(titleSizeSp = (activeSlide.titleSizeSp - 2).coerceAtLeast(14)))
                            } else {
                                onUpdateSlide(activeSlide.copy(bodySizeSp = (activeSlide.bodySizeSp - 1).coerceAtLeast(10)))
                            }
                        }
                    )
                    Text(
                        text = "${curSize}pt",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    RibbonIconButton(
                        icon = Icons.Rounded.TextIncrease,
                        description = "Tăng cỡ chữ",
                        onClick = {
                            if (isTitleTarget) {
                                onUpdateSlide(activeSlide.copy(titleSizeSp = (activeSlide.titleSizeSp + 2).coerceAtMost(48)))
                            } else {
                                onUpdateSlide(activeSlide.copy(bodySizeSp = (activeSlide.bodySizeSp + 1).coerceAtMost(32)))
                            }
                        }
                    )

                    // B / I / U
                    RibbonIconButton(
                        icon = Icons.Rounded.FormatBold,
                        description = "In đậm",
                        selected = curBold,
                        onClick = {
                            onUpdateSlide(
                                if (isTitleTarget) activeSlide.copy(titleBold = !activeSlide.titleBold)
                                else activeSlide.copy(bodyBold = !activeSlide.bodyBold)
                            )
                        }
                    )
                    RibbonIconButton(
                        icon = Icons.Rounded.FormatItalic,
                        description = "In nghiêng",
                        selected = curItalic,
                        onClick = {
                            onUpdateSlide(
                                if (isTitleTarget) activeSlide.copy(titleItalic = !activeSlide.titleItalic)
                                else activeSlide.copy(bodyItalic = !activeSlide.bodyItalic)
                            )
                        }
                    )
                    RibbonIconButton(
                        icon = Icons.Rounded.FormatUnderlined,
                        description = "Gạch chân",
                        selected = curUnderline,
                        onClick = {
                            onUpdateSlide(
                                if (isTitleTarget) activeSlide.copy(titleUnderline = !activeSlide.titleUnderline)
                                else activeSlide.copy(bodyUnderline = !activeSlide.bodyUnderline)
                            )
                        }
                    )

                    // Text Color
                    Box {
                        RibbonIconButton(
                            icon = Icons.Rounded.FormatColorText,
                            description = "Màu chữ",
                            onClick = { textColorMenu = true }
                        )
                        DropdownMenu(expanded = textColorMenu, onDismissRequest = { textColorMenu = false }) {
                            slideTextPalette.forEach { (hex, name) ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    parseHexColorOrNull(hex) ?: MaterialTheme.colorScheme.onSurface
                                                )
                                        )
                                    },
                                    onClick = {
                                        textColorMenu = false
                                        onUpdateSlide(
                                            if (isTitleTarget) activeSlide.copy(titleColorHex = hex)
                                            else activeSlide.copy(bodyColorHex = hex)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Alignment
                    RibbonIconButton(
                        icon = Icons.AutoMirrored.Rounded.FormatAlignLeft,
                        description = "Căn trái",
                        selected = curAlign == TextAlignType.LEFT,
                        onClick = {
                            onUpdateSlide(
                                if (isTitleTarget) activeSlide.copy(titleAlign = TextAlignType.LEFT)
                                else activeSlide.copy(bodyAlign = TextAlignType.LEFT)
                            )
                        }
                    )
                    RibbonIconButton(
                        icon = Icons.Rounded.FormatAlignCenter,
                        description = "Căn giữa",
                        selected = curAlign == TextAlignType.CENTER,
                        onClick = {
                            onUpdateSlide(
                                if (isTitleTarget) activeSlide.copy(titleAlign = TextAlignType.CENTER)
                                else activeSlide.copy(bodyAlign = TextAlignType.CENTER)
                            )
                        }
                    )
                    RibbonIconButton(
                        icon = Icons.AutoMirrored.Rounded.FormatAlignRight,
                        description = "Căn phải",
                        selected = curAlign == TextAlignType.RIGHT,
                        onClick = {
                            onUpdateSlide(
                                if (isTitleTarget) activeSlide.copy(titleAlign = TextAlignType.RIGHT)
                                else activeSlide.copy(bodyAlign = TextAlignType.RIGHT)
                            )
                        }
                    )

                    RibbonActionChip(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Nhân bản",
                        onClick = onDuplicateSlide
                    )
                    if (deck.slides.size > 1) {
                        RibbonActionChip(
                            icon = Icons.Rounded.Delete,
                            label = "Xóa",
                            onClick = onDeleteSlide
                        )
                    }
                }

                PowerPointRibbonTab.INSERT -> {
                    RibbonActionChip(
                        icon = Icons.Rounded.Image,
                        label = "Chèn ảnh",
                        highlighted = true,
                        onClick = onPickImage,
                        testTag = "ppt_insert_image_btn"
                    )
                    if (activeSlide.imageDataBase64.isNotBlank()) {
                        RibbonActionChip(
                            icon = Icons.Rounded.DeleteOutline,
                            label = "Xóa ảnh",
                            onClick = { onUpdateSlide(activeSlide.copy(imageDataBase64 = "")) }
                        )
                    }
                    RibbonActionChip(
                        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        label = "Thêm gạch đầu dòng",
                        onClick = {
                            val sep = if (activeSlide.body.isBlank() || activeSlide.body.endsWith("\n")) "" else "\n"
                            onUpdateSlide(activeSlide.copy(body = activeSlide.body + sep + "• "))
                        }
                    )
                    RibbonActionChip(
                        icon = Icons.Rounded.FormatListNumbered,
                        label = "Thêm mục số",
                        onClick = {
                            val lines = activeSlide.body.lines().count { it.isNotBlank() } + 1
                            val sep = if (activeSlide.body.isBlank() || activeSlide.body.endsWith("\n")) "" else "\n"
                            onUpdateSlide(activeSlide.copy(body = activeSlide.body + sep + "$lines. "))
                        }
                    )
                    RibbonActionChip(
                        icon = Icons.Rounded.Insights,
                        label = "Thẻ số liệu KPI",
                        onClick = {
                            onUpdateSlide(
                                activeSlide.copy(
                                    layout = SlideLayoutType.KEY_METRICS,
                                    highlightMetric = activeSlide.highlightMetric.ifBlank { "+35%" },
                                    highlightCaption = activeSlide.highlightCaption.ifBlank { "Hiệu suất đạt được" }
                                )
                            )
                        }
                    )
                    RibbonActionChip(
                        icon = Icons.Rounded.FormatQuote,
                        label = "Khung trích dẫn",
                        onClick = {
                            onUpdateSlide(
                                activeSlide.copy(
                                    layout = SlideLayoutType.QUOTE_SLIDE,
                                    titleAlign = TextAlignType.CENTER,
                                    bodyAlign = TextAlignType.CENTER
                                )
                            )
                        }
                    )
                    RibbonActionChip(
                        icon = Icons.Rounded.Mic,
                        label = "Nhập giọng nói",
                        onClick = onToggleVoice
                    )
                }

                PowerPointRibbonTab.DESIGN -> {
                    Box {
                        RibbonActionChip(
                            icon = Icons.Rounded.Palette,
                            label = "Chủ đề: ${deck.theme.label}",
                            highlighted = true,
                            onClick = { themeMenu = true },
                            testTag = "ppt_theme_btn"
                        )
                        DropdownMenu(expanded = themeMenu, onDismissRequest = { themeMenu = false }) {
                            SlideThemePreset.entries.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.label) },
                                    leadingIcon = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Box(
                                                Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(parseHexColorOrNull(preset.backgroundHex) ?: Color.White)
                                            )
                                            Box(
                                                Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(parseHexColorOrNull(preset.accentHex) ?: Color.Blue)
                                            )
                                        }
                                    },
                                    onClick = {
                                        themeMenu = false
                                        onChangeTheme(preset)
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        RibbonActionChip(
                            icon = Icons.Rounded.ViewQuilt,
                            label = "Bố cục: ${activeSlide.layout.label}",
                            onClick = { layoutMenu = true },
                            testTag = "ppt_layout_btn"
                        )
                        DropdownMenu(expanded = layoutMenu, onDismissRequest = { layoutMenu = false }) {
                            SlideLayoutType.entries.forEach { layout ->
                                DropdownMenuItem(
                                    text = { Text(layout.label) },
                                    onClick = {
                                        layoutMenu = false
                                        onUpdateSlide(activeSlide.copy(layout = layout))
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        RibbonActionChip(
                            icon = Icons.Rounded.ColorLens,
                            label = "Màu nền Slide",
                            onClick = { bgColorMenu = true }
                        )
                        DropdownMenu(expanded = bgColorMenu, onDismissRequest = { bgColorMenu = false }) {
                            slideBgPalette.forEach { (hex, name) ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColorOrNull(hex) ?: MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                    },
                                    onClick = {
                                        bgColorMenu = false
                                        onUpdateSlide(activeSlide.copy(customBgHex = hex))
                                    }
                                )
                            }
                        }
                    }

                    RibbonActionChip(
                        icon = Icons.Rounded.Numbers,
                        label = if (deck.showSlideNumbers) "Số trang: Bật" else "Số trang: Tắt",
                        highlighted = deck.showSlideNumbers,
                        onClick = onToggleSlideNumbers
                    )
                }

                PowerPointRibbonTab.TRANSITIONS -> {
                    SlideTransitionType.entries.forEach { tr ->
                        RibbonActionChip(
                            icon = Icons.Rounded.AutoAwesomeMotion,
                            label = tr.label,
                            highlighted = activeSlide.transition == tr,
                            onClick = { onUpdateSlide(activeSlide.copy(transition = tr)) }
                        )
                    }
                    RibbonActionChip(
                        icon = Icons.Rounded.Slideshow,
                        label = "Áp dụng cho tất cả",
                        onClick = { onApplyTransitionAll(activeSlide.transition) }
                    )
                }

                PowerPointRibbonTab.SLIDESHOW -> {
                    RibbonActionChip(
                        icon = Icons.Rounded.PlayArrow,
                        label = "Từ Slide đầu",
                        highlighted = true,
                        onClick = onPresentFromStart
                    )
                    RibbonActionChip(
                        icon = Icons.Rounded.Slideshow,
                        label = "Từ Slide hiện tại",
                        onClick = onPresentFromCurrent
                    )
                    RibbonActionChip(
                        icon = Icons.Rounded.AddToDrive,
                        label = "Xuất PDF lên Google Drive",
                        onClick = onExportPdfToDrive
                    )
                }

                PowerPointRibbonTab.NPT_AI -> {
                    NptAiActionPill(
                        label = "Tạo bộ Slide bằng AI",
                        selected = true,
                        onClick = onOpenAiGenerator
                    )
                }
            }
        }
    }
}

@Composable
private fun RibbonActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RibbonIconButton(
    icon: ImageVector,
    description: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun NptAiSlideGeneratorDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onGenerate: (topic: String, slideCount: Int, replaceDeck: Boolean) -> Unit
) {
    var topic by remember { mutableStateOf("") }
    var slideCount by remember { mutableIntStateOf(5) }
    var replaceDeck by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NptAiLogoPill(height = 26.dp)
                Text("Thiết kế PowerPoint")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Chủ đề bài thuyết trình") },
                    placeholder = { Text("VD: Chuyển đổi số trong giáo dục đại học") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ppt_ai_topic_input")
                )

                Text("Số lượng trang slide:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 5, 6).forEach { count ->
                        FilterChip(
                            selected = slideCount == count,
                            onClick = { if (!isLoading) slideCount = count },
                            label = { Text("$count slide") }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !replaceDeck,
                        onClick = { if (!isLoading) replaceDeck = false },
                        label = { Text("Chèn thêm vào bài") }
                    )
                    FilterChip(
                        selected = replaceDeck,
                        onClick = { if (!isLoading) replaceDeck = true },
                        label = { Text("Tạo mới toàn bộ") }
                    )
                }

                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("NPTAi đang biên soạn bố cục và nội dung slide...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isLoading && topic.isNotBlank(),
                onClick = { onGenerate(topic, slideCount, replaceDeck) },
                modifier = Modifier.testTag("ppt_ai_generate_confirm")
            ) {
                Text("Tạo Slide ngay")
            }
        },
        dismissButton = {
            TextButton(enabled = !isLoading, onClick = onDismiss) {
                Text("Đóng")
            }
        }
    )
}
