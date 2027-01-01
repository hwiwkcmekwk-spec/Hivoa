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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.IpLocationInfo
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.vpn.TunnelHealthStatus
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnTelemetry
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private data class GeoPoint(val lat: Double, val lon: Double)

private val EXIT_COUNTRY_COORDS: Map<String, GeoPoint> = mapOf(
    "DE" to GeoPoint(51.16, 10.45),
    "NL" to GeoPoint(52.13, 5.29),
    "GB" to GeoPoint(55.37, -3.43),
    "UK" to GeoPoint(55.37, -3.43),
    "FR" to GeoPoint(46.22, 2.21),
    "FI" to GeoPoint(61.92, 25.74),
    "SE" to GeoPoint(60.12, 18.64),
    "NO" to GeoPoint(60.47, 8.46),
    "DK" to GeoPoint(56.26, 9.50),
    "CH" to GeoPoint(46.81, 8.22),
    "AT" to GeoPoint(47.51, 14.55),
    "PL" to GeoPoint(51.91, 19.14),
    "CZ" to GeoPoint(49.81, 15.47),
    "IT" to GeoPoint(41.87, 12.56),
    "ES" to GeoPoint(40.46, -3.74),
    "PT" to GeoPoint(39.39, -8.22),
    "RO" to GeoPoint(45.94, 24.96),
    "BG" to GeoPoint(42.73, 25.48),
    "UA" to GeoPoint(48.37, 31.16),
    "RU" to GeoPoint(55.75, 37.61),
    "TR" to GeoPoint(38.96, 35.24),
    "AE" to GeoPoint(23.42, 53.84),
    "IR" to GeoPoint(35.69, 51.39),
    "IN" to GeoPoint(20.59, 78.96),
    "SG" to GeoPoint(1.35, 103.82),
    "JP" to GeoPoint(36.20, 138.25),
    "KR" to GeoPoint(35.90, 127.76),
    "HK" to GeoPoint(22.31, 114.16),
    "TW" to GeoPoint(23.69, 120.96),
    "AU" to GeoPoint(-25.27, 133.77),
    "US" to GeoPoint(37.09, -95.71),
    "CA" to GeoPoint(56.13, -106.34),
    "BR" to GeoPoint(-14.23, -51.92),
    "MX" to GeoPoint(23.63, -102.55),
    "ZA" to GeoPoint(-30.55, 22.93),
    "IL" to GeoPoint(31.04, 34.85),
    "KZ" to GeoPoint(48.01, 66.92),
    "AM" to GeoPoint(40.06, 45.03),
    "GE" to GeoPoint(42.31, 43.35),
    "LV" to GeoPoint(56.87, 24.60),
    "LT" to GeoPoint(55.16, 23.88),
    "EE" to GeoPoint(58.59, 25.01),
    "IE" to GeoPoint(53.41, -8.24),
    "LU" to GeoPoint(49.81, 6.12),
    "HU" to GeoPoint(47.16, 19.50),
    "BE" to GeoPoint(50.50, 4.46),
    "CDN" to GeoPoint(50.11, 8.68)
)

// Simplified high-clarity vector continent silhouettes (normalized equirectangular lon/lat)
private val WORLD_CONTINENTS: List<List<Pair<Float, Float>>> = listOf(
    // North America
    listOf(-168f to 65f, -140f to 70f, -100f to 72f, -62f to 62f, -55f to 50f, -72f to 40f, -82f to 25f, -97f to 26f, -105f to 20f, -82f to 8f, -90f to 15f, -110f to 24f, -125f to 40f, -135f to 58f, -162f to 55f),
    // South America
    listOf(-78f to 9f, -60f to 10f, -35f to -5f, -38f to -16f, -53f to -34f, -68f to -55f, -74f to -45f, -71f to -22f, -81f to -5f),
    // Europe
    listOf(-9f to 37f, -9f to 44f, 0f to 49f, 5f to 53f, 10f to 58f, 20f to 69f, 32f to 70f, 38f to 56f, 29f to 42f, 19f to 40f, 10f to 44f, 2f to 42f),
    // Africa
    listOf(-17f to 15f, -6f to 35f, 12f to 36f, 32f to 31f, 43f to 12f, 50f to 11f, 40f to -14f, 32f to -28f, 20f to -35f, 12f to -18f, 8f to 4f, -10f to 6f),
    // Asia
    listOf(28f to 42f, 42f to 68f, 95f to 74f, 145f to 70f, 172f to 65f, 140f to 52f, 130f to 36f, 121f to 22f, 104f to 2f, 95f to 16f, 78f to 8f, 67f to 25f, 52f to 24f, 36f to 36f),
    // Australia
    listOf(114f to -22f, 130f to -12f, 145f to -14f, 153f to -28f, 145f to -39f, 130f to -33f, 115f to -34f),
    // Greenland
    listOf(-55f to 62f, -45f to 82f, -18f to 80f, -26f to 66f, -44f to 60f)
)

private fun GeoPoint.toCanvasOffset(width: Float, height: Float): Offset {
    val x = ((lon + 180.0) / 360.0).toFloat().coerceIn(0f, 1f) * width
    val y = ((85.0 - lat) / 145.0).toFloat().coerceIn(0f, 1f) * height
    return Offset(x, y)
}

private fun haversineKm(a: GeoPoint, b: GeoPoint): Int {
    val r = 6371.0
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lon - a.lon)
    val s = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2) * sin(dLon / 2)
    return (r * 2 * atan2(sqrt(s), sqrt(1 - s))).roundToInt()
}

/**
 * Next-Gen 2027 Dark-OLED Cyber World Vector Map & Geodesic Arc Radar.
 * Projects a live animated fiber-optic arc from origin (IR) directly to the real verified exit country.
 */
@Composable
fun WorldExitArcMapCard(
    telemetry: VpnTelemetry,
    myIpInfo: IpLocationInfo?,
    modifier: Modifier = Modifier
) {
    val originCode = myIpInfo?.countryCode?.uppercase().orEmpty()
    val exitCode = telemetry.exitCountryCode.uppercase()
    val exitFlag = telemetry.activeFlag.takeIf { it.isNotBlank() && it != "⚡" && it != "🌐" } ?: "🌐"
    val exitCountry = telemetry.exitCountryName
        .ifBlank { if (exitCode.isNotBlank()) exitCode else "نامشخص" }

    val origin = remember(originCode) { EXIT_COUNTRY_COORDS[originCode] }
    val destination = remember(exitCode) { EXIT_COUNTRY_COORDS[exitCode] }
    val distanceKm = remember(origin, destination) {
        if (origin != null && destination != null) haversineKm(origin, destination) else null
    }

    val accent = when (telemetry.healthStatus) {
        TunnelHealthStatus.VERIFIED -> AppleGreen
        TunnelHealthStatus.VERIFYING -> AppleTeal
        TunnelHealthStatus.DEGRADED -> AppleOrange
        TunnelHealthStatus.NO_INTERNET -> AppleRed
        TunnelHealthStatus.IDLE -> AppleTeal
    }

    val isActiveTunnel = telemetry.state == VpnConnectionState.CONNECTED ||
        telemetry.state == VpnConnectionState.CONNECTING
    val pulseT: Float
    val radarPhase: Float
    if (isActiveTunnel) {
        val motion = rememberInfiniteTransition(label = "worldArcMotion")
        val aPulseT by motion.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "arcPulseT"
        )
        val aRadarPhase by motion.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "destRadar"
        )
        pulseT = aPulseT
        radarPhase = aRadarPhase
    } else {
        pulseT = 0.5f
        radarPhase = 0f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF03070D).copy(alpha = 0.96f))
            .border(0.8.dp, accent.copy(alpha = 0.44f), RoundedCornerShape(22.dp))
            .testTag("home_world_exit_arc_map")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(
                color = accent.copy(alpha = 0.72f),
                cornerLength = 12.dp,
                strokeWidth = 1.5.dp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BreathingStatusDot(color = accent, size = 6.dp, isActive = isActiveTunnel)
                    Text(
                        text = when {
                            originCode.isNotBlank() && exitCode.isNotBlank() -> "GEO-LINK // $originCode → $exitCode"
                            exitCode.isNotBlank() -> "EXIT // $exitCode"
                            else -> "EXIT // نامشخص"
                        },
                        color = accent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.7.sp
                    )
                }
                Text(
                    text = if (distanceKm != null) "$distanceKm km • $exitFlag $exitCountry" else "$exitFlag $exitCountry",
                    color = AppleTextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF040B14), Color(0xFF02060B))
                        )
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Subtle latitude/longitude graticule
                    val gridColor = accent.copy(alpha = 0.07f)
                    for (i in 1..4) {
                        val y = h * (i / 5f)
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.7.dp.toPx())
                    }
                    for (j in 1..7) {
                        val x = w * (j / 8f)
                        drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 0.7.dp.toPx())
                    }

                    // Continents silhouette fill + crisp neon rim
                    val landFill = Color(0xFF0D1D2C)
                    val landRim = accent.copy(alpha = 0.24f)
                    for (poly in WORLD_CONTINENTS) {
                        val path = Path()
                        poly.forEachIndexed { idx, (lon, lat) ->
                            val pt = GeoPoint(lat.toDouble(), lon.toDouble()).toCanvasOffset(w, h)
                            if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        }
                        path.close()
                        drawPath(path, color = landFill)
                        drawPath(
                            path,
                            color = landRim,
                            style = Stroke(width = 0.8.dp.toPx(), join = StrokeJoin.Round)
                        )
                    }

                    // Geodesic Bezier Arc only when both real origin and exit coordinates are known
                    val p0 = origin?.toCanvasOffset(w, h)
                    val p2 = destination?.toCanvasOffset(w, h)
                    if (p0 != null && p2 != null) {
                        val midX = (p0.x + p2.x) / 2f
                        val arcLift = (sqrt((p2.x - p0.x) * (p2.x - p0.x) + (p2.y - p0.y) * (p2.y - p0.y)) * 0.36f)
                            .coerceIn(18.dp.toPx(), 64.dp.toPx())
                        val p1 = Offset(midX, ((p0.y + p2.y) / 2f - arcLift).coerceAtLeast(8.dp.toPx()))

                        val arcPath = Path().apply {
                            moveTo(p0.x, p0.y)
                            quadraticTo(p1.x, p1.y, p2.x, p2.y)
                        }

                        drawPath(
                            path = arcPath,
                            color = accent.copy(alpha = 0.28f),
                            style = Stroke(
                                width = 1.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                        )

                        drawPath(
                            path = arcPath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(AppleTeal.copy(alpha = 0.65f), accent),
                                startX = minOf(p0.x, p2.x),
                                endX = maxOf(p0.x, p2.x).coerceAtLeast(minOf(p0.x, p2.x) + 1f)
                            ),
                            style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
                        )

                        for (k in 0..1) {
                            val t = (pulseT + k * 0.5f) % 1f
                            val omt = 1f - t
                            val bx = omt * omt * p0.x + 2f * omt * t * p1.x + t * t * p2.x
                            val by = omt * omt * p0.y + 2f * omt * t * p1.y + t * t * p2.y
                            drawCircle(
                                color = accent.copy(alpha = 0.45f),
                                radius = 6.5.dp.toPx(),
                                center = Offset(bx, by)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.3.dp.toPx(),
                                center = Offset(bx, by)
                            )
                        }
                    }

                    if (p0 != null) {
                        drawCircle(
                            color = AppleTeal.copy(alpha = 0.35f),
                            radius = 6.dp.toPx(),
                            center = p0
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 2.6.dp.toPx(),
                            center = p0
                        )
                    }

                    if (p2 != null) {
                        val rPulse = 6.dp.toPx() + radarPhase * 18.dp.toPx()
                        drawCircle(
                            color = accent.copy(alpha = (1f - radarPhase) * 0.65f),
                            radius = rPulse,
                            center = p2,
                            style = Stroke(width = 1.3.dp.toPx())
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.32f),
                            radius = 10.dp.toPx(),
                            center = p2
                        )
                        drawCircle(
                            color = accent,
                            radius = 3.5.dp.toPx(),
                            center = p2
                        )
                    }
                }

                // Bottom-left crisp legend pill
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF06101B).copy(alpha = 0.88f))
                        .border(0.6.dp, accent.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (originCode.isNotBlank()) {
                        Text(text = originCode, color = AppleTeal, fontSize = 8.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        Text(text = "⟶", color = AppleTextTertiary, fontSize = 9.sp)
                    }
                    Text(text = "$exitFlag ${exitCode.ifBlank { "نامشخص" }}", color = AppleTextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }

                if (destination != null) {
                    Text(
                        text = String.format(java.util.Locale.US, "%.2f°, %.2f°", destination.lat, destination.lon),
                        color = accent.copy(alpha = 0.72f),
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}
