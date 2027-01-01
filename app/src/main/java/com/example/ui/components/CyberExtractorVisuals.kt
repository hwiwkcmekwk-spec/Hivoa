package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ConfigSource
import com.example.data.SourceFetchResult
import com.example.data.SourceFetchState
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiPurple
import com.example.ui.theme.HivaTheme

/**
 * Centerpiece Palantir / OSINT-style Neural Harvester Node Topology.
 * Connects all real configured repositories to the central HIVA CORE via curved
 * fiber-optic bezier paths with live traveling data packets driven by actual fetch state.
 */
@Composable
fun NeuralHarvesterTopologyCard(
    sources: List<ConfigSource>,
    sourceResults: Map<String, SourceFetchResult>,
    isExtracting: Boolean,
    onSmartSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val packetPhase: Float
    val coreOrbit: Float
    val pulse: Float
    if (isExtracting) {
        val infiniteTransition = rememberInfiniteTransition(label = "harvesterTopology")
        val aPacket by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1150, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "harvesterPacketPhase"
        )
        val aOrbit by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "harvesterCoreOrbit"
        )
        val aPulse by infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "harvesterPulse"
        )
        packetPhase = aPacket
        coreOrbit = aOrbit
        pulse = aPulse
    } else {
        packetPhase = 0f
        coreOrbit = 0f
        pulse = 1f
    }
    val pm = remember { PathMeasure() }

    val successCount = remember(sourceResults) { sourceResults.values.count { it.state == SourceFetchState.SUCCESS } }
    val extractedTotal = remember(sourceResults) { sourceResults.values.filter { it.state == SourceFetchState.SUCCESS }.sumOf { it.count } }
    val mirrorHits = remember(sourceResults) { sourceResults.values.count { it.state == SourceFetchState.SUCCESS && it.usedMirror } }
    val activeAccent = if (isExtracting) AppleTeal else if (successCount > 0) AppleGreen else paletteColors.accent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF04080D).copy(alpha = 0.94f))
            .gyroMetallicSheen(sheenColor = activeAccent, cornerRadius = 26.dp, intensity = 0.16f)
            .border(
                width = 0.8.dp,
                brush = Brush.linearGradient(
                    listOf(activeAccent.copy(alpha = 0.62f), Color.White.copy(alpha = 0.12f), paletteColors.accent.copy(alpha = 0.42f))
                ),
                shape = RoundedCornerShape(26.dp)
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(color = activeAccent.copy(alpha = 0.78f), cornerLength = 15.dp, strokeWidth = 1.8.dp)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "هسته استخراج عصبی",
                        color = AppleTextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isExtracting) "INGESTING // BASE64 + MIRRORS" else "NEURAL PIPELINE • ${sources.size} UPLINKS",
                        color = activeAccent,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(activeAccent.copy(alpha = 0.14f))
                        .border(0.6.dp, activeAccent.copy(alpha = 0.42f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isExtracting) "SYNCING" else "ANTI-CENSOR",
                        color = activeAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Live Fiber-Optic Constellation Graph
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(paletteColors.background.copy(alpha = 0.56f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w / 2f, h / 2f)

                    // Subtle background matrix grid
                    val gridStep = 24.dp.toPx()
                    var gx = gridStep
                    while (gx < w) {
                        drawLine(activeAccent.copy(alpha = 0.05f), Offset(gx, 0f), Offset(gx, h), 0.6.dp.toPx())
                        gx += gridStep
                    }
                    var gy = gridStep
                    while (gy < h) {
                        drawLine(activeAccent.copy(alpha = 0.05f), Offset(0f, gy), Offset(w, gy), 0.6.dp.toPx())
                        gy += gridStep
                    }

                    // Split real sources evenly across Left & Right orbits
                    val displaySources = sources.take(8)
                    val leftCount = (displaySources.size + 1) / 2
                    val rightCount = displaySources.size - leftCount

                    displaySources.forEachIndexed { idx, src ->
                        val isLeft = idx < leftCount
                        val sideIdx = if (isLeft) idx else idx - leftCount
                        val sideTotal = if (isLeft) leftCount else rightCount
                        val yFrac = (sideIdx + 1f) / (sideTotal + 1f)
                        val nodePos = Offset(
                            x = if (isLeft) w * 0.11f else w * 0.89f,
                            y = h * (0.10f + yFrac * 0.80f)
                        )
                        val fetchState = sourceResults[src.id]?.state ?: SourceFetchState.IDLE
                        val nodeColor = when (fetchState) {
                            SourceFetchState.LOADING -> AppleTeal
                            SourceFetchState.SUCCESS -> AppleGreen
                            SourceFetchState.FAILED -> AppleRed
                            SourceFetchState.IDLE -> paletteColors.accent.copy(alpha = 0.72f)
                        }

                        // Curved fiber-optic bezier line
                        val ctrlX = if (isLeft) w * 0.31f else w * 0.69f
                        val path = Path().apply {
                            moveTo(nodePos.x, nodePos.y)
                            cubicTo(ctrlX, nodePos.y, ctrlX, center.y, center.x, center.y)
                        }

                        drawPath(
                            path = path,
                            color = nodeColor.copy(alpha = if (fetchState == SourceFetchState.LOADING) 0.72f else 0.28f),
                            style = Stroke(width = if (fetchState == SourceFetchState.LOADING) 1.8.dp.toPx() else 1.1.dp.toPx())
                        )

                        // Traveling data packet dot toward core while actively extracting
                        if (isExtracting && (fetchState == SourceFetchState.LOADING || fetchState == SourceFetchState.SUCCESS)) {
                            pm.setPath(path, false)
                            val t = (packetPhase + idx * 0.13f) % 1f
                            val pt = pm.getPosition(pm.length * t)
                            drawCircle(
                                color = nodeColor.copy(alpha = 0.42f),
                                radius = 5.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 1.9.dp.toPx(),
                                center = pt
                            )
                        }

                        // Satellite node dot
                        val nRad = if (fetchState == SourceFetchState.LOADING) 6.dp.toPx() * pulse else 4.6.dp.toPx()
                        drawCircle(color = nodeColor.copy(alpha = 0.28f), radius = nRad * 1.9f, center = nodePos)
                        drawCircle(color = nodeColor, radius = nRad, center = nodePos)
                        drawCircle(color = Color.White, radius = 1.6.dp.toPx(), center = nodePos)
                    }

                    // Central HIVA Core Hub Glow & Rotating Ring
                    val hubR = 26.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = 0.34f), Color.Transparent),
                            center = center,
                            radius = hubR * 1.9f * pulse
                        ),
                        radius = hubR * 1.9f * pulse,
                        center = center
                    )
                    drawCircle(
                        color = Color(0xFF071018),
                        radius = hubR,
                        center = center
                    )
                    rotate(coreOrbit, pivot = center) {
                        drawCircle(
                            color = activeAccent.copy(alpha = 0.55f),
                            radius = hubR + 6.dp.toPx(),
                            center = center,
                            style = Stroke(
                                width = 1.3.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 7f), 0f)
                            )
                        )
                    }
                    drawCircle(
                        color = activeAccent,
                        radius = hubR,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                // Core Center Icon
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "CORE",
                        color = activeAccent,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // 3-Column Bento Ingestion Telemetry
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CyberBentoStatTile(
                    label = "منابع موفق",
                    value = "$successCount/${sources.size}",
                    accent = if (successCount > 0) AppleGreen else AppleTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                CyberBentoStatTile(
                    label = "استخراج‌شده",
                    value = "$extractedTotal",
                    accent = AppleTeal,
                    modifier = Modifier.weight(1f)
                )
                CyberBentoStatTile(
                    label = "آینه CDN",
                    value = "$mirrorHits",
                    accent = GeminiPurple,
                    modifier = Modifier.weight(1f)
                )
            }

            // Master Smart Sync CTA
            LuxuryButton(
                text = if (isExtracting) "در حال همگام‌سازی عصبی..." else "استخراج هوشمند از همه ${sources.size} منبع زنده",
                onClick = onSmartSync,
                icon = Icons.Rounded.CloudSync,
                isLoading = isExtracting,
                enabled = !isExtracting,
                containerColor = paletteColors.accent,
                contentColor = paletteColors.onAccent,
                height = 48.dp,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("extractor_smart_sync_all_button")
            )
        }
    }
}

/**
 * Real-time payload scanner showing exact detected proxy protocol counts as the user types or pastes.
 */
@Composable
fun LivePayloadScannerBar(
    rawText: String,
    modifier: Modifier = Modifier
) {
    val counts = remember(rawText) {
        if (rawText.isBlank()) return@remember emptyList<Triple<String, Int, Color>>()
        val lower = rawText.lowercase()
        val entries = listOf(
            Triple("VLESS", Regex("vless://").findAll(lower).count(), Color(0xFF0A84FF)),
            Triple("VMESS", Regex("vmess://").findAll(lower).count(), AppleGreen),
            Triple("TROJAN", Regex("trojan://").findAll(lower).count(), AppleOrange),
            Triple("SS", Regex("(?<![a-z])ss://").findAll(lower).count(), GeminiPurple),
            Triple("HY2", Regex("(hy2|hysteria2)://").findAll(lower).count(), AppleTeal),
            Triple("TUIC", Regex("tuic://").findAll(lower).count(), Color(0xFFFF6B9A))
        ).filter { it.second > 0 }
        entries
    }

    if (counts.isEmpty()) return

    val total = counts.sumOf { it.second }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(AppleGreen.copy(alpha = 0.16f))
                .border(0.6.dp, AppleGreen.copy(alpha = 0.55f), CircleShape)
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = "DETECTED: $total",
                color = AppleGreen,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
        }

        counts.forEach { (proto, cnt, color) ->
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f))
                    .border(0.6.dp, color.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$proto ×$cnt",
                    color = color,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
