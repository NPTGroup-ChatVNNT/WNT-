package com.example.ui.editor

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.editor.RichTextEngine
import com.example.model.ActiveTextFormat
import kotlin.math.roundToInt

private const val PREFS_NAME = "wnt_floating_toolbar"
private const val KEY_X_FRAC = "x_frac"
private const val KEY_Y_FRAC = "y_frac"
private const val KEY_VERTICAL = "is_vertical"
private const val KEY_MINIMIZED = "is_minimized"

private val quickTextColors = listOf(
    "#0F172A" to "Đen",
    "#1B56DB" to "Xanh dương",
    "#DC2626" to "Đỏ",
    "#16A34A" to "Xanh lá",
    "#EA580C" to "Cam",
    "#7C3AED" to "Tím",
    "#B45309" to "Nâu",
    "#64748B" to "Xám"
)

@Composable
fun FloatingFormatToolbar(
    visible: Boolean,
    activeFormat: ActiveTextFormat,
    resetPositionSignal: Int = 0,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onSelectTextColor: (String) -> Unit,
    onOpenMoreColors: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var xFraction by remember {
        mutableFloatStateOf(prefs.getFloat(KEY_X_FRAC, 0.5f).coerceIn(0f, 1f))
    }
    var yFraction by remember {
        mutableFloatStateOf(prefs.getFloat(KEY_Y_FRAC, 0.90f).coerceIn(0f, 1f))
    }
    LaunchedEffect(resetPositionSignal) {
        if (resetPositionSignal > 0) {
            xFraction = 0.5f
            yFraction = 0.90f
            prefs.edit().putFloat(KEY_X_FRAC, 0.5f).putFloat(KEY_Y_FRAC, 0.90f).apply()
        }
    }
    var isVertical by remember {
        mutableStateOf(prefs.getBoolean(KEY_VERTICAL, false))
    }
    var isMinimized by remember {
        mutableStateOf(prefs.getBoolean(KEY_MINIMIZED, false))
    }
    var showColorPalette by remember { mutableStateOf(false) }
    var toolbarSize by remember { mutableStateOf(IntSize.Zero) }

    val activeColor = remember(activeFormat.colorHex) {
        RichTextEngine.parseHexColor(activeFormat.colorHex) ?: Color(0xFF0F172A)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val marginPx = with(density) { 12.dp.toPx() }
        val availW = (maxW - toolbarSize.width - marginPx * 2f).coerceAtLeast(1f)
        val availH = (maxH - toolbarSize.height - marginPx * 2f).coerceAtLeast(1f)
        val offsetX = (marginPx + xFraction * availW).roundToInt()
        val offsetY = (marginPx + yFraction * availH).roundToInt()

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut() + scaleOut(targetScale = 0.88f),
            modifier = Modifier
                .offset { IntOffset(offsetX, offsetY) }
                .onSizeChanged { toolbarSize = it }
        ) {
            val dragModifier = Modifier.pointerInput(availW, availH) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        xFraction = ((xFraction * availW + dragAmount.x) / availW).coerceIn(0f, 1f)
                        yFraction = ((yFraction * availH + dragAmount.y) / availH).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        prefs.edit()
                            .putFloat(KEY_X_FRAC, xFraction)
                            .putFloat(KEY_Y_FRAC, yFraction)
                            .apply()
                    }
                )
            }

            if (isMinimized) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shadowElevation = 8.dp,
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = dragModifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .clickable {
                            isMinimized = false
                            prefs.edit().putBoolean(KEY_MINIMIZED, false).apply()
                        }
                        .testTag("floating_toolbar_minimized")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.UnfoldMore,
                            contentDescription = "Mở rộng thanh công cụ nổi",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("floating_toolbar")
                ) {
                    // Quick Color Swatch Strip when expanded
                    AnimatedVisibility(
                        visible = showColorPalette,
                        enter = fadeIn() + scaleIn(initialScale = 0.92f),
                        exit = fadeOut() + scaleOut(targetScale = 0.92f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 8.dp,
                            tonalElevation = 4.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("floating_color_palette")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                quickTextColors.forEachIndexed { idx, (hex, name) ->
                                    val swatchColor = RichTextEngine.parseHexColor(hex) ?: Color.Black
                                    val selected = activeFormat.colorHex.equals(hex, ignoreCase = true)
                                    Surface(
                                        shape = CircleShape,
                                        color = swatchColor,
                                        border = BorderStroke(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f)
                                        ),
                                        shadowElevation = if (selected) 3.dp else 0.dp,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                onSelectTextColor(hex)
                                                showColorPalette = false
                                            }
                                            .testTag("floating_color_swatch_$idx")
                                    ) {}
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            showColorPalette = false
                                            onOpenMoreColors()
                                        }
                                        .testTag("floating_color_more")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreHoriz,
                                            contentDescription = "Thêm màu khác",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Main Floating Formatting Pill
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                        shadowElevation = 10.dp,
                        tonalElevation = 4.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = dragModifier
                    ) {
                        if (isVertical) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 40.dp, height = 28.dp)
                                        .testTag("floating_drag_handle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragIndicator,
                                        contentDescription = "Kéo để di chuyển thanh công cụ",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.width(30.dp))
                                FloatingFormatButton(
                                    icon = Icons.Rounded.FormatBold,
                                    contentDescription = "In đậm",
                                    selected = activeFormat.bold,
                                    onClick = onToggleBold,
                                    tag = "floating_bold"
                                )
                                FloatingFormatButton(
                                    icon = Icons.Rounded.FormatItalic,
                                    contentDescription = "In nghiêng",
                                    selected = activeFormat.italic,
                                    onClick = onToggleItalic,
                                    tag = "floating_italic"
                                )
                                FloatingFormatButton(
                                    icon = Icons.Rounded.FormatUnderlined,
                                    contentDescription = "Gạch chân",
                                    selected = activeFormat.underline,
                                    onClick = onToggleUnderline,
                                    tag = "floating_underline"
                                )
                                FloatingColorButton(
                                    activeColor = activeColor,
                                    selected = showColorPalette,
                                    onClick = { showColorPalette = !showColorPalette }
                                )
                                HorizontalDivider(modifier = Modifier.width(30.dp))
                                FloatingFormatButton(
                                    icon = Icons.Rounded.ScreenRotation,
                                    contentDescription = "Xoay ngang/dọc thanh công cụ",
                                    selected = false,
                                    onClick = {
                                        isVertical = false
                                        prefs.edit().putBoolean(KEY_VERTICAL, false).apply()
                                    },
                                    tag = "floating_toggle_orientation"
                                )
                                FloatingFormatButton(
                                    icon = Icons.Rounded.UnfoldLess,
                                    contentDescription = "Thu gọn thanh công cụ",
                                    selected = false,
                                    onClick = {
                                        showColorPalette = false
                                        isMinimized = true
                                        prefs.edit().putBoolean(KEY_MINIMIZED, true).apply()
                                    },
                                    tag = "floating_minimize"
                                )
                                FloatingFormatButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "Ẩn thanh công cụ nổi",
                                    selected = false,
                                    onClick = onClose,
                                    tag = "floating_close"
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 28.dp, height = 40.dp)
                                        .testTag("floating_drag_handle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragIndicator,
                                        contentDescription = "Kéo để di chuyển thanh công cụ",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                VerticalDivider(modifier = Modifier.height(26.dp))
                                FloatingFormatButton(
                                    icon = Icons.Rounded.FormatBold,
                                    contentDescription = "In đậm",
                                    selected = activeFormat.bold,
                                    onClick = onToggleBold,
                                    tag = "floating_bold"
                                )
                                FloatingFormatButton(
                                    icon = Icons.Rounded.FormatItalic,
                                    contentDescription = "In nghiêng",
                                    selected = activeFormat.italic,
                                    onClick = onToggleItalic,
                                    tag = "floating_italic"
                                )
                                FloatingFormatButton(
                                    icon = Icons.Rounded.FormatUnderlined,
                                    contentDescription = "Gạch chân",
                                    selected = activeFormat.underline,
                                    onClick = onToggleUnderline,
                                    tag = "floating_underline"
                                )
                                FloatingColorButton(
                                    activeColor = activeColor,
                                    selected = showColorPalette,
                                    onClick = { showColorPalette = !showColorPalette }
                                )
                                VerticalDivider(modifier = Modifier.height(26.dp))
                                FloatingFormatButton(
                                    icon = Icons.Rounded.ScreenRotation,
                                    contentDescription = "Xoay ngang/dọc thanh công cụ",
                                    selected = false,
                                    onClick = {
                                        isVertical = true
                                        prefs.edit().putBoolean(KEY_VERTICAL, true).apply()
                                    },
                                    tag = "floating_toggle_orientation"
                                )
                                FloatingFormatButton(
                                    icon = Icons.Rounded.UnfoldLess,
                                    contentDescription = "Thu gọn thanh công cụ",
                                    selected = false,
                                    onClick = {
                                        showColorPalette = false
                                        isMinimized = true
                                        prefs.edit().putBoolean(KEY_MINIMIZED, true).apply()
                                    },
                                    tag = "floating_minimize"
                                )
                                FloatingFormatButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "Ẩn thanh công cụ nổi",
                                    selected = false,
                                    onClick = onClose,
                                    tag = "floating_close"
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
private fun FloatingFormatButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier
            .size(42.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FloatingColorButton(
    activeColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier
            .size(42.dp)
            .testTag("floating_color_button")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FormatColorText,
                contentDescription = "Màu văn bản",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.height(1.dp))
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(activeColor)
            )
        }
    }
}
