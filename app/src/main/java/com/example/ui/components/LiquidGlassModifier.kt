package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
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
 * Navigation-layer Liquid Glass effect (API 33+ AGSL shader, frosted fallback on API 24–32).
 * Zero infinite idle animations: shader renders statically until the user actually touches it,
 * and brushes are cached via drawWithCache to eliminate per-frame allocations.
 */
private const val LIQUID_GLASS_AGSL = """
    uniform float2 iResolution;
    uniform float2 iTouch;
    uniform float iTouchActive;
    uniform float3 iTint;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0, 1.0));
        float aspect = iResolution.x / max(iResolution.y, 1.0);

        float topRim = smoothstep(0.32, 0.0, uv.y);
        float bottomRim = smoothstep(0.68, 1.0, uv.y) * 0.45;
        float rim = topRim + bottomRim;

        float2 touchUV = iTouch / max(iResolution, float2(1.0, 1.0));
        float2 d = float2((uv.x - touchUV.x) * aspect, uv.y - touchUV.y);
        float dist = length(d);
        float lens = exp(-dist * 5.2) * iTouchActive;

        half3 dispersion = mix(half3(0.45, 0.78, 1.0), half3(0.75, 0.52, 1.0), uv.x);
        half3 baseCol = mix(half3(iTint), dispersion, 0.25) * (rim * 0.16);
        half3 touchCol = half3(1.0, 1.0, 1.0) * (lens * 0.18);
        float alpha = clamp(rim * 0.14 + lens * 0.18, 0.0, 0.32);

        return half4(baseCol + touchCol, alpha);
    }
"""

fun Modifier.agslLiquidGlass(
    tintColor: Color,
    cornerRadius: Dp = 28.dp,
    borderWidth: Dp = 0.75.dp,
    interactiveTouch: Boolean = true
): Modifier = composed {
    var touchPos by remember { mutableStateOf(Offset.Zero) }
    var touchActive by remember { mutableFloatStateOf(0f) }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val shaderBrush = remember(shader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            runCatching { ShaderBrush(shader) }.getOrNull()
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

    touchMod.drawWithCache {
        val cr = cornerRadius.toPx()
        val corner = CornerRadius(cr, cr)
        val strokePx = borderWidth.toPx()
        val frostedBrush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.10f),
                Color.Transparent,
                tintColor.copy(alpha = 0.05f)
            )
        )
        val rimBrush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.28f),
                tintColor.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.05f)
            )
        )

        onDrawWithContent {
            drawContent()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && shaderBrush != null) {
                try {
                    shader.setFloatUniform("iResolution", size.width, size.height)
                    shader.setFloatUniform("iTouch", touchPos.x, touchPos.y)
                    shader.setFloatUniform("iTouchActive", touchActive)
                    shader.setFloatUniform("iTint", tintColor.red, tintColor.green, tintColor.blue)
                    drawRoundRect(
                        brush = shaderBrush,
                        cornerRadius = corner,
                        size = Size(size.width, size.height)
                    )
                } catch (_: Throwable) {
                    drawRoundRect(brush = frostedBrush, cornerRadius = corner)
                }
            } else {
                drawRoundRect(brush = frostedBrush, cornerRadius = corner)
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
            drawRoundRect(
                brush = rimBrush,
                cornerRadius = corner,
                style = Stroke(width = strokePx)
            )
        }
    }
}
