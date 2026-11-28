package com.example.ui.slides

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.PresentationDeck
import com.example.model.SlideTransitionType
import kotlinx.coroutines.delay

@Composable
fun SlideshowPresenterOverlay(
    deck: PresentationDeck,
    initialIndex: Int,
    onExit: () -> Unit
) {
    var currentIdx by remember { mutableIntStateOf(initialIndex.coerceIn(0, deck.slides.lastIndex)) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var showNotes by remember { mutableStateOf(true) }
    var penMode by remember { mutableStateOf(false) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    LaunchedEffect(currentIdx) {
        strokes.clear()
        activeStroke = emptyList()
    }

    val slide = deck.slides[currentIdx.coerceIn(0, deck.slides.lastIndex)]
    val timerText = remember(elapsedSeconds) {
        val m = elapsedSeconds / 60
        val s = elapsedSeconds % 60
        String.format("%02d:%02d", m, s)
    }

    fun goNext() {
        if (currentIdx < deck.slides.lastIndex) currentIdx++
    }

    fun goPrev() {
        if (currentIdx > 0) currentIdx--
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Presenter Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(15.dp))
                            Text(text = timerText, color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text(
                        text = "${deck.title} • ${currentIdx + 1}/${deck.slides.size}",
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { penMode = !penMode },
                        modifier = Modifier.testTag("presenter_pen_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = if (penMode) "Tắt bút vẽ" else "Bật bút vẽ trình chiếu",
                            tint = if (penMode) Color(0xFFF87171) else Color.White
                        )
                    }
                    if (strokes.isNotEmpty()) {
                        IconButton(onClick = { strokes.clear() }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Xóa nét vẽ",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = { showNotes = !showNotes }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Notes,
                            contentDescription = "Ẩn/hiện ghi chú diễn giả",
                            tint = if (showNotes) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.7f)
                        )
                    }
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("presenter_exit_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Thoát trình chiếu", tint = Color.White)
                    }
                }
            }

            // Animated Slide Stage + Swipe + Ink Annotation Canvas
            var dragAccumulator by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        if (!penMode) {
                            Modifier
                                .pointerInput(currentIdx, deck.slides.size) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragAccumulator = 0f },
                                        onHorizontalDrag = { _, dragAmount -> dragAccumulator += dragAmount },
                                        onDragEnd = {
                                            if (dragAccumulator < -75f) goNext()
                                            else if (dragAccumulator > 75f) goPrev()
                                            dragAccumulator = 0f
                                        }
                                    )
                                }
                                .pointerInput(currentIdx, deck.slides.size) {
                                    detectTapGestures { offset ->
                                        if (offset.x < size.width * 0.25f) goPrev()
                                        else goNext()
                                    }
                                }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = currentIdx,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        val targetSlide = deck.slides[targetState.coerceIn(0, deck.slides.lastIndex)]
                        when (targetSlide.transition) {
                            SlideTransitionType.NONE -> EnterTransition.None togetherWith ExitTransition.None
                            SlideTransitionType.FADE -> fadeIn(tween(340)) togetherWith fadeOut(tween(260))
                            SlideTransitionType.ZOOM -> (scaleIn(initialScale = 0.86f, animationSpec = tween(320)) + fadeIn(tween(280))) togetherWith
                                (scaleOut(targetScale = 1.06f, animationSpec = tween(240)) + fadeOut(tween(220)))
                            SlideTransitionType.SLIDE_HORIZONTAL -> {
                                if (forward) {
                                    (slideInHorizontally(tween(320)) { it / 2 } + fadeIn(tween(240))) togetherWith
                                        (slideOutHorizontally(tween(260)) { -it / 3 } + fadeOut(tween(200)))
                                } else {
                                    (slideInHorizontally(tween(320)) { -it / 2 } + fadeIn(tween(240))) togetherWith
                                        (slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(200)))
                                }
                            }
                        }
                    },
                    label = "slide_presenter_transition"
                ) { idx ->
                    val displaySlide = deck.slides[idx.coerceIn(0, deck.slides.lastIndex)]
                    Box(
                        modifier = Modifier
                            .widthIn(max = 920.dp)
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        SlideCanvasView(
                            slide = displaySlide,
                            theme = deck.theme,
                            slideNumber = idx + 1,
                            totalSlides = deck.slides.size,
                            showSlideNumbers = deck.showSlideNumbers,
                            showHeaderBar = deck.showHeaderBar,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Ink Annotation Layer
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (penMode) {
                                        Modifier.pointerInput(idx) {
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    activeStroke = listOf(start)
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    activeStroke = activeStroke + change.position
                                                },
                                                onDragEnd = {
                                                    if (activeStroke.size > 1) {
                                                        strokes.add(activeStroke)
                                                    }
                                                    activeStroke = emptyList()
                                                },
                                                onDragCancel = {
                                                    activeStroke = emptyList()
                                                }
                                            )
                                        }
                                    } else Modifier
                                )
                        ) {
                            val strokeStyle = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            val allPaths = strokes + listOfNotNull(activeStroke.takeIf { it.size > 1 })
                            allPaths.forEach { pts ->
                                if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) {
                                            lineTo(pts[i].x, pts[i].y)
                                        }
                                    }
                                    drawPath(path = path, color = Color(0xFFEF4444), style = strokeStyle)
                                }
                            }
                        }
                    }
                }
            }

            if (showNotes && slide.speakerNotes.isNotBlank()) {
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Ghi chú: ${slide.speakerNotes}",
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
            }

            // Bottom Navigation Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    enabled = currentIdx > 0,
                    onClick = ::goPrev
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.NavigateBefore,
                        contentDescription = "Trang trước",
                        tint = if (currentIdx > 0) Color.White else Color.Gray,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(Modifier.width(18.dp))
                Text(
                    text = "${currentIdx + 1} / ${deck.slides.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(18.dp))
                IconButton(
                    enabled = currentIdx < deck.slides.lastIndex,
                    onClick = ::goNext
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.NavigateNext,
                        contentDescription = "Trang tiếp",
                        tint = if (currentIdx < deck.slides.lastIndex) Color.White else Color.Gray,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }
    }
}
