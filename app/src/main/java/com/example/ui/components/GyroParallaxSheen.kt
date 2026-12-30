package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

data class DeviceTilt(
    val x: Float = 0f, // normalized -1..1 (left/right)
    val y: Float = 0f, // normalized -1..1 (up/down)
    val isHardwareActive: Boolean = false
)

/**
 * Hardware tilt observer using TYPE_ACCELEROMETER (zero permissions, universally present).
 * Remaps axes strictly using DisplayManager per modern Android guidelines (API 24–37+).
 */
@Composable
fun rememberDeviceTilt(): State<DeviceTilt> {
    val context = LocalContext.current
    val tiltState = remember { mutableStateOf(DeviceTilt()) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            onDispose { }
        } else {
            var smoothX = 0f
            var smoothY = 0f

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val ax = event.values[0]
                    val ay = event.values[1]
                    val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                        ?: Surface.ROTATION_0

                    val (rx, ry) = when (rotation) {
                        Surface.ROTATION_90 -> -ay to ax
                        Surface.ROTATION_180 -> -ax to -ay
                        Surface.ROTATION_270 -> ay to -ax
                        else -> ax to ay
                    }

                    // Normalize roughly around ±5 m/s² so gentle wrist tilts sweep sheen smoothly
                    val targetX = (-rx / 5.5f).coerceIn(-1f, 1f)
                    val targetY = (ry / 5.5f - 0.55f).coerceIn(-1f, 1f)
                    smoothX += (targetX - smoothX) * 0.14f
                    smoothY += (targetY - smoothY) * 0.14f
                    tiltState.value = DeviceTilt(x = smoothX, y = smoothY, isHardwareActive = true)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }

            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    return tiltState
}

/**
 * Apple Card–style metallic specular sheen driven by phone tilt
 * (with calm ambient drift fallback when stationary/unavailable).
 */
fun Modifier.gyroMetallicSheen(
    sheenColor: Color = Color.White,
    cornerRadius: Dp = 24.dp,
    intensity: Float = 0.22f,
    showRim: Boolean = true
): Modifier = composed {
    val tilt by rememberDeviceTilt()
    val transition = rememberInfiniteTransition(label = "gyroFallbackDrift")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gyroDriftPhase"
    )

    this.drawWithContent {
        drawContent()
        val cr = cornerRadius.toPx()
        val nx = if (tilt.isHardwareActive) (tilt.x * 0.5f + 0.5f) else (0.5f + 0.35f * sin(drift * 2f * PI.toFloat()))
        val ny = if (tilt.isHardwareActive) (tilt.y * 0.5f + 0.5f) else (0.28f + 0.18f * sin(drift * 4f * PI.toFloat()))
        val center = Offset(size.width * nx.coerceIn(0f, 1f), size.height * ny.coerceIn(0f, 1f))

        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    sheenColor.copy(alpha = intensity * 0.55f),
                    Color.White.copy(alpha = intensity * 0.12f),
                    Color.Transparent
                ),
                center = center,
                radius = size.maxDimension * 0.72f
            ),
            cornerRadius = CornerRadius(cr, cr)
        )

        if (showRim) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = intensity * 1.1f),
                        sheenColor.copy(alpha = intensity * 0.35f),
                        Color.Transparent,
                        sheenColor.copy(alpha = intensity * 0.22f)
                    ),
                    start = Offset(size.width * (1f - nx), 0f),
                    end = Offset(size.width * nx, size.height)
                ),
                cornerRadius = CornerRadius(cr, cr),
                style = Stroke(width = 0.85.dp.toPx())
            )
        }
    }
}
