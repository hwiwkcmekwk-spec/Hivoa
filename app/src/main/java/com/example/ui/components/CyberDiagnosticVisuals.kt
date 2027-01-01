package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ProxyConfig
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaMonoFontFamily
import com.example.ui.theme.HivaTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Aerospace / SOC Tactical Sonar Radar plotting real server nodes by measured latency
 * and true geodesic azimuth bearing from the user's detected country.
 * Nodes without verified country coordinates (and Anycast/CDN nodes) are omitted rather than faked.
 */
@Composable
fun SocThreatSonarRadar(
    configs: List<ProxyConfig>,
    isScanning: Boolean,
    originCountryCode: String = "",
    onRunQuickScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val sweepAngle: Float
    val blipPulse: Float
    if (isScanning) {
        val infiniteTransition = rememberInfiniteTransition(label = "socRadarSweep")
        val aSweep by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radarAngle"
        )
        val aBlip by infiniteTransition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "radarBlipPulse"
        )
        sweepAngle = aSweep
        blipPulse = aBlip
    } else {
        sweepAngle = 0f
        blipPulse = 1f
    }

    val alive = remember(configs) { configs.filter { it.isAlive && it.pingMs > 0 } }
    val dead = remember(configs) { configs.filter { !it.isAlive && it.lastTestedMs > 0 } }
    val bestPing = remember(alive) { alive.minOfOrNull { it.pingMs } ?: -1L }
    val healthPct = remember(configs, alive) {
        if (configs.isEmpty()) 0 else ((alive.size.toFloat() / configs.size) * 100f).toInt()
    }

    val originCoord = remember(originCountryCode) { GeoCoords.lookupCountry(originCountryCode) }

    // Plot ONLY nodes with real country coordinates relative to real user origin (never hash angles)
    val plottedBlips = remember(alive, dead, originCoord) {
        if (originCoord == null) return@remember emptyList()
        val list = mutableListOf<RadarBlip>()
        alive.sortedBy { it.pingMs }.take(30).forEachIndexed { idx, cfg ->
            val destCoord = GeoCoords.lookupCountry(cfg.countryCode) ?: return@forEachIndexed
            val bearingDeg = GeoCoords.bearingDegrees(originCoord, destCoord)
            // Convert compass bearing (0°=North) to Canvas angle (0°=East, -90°=North)
            val canvasAngleDeg = bearingDeg - 90f
            val radiusFrac = when {
                cfg.pingMs <= 250 -> 0.18f + (cfg.pingMs / 250f) * 0.22f
                cfg.pingMs <= 500 -> 0.42f + ((cfg.pingMs - 250f) / 250f) * 0.22f
                else -> 0.66f + ((cfg.pingMs - 500f).coerceAtMost(1000f) / 1000f) * 0.18f
            }
            val color = when {
                cfg.pingMs <= 250 -> AppleGreen
                cfg.pingMs <= 500 -> AppleTeal
                else -> AppleOrange
            }
            list.add(RadarBlip(canvasAngleDeg, radiusFrac.coerceIn(0.14f, 0.86f), color, isHighlight = idx == 0))
        }
        dead.take(12).forEach { cfg ->
            val destCoord = GeoCoords.lookupCountry(cfg.countryCode) ?: return@forEach
            val canvasAngleDeg = GeoCoords.bearingDegrees(originCoord, destCoord) - 90f
            list.add(RadarBlip(canvasAngleDeg, 0.92f, AppleRed.copy(alpha = 0.72f), isHighlight = false))
        }
        list
    }

    val radarAccent = if (isScanning) AppleTeal else if (alive.isNotEmpty()) AppleGreen else paletteColors.accent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF04080D).copy(alpha = 0.94f))
            .gyroMetallicSheen(sheenColor = radarAccent, cornerRadius = 24.dp, intensity = 0.14f)
            .border(0.8.dp, radarAccent.copy(alpha = 0.34f), RoundedCornerShape(24.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(color = radarAccent.copy(alpha = 0.72f), cornerLength = 14.dp, strokeWidth = 1.6.dp)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = radarAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "رادار تاکتیکی سرورها",
                            color = AppleTextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                isScanning -> "ACTIVE SWEEP • SCANNING"
                                originCoord == null -> "مبدأ نامشخص • استعلام IP لازم است"
                                plottedBlips.isEmpty() -> "داده مکانی واقعی ثبت نشده"
                                else -> "AZIMUTH RADAR • ${plottedBlips.size} NODES"
                            },
                            color = radarAccent,
                            fontSize = 9.5.sp,
                            fontFamily = HivaMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                val scanInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidSpringScale(scanInteraction, pressedScale = 0.93f)
                        .clip(CircleShape)
                        .background(radarAccent.copy(alpha = 0.15f))
                        .border(0.7.dp, radarAccent.copy(alpha = 0.45f), CircleShape)
                        .clickable(
                            interactionSource = scanInteraction,
                            indication = ripple(color = radarAccent.copy(alpha = 0.25f)),
                            onClick = {
                                haptics.tap()
                                onRunQuickScan()
                            }
                        )
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                        .testTag("diag_radar_scan_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "اسکن مجدد",
                        tint = radarAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isScanning) "اسکن..." else "اسکن TCP",
                        color = radarAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Radar + Side Tactical Readouts
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(164.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val maxR = size.minDimension / 2f - 4.dp.toPx()

                        // Dark sonar dish base
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(radarAccent.copy(alpha = 0.12f), Color(0xFF020508)),
                                center = c,
                                radius = maxR
                            ),
                            radius = maxR,
                            center = c
                        )

                        // Concentric range rings
                        listOf(0.33f, 0.66f, 1f).forEachIndexed { idx, frac ->
                            drawCircle(
                                color = radarAccent.copy(alpha = if (idx == 2) 0.42f else 0.18f),
                                radius = maxR * frac,
                                center = c,
                                style = Stroke(
                                    width = if (idx == 2) 1.2.dp.toPx() else 0.8.dp.toPx(),
                                    pathEffect = if (idx == 1) PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) else null
                                )
                            )
                        }

                        // Crosshair axis lines
                        drawLine(
                            radarAccent.copy(alpha = 0.16f),
                            Offset(c.x - maxR, c.y),
                            Offset(c.x + maxR, c.y),
                            0.7.dp.toPx()
                        )
                        drawLine(
                            radarAccent.copy(alpha = 0.16f),
                            Offset(c.x, c.y - maxR),
                            Offset(c.x, c.y + maxR),
                            0.7.dp.toPx()
                        )

                        // Sweeping phosphor cone + leading blade
                        rotate(degrees = sweepAngle, pivot = c) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    0f to Color.Transparent,
                                    0.72f to Color.Transparent,
                                    0.94f to radarAccent.copy(alpha = 0.24f),
                                    1f to radarAccent.copy(alpha = 0.52f),
                                    center = c
                                ),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = true,
                                topLeft = Offset(c.x - maxR, c.y - maxR),
                                size = Size(maxR * 2f, maxR * 2f)
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.88f),
                                start = c,
                                end = Offset(c.x + maxR, c.y),
                                strokeWidth = 1.6.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Real Server Blips
                        plottedBlips.forEach { blip ->
                            val rad = blip.angleDeg * PI / 180.0
                            val r = blip.radiusFraction * maxR
                            val pos = Offset(c.x + cos(rad).toFloat() * r, c.y + sin(rad).toFloat() * r)
                            val dotR = if (blip.isHighlight) 3.6.dp.toPx() * blipPulse else 2.6.dp.toPx()
                            drawCircle(
                                color = blip.color.copy(alpha = if (blip.isHighlight) 0.42f else 0.28f),
                                radius = dotR * 1.9f,
                                center = pos
                            )
                            drawCircle(
                                color = if (blip.isHighlight) Color.White else blip.color,
                                radius = if (blip.isHighlight) 2.5.dp.toPx() else 2.dp.toPx(),
                                center = pos
                            )
                        }

                        // Center origin beacon
                        drawCircle(color = radarAccent, radius = 3.2.dp.toPx(), center = c)
                    }
                }

                // Side tactical readouts (100% measured data)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadarMetricLine("HEALTH", "$healthPct%", if (healthPct >= 40) AppleGreen else AppleOrange)
                    RadarMetricLine("ALIVE", "${alive.size} / ${configs.size}", AppleTeal)
                    RadarMetricLine("BEST RTT", if (bestPing > 0) "${bestPing} ms" else "--", if (bestPing in 1..250) AppleGreen else AppleTextPrimary)
                    RadarMetricLine("DEAD", "${dead.size}", if (dead.isNotEmpty()) AppleRed else AppleTextSecondary)
                }
            }
        }
    }
}

private data class RadarBlip(
    val angleDeg: Float,
    val radiusFraction: Float,
    val color: Color,
    val isHighlight: Boolean
)

@Composable
private fun RadarMetricLine(label: String, value: String, valueColor: Color) {
    val paletteColors = HivaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(paletteColors.surfaceElevated.copy(alpha = 0.56f))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = AppleTextTertiary,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = HivaMonoFontFamily,
            maxLines = 1
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Black,
            fontFamily = HivaMonoFontFamily,
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
            maxLines = 1
        )
    }
}

data class DnsRaceTarget(
    val name: String,
    val host: String,
    val accent: Color,
    val latencyMs: Long = -1L,
    val status: String = "آماده"
)

/**
 * Live concurrent Global DNS Benchmark Arena with animated neon race bars.
 */
@Composable
fun DnsRaceBattleCard(
    targets: List<DnsRaceTarget>,
    isRacing: Boolean,
    onStartRace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val bestMs = remember(targets) { targets.filter { it.latencyMs > 0 }.minOfOrNull { it.latencyMs } ?: -1L }
    val maxMs = remember(targets) { (targets.filter { it.latencyMs > 0 }.maxOfOrNull { it.latencyMs } ?: 400L).coerceAtLeast(150L) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = paletteColors.surface.copy(alpha = 0.92f),
        modifier = modifier
            .fillMaxWidth()
            .border(0.7.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "تأخیر اتصال به سرویس‌ها",
                        color = AppleTextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "تست همزمان Cloudflare • Google • Quad9 • OpenDNS",
                        color = AppleTextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val raceInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidSpringScale(raceInteraction, pressedScale = 0.94f, enabled = !isRacing)
                        .clip(CircleShape)
                        .background(paletteColors.accentSoft)
                        .border(0.7.dp, paletteColors.accent.copy(alpha = 0.55f), CircleShape)
                        .clickable(
                            enabled = !isRacing,
                            interactionSource = raceInteraction,
                            indication = ripple(color = paletteColors.accent.copy(alpha = 0.25f)),
                            onClick = {
                                haptics.tap()
                                onStartRace()
                            }
                        )
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                        .testTag("diag_dns_race_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isRacing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.6.dp,
                            color = paletteColors.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "شروع مسابقه DNS",
                            tint = paletteColors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (isRacing) "تست..." else "مسابقه",
                        color = paletteColors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            targets.forEach { target ->
                val isWinner = bestMs > 0L && target.latencyMs == bestMs
                val targetRatio = when {
                    target.latencyMs > 0L -> (target.latencyMs.toFloat() / maxMs.toFloat()).coerceIn(0.08f, 1f)
                    else -> 0f
                }
                val animRatio by animateFloatAsState(
                    targetValue = targetRatio,
                    animationSpec = tween(550, easing = FastOutSlowInEasing),
                    label = "dnsRaceBar_${target.name}"
                )
                val barColor by animateColorAsState(
                    targetValue = when {
                        isWinner -> AppleGreen
                        target.latencyMs in 1..280 -> AppleTeal
                        target.latencyMs > 280 -> AppleOrange
                        target.status.startsWith("خطا") || target.status.startsWith("تایم") || target.status.startsWith("جعل") || target.status.startsWith("پورت") || target.status.startsWith("مسیر") || target.status.startsWith("اتصال") -> AppleRed
                        else -> target.accent
                    },
                    label = "dnsBarColor_${target.name}"
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isWinner) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "سریع‌ترین",
                                    tint = AppleGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = target.name,
                                color = if (isWinner) AppleGreen else AppleTextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isWinner) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(
                                text = target.host.take(18),
                                color = AppleTextTertiary,
                                fontSize = 9.5.sp,
                                fontFamily = HivaMonoFontFamily
                            )
                        }
                        Text(
                            text = if (target.latencyMs > 0L) "${target.latencyMs} ms" else target.status,
                            color = barColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = HivaMonoFontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (animRatio > 0f) {
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(barColor.copy(alpha = 0.55f), barColor)
                                    ),
                                    size = Size(size.width * animRatio, size.height),
                                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

data class JitterProbeSummary(
    val samplesMs: List<Long>,
    val avgMs: Long,
    val minMs: Long,
    val maxMs: Long,
    val jitterMs: Long,
    val lossPercent: Int
)

/**
 * Phosphor oscilloscope display for real 3-sample Jitter & Packet Loss measurements.
 */
@Composable
fun JitterOscilloscopeResult(
    summary: JitterProbeSummary,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val maxSample = remember(summary) { (summary.samplesMs.filter { it > 0 }.maxOrNull() ?: 250L).coerceAtLeast(100L) }
    val statusColor = when {
        summary.lossPercent >= 100 -> AppleRed
        summary.lossPercent > 0 || summary.jitterMs > 120 -> AppleOrange
        else -> AppleGreen
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF04080D))
            .border(0.7.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "تحلیل Jitter و نرخ خطای اتصال (${summary.samplesMs.size} پالس)",
                color = statusColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "خطا ${summary.lossPercent}%",
                color = if (summary.lossPercent == 0) AppleGreen else AppleRed,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                fontFamily = HivaMonoFontFamily
            )
        }

        // Oscilloscope vertical sample bars
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            summary.samplesMs.forEachIndexed { idx, ms ->
                val frac = if (ms > 0) (ms.toFloat() / maxSample.toFloat()).coerceIn(0.18f, 1f) else 0.12f
                val barTint = if (ms > 0) (if (ms < 250) AppleGreen else AppleOrange) else AppleRed
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = if (ms > 0) "${ms}ms" else "DROP",
                        color = barTint,
                        fontSize = 9.5.sp,
                        fontFamily = HivaMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((26f * frac).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(barTint.copy(alpha = 0.85f))
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MiniStatPill("MIN", if (summary.minMs > 0) "${summary.minMs}ms" else "--", AppleGreen, Modifier.weight(1f))
            MiniStatPill("AVG", if (summary.avgMs > 0) "${summary.avgMs}ms" else "--", AppleTeal, Modifier.weight(1f))
            MiniStatPill("MAX", if (summary.maxMs > 0) "${summary.maxMs}ms" else "--", AppleOrange, Modifier.weight(1f))
            MiniStatPill("JITTER", if (summary.jitterMs >= 0) "${summary.jitterMs}ms" else "--", paletteColors.accent, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniStatPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = AppleTextTertiary,
            fontSize = 8.sp,
            fontFamily = HivaMonoFontFamily,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            color = color,
            fontSize = 10.5.sp,
            fontFamily = HivaMonoFontFamily,
            fontWeight = FontWeight.Bold
        )
    }
}
