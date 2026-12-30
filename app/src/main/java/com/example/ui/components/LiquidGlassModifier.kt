package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Real GPU AGSL Liquid Glass Refraction shader for Android 13+ (API 33+)
 * with crisp optical rim & touch-reactive specular fallback on API 24–32.
 *
 * Applies subtle fluid caustic shimmer, chromatic micro-refraction along the glass rim,
 * and a touch-following lens highlight without compromising legibility.
 */
private const val LIQUID_GLASS_AGSL = """
    uniform float2 iResolution;
    uniform float iTime;
    uniform float2 iTouch;
    uniform float iTouchActive;
    uniform float3 iTint;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0, 1.0));
        float aspect = iResolution.x / max(iResolution.y, 1.0);

        // Gentle caustic wave distortion across the glass pane
        float wave1 = sin((uv.x * aspect * 4.5 + iTime * 0.9) + cos(uv.y * 5.0 - iTime * 0.6));
        float wave2 = cos((uv.x * aspect * 3.0 - iTime * 0.7) + sin(uv.y * 4.2 + iTime * 0.8));
        float caustic = clamp((wave1 + wave2) * 0.25 + 0.5, 0.0, 1.0);

        // Specular edge fresnel (bright top rim, subtle bottom bounce)
        float topRim = smoothstep(0.32, 0.0, uv.y);
        float bottomRim = smoothstep(0.68, 1.0, uv.y) * 0.45;
        float rim = topRim + bottomRim;

        // Touch-reactive optical lens flare
        float2 touchUV = iTouch / max(iResolution, float2(1.0, 1.0));
        float2 d = float2((uv.x - touchUV.x) * aspect, uv.y - touchUV.y);
        float dist = length(d);
        float lens = exp(-dist * 5.2) * iTouchActive;
        float ripple = sin(dist * 26.0 - iTime * 6.0) * exp(-dist * 4.5) * iTouchActive * 0.5;

        // Subtle chromatic dispersion tint (cyan/violet edge split)
        float chroma = sin(uv.x * 6.28318 + iTime * 0.5) * 0.5 + 0.5;
        half3 dispersion = mix(half3(0.45, 0.78, 1.0), half3(0.75, 0.52, 1.0), chroma);

        half3 baseCol = mix(half3(iTint), dispersion, 0.28) * (caustic * 0.08 + rim * 0.16);
        half3 touchCol = half3(1.0, 1.0, 1.0) * (lens * 0.16 + max(ripple, 0.0) * 0.12);
        float alpha = clamp(caustic * 0.055 + rim * 0.14 + lens * 0.18 + max(ripple, 0.0) * 0.09, 0.0, 0.34);

        return half4(baseCol + touchCol, alpha);
    }
"""

fun Modifier.agslLiquidGlass(
    tintColor: Color,
    cornerRadius: Dp = 28.dp,
    borderWidth: Dp = 0.75.dp,
    interactiveTouch: Boolean = true
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "liquidGlassPhase")
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 62.8318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquidGlassTime"
    )

    var touchPos by remember { mutableStateOf(Offset.Zero) }
    var touchActive by remember { mutableStateOf(0f) }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                RuntimeShader(LIQUID_GLASS_AGSL)
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    val touchMod = if (interactiveTouch) {
        this.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                touchPos = down.position
                touchActive = 1f
                do {
                    val event = awaitPointerEvent()
                    event.changes.firstOrNull()?.let { ch ->
                        touchPos = ch.position
                    }
                } while (event.changes.any { it.pressed })
                touchActive = 0f
            }
        }
    } else {
        this
    }

    touchMod.drawWithContent {
        drawContent()
        val cr = cornerRadius.toPx()
        val strokePx = borderWidth.toPx()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            try {
                shader.setFloatUniform("iResolution", size.width, size.height)
                shader.setFloatUniform("iTime", time)
                shader.setFloatUniform("iTouch", touchPos.x, touchPos.y)
                shader.setFloatUniform("iTouchActive", touchActive)
                shader.setFloatUniform("iTint", tintColor.red, tintColor.green, tintColor.blue)
                drawRoundRect(
                    brush = ShaderBrush(shader),
                    cornerRadius = CornerRadius(cr, cr),
                    size = Size(size.width, size.height)
                )
            } catch (_: Throwable) {
                // Safe fallback draw below
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.12f), Color.Transparent, tintColor.copy(alpha = 0.06f))
                    ),
                    cornerRadius = CornerRadius(cr, cr)
                )
            }
        } else {
            // Optical frosted fallback for Android 7–12 (API 24–32)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.10f),
                        Color.Transparent,
                        tintColor.copy(alpha = 0.05f)
                    )
                ),
                cornerRadius = CornerRadius(cr, cr)
            )
            if (touchActive > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                        center = touchPos,
                        radius = size.maxDimension * 0.45f
                    ),
                    radius = size.maxDimension * 0.45f,
                    center = touchPos
                )
            }
        }

        // Crisp specular Liquid Glass rim
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.30f),
                    tintColor.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.05f)
                )
            ),
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = strokePx)
        )
    }
}
