package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiPurple
import com.example.ui.theme.HivaTheme
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStateHolder
import com.example.vpn.VpnTelemetry

/**
 * Single real protocol count segment for the live cluster spectrum bar.
 */
data class ClusterProtocolSegment(
    val label: String,
    val count: Int,
    val color: Color
)

/**
 * Centerpiece Cyber-Ops Global Proxy Cluster Matrix Hero Card.
 * Features rotating orbital radar sweep around the real health % ring,
 * CRT laser scanline, HUD targeting corners, 3-column bento KPI tiles,
 * and live segmented protocol distribution spectrum.
 */
@Composable
fun ClusterHealthHeroCard(
    total: Int,
    alive: Int,
    bestPingMs: Long,
    geminiReady: Int,
    healthRatio: Float,
    protocolSegments: List<ClusterProtocolSegment>,
    isExtracting: Boolean,
    isTesting: Boolean,
    sourceCount: Int,
    onSmartSync: () -> Unit,
    onOpenExtractor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val isClusterActive = isTesting || isExtracting
    val radarAngle: Float
    val counterOrbit: Float
    val scanY: Float
    if (isClusterActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "clusterHeroMotion")
        val aRadar by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "clusterRadarAngle"
        )
        val aCounter by infiniteTransition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "clusterCounterOrbit"
        )
        val aScanY by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isExtracting) 2000 else 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "clusterScanY"
        )
        radarAngle = aRadar
        counterOrbit = aCounter
        scanY = aScanY
    } else {
        radarAngle = 0f
        counterOrbit = 0f
        scanY = -1f
    }
    val animatedRatio by animateFloatAsState(
        targetValue = healthRatio.coerceIn(0f, 1f),
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "clusterHealthRatio"
    )

    val statusColor = when {
        isTesting || isExtracting -> AppleTeal
        alive > 0 && healthRatio >= 0.35f -> AppleGreen
        alive > 0 -> paletteColors.accent
        else -> paletteColors.accent
    }

    val activeSegments = remember(protocolSegments) {
        protocolSegments.filter { it.count > 0 }
    }
    val segmentSum = remember(activeSegments) {
        activeSegments.sumOf { it.count }.coerceAtLeast(1)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF04080D).copy(alpha = 0.94f))
            .gyroMetallicSheen(
                sheenColor = statusColor,
                cornerRadius = 26.dp,
                intensity = 0.22f
            )
            .border(
                width = 0.9.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        statusColor.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.12f),
                        paletteColors.secondaryAccent.copy(alpha = 0.42f)
                    )
                ),
                shape = RoundedCornerShape(26.dp)
            )
    ) {
        // Subtle sweeping CRT scanline + HUD corner targeting brackets
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            // Soft spotlight bloom behind gauge
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        statusColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.2f, h * 0.42f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.2f, h * 0.42f)
            )

            // Horizontal laser scanline (active scan/sync only)
            if (isClusterActive && scanY >= 0f) {
                val ly = h * scanY
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            statusColor.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.34f),
                            statusColor.copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, ly),
                    end = Offset(w, ly),
                    strokeWidth = 1.dp.toPx()
                )
            }

            drawHudCorners(
                color = statusColor.copy(alpha = 0.78f),
                cornerLength = 16.dp,
                strokeWidth = 2.dp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            // 1. Classified Cluster Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    BreathingStatusDot(color = statusColor, size = 7.dp, isActive = isClusterActive)
                    Text(
                        text = when {
                            isExtracting -> "HARVEST // SYNCING"
                            isTesting -> "SONAR // PROBING"
                            else -> "CLUSTER // PROXY_MATRIX"
                        },
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.9.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.13f))
                        .border(0.6.dp, statusColor.copy(alpha = 0.40f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "ONLINE: $alive/$total",
                        color = if (alive > 0) statusColor else AppleTextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // 2. Radar Health Gauge + 3-Column Cyber Bento KPIs
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(84.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerR = size.minDimension / 2f - 2.dp.toPx()
                        val ringR = outerR - 8.dp.toPx()
                        val strokeW = 5.5.dp.toPx()

                        // Counter-rotating dashed outer reticle
                        rotate(counterOrbit, pivot = center) {
                            drawCircle(
                                color = statusColor.copy(alpha = 0.30f),
                                radius = outerR,
                                center = center,
                                style = Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                )
                            )
                        }

                        // Rotating radar sweep arc
                        rotate(radarAngle, pivot = center) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        statusColor.copy(alpha = 0.08f),
                                        statusColor.copy(alpha = 0.55f)
                                    ),
                                    center = center
                                ),
                                startAngle = 0f,
                                sweepAngle = 80f,
                                useCenter = false,
                                topLeft = Offset(center.x - outerR, center.y - outerR),
                                size = Size(outerR * 2f, outerR * 2f),
                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        // Background track ring
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = ringR,
                            center = center,
                            style = Stroke(width = strokeW)
                        )

                        // Real health ratio arc
                        val sweep = if (total == 0) 0f
                        else (animatedRatio * 360f).coerceAtLeast(if (alive > 0) 14f else 0f)
                        if (sweep > 0f) {
                            drawArc(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        statusColor,
                                        paletteColors.secondaryAccent
                                    )
                                ),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(center.x - ringR, center.y - ringR),
                                size = Size(ringR * 2f, ringR * 2f),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${(animatedRatio * 100).toInt()}%",
                            color = AppleTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                        Text(
                            text = "سلامت",
                            color = AppleTextSecondary,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // 3-Column Bento KPI Trio
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ClusterKpiTile(
                        label = "بهترین پینگ",
                        value = if (bestPingMs > 0) "${bestPingMs}ms" else "--",
                        accent = if (bestPingMs in 1..250) AppleGreen else if (bestPingMs > 250) AppleOrange else AppleTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    ClusterKpiTile(
                        label = "سرور سالم",
                        value = "$alive/$total",
                        accent = if (alive > 0) AppleTeal else AppleTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    ClusterKpiTile(
                        label = "Gemini",
                        value = "$geminiReady",
                        accent = if (geminiReady > 0) GeminiPurple else AppleTextSecondary,
                        modifier = Modifier.weight(0.84f)
                    )
                }
            }

            // 3. Live Protocol Distribution Spectrum Bar
            if (activeSegments.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f)),
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                    ) {
                        activeSegments.forEach { seg ->
                            val weight = (seg.count.toFloat() / segmentSum.toFloat()).coerceAtLeast(0.03f)
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .background(seg.color)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeSegments.take(5).forEach { seg ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(seg.color)
                                )
                                Text(
                                    text = "${seg.label} ${seg.count}",
                                    color = AppleTextSecondary,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 4. Primary Action Row (Preserving exact testTags!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LuxuryButton(
                    text = if (isExtracting) "در حال همگام‌سازی..." else "دریافت هوشمند از $sourceCount منبع",
                    onClick = onSmartSync,
                    icon = Icons.Rounded.CloudSync,
                    isLoading = isExtracting,
                    enabled = !isExtracting,
                    containerColor = paletteColors.accent,
                    contentColor = paletteColors.onAccent,
                    height = 46.dp,
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_smart_sync_button")
                )

                val repoInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptics.tap()
                        onOpenExtractor()
                    },
                    shape = CircleShape,
                    color = Color(0xFF0C1420),
                    interactionSource = repoInteraction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidSpringScale(repoInteraction, pressedScale = 0.94f)
                        .height(46.dp)
                        .border(0.8.dp, paletteColors.secondaryAccent.copy(alpha = 0.42f), CircleShape)
                        .testTag("hero_open_extractor_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = "مخازن",
                            tint = paletteColors.secondaryAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "مخازن",
                            color = AppleTextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClusterKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xFF0B121D).copy(alpha = 0.92f))
            .border(0.7.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(15.dp))
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Text(
            text = label,
            color = AppleTextSecondary,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact live banner shown inside the Servers matrix while the encrypted tunnel is active.
 * Displays 100% real active node, protocol, tunnel latency, and downlink/uplink speed.
 */
@Composable
fun LiveTunnelActiveStrip(
    telemetry: VpnTelemetry,
    modifier: Modifier = Modifier
) {
    val isConnected = telemetry.state == VpnConnectionState.CONNECTED
    val accent = if (isConnected) AppleGreen else AppleOrange

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.16f),
                        Color(0xFF060C14).copy(alpha = 0.95f)
                    )
                )
            )
            .border(0.8.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("live_tunnel_strip")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        BreathingStatusDot(color = accent, size = 6.dp, isActive = true)
                        Text(
                            text = if (isConnected) "TUNNEL ACTIVE" else "CONNECTING...",
                            color = accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.7.sp
                        )
                        if (isConnected && telemetry.tunnelLatencyMs > 0) {
                            Text(
                                text = "• ${telemetry.tunnelLatencyMs}ms",
                                color = AppleTextSecondary,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Text(
                        text = "${telemetry.activeFlag} ${telemetry.activeName.ifBlank { telemetry.activeServer }}",
                        color = AppleTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isConnected) {
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "دانلود",
                            tint = AppleGreen,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = VpnStateHolder.formatRate(telemetry.downlinkBytesPerSec),
                            color = AppleTextPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "آپلود",
                            tint = AppleTeal,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = VpnStateHolder.formatRate(telemetry.uplinkBytesPerSec),
                            color = AppleTextTertiary,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}
