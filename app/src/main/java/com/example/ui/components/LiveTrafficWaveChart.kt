package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.HivaMonoFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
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
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/**
 * Real-time dual-channel Cyber Oscilloscope deck & 4 KPI tiles fed strictly by sing-box CommandClient telemetry.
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

    val idlePhase: Float
    val scanX: Float
    if (isConnected) {
        val activeTransition = rememberInfiniteTransition(label = "waveActive")
        val aPhase by activeTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waveIdlePhase"
        )
        val aScanX by activeTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waveScanX"
        )
        idlePhase = aPhase
        scanX = aScanX
    } else {
        idlePhase = 0f
        scanX = 0f
    }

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

    val frameAccent = if (isConnected) AppleGreen else paletteColors.accent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF04080D).copy(alpha = 0.94f))
            .gyroMetallicSheen(
                sheenColor = frameAccent,
                cornerRadius = 24.dp,
                intensity = 0.16f
            )
            .border(
                width = 0.8.dp,
                color = if (isConnected) AppleGreen.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(
                color = frameAccent.copy(alpha = if (isConnected) 0.72f else 0.34f),
                cornerLength = 13.dp,
                strokeWidth = 1.6.dp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Classified Monospace Tag + Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isConnected) {
                        BreathingStatusDot(color = AppleGreen, size = 7.dp, isActive = true)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(AppleTextTertiary)
                        )
                    }
                    val srcSuffix = telemetry.speedSource.takeIf { it.isNotBlank() && isConnected }?.let { " • $it" }.orEmpty()
                    Text(
                        text = if (isConnected) "زنده$srcSuffix" else "در انتظار اتصال",
                        color = if (isConnected) AppleGreen else AppleTextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = HivaMonoFontFamily,
                        letterSpacing = 0.8.sp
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

            // Twin Animated Radial Cyber Speedometer Arcs (logarithmic scale for crisp KB/s & MB/s response)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RadialSpeedGaugeCard(
                    label = "سرعت دانلود",
                    bps = if (isConnected) telemetry.downlinkBytesPerSec else 0L,
                    subText = if (telemetry.peakDownlinkBps > 0L) "اوج ${VpnStateHolder.formatRate(telemetry.peakDownlinkBps)}" else "کل ${VpnStateHolder.formatBytes(telemetry.downlinkTotalBytes)}",
                    accent = AppleGreen,
                    isLive = isConnected,
                    modifier = Modifier.weight(1f).testTag("home_download_speed_gauge")
                )
                RadialSpeedGaugeCard(
                    label = "سرعت آپلود",
                    bps = if (isConnected) telemetry.uplinkBytesPerSec else 0L,
                    subText = if (telemetry.peakUplinkBps > 0L) "اوج ${VpnStateHolder.formatRate(telemetry.peakUplinkBps)}" else "کل ${VpnStateHolder.formatBytes(telemetry.uplinkTotalBytes)}",
                    accent = AppleTeal,
                    isLive = isConnected,
                    modifier = Modifier.weight(1f).testTag("home_upload_speed_gauge")
                )
            }

            // Smooth dual-channel cubic-bezier oscilloscope canvas with reticle grid
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF020508))
                    .border(
                        width = 0.6.dp,
                        color = if (isConnected) AppleGreen.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .padding(vertical = 8.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    // Horizontal & vertical tactical oscilloscope reticle grid
                    val gridColor = frameAccent.copy(alpha = 0.08f)
                    for (line in 0..2) {
                        val y = h * (line / 2f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 0.7.dp.toPx()
                        )
                    }
                    for (col in 1..5) {
                        val x = w * (col / 6f)
                        drawLine(
                            color = gridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 0.6.dp.toPx()
                        )
                    }

                    // Sweeping vertical CRT beam while connected
                    if (isConnected) {
                        val sx = w * scanX
                        drawLine(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, AppleGreen.copy(alpha = 0.28f), Color.Transparent)
                            ),
                            start = Offset(sx, 0f),
                            end = Offset(sx, h),
                            strokeWidth = 1.6.dp.toPx()
                        )
                    }

                    if (!isConnected || (downSamples.size < 2 && upSamples.size < 2)) {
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
                            color = paletteColors.accent.copy(alpha = 0.42f),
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
                                        strokeColor.copy(alpha = 0.36f),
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

                        val last = pts.last()
                        drawCircle(
                            color = strokeColor.copy(alpha = 0.36f),
                            radius = 6.dp.toPx(),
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

            // 2x2 Dark Glass Cyber KPI Tiles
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
private fun RadialSpeedGaugeCard(
    label: String,
    bps: Long,
    subText: String,
    accent: Color,
    isLive: Boolean,
    modifier: Modifier = Modifier
) {
    // Logarithmic normalization so 10 KB/s, 500 KB/s, and 20 MB/s all show vivid, meaningful needle deflection
    val targetFraction = remember(bps, isLive) {
        if (!isLive || bps <= 0L) 0f
        else (ln(1.0 + bps.toDouble() / 1024.0) / ln(1.0 + 30_720.0)).toFloat().coerceIn(0.04f, 1f)
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "speedGaugeArc"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF070E16).copy(alpha = 0.94f))
            .border(0.7.dp, accent.copy(alpha = if (isLive) 0.36f else 0.14f), RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(92.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val strokeW = 7.dp.toPx()
                val pad = strokeW / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                val topLeft = Offset(pad, pad)
                val startAngle = 140f
                val maxSweep = 260f

                // Track arc
                drawArc(
                    color = Color.White.copy(alpha = 0.09f),
                    startAngle = startAngle,
                    sweepAngle = maxSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Active neon arc
                val activeSweep = maxSweep * animatedFraction
                if (activeSweep > 1f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(accent.copy(alpha = 0.55f), accent, Color.White.copy(alpha = 0.9f), accent),
                            center = center
                        ),
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    // Glowing photon head dot
                    val headRad = Math.toRadians((startAngle + activeSweep).toDouble())
                    val r = arcSize.width / 2f
                    val hx = center.x + cos(headRad).toFloat() * r
                    val hy = center.y + sin(headRad).toFloat() * r
                    drawCircle(
                        color = accent.copy(alpha = 0.45f),
                        radius = 6.dp.toPx(),
                        center = Offset(hx, hy)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.4.dp.toPx(),
                        center = Offset(hx, hy)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isLive) VpnStateHolder.formatRate(bps) else "0 B/s",
                    color = if (isLive && bps > 0L) AppleTextPrimary else AppleTextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = HivaMonoFontFamily,
                    style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                    maxLines = 1
                )
                Text(
                    text = label,
                    color = accent,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subText,
            color = AppleTextTertiary,
            fontSize = 9.sp,
            fontFamily = HivaMonoFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0A111B).copy(alpha = 0.92f))
            .border(0.7.dp, iconTint.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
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
            fontWeight = FontWeight.Black,
            fontFamily = HivaMonoFontFamily,
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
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
