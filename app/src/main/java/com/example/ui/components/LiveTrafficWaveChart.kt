package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaTheme
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStateHolder
import com.example.vpn.VpnTelemetry
import kotlin.math.PI
import kotlin.math.sin

/**
 * Real-time dual-channel oscilloscope chart & 4 KPI tiles fed strictly by sing-box CommandClient telemetry.
 * Shows a calm baseline wave when idle/disconnected (never fabricates fake speed numbers).
 */
@Composable
fun LiveTrafficWaveChart(
    telemetry: VpnTelemetry,
    onTestTunnelPing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val isConnected = telemetry.state == VpnConnectionState.CONNECTED

    val idleTransition = rememberInfiniteTransition(label = "waveIdle")
    val idlePhase by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveIdlePhase"
    )

    val downSamples = telemetry.downlinkHistory
    val upSamples = telemetry.uplinkHistory

    val maxScale = remember(downSamples, upSamples) {
        val peak = maxOf(
            downSamples.maxOrNull() ?: 0L,
            upSamples.maxOrNull() ?: 0L,
            1024L
        )
        peak.toFloat() * 1.18f
    }

    val pingColor = when {
        telemetry.tunnelLatencyMs <= 0L -> AppleTextSecondary
        telemetry.tunnelLatencyMs < 260L -> AppleGreen
        telemetry.tunnelLatencyMs < 650L -> AppleOrange
        else -> AppleRed
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .gyroMetallicSheen(
                sheenColor = if (isConnected) AppleGreen else paletteColors.sheenColor,
                cornerRadius = 24.dp,
                intensity = 0.14f
            )
            .border(
                width = 0.7.dp,
                color = if (isConnected) AppleGreen.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(24.dp)
            ),
        color = paletteColors.surface.copy(alpha = 0.92f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) AppleGreen else AppleTextTertiary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isConnected) "ترافیک زنده تونل" else "نمودار ترافیک (آماده)",
                        color = AppleTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = AppleGreen, label = "دانلود")
                    LegendDot(color = AppleTeal, label = "آپلود")
                }
            }

            // Smooth cubic-bezier waveform canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(paletteColors.background.copy(alpha = 0.52f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .padding(vertical = 8.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    // Subtle horizontal grid lines
                    val gridColor = Color.White.copy(alpha = 0.06f)
                    for (line in 0..2) {
                        val y = h * (line / 2f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 0.8.dp.toPx()
                        )
                    }

                    if (!isConnected || (downSamples.size < 2 && upSamples.size < 2)) {
                        // Calm zero-data breathing idle line
                        val path = Path()
                        val steps = 40
                        val baseY = h * 0.78f
                        for (i in 0..steps) {
                            val t = i.toFloat() / steps
                            val x = t * w
                            val y = baseY + sin(t * 2f * PI.toFloat() + idlePhase) * 2.5.dp.toPx()
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = paletteColors.accent.copy(alpha = 0.35f),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        return@Canvas
                    }

                    fun drawChannel(samples: List<Long>, strokeColor: Color, fillArea: Boolean) {
                        if (samples.isEmpty()) return
                        val padded = if (samples.size == 1) listOf(0L, samples[0]) else samples
                        val stepX = if (padded.size > 1) w / (padded.size - 1).toFloat() else w
                        val pts = padded.mapIndexed { idx, value ->
                            val ratio = (value.toFloat() / maxScale).coerceIn(0f, 1f)
                            Offset(
                                x = idx * stepX,
                                y = h - (ratio * (h - 4.dp.toPx())) - 2.dp.toPx()
                            )
                        }

                        val linePath = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 0 until pts.size - 1) {
                                val p0 = pts[i]
                                val p1 = pts[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                        }

                        if (fillArea) {
                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(pts.last().x, h)
                                lineTo(pts.first().x, h)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        strokeColor.copy(alpha = 0.34f),
                                        strokeColor.copy(alpha = 0.02f)
                                    ),
                                    startY = 0f,
                                    endY = h
                                )
                            )
                        }

                        drawPath(
                            path = linePath,
                            color = strokeColor,
                            style = Stroke(
                                width = if (fillArea) 2.2.dp.toPx() else 1.7.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Glowing head point
                        val last = pts.last()
                        drawCircle(
                            color = strokeColor.copy(alpha = 0.32f),
                            radius = 5.5.dp.toPx(),
                            center = last
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 2.2.dp.toPx(),
                            center = last
                        )
                    }

                    drawChannel(upSamples, AppleTeal, fillArea = false)
                    drawChannel(downSamples, AppleGreen, fillArea = true)
                }
            }

            // 2x2 Glass KPI Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrafficKpiTile(
                    icon = Icons.Rounded.ArrowDownward,
                    iconTint = AppleGreen,
                    label = "دانلود زنده",
                    value = if (isConnected) VpnStateHolder.formatRate(telemetry.downlinkBytesPerSec) else "0 B/s",
                    subValue = if (telemetry.peakDownlinkBps > 0L) "اوج ${VpnStateHolder.formatRate(telemetry.peakDownlinkBps)}" else "کل ${VpnStateHolder.formatBytes(telemetry.downlinkTotalBytes)}",
                    modifier = Modifier.weight(1f)
                )
                TrafficKpiTile(
                    icon = Icons.Rounded.ArrowUpward,
                    iconTint = AppleTeal,
                    label = "آپلود زنده",
                    value = if (isConnected) VpnStateHolder.formatRate(telemetry.uplinkBytesPerSec) else "0 B/s",
                    subValue = "کل ${VpnStateHolder.formatBytes(telemetry.uplinkTotalBytes)}",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrafficKpiTile(
                    icon = Icons.Rounded.Hub,
                    iconTint = paletteColors.accent,
                    label = "اتصالات فعال",
                    value = if (isConnected) "${telemetry.connectionsCount}" else "0",
                    subValue = if (telemetry.isAutoMode) "${telemetry.activeGroupSize} نود هوشمند" else "تونل اختصاصی",
                    modifier = Modifier.weight(1f)
                )

                val pingInteraction = remember { MutableInteractionSource() }
                TrafficKpiTile(
                    icon = Icons.Rounded.Speed,
                    iconTint = pingColor,
                    label = "پینگ تونل",
                    value = when {
                        telemetry.isTestingTunnel -> "..."
                        telemetry.tunnelLatencyMs > 0L -> "${telemetry.tunnelLatencyMs} ms"
                        else -> "--"
                    },
                    subValue = if (isConnected) "برای تست لمس کنید" else "پس از اتصال",
                    isLoading = telemetry.isTestingTunnel,
                    valueColor = pingColor,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .liquidSpringScale(pingInteraction, pressedScale = 0.95f, enabled = isConnected && !telemetry.isTestingTunnel)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            enabled = isConnected && !telemetry.isTestingTunnel,
                            interactionSource = pingInteraction,
                            indication = ripple(color = pingColor.copy(alpha = 0.25f)),
                            onClick = {
                                haptics.tap()
                                onTestTunnelPing()
                            }
                        )
                        .testTag("home_tunnel_ping_tile")
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = AppleTextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TrafficKpiTile(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    subValue: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    valueColor: Color = AppleTextPrimary
) {
    val paletteColors = HivaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(paletteColors.surfaceElevated.copy(alpha = 0.78f))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.6.dp,
                    color = iconTint
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                color = AppleTextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = value,
            color = valueColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subValue,
            color = AppleTextTertiary,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
