package com.example.ui.slides

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.editor.RichTextEngine
import com.example.model.PresentationDeck
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.SlideThemePreset
import com.example.model.SlideTransitionType
import com.example.model.TextAlignType

internal fun parseHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        null
    }
}

private fun TextAlignType.toComposeAlign(defaultCenter: Boolean = false): TextAlign {
    if (defaultCenter && this == TextAlignType.LEFT) return TextAlign.Center
    return when (this) {
        TextAlignType.CENTER -> TextAlign.Center
        TextAlignType.RIGHT -> TextAlign.End
        TextAlignType.JUSTIFY -> TextAlign.Justify
        TextAlignType.LEFT -> TextAlign.Start
    }
}

@Composable
fun SlideCanvasView(
    slide: SlideItem,
    theme: SlideThemePreset,
    slideNumber: Int,
    totalSlides: Int,
    showSlideNumbers: Boolean = true,
    showHeaderBar: Boolean = true,
    focusedField: String? = null,
    onFocusField: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bgColor = remember(theme, slide.customBgHex) {
        parseHexColorOrNull(slide.customBgHex) ?: Color(android.graphics.Color.parseColor(theme.backgroundHex))
    }
    val titleColor = remember(theme, slide.titleColorHex) {
        parseHexColorOrNull(slide.titleColorHex) ?: Color(android.graphics.Color.parseColor(theme.titleHex))
    }
    val bodyColor = remember(theme, slide.bodyColorHex) {
        parseHexColorOrNull(slide.bodyColorHex) ?: Color(android.graphics.Color.parseColor(theme.bodyHex))
    }
    val accentColor = remember(theme) { Color(android.graphics.Color.parseColor(theme.accentHex)) }
    val fontFamily = RichTextEngine.toComposeFontFamily(slide.fontFamily)

    val titleWeight = if (slide.titleBold) FontWeight.Bold else FontWeight.Normal
    val titleStyle = if (slide.titleItalic) FontStyle.Italic else FontStyle.Normal
    val titleDeco = if (slide.titleUnderline) TextDecoration.Underline else TextDecoration.None

    val bodyWeight = if (slide.bodyBold) FontWeight.Bold else FontWeight.Normal
    val bodyStyle = if (slide.bodyItalic) FontStyle.Italic else FontStyle.Normal
    val bodyDeco = if (slide.bodyUnderline) TextDecoration.Underline else TextDecoration.None

    val isCenteredLayout = slide.layout == SlideLayoutType.TITLE_SLIDE ||
        slide.layout == SlideLayoutType.QUOTE_SLIDE ||
        slide.layout == SlideLayoutType.SECTION_HEADER
    val titleAlign = slide.titleAlign.toComposeAlign(defaultCenter = isCenteredLayout)
    val bodyAlign = slide.bodyAlign.toComposeAlign(defaultCenter = isCenteredLayout)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier.aspectRatio(16f / 9f)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val scaleFactor = (maxWidth.value / 420f).coerceIn(0.75f, 1.55f)
            val titleModifier = if (onFocusField != null) {
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (focusedField == "title") {
                            Modifier.border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        } else Modifier
                    )
                    .clickable { onFocusField("title") }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            } else Modifier

            val bodyModifier = if (onFocusField != null) {
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (focusedField == "body") {
                            Modifier.border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        } else Modifier
                    )
                    .clickable { onFocusField("body") }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            } else Modifier

            val secondaryModifier = if (onFocusField != null) {
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (focusedField == "secondary") {
                            Modifier.border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        } else Modifier
                    )
                    .clickable { onFocusField("secondary") }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            } else Modifier

            Column(modifier = Modifier.fillMaxSize()) {
                if (showHeaderBar) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((6 * scaleFactor).dp)
                            .background(accentColor)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = (20 * scaleFactor).dp, vertical = (14 * scaleFactor).dp)
                ) {
                    when (slide.layout) {
                        SlideLayoutType.TITLE_SLIDE -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = slide.title.ifBlank { "TIÊU ĐỀ BÀI THUYẾT TRÌNH" },
                                    color = titleColor,
                                    fontFamily = fontFamily,
                                    fontWeight = titleWeight,
                                    fontStyle = titleStyle,
                                    textDecoration = titleDeco,
                                    fontSize = (slide.titleSizeSp * 0.85f * scaleFactor).sp,
                                    lineHeight = (slide.titleSizeSp * 1.05f * scaleFactor).sp,
                                    textAlign = titleAlign,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = titleModifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height((8 * scaleFactor).dp))
                                Box(
                                    modifier = Modifier
                                        .width((64 * scaleFactor).dp)
                                        .height(3.dp)
                                        .background(accentColor, RoundedCornerShape(2.dp))
                                )
                                Spacer(Modifier.height((8 * scaleFactor).dp))
                                Text(
                                    text = slide.body,
                                    color = bodyColor,
                                    fontFamily = fontFamily,
                                    fontWeight = bodyWeight,
                                    fontStyle = bodyStyle,
                                    textDecoration = bodyDeco,
                                    fontSize = (slide.bodySizeSp * 0.85f * scaleFactor).sp,
                                    textAlign = bodyAlign,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = bodyModifier.fillMaxWidth()
                                )
                            }
                        }
                        SlideLayoutType.SECTION_HEADER -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(accentColor.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                    .padding((16 * scaleFactor).dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width((48 * scaleFactor).dp)
                                        .height(4.dp)
                                        .background(accentColor, RoundedCornerShape(2.dp))
                                )
                                Spacer(Modifier.height((10 * scaleFactor).dp))
                                Text(
                                    text = slide.title.ifBlank { "PHẦN MỚI" },
                                    color = titleColor,
                                    fontFamily = fontFamily,
                                    fontWeight = titleWeight,
                                    fontStyle = titleStyle,
                                    textDecoration = titleDeco,
                                    fontSize = (slide.titleSizeSp * 0.88f * scaleFactor).sp,
                                    textAlign = titleAlign,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = titleModifier.fillMaxWidth()
                                )
                                if (slide.body.isNotBlank()) {
                                    Spacer(Modifier.height((6 * scaleFactor).dp))
                                    Text(
                                        text = slide.body,
                                        color = bodyColor,
                                        fontFamily = fontFamily,
                                        fontWeight = bodyWeight,
                                        fontStyle = bodyStyle,
                                        textDecoration = bodyDeco,
                                        fontSize = (slide.bodySizeSp * 0.82f * scaleFactor).sp,
                                        textAlign = bodyAlign,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = bodyModifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        SlideLayoutType.QUOTE_SLIDE -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val quoteColor = if (slide.titleColorHex.isBlank()) accentColor else titleColor
                                Text(
                                    text = slide.title.ifBlank { "\"Câu trích dẫn nổi bật\"" },
                                    color = quoteColor,
                                    fontFamily = fontFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = titleWeight,
                                    textDecoration = titleDeco,
                                    fontSize = (slide.titleSizeSp * 0.78f * scaleFactor).sp,
                                    lineHeight = (slide.titleSizeSp * 1.02f * scaleFactor).sp,
                                    textAlign = titleAlign,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = titleModifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height((8 * scaleFactor).dp))
                                Text(
                                    text = slide.body,
                                    color = bodyColor,
                                    fontFamily = fontFamily,
                                    fontWeight = bodyWeight,
                                    fontStyle = bodyStyle,
                                    textDecoration = bodyDeco,
                                    fontSize = (slide.bodySizeSp * 0.82f * scaleFactor).sp,
                                    textAlign = bodyAlign,
                                    modifier = bodyModifier.fillMaxWidth()
                                )
                            }
                        }
                        SlideLayoutType.KEY_METRICS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = slide.title,
                                    color = titleColor,
                                    fontFamily = fontFamily,
                                    fontWeight = titleWeight,
                                    fontStyle = titleStyle,
                                    textDecoration = titleDeco,
                                    fontSize = (slide.titleSizeSp * 0.78f * scaleFactor).sp,
                                    textAlign = titleAlign,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = titleModifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height((8 * scaleFactor).dp))
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy((12 * scaleFactor).dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = accentColor.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                                        modifier = secondaryModifier
                                            .weight(0.85f)
                                            .fillMaxHeight()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding((10 * scaleFactor).dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = slide.highlightMetric.ifBlank { "95%" },
                                                color = accentColor,
                                                fontFamily = fontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = (28 * scaleFactor).sp,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = slide.highlightCaption.ifBlank { "Chỉ số trọng tâm" },
                                                color = bodyColor,
                                                fontFamily = fontFamily,
                                                fontSize = (11.5f * scaleFactor).sp,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Text(
                                        text = slide.body,
                                        color = bodyColor,
                                        fontFamily = fontFamily,
                                        fontWeight = bodyWeight,
                                        fontStyle = bodyStyle,
                                        textDecoration = bodyDeco,
                                        fontSize = (slide.bodySizeSp * 0.78f * scaleFactor).sp,
                                        lineHeight = (slide.bodySizeSp * 1.08f * scaleFactor).sp,
                                        textAlign = bodyAlign,
                                        modifier = bodyModifier.weight(1.15f)
                                    )
                                }
                            }
                        }
                        SlideLayoutType.TWO_COLUMNS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = slide.title,
                                    color = titleColor,
                                    fontFamily = fontFamily,
                                    fontWeight = titleWeight,
                                    fontStyle = titleStyle,
                                    textDecoration = titleDeco,
                                    fontSize = (slide.titleSizeSp * 0.78f * scaleFactor).sp,
                                    textAlign = titleAlign,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = titleModifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height((8 * scaleFactor).dp))
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy((12 * scaleFactor).dp)
                                ) {
                                    Text(
                                        text = slide.body,
                                        color = bodyColor,
                                        fontFamily = fontFamily,
                                        fontWeight = bodyWeight,
                                        fontStyle = bodyStyle,
                                        textDecoration = bodyDeco,
                                        fontSize = (slide.bodySizeSp * 0.76f * scaleFactor).sp,
                                        lineHeight = (slide.bodySizeSp * 1.06f * scaleFactor).sp,
                                        textAlign = bodyAlign,
                                        modifier = bodyModifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(accentColor.copy(alpha = 0.25f))
                                    )
                                    Text(
                                        text = slide.secondaryBody.ifBlank { "Nội dung cột phải..." },
                                        color = bodyColor,
                                        fontFamily = fontFamily,
                                        fontWeight = bodyWeight,
                                        fontStyle = bodyStyle,
                                        textDecoration = bodyDeco,
                                        fontSize = (slide.bodySizeSp * 0.76f * scaleFactor).sp,
                                        lineHeight = (slide.bodySizeSp * 1.06f * scaleFactor).sp,
                                        textAlign = bodyAlign,
                                        modifier = secondaryModifier.weight(1f)
                                    )
                                }
                            }
                        }
                        SlideLayoutType.IMAGE_AND_TEXT -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = slide.title,
                                    color = titleColor,
                                    fontFamily = fontFamily,
                                    fontWeight = titleWeight,
                                    fontStyle = titleStyle,
                                    textDecoration = titleDeco,
                                    fontSize = (slide.titleSizeSp * 0.78f * scaleFactor).sp,
                                    textAlign = titleAlign,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = titleModifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height((8 * scaleFactor).dp))
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy((12 * scaleFactor).dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = slide.body,
                                        color = bodyColor,
                                        fontFamily = fontFamily,
                                        fontWeight = bodyWeight,
                                        fontStyle = bodyStyle,
                                        textDecoration = bodyDeco,
                                        fontSize = (slide.bodySizeSp * 0.76f * scaleFactor).sp,
                                        lineHeight = (slide.bodySizeSp * 1.06f * scaleFactor).sp,
                                        textAlign = bodyAlign,
                                        modifier = bodyModifier.weight(1f)
                                    )
                                    val imgBmp = remember(slide.imageDataBase64) {
                                        if (slide.imageDataBase64.isBlank()) null
                                        else try {
                                            val bytes = Base64.decode(slide.imageDataBase64, Base64.DEFAULT)
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        } catch (_: Exception) {
                                            null
                                        }
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(accentColor.copy(alpha = 0.08f))
                                    ) {
                                        if (imgBmp != null) {
                                            Image(
                                                bitmap = imgBmp.asImageBitmap(),
                                                contentDescription = "Hình minh họa slide",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                Icons.Rounded.Image,
                                                contentDescription = "Chưa có ảnh",
                                                tint = accentColor.copy(alpha = 0.55f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        SlideLayoutType.BLANK_FREE, SlideLayoutType.TITLE_AND_CONTENT -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (slide.title.isNotBlank() || slide.layout == SlideLayoutType.TITLE_AND_CONTENT) {
                                    Text(
                                        text = slide.title,
                                        color = titleColor,
                                        fontFamily = fontFamily,
                                        fontWeight = titleWeight,
                                        fontStyle = titleStyle,
                                        textDecoration = titleDeco,
                                        fontSize = (slide.titleSizeSp * 0.78f * scaleFactor).sp,
                                        textAlign = titleAlign,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = titleModifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height((6 * scaleFactor).dp))
                                }
                                Text(
                                    text = slide.body,
                                    color = bodyColor,
                                    fontFamily = fontFamily,
                                    fontWeight = bodyWeight,
                                    fontStyle = bodyStyle,
                                    textDecoration = bodyDeco,
                                    fontSize = (slide.bodySizeSp * 0.82f * scaleFactor).sp,
                                    lineHeight = (slide.bodySizeSp * 1.15f * scaleFactor).sp,
                                    textAlign = bodyAlign,
                                    modifier = bodyModifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (showSlideNumbers) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = (16 * scaleFactor).dp, vertical = (5 * scaleFactor).dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "$slideNumber / $totalSlides",
                            color = accentColor,
                            fontSize = (10 * scaleFactor).sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SlideThumbnailStrip(
    deck: PresentationDeck,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onMoveSlide: (Int, Int) -> Unit,
    onAddSlide: () -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in deck.slides.indices) {
            listState.animateScrollToItem(selectedIndex)
        }
    }

    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        itemsIndexed(deck.slides, key = { _, item -> item.slideId }) { idx, slide ->
            val selected = idx == selectedIndex
            val cardBg = remember(deck.theme, slide.customBgHex) {
                parseHexColorOrNull(slide.customBgHex) ?: Color(android.graphics.Color.parseColor(deck.theme.backgroundHex))
            }
            val titleClr = remember(deck.theme, slide.titleColorHex) {
                parseHexColorOrNull(slide.titleColorHex) ?: Color(android.graphics.Color.parseColor(deck.theme.titleHex))
            }
            val accentClr = remember(deck.theme) { Color(android.graphics.Color.parseColor(deck.theme.accentHex)) }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = { onSelect(idx) },
                    shape = RoundedCornerShape(10.dp),
                    color = cardBg,
                    border = BorderStroke(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    shadowElevation = if (selected) 3.dp else 0.dp,
                    modifier = Modifier
                        .width(134.dp)
                        .height(78.dp)
                        .testTag("slide_thumb_$idx")
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(accentClr)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = slide.title.ifBlank { "Slide ${idx + 1}" },
                                color = titleClr,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = accentClr,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (slide.transition != SlideTransitionType.NONE) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesomeMotion,
                                        contentDescription = slide.transition.label,
                                        tint = accentClr.copy(alpha = 0.8f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (selected && deck.slides.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { if (idx > 0) onMoveSlide(idx, idx - 1) },
                            enabled = idx > 0,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Chuyển slide sang trái",
                                    modifier = Modifier.size(18.dp),
                                    tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                )
                            }
                        }
                        Surface(
                            onClick = { if (idx < deck.slides.lastIndex) onMoveSlide(idx, idx + 1) },
                            enabled = idx < deck.slides.lastIndex,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Chuyển slide sang phải",
                                    modifier = Modifier.size(18.dp),
                                    tint = if (idx < deck.slides.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                onClick = onAddSlide,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .width(92.dp)
                    .height(78.dp)
                    .testTag("slide_thumb_add")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Thêm Slide mới",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Thêm Slide",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun SlideInspectorColumn(
    slide: SlideItem,
    focusedField: String,
    onFocusField: (String) -> Unit,
    onUpdateSlide: (SlideItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Biên tập nội dung",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = focusedField == "title",
                onClick = { onFocusField("title") },
                label = { Text("Định dạng: Tiêu đề", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = focusedField == "body",
                onClick = { onFocusField("body") },
                label = { Text("Định dạng: Nội dung", style = MaterialTheme.typography.labelSmall) }
            )
        }

        OutlinedTextField(
            value = slide.title,
            onValueChange = {
                onFocusField("title")
                onUpdateSlide(slide.copy(title = it))
            },
            label = {
                Text(
                    if (slide.layout == SlideLayoutType.QUOTE_SLIDE) "Câu trích dẫn nổi bật"
                    else "Tiêu đề Slide"
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("slide_title_input")
        )

        if (slide.layout == SlideLayoutType.KEY_METRICS) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = slide.highlightMetric,
                    onValueChange = {
                        onFocusField("secondary")
                        onUpdateSlide(slide.copy(highlightMetric = it))
                    },
                    label = { Text("Số liệu nổi bật") },
                    placeholder = { Text("VD: +45% hoặc 98.5%") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = slide.highlightCaption,
                    onValueChange = {
                        onFocusField("secondary")
                        onUpdateSlide(slide.copy(highlightCaption = it))
                    },
                    label = { Text("Chú thích số liệu") },
                    singleLine = true,
                    modifier = Modifier.weight(1.1f)
                )
            }
        }

        OutlinedTextField(
            value = slide.body,
            onValueChange = {
                onFocusField("body")
                onUpdateSlide(slide.copy(body = it))
            },
            label = {
                Text(
                    when (slide.layout) {
                        SlideLayoutType.TWO_COLUMNS -> "Nội dung cột trái"
                        SlideLayoutType.TITLE_SLIDE -> "Phụ đề / Tác giả"
                        SlideLayoutType.QUOTE_SLIDE -> "Tác giả / Nguồn trích dẫn"
                        else -> "Nội dung chính"
                    }
                )
            },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("slide_body_input")
        )

        if (slide.layout == SlideLayoutType.TWO_COLUMNS) {
            OutlinedTextField(
                value = slide.secondaryBody,
                onValueChange = {
                    onFocusField("secondary")
                    onUpdateSlide(slide.copy(secondaryBody = it))
                },
                label = { Text("Nội dung cột phải") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = slide.speakerNotes,
            onValueChange = { onUpdateSlide(slide.copy(speakerNotes = it)) },
            label = { Text("Ghi chú diễn giả (Speaker Notes)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
