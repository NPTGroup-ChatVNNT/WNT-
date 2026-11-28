package com.example.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Renders the signature WNT light sky-blue holographic backdrop in Light mode,
 * or a low-power midnight holographic backdrop in Dark mode.
 */
@Composable
fun WntHologramBackground(
    isDark: Boolean = LocalIsDarkTheme.current,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wnt_hologram_shimmer")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hologram_drift"
    )

    val baseBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF050A12),
                Color(0xFF091322),
                Color(0xFF060B14)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFD6EEFF), // Light sky blue top-left
                Color(0xFFEAF6FF), // Luminous airy sky blue center
                Color(0xFFCDE9FF)  // Fresh sky blue bottom-right
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            if (!isDark) {
                // Soft sky-blue & prismatic iridescent hologram blooms
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF7DD3FC).copy(alpha = 0.42f),
                            Color(0xFFBAE6FD).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(w * (0.18f + 0.10f * drift), h * (0.14f + 0.05f * drift)),
                        radius = w * 0.65f
                    ),
                    center = Offset(w * (0.18f + 0.10f * drift), h * (0.14f + 0.05f * drift)),
                    radius = w * 0.65f
                )

                // Prismatic lavender-pink hologram sheen
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE0C3FC).copy(alpha = 0.34f),
                            Color(0xFFFBCFE8).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(w * (0.86f - 0.12f * drift), h * (0.30f + 0.08f * drift)),
                        radius = w * 0.58f
                    ),
                    center = Offset(w * (0.86f - 0.12f * drift), h * (0.30f + 0.08f * drift)),
                    radius = w * 0.58f
                )

                // Iridescent aqua-mint hologram wave at lower half
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF99F6E4).copy(alpha = 0.32f),
                            Color(0xFF93C5FD).copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(w * (0.32f + 0.16f * drift), h * (0.82f - 0.06f * drift)),
                        radius = w * 0.72f
                    ),
                    center = Offset(w * (0.32f + 0.16f * drift), h * (0.82f - 0.06f * drift)),
                    radius = w * 0.72f
                )

                // Diagonal prismatic hologram ribbon sweep
                val ribbonOffset = (drift - 0.5f) * w * 0.25f
                val ribbonPath = Path().apply {
                    moveTo(-w * 0.2f + ribbonOffset, h * 0.38f)
                    lineTo(w * 1.2f + ribbonOffset, h * 0.10f)
                    lineTo(w * 1.2f + ribbonOffset, h * 0.28f)
                    lineTo(-w * 0.2f + ribbonOffset, h * 0.56f)
                    close()
                }
                drawPath(
                    path = ribbonPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.0f),
                            Color(0xFFE0F2FE).copy(alpha = 0.42f),
                            Color(0xFFDDD6FE).copy(alpha = 0.28f),
                            Color(0xFFA7F3D0).copy(alpha = 0.26f),
                            Color.White.copy(alpha = 0.0f)
                        ),
                        start = Offset(0f, h * 0.5f),
                        end = Offset(w, h * 0.15f)
                    )
                )

                // Subtle crystal hologram prism facets
                val facetStroke = Stroke(width = 1.4f)
                drawArc(
                    color = Color.White.copy(alpha = 0.36f),
                    startAngle = 190f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(w * 0.55f, -h * 0.08f),
                    size = androidx.compose.ui.geometry.Size(w * 0.7f, w * 0.7f),
                    style = facetStroke
                )
                drawArc(
                    color = Color(0xFF7DD3FC).copy(alpha = 0.30f),
                    startAngle = 10f,
                    sweepAngle = 135f,
                    useCenter = false,
                    topLeft = Offset(-w * 0.28f, h * 0.58f),
                    size = androidx.compose.ui.geometry.Size(w * 0.75f, w * 0.75f),
                    style = facetStroke
                )
            } else {
                // Ultra-low-luminance battery-saving aurora hologram in dark mode
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0EA5E9).copy(alpha = 0.14f),
                            Color(0xFF6366F1).copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(w * (0.20f + 0.08f * drift), h * 0.16f),
                        radius = w * 0.62f
                    ),
                    center = Offset(w * (0.20f + 0.08f * drift), h * 0.16f),
                    radius = w * 0.62f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2DD4BF).copy(alpha = 0.10f),
                            Color(0xFF38BDF8).copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(w * (0.80f - 0.08f * drift), h * 0.78f),
                        radius = w * 0.58f
                    ),
                    center = Offset(w * (0.80f - 0.08f * drift), h * 0.78f),
                    radius = w * 0.58f
                )
            }
        }

        content()
    }
}
