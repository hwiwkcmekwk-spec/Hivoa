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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.IpLocationInfo
import com.example.model.ProxyConfig
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.HivaTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class GeoCoord(val latDeg: Double, val lonDeg: Double)

private data class GlobeCountryCluster(
    val code: String,
    val flag: String,
    val name: String,
    val coord: GeoCoord,
    val totalCount: Int,
    val aliveCount: Int,
    val bestPing: Long
)

private val COUNTRY_COORDS = mapOf(
    "IR" to GeoCoord(35.69, 51.39),
    "DE" to GeoCoord(50.11, 8.68),
    "NL" to GeoCoord(52.37, 4.90),
    "FI" to GeoCoord(60.17, 24.94),
    "FR" to GeoCoord(48.86, 2.35),
    "GB" to GeoCoord(51.51, -0.13),
    "US" to GeoCoord(38.90, -77.04),
    "CA" to GeoCoord(43.65, -79.38),
    "SE" to GeoCoord(59.33, 18.07),
    "CH" to GeoCoord(47.37, 8.54),
    "AT" to GeoCoord(48.21, 16.37),
    "PL" to GeoCoord(52.23, 21.01),
    "TR" to GeoCoord(41.01, 28.98),
    "AE" to GeoCoord(25.20, 55.27),
    "SG" to GeoCoord(1.35, 103.82),
    "JP" to GeoCoord(35.68, 139.69),
    "KR" to GeoCoord(37.57, 126.98),
    "HK" to GeoCoord(22.32, 114.17),
    "AU" to GeoCoord(-33.87, 151.21),
    "IT" to GeoCoord(41.90, 12.50),
    "ES" to GeoCoord(40.42, -3.70),
    "RO" to GeoCoord(44.43, 26.10),
    "RU" to GeoCoord(55.76, 37.62),
    "IN" to GeoCoord(19.08, 72.88),
    "BR" to GeoCoord(-23.55, -46.63),
    "NO" to GeoCoord(59.91, 10.75),
    "DK" to GeoCoord(55.68, 12.57),
    "BE" to GeoCoord(50.85, 4.35),
    "CZ" to GeoCoord(50.08, 14.44),
    "HU" to GeoCoord(47.50, 19.04),
    "BG" to GeoCoord(42.70, 23.32),
    "UA" to GeoCoord(50.45, 30.52),
    "EE" to GeoCoord(59.44, 24.75),
    "LV" to GeoCoord(56.95, 24.11),
    "LT" to GeoCoord(54.69, 25.28),
    "IE" to GeoCoord(53.35, -6.26),
    "PT" to GeoCoord(38.72, -9.14),
    "IL" to GeoCoord(32.09, 34.78),
    "TW" to GeoCoord(25.03, 121.57),
    "MY" to GeoCoord(3.14, 101.69),
    "TH" to GeoCoord(13.76, 100.50),
    "CDN" to GeoCoord(37.77, -122.42)
)

/**
 * Interactive 3D Dot-Matrix Wireframe Globe (inspired by Proton / top 2026 Dribbble VPN concepts).
 * - Smooth drag-to-orbit (`pointerInput`) + gentle idle spin
 * - Real glowing nodes plotted strictly from resolved config countries
 * - Animated great-circle connection arcs from user's real detected IP country
 * - Country pill strip below to focus & inspect exact ping/count with haptic feedback
 */
@Composable
fun InteractiveWireframeGlobe(
    configs: List<ProxyConfig>,
    myIpInfo: IpLocationInfo?,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()

    val clusters = remember(configs) {
        configs
            .filter { it.countryCode.isNotBlank() && COUNTRY_COORDS.containsKey(it.countryCode) }
            .groupBy { it.countryCode }
            .map { (code, list) ->
                val sample = list.first()
                val alive = list.filter { it.isAlive }
                val best = alive.mapNotNull { it.pingMs.takeIf { ms -> ms > 0 } }.minOrNull() ?: -1L
                GlobeCountryCluster(
                    code = code,
                    flag = sample.flagEmoji.ifBlank { "🌐" },
                    name = if (code == "CDN") "CDN" else sample.countryName.substringBefore(" ("),
                    coord = COUNTRY_COORDS[code]!!,
                    totalCount = list.size,
                    aliveCount = alive.size,
                    bestPing = best
                )
            }
            .sortedWith(compareByDescending<GlobeCountryCluster> { it.aliveCount }.thenByDescending { it.totalCount })
    }

    var selectedCode by remember { mutableStateOf<String?>(null) }
    var dragYawDeg by remember { mutableFloatStateOf(-18f) }
    var dragPitchDeg by remember { mutableFloatStateOf(26f) }

    val transition = rememberInfiniteTransition(label = "globeOrbit")
    val autoSpinDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 48000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "globeAutoSpin"
    )
    val arcPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "globeArcPulse"
    )
    val pulseScale by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "globeNodePulse"
    )

    // Precompute sphere wireframe dot grid once (zero allocations inside onDraw!)
    val spherePoints = remember {
        val pts = mutableListOf<Triple<Float, Float, Float>>()
        for (lat in -60..60 step 15) {
            val latR = lat * PI / 180.0
            val count = (cos(latR) * 28).toInt().coerceAtLeast(8)
            for (i in 0 until count) {
                val lonR = (i.toDouble() / count) * 2.0 * PI
                val x = (cos(latR) * sin(lonR)).toFloat()
                val y = sin(latR).toFloat()
                val z = (cos(latR) * cos(lonR)).toFloat()
                pts.add(Triple(x, y, z))
            }
        }
        pts
    }

    val originCoord = remember(myIpInfo?.countryCode) {
        val code = myIpInfo?.countryCode?.uppercase().orEmpty()
        COUNTRY_COORDS[code] ?: COUNTRY_COORDS["IR"]!!
    }

    val selectedCluster = clusters.firstOrNull { it.code == selectedCode }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(paletteColors.surface)
            .border(0.5.dp, paletteColors.separator, RoundedCornerShape(22.dp))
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
                    text = "کره زنده سرورهای جهان",
                    color = AppleTextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (selectedCluster != null) {
                        "${selectedCluster.flag} ${selectedCluster.name} • ${selectedCluster.aliveCount}/${selectedCluster.totalCount} سالم" +
                            if (selectedCluster.bestPing > 0) " • ${selectedCluster.bestPing}ms" else ""
                    } else {
                        "${clusters.size} موقعیت فعال • برای چرخاندن بکشید"
                    },
                    color = if (selectedCluster != null) paletteColors.accent else AppleTextSecondary,
                    fontSize = 11.5.sp
                )
            }
            BreathingStatusDot(
                color = if (clusters.any { it.aliveCount > 0 }) AppleGreen else paletteColors.accent,
                size = 7.dp
            )
        }

        // Interactive 3D Canvas Sphere
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(paletteColors.background)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        dragYawDeg += dragAmount.x * 0.42f
                        dragPitchDeg = (dragPitchDeg - dragAmount.y * 0.3f).coerceIn(-55f, 65f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val yawRad = ((dragYawDeg + if (selectedCode == null) autoSpinDeg else 0f) * PI / 180.0).toFloat()
            val pitchRad = (dragPitchDeg * PI / 180.0).toFloat()

            fun project(x0: Float, y0: Float, z0: Float, radius: Float, cx: Float, cy: Float): Triple<Float, Float, Float> {
                val cosY = cos(yawRad)
                val sinY = sin(yawRad)
                val x1 = x0 * cosY + z0 * sinY
                val z1 = -x0 * sinY + z0 * cosY

                val cosP = cos(pitchRad)
                val sinP = sin(pitchRad)
                val y2 = y0 * cosP - z1 * sinP
                val z2 = y0 * sinP + z1 * cosP

                return Triple(cx + x1 * radius, cy - y2 * radius, z2)
            }

            fun latLonToXYZ(c: GeoCoord): Triple<Float, Float, Float> {
                val latR = c.latDeg * PI / 180.0
                val lonR = c.lonDeg * PI / 180.0
                val x = (cos(latR) * sin(lonR)).toFloat()
                val y = sin(latR).toFloat()
                val z = (cos(latR) * cos(lonR)).toFloat()
                return Triple(x, y, z)
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = (size.minDimension * 0.41f)

                // Soft atmospheric sphere rim
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            paletteColors.accent.copy(alpha = 0.14f),
                            paletteColors.accent.copy(alpha = 0.03f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = radius * 1.28f
                    ),
                    radius = radius * 1.28f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = paletteColors.accent.copy(alpha = 0.24f),
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )

                // Equator dashed ring
                val eqPath = Path()
                for (i in 0..48) {
                    val a = (i / 48f) * 2f * PI.toFloat()
                    val (px, py, pz) = project(sin(a), 0f, cos(a), radius, cx, cy)
                    if (i == 0) eqPath.moveTo(px, py) else if (pz > -0.15f) eqPath.lineTo(px, py) else eqPath.moveTo(px, py)
                }
                drawPath(
                    path = eqPath,
                    color = Color.White.copy(alpha = 0.10f),
                    style = Stroke(
                        width = 0.7.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f))
                    )
                )

                // 3D dot-matrix wireframe points
                spherePoints.forEach { (x, y, z) ->
                    val (px, py, pz) = project(x, y, z, radius, cx, cy)
                    if (pz > -0.2f) {
                        val depthAlpha = ((pz + 0.2f) / 1.2f).coerceIn(0.08f, 0.48f)
                        drawCircle(
                            color = paletteColors.secondaryAccent.copy(alpha = depthAlpha * 0.6f),
                            radius = (1.1f + depthAlpha * 1.1f).dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }

                // Origin node (user location)
                val (ox, oy, oz) = latLonToXYZ(originCoord)
                val (opx, opy, opz) = project(ox, oy, oz, radius, cx, cy)

                // Great-circle connection arcs to real active server countries
                clusters.take(10).forEach { cluster ->
                    val (tx, ty, tz) = latLonToXYZ(cluster.coord)
                    val isSelected = selectedCode == cluster.code
                    val arcColor = when {
                        isSelected -> paletteColors.accent
                        cluster.aliveCount > 0 -> AppleGreen
                        else -> AppleTeal
                    }

                    val arcPath = Path()
                    val steps = 20
                    var started = false
                    var travelerPos: Offset? = null
                    val travelStep = (arcPhase * steps).toInt().coerceIn(0, steps)

                    for (s in 0..steps) {
                        val t = s / steps.toFloat()
                        val lx = ox + (tx - ox) * t
                        val ly = oy + (ty - oy) * t
                        val lz = oz + (tz - oz) * t
                        val norm = kotlin.math.sqrt(lx * lx + ly * ly + lz * lz).coerceAtLeast(0.001f)
                        // Lift midpoint smoothly above sphere surface
                        val lift = 1f + sin(t * PI.toFloat()) * 0.24f
                        val (px, py, pz) = project(
                            (lx / norm) * lift,
                            (ly / norm) * lift,
                            (lz / norm) * lift,
                            radius, cx, cy
                        )
                        if (pz > -0.25f) {
                            if (!started) {
                                arcPath.moveTo(px, py)
                                started = true
                            } else {
                                arcPath.lineTo(px, py)
                            }
                            if (s == travelStep && (cluster.aliveCount > 0 || isSelected)) {
                                travelerPos = Offset(px, py)
                            }
                        } else {
                            started = false
                        }
                    }

                    drawPath(
                        path = arcPath,
                        color = arcColor.copy(alpha = if (isSelected) 0.85f else if (cluster.aliveCount > 0) 0.42f else 0.16f),
                        style = Stroke(width = (if (isSelected) 1.8f else 1.0f).dp.toPx())
                    )
                    travelerPos?.let { pos ->
                        drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = pos)
                    }

                    // Server Country Node Glow
                    val (npx, npy, npz) = project(tx, ty, tz, radius, cx, cy)
                    if (npz > -0.15f) {
                        val nRadius = if (isSelected) 5.5.dp.toPx() else if (cluster.aliveCount > 0) 4.dp.toPx() else 2.8.dp.toPx()
                        if (isSelected || cluster.aliveCount > 0) {
                            drawCircle(
                                color = arcColor.copy(alpha = if (isSelected) 0.34f else 0.22f),
                                radius = nRadius * pulseScale * 1.4f,
                                center = Offset(npx, npy)
                            )
                        }
                        drawCircle(color = arcColor, radius = nRadius, center = Offset(npx, npy))
                        drawCircle(color = Color.White, radius = nRadius * 0.4f, center = Offset(npx, npy))
                    }
                }

                // Draw origin beacon if front-facing
                if (opz > -0.15f) {
                    drawCircle(
                        color = paletteColors.accent.copy(alpha = 0.28f),
                        radius = 8.dp.toPx() * pulseScale,
                        center = Offset(opx, opy)
                    )
                    drawCircle(color = paletteColors.accent, radius = 4.2.dp.toPx(), center = Offset(opx, opy))
                    drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = Offset(opx, opy))
                }
            }
        }

        // Focus Pills for Real Resolved Countries
        if (clusters.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                clusters.take(10).forEach { cluster ->
                    val isSelected = selectedCode == cluster.code
                    Surface(
                        onClick = {
                            haptics.tick()
                            if (isSelected) {
                                selectedCode = null
                            } else {
                                selectedCode = cluster.code
                                dragYawDeg = -cluster.coord.lonDeg.toFloat()
                                dragPitchDeg = cluster.coord.latDeg.toFloat().coerceIn(-40f, 55f)
                            }
                        },
                        shape = CircleShape,
                        color = if (isSelected) paletteColors.accentSoft else paletteColors.surfaceElevated,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .border(
                                0.5.dp,
                                if (isSelected) paletteColors.accent.copy(alpha = 0.65f) else Color.Transparent,
                                CircleShape
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = cluster.flag, fontSize = 13.sp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = cluster.code,
                                color = if (isSelected) paletteColors.accent else AppleTextPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            )
                            if (cluster.bestPing > 0) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${cluster.bestPing}",
                                    color = AppleGreen,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
