package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView

/**
 * Tactile iOS/Linear-inspired micro-haptics synchronized with UI physics.
 * Works safely across Android API 24–36 with zero extra permissions.
 */
class LuxuryHaptics(private val perform: (Int) -> Unit) {
    /** Ultra-crisp mechanical tick (tab switch, sparkline scrub point, palette change). */
    fun tick() {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        perform(flag)
    }

    /** Soft glass tap (buttons, chips, card press). */
    fun tap() {
        perform(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    /** Satisfying lock-in confirmation (copy success, sync complete, test done). */
    fun confirm() {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        perform(flag)
    }

    /** Subtle warning/reject pulse (delete or error). */
    fun reject() {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        perform(flag)
    }
}

@Composable
fun rememberLuxuryHaptics(): LuxuryHaptics {
    val view = LocalView.current
    return remember(view) {
        LuxuryHaptics { constant ->
            try {
                view.performHapticFeedback(constant)
            } catch (_: Exception) {
                try {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                } catch (_: Exception) {}
            }
        }
    }
}

/**
 * Liquid spring squish-and-rebound modifier synced to an existing [interactionSource].
 */
fun Modifier.liquidSpringScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = if (pressed) Spring.DampingRatioNoBouncy else 0.52f,
            stiffness = if (pressed) Spring.StiffnessHigh else 460f
        ),
        label = "liquidSpringScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
