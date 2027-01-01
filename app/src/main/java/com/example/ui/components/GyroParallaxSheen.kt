package com.example.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Stable
data class DeviceTilt(
    val x: Float = 0f,
    val y: Float = 0f,
    val isHardwareActive: Boolean = false
)

/**
 * Lightweight, zero-idle-cost metallic specular rim & sheen.
 * Replaces per-card accelerometer listeners and infinite idle drift animations
 * so scrolling cards render zero frames when idle.
 */
fun Modifier.gyroMetallicSheen(
    sheenColor: Color = Color.White,
    cornerRadius: Dp = 24.dp,
    intensity: Float = 0.22f,
    showRim: Boolean = true
): Modifier = this.drawWithCache {
    val cr = cornerRadius.toPx()
    val corner = CornerRadius(cr, cr)
    val strokePx = 0.85.dp.toPx()
    val radialBrush = Brush.radialGradient(
        colors = listOf(
            sheenColor.copy(alpha = intensity * 0.42f),
            Color.White.copy(alpha = intensity * 0.08f),
            Color.Transparent
        ),
        center = Offset(size.width * 0.22f, size.height * 0.14f),
        radius = size.maxDimension * 0.72f
    )
    val rimBrush = if (showRim) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = intensity * 0.95f),
                sheenColor.copy(alpha = intensity * 0.30f),
                Color.Transparent,
                sheenColor.copy(alpha = intensity * 0.18f)
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
    } else null

    onDrawWithContent {
        drawContent()
        drawRoundRect(brush = radialBrush, cornerRadius = corner)
        if (rimBrush != null) {
            drawRoundRect(brush = rimBrush, cornerRadius = corner, style = Stroke(width = strokePx))
        }
    }
}
