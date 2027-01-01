package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.HivaTheme
import kotlin.math.PI
import kotlin.math.sin

enum class NetworkAuraState {
    IDLE,
    HEALTHY,
    SCANNING
}

/**
 * Adaptive OLED ambient atmosphere.
 * Zero idle frames: renders a static cached radial sheen in IDLE/HEALTHY states,
 * and animates smoothly only while actively SCANNING.
 */
@Composable
fun AmbientBackdrop2027(
    auraState: NetworkAuraState = NetworkAuraState.IDLE,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val targetColor = when (auraState) {
        NetworkAuraState.SCANNING -> AppleOrange
        NetworkAuraState.HEALTHY -> AppleGreen
        NetworkAuraState.IDLE -> paletteColors.accent
    }
    val glowColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(600),
        label = "adaptiveAuraColor"
    )

    val phase = if (auraState == NetworkAuraState.SCANNING) {
        val transition = rememberInfiniteTransition(label = "ambientScanning")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ambientScanPhase"
        ).value
    } else {
        0f
    }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cy = h * 0.03f
                val alpha = if (auraState == NetworkAuraState.SCANNING) 0.11f else 0.085f
                val staticBrush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = alpha), Color.Transparent),
                    center = Offset(w * 0.5f, cy),
                    radius = w * 0.85f
                )
                onDrawBehind {
                    if (auraState == NetworkAuraState.SCANNING) {
                        val cx = w * (0.5f + 0.16f * sin(phase * 2f * PI.toFloat()))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(glowColor.copy(alpha = alpha), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = w * 0.85f
                            ),
                            radius = w * 0.85f,
                            center = Offset(cx, cy)
                        )
                    } else {
                        drawCircle(
                            brush = staticBrush,
                            radius = w * 0.85f,
                            center = Offset(w * 0.5f, cy)
                        )
                    }
                }
            }
    )
}
