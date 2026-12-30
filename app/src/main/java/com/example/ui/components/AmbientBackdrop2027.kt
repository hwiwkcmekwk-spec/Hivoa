package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
 * Adaptive iOS OLED ambient atmosphere.
 * Whisper-soft zenith sheen that smoothly shifts its undertone based on real network state:
 * - IDLE: active palette accent (Sapphire / Emerald / Titanium)
 * - HEALTHY: subtle Emerald glow when fast alive nodes exist
 * - SCANNING: warm Amber glow while testing/syncing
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
        animationSpec = tween(900),
        label = "adaptiveAuraColor"
    )

    val transition = rememberInfiniteTransition(label = "iosAmbient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "iosAmbientPhase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val angle = phase * 2f * PI.toFloat()

        // Whisper-soft top glow reacting to live network state
        val cx = w * (0.5f + 0.16f * sin(angle))
        val cy = h * 0.03f
        val alpha = if (auraState == NetworkAuraState.SCANNING) 0.11f else 0.085f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = alpha),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(cx, cy)
        )
    }
}
