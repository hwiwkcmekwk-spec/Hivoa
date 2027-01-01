package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.HivaMonoFontFamily
import com.example.ui.theme.HivaTheme
import com.example.vpn.TunnelHealthStatus
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStateHolder
import com.example.vpn.VpnTelemetry
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Flagship Cyber-Ops Quantum Reactor VPN Power Core.
 * Features:
 * - Rotating 3D wireframe globe backdrop + orbiting node beacons
 * - Calibrated precision compass ticks + counter-rotating dashed orbital rings
 * - Sweeping threat-defense sonar radar arc when CONNECTED / CONNECTING
 * - Inward-streaming handshake particles during CONNECTING
 * - Octagonal specular holographic glass core with micro-haptics & live timer
 */
@Composable
fun VpnOrbHero(
    telemetry: VpnTelemetry,
    engineBadge: String,
    hasServerReady: Boolean,
    onPowerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val state = telemetry.state
    val health = telemetry.healthStatus

    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> when (health) {
                TunnelHealthStatus.VERIFIED -> AppleGreen
                TunnelHealthStatus.VERIFYING, TunnelHealthStatus.IDLE -> AppleTeal
                TunnelHealthStatus.DEGRADED -> AppleOrange
                TunnelHealthStatus.NO_INTERNET -> AppleRed
            }
            VpnConnectionState.CONNECTING -> AppleTeal
            VpnConnectionState.DISCONNECTING -> AppleOrange
            VpnConnectionState.ERROR -> AppleRed
            VpnConnectionState.DISCONNECTED -> paletteColors.accent
        },
        animationSpec = tween(520),
        label = "orbPrimaryColor"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> when (health) {
                TunnelHealthStatus.VERIFIED -> Color(0xFF00F5A0)
                TunnelHealthStatus.VERIFYING, TunnelHealthStatus.IDLE -> Color(0xFF00D4FF)
                TunnelHealthStatus.DEGRADED -> Color(0xFFFFB74D)
                TunnelHealthStatus.NO_INTERNET -> Color(0xFFFF6B6B)
            }
            VpnConnectionState.CONNECTING -> Color(0xFF00D4FF)
            VpnConnectionState.DISCONNECTING -> Color(0xFFFFB74D)
            VpnConnectionState.ERROR -> Color(0xFFFF6B6B)
            VpnConnectionState.DISCONNECTED -> paletteColors.secondaryAccent
        },
        animationSpec = tween(520),
        label = "orbSecondaryColor"
    )

    val reduceMotion = rememberReduceMotion()
    val isReactorActive = !reduceMotion && (
        state == VpnConnectionState.CONNECTING ||
            state == VpnConnectionState.CONNECTED ||
            state == VpnConnectionState.DISCONNECTING
        )

    val buttonCornerRadius by animateDpAsState(
        targetValue = when (state) {
            VpnConnectionState.DISCONNECTED -> 76.dp // Full circle
            VpnConnectionState.CONNECTING -> 42.dp   // Expressive rounded square
            VpnConnectionState.CONNECTED -> 34.dp    // Shield squircle
            VpnConnectionState.DISCONNECTING -> 44.dp
            VpnConnectionState.ERROR -> 22.dp        // Sharper warning edges
        },
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "orbButtonShape"
    )
    val buttonShape = RoundedCornerShape(buttonCornerRadius)

    val orbitAngle: Float
    val counterOrbitAngle: Float
    val sonarSweep: Float
    val globePhase: Float
    val breathe: Float
    val rippleProgress: Float

    if (isReactorActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "vpnReactorMotion")
        val aOrbit by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        VpnConnectionState.CONNECTING -> 1900
                        VpnConnectionState.CONNECTED -> 7600
                        else -> 3200
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbitAngle"
        )
        val aCounter by infiniteTransition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == VpnConnectionState.CONNECTING) 2800 else 14000,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "counterOrbitAngle"
        )
        val aSonar by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == VpnConnectionState.CONNECTING) 2000 else 5400,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "sonarSweep"
        )
        val aGlobe by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "globePhase"
        )
        val aBreathe by infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.09f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == VpnConnectionState.CONNECTING) 900 else 2500,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orbBreathe"
        )
        val aRipple by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == VpnConnectionState.CONNECTING) 1250 else 2400,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbRipple"
        )
        orbitAngle = aOrbit
        counterOrbitAngle = aCounter
        sonarSweep = aSonar
        globePhase = aGlobe
        breathe = aBreathe
        rippleProgress = aRipple
    } else {
        orbitAngle = 0f
        counterOrbitAngle = 0f
        sonarSweep = 0f
        globePhase = 0f
        breathe = 1f
        rippleProgress = 0f
    }

    val orbScale by animateFloatAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> 1.04f
            VpnConnectionState.CONNECTING -> 0.97f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "orbScale"
    )

    // Live session timer
    var elapsedMs by remember(telemetry.connectedSinceMs, state) { mutableLongStateOf(0L) }
    LaunchedEffect(state, telemetry.connectedSinceMs) {
        if (state == VpnConnectionState.CONNECTED && telemetry.connectedSinceMs > 0L) {
            while (true) {
                elapsedMs = (System.currentTimeMillis() - telemetry.connectedSinceMs).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            elapsedMs = 0L
        }
    }

    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(282.dp),
            contentAlignment = Alignment.Center
        ) {
            // Outer HUD targeting brackets framing the reactor chamber
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp)) {
                drawHudCorners(
                    color = primaryColor.copy(
                        alpha = if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) 0.58f else 0.24f
                    ),
                    cornerLength = 18.dp,
                    strokeWidth = 1.6.dp
                )
            }

            // Ambient rotating 3D globe + calibrated tick dial + sonar sweep + quantum particles
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                val orbR = 76.dp.toPx()

                // 1. Volumetric breathing radial aura
                val auraR = maxR * (if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) 1.0f else 0.86f) * breathe
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(
                                alpha = when (state) {
                                    VpnConnectionState.CONNECTED -> 0.34f
                                    VpnConnectionState.CONNECTING -> 0.28f
                                    VpnConnectionState.ERROR -> 0.22f
                                    else -> 0.16f
                                }
                            ),
                            secondaryColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = auraR
                    ),
                    radius = auraR,
                    center = center
                )

                // 2. Subtle 3D global latitude/longitude wireframe sphere behind reactor
                val globeR = maxR * 0.88f
                val gridAlpha = when (state) {
                    VpnConnectionState.CONNECTED -> 0.19f
                    VpnConnectionState.CONNECTING -> 0.16f
                    else -> 0.09f
                }
                drawCircle(
                    color = primaryColor.copy(alpha = gridAlpha * 0.72f),
                    radius = globeR,
                    center = center,
                    style = Stroke(width = 0.8.dp.toPx())
                )
                val latLevels = floatArrayOf(-0.62f, -0.32f, 0f, 0.32f, 0.62f)
                for (lat in latLevels) {
                    val y = center.y + lat * globeR
                    val halfW = kotlin.math.sqrt((1f - lat * lat).coerceAtLeast(0f)) * globeR
                    val halfH = halfW * 0.18f
                    drawOval(
                        color = primaryColor.copy(alpha = gridAlpha * (if (lat == 0f) 0.9f else 0.55f)),
                        topLeft = Offset(center.x - halfW, y - halfH),
                        size = Size(halfW * 2f, halfH * 2f),
                        style = Stroke(width = 0.65.dp.toPx())
                    )
                }
                for (i in 0 until 4) {
                    val lon = globePhase + i * (PI.toFloat() / 4f)
                    val rx = kotlin.math.abs(cos(lon)) * globeR
                    if (rx > 4f) {
                        drawOval(
                            color = secondaryColor.copy(alpha = gridAlpha * 0.55f),
                            topLeft = Offset(center.x - rx, center.y - globeR),
                            size = Size(rx * 2f, globeR * 2f),
                            style = Stroke(width = 0.65.dp.toPx())
                        )
                    }
                }
                for (i in 0 until 6) {
                    val a = globePhase * 1.4f + i * (2f * PI.toFloat() / 6f)
                    val lat = sin(i * 1.3f) * 0.55f
                    val ringR = kotlin.math.sqrt((1f - lat * lat).coerceAtLeast(0f)) * globeR
                    val px = center.x + cos(a) * ringR
                    val py = center.y + lat * globeR + sin(a) * ringR * 0.14f
                    val frontFactor = ((sin(a) + 1f) / 2f).coerceIn(0.2f, 1f)
                    drawCircle(
                        color = primaryColor.copy(alpha = gridAlpha * 2.6f * frontFactor),
                        radius = 2.1.dp.toPx() * (0.7f + 0.5f * frontFactor),
                        center = Offset(px, py)
                    )
                }

                // 3. Sweeping threat-defense sonar radar wedge when CONNECTED / CONNECTING
                if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
                    rotate(degrees = sonarSweep, pivot = center) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    primaryColor.copy(alpha = 0.18f),
                                    secondaryColor.copy(alpha = 0.30f)
                                ),
                                center = center
                            ),
                            startAngle = 290f,
                            sweepAngle = 70f,
                            useCenter = true,
                            topLeft = Offset(center.x - globeR, center.y - globeR),
                            size = Size(globeR * 2f, globeR * 2f)
                        )
                    }
                }

                // 4. Precision calibrated compass tick marks around outer perimeter
                val tickOuter = maxR * 0.94f
                for (t in 0 until 36) {
                    val deg = t * 10.0
                    val rad = Math.toRadians(deg)
                    val isMajor = t % 3 == 0
                    val innerR = tickOuter - (if (isMajor) 7.dp.toPx() else 3.5.dp.toPx())
                    drawLine(
                        color = primaryColor.copy(alpha = if (isMajor) 0.45f else 0.18f),
                        start = Offset(center.x + cos(rad).toFloat() * innerR, center.y + sin(rad).toFloat() * innerR),
                        end = Offset(center.x + cos(rad).toFloat() * tickOuter, center.y + sin(rad).toFloat() * tickOuter),
                        strokeWidth = (if (isMajor) 1.4.dp else 0.8.dp).toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // 5. Expanding wave pulses (CONNECTED) OR Inward quantum particles (CONNECTING)
                if (state == VpnConnectionState.CONNECTED) {
                    for (wave in 0..1) {
                        val p = (rippleProgress + wave * 0.5f) % 1f
                        val r = orbR + p * (maxR - orbR) * 0.94f
                        val alpha = (1f - p) * 0.30f
                        drawCircle(
                            color = primaryColor.copy(alpha = alpha),
                            radius = r,
                            center = center,
                            style = Stroke(width = (1.6f * (1f - p * 0.5f)).dp.toPx())
                        )
                    }
                } else if (state == VpnConnectionState.CONNECTING) {
                    for (i in 0 until 8) {
                        val p = (rippleProgress + i * 0.125f) % 1f
                        val r = maxR * 0.92f - p * (maxR * 0.92f - orbR)
                        val ang = Math.toRadians((i * 45.0) + orbitAngle * 0.4)
                        val px = center.x + cos(ang).toFloat() * r
                        val py = center.y + sin(ang).toFloat() * r
                        drawCircle(
                            color = secondaryColor.copy(alpha = (1f - p * 0.3f) * 0.85f),
                            radius = (2.8f - p * 1.1f).dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }

                // 6. Outer counter-rotating dashed orbital ring
                val outerRingR = orbR + 30.dp.toPx()
                rotate(degrees = counterOrbitAngle, pivot = center) {
                    drawCircle(
                        color = primaryColor.copy(alpha = if (state == VpnConnectionState.CONNECTED) 0.28f else 0.14f),
                        radius = outerRingR,
                        center = center,
                        style = Stroke(
                            width = 1.1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 12f), 0f)
                        )
                    )
                }

                // 7. Inner rotating luminous reactor arc + glowing photon head
                val arcRingR = orbR + 15.dp.toPx()
                val arcBox = Size(arcRingR * 2f, arcRingR * 2f)
                val arcTopLeft = Offset(center.x - arcRingR, center.y - arcRingR)

                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = arcRingR,
                    center = center,
                    style = Stroke(width = 1.8.dp.toPx())
                )

                rotate(degrees = orbitAngle, pivot = center) {
                    val sweep = when (state) {
                        VpnConnectionState.CONNECTED -> 300f
                        VpnConnectionState.CONNECTING -> 130f
                        VpnConnectionState.DISCONNECTING -> 95f
                        VpnConnectionState.ERROR -> 65f
                        VpnConnectionState.DISCONNECTED -> 175f
                    }
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                primaryColor.copy(alpha = 0.45f),
                                secondaryColor,
                                primaryColor
                            ),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcBox,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )

                    val headRad = Math.toRadians(sweep.toDouble())
                    val hx = center.x + cos(headRad).toFloat() * arcRingR
                    val hy = center.y + sin(headRad).toFloat() * arcRingR
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.42f),
                        radius = 7.5.dp.toPx(),
                        center = Offset(hx, hy)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.8.dp.toPx(),
                        center = Offset(hx, hy)
                    )
                }

                if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
                    rotate(degrees = counterOrbitAngle * 1.45f, pivot = center) {
                        drawArc(
                            color = secondaryColor.copy(alpha = 0.68f),
                            startAngle = 12f,
                            sweepAngle = 68f,
                            useCenter = false,
                            topLeft = Offset(center.x - outerRingR, center.y - outerRingR),
                            size = Size(outerRingR * 2f, outerRingR * 2f),
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        val r2 = Math.toRadians(80.0)
                        drawCircle(
                            color = Color.White,
                            radius = 2.4.dp.toPx(),
                            center = Offset(
                                center.x + cos(r2).toFloat() * outerRingR,
                                center.y + sin(r2).toFloat() * outerRingR
                            )
                        )
                    }
                }
            }

            // 8. Expressive State-Morphed Primary Action Core
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidSpringScale(interactionSource, pressedScale = 0.92f)
                    .scale(orbScale)
                    .size(152.dp)
                    .clip(buttonShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(
                                    alpha = when (state) {
                                        VpnConnectionState.CONNECTED -> 0.44f
                                        VpnConnectionState.CONNECTING -> 0.36f
                                        VpnConnectionState.ERROR -> 0.32f
                                        else -> 0.22f
                                    }
                                ),
                                Color(0xFF0A121D),
                                Color(0xFF05080D)
                            ),
                            center = Offset(120f, 96f),
                            radius = 330f
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.42f),
                                primaryColor.copy(alpha = 0.72f),
                                secondaryColor.copy(alpha = 0.32f)
                            )
                        ),
                        shape = buttonShape
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true, color = primaryColor.copy(alpha = 0.38f)),
                        onClick = {
                            if (state == VpnConnectionState.CONNECTED) {
                                haptics.tick()
                            } else {
                                haptics.confirm()
                            }
                            onPowerClick()
                        }
                    )
                    .testTag("home_vpn_orb_button"),
                contentAlignment = Alignment.Center
            ) {
                // Specular top glass highlight + inner reticle ring
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.24f),
                        radius = size.minDimension / 2f - 10.dp.toPx(),
                        style = Stroke(
                            width = 0.8.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                        )
                    )
                    drawOval(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        ),
                        topLeft = Offset(size.width * 0.16f, size.height * 0.06f),
                        size = Size(size.width * 0.68f, size.height * 0.34f)
                    )
                }

                AnimatedContent(
                    targetState = state,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.78f, animationSpec = tween(240)))
                            .togetherWith(fadeOut(tween(160)) + scaleOut(targetScale = 0.85f))
                    },
                    label = "orbIconState"
                ) { st ->
                    if (st == VpnConnectionState.CONNECTED) {
                        val flagGlyph = telemetry.activeFlag.ifBlank { "🌐" }
                        val codeLabel = telemetry.exitCountryCode.ifBlank { "VPN" }.uppercase()
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier.size(72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                // Animated rotating halo around country flag crest
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    rotate(degrees = -orbitAngle * 1.4f, pivot = center) {
                                        drawArc(
                                            brush = Brush.sweepGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    primaryColor.copy(alpha = 0.78f),
                                                    secondaryColor,
                                                    Color.Transparent
                                                ),
                                                center = center
                                            ),
                                            startAngle = 0f,
                                            sweepAngle = 240f,
                                            useCenter = false,
                                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF07131D).copy(alpha = 0.90f))
                                        .border(1.dp, primaryColor.copy(alpha = 0.58f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = flagGlyph,
                                        fontSize = 36.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                // Honest health shield badge pinned at bottom-right
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(primaryColor)
                                        .border(1.4.dp, Color(0xFF03080D), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (health == TunnelHealthStatus.VERIFIED) Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                                        contentDescription = when (health) {
                                            TunnelHealthStatus.VERIFIED -> "اتصال تاییدشده"
                                            TunnelHealthStatus.VERIFYING, TunnelHealthStatus.IDLE -> "در حال بررسی تونل"
                                            TunnelHealthStatus.DEGRADED -> "اتصال ناپایدار"
                                            TunnelHealthStatus.NO_INTERNET -> "بدون تبادل داده"
                                        },
                                        tint = Color(0xFF02110B),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val healthLabel = when (health) {
                                TunnelHealthStatus.VERIFIED -> "VERIFIED"
                                TunnelHealthStatus.VERIFYING, TunnelHealthStatus.IDLE -> "CHECKING"
                                TunnelHealthStatus.DEGRADED -> "DEGRADED"
                                TunnelHealthStatus.NO_INTERNET -> "NO DATA"
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(primaryColor.copy(alpha = 0.22f))
                                    .border(0.6.dp, primaryColor.copy(alpha = 0.65f), CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "$codeLabel • $healthLabel",
                                    color = Color.White,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = HivaMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = when (st) {
                                    VpnConnectionState.CONNECTING -> Icons.Rounded.Lock
                                    VpnConnectionState.DISCONNECTING -> Icons.Rounded.PowerSettingsNew
                                    VpnConnectionState.ERROR -> Icons.Rounded.Refresh
                                    else -> Icons.Rounded.PowerSettingsNew
                                },
                                contentDescription = when (st) {
                                    VpnConnectionState.CONNECTING -> "در حال اتصال"
                                    else -> "اتصال VPN"
                                },
                                tint = when (st) {
                                    VpnConnectionState.ERROR -> AppleRed
                                    else -> Color.White
                                },
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = when (st) {
                                    VpnConnectionState.CONNECTING -> "صبر کنید"
                                    VpnConnectionState.DISCONNECTING -> "در حال قطع"
                                    VpnConnectionState.ERROR -> "تلاش مجدد"
                                    else -> if (hasServerReady) "اتصال" else "دریافت سرور"
                                },
                                color = Color.White.copy(alpha = 0.96f),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (st) {
                                    VpnConnectionState.CONNECTING -> "HANDSHAKE"
                                    VpnConnectionState.DISCONNECTING -> "CLOSING"
                                    VpnConnectionState.ERROR -> "RETRY"
                                    else -> "INITIATE"
                                },
                                color = primaryColor,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = HivaMonoFontFamily,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        val headline = when (state) {
            VpnConnectionState.CONNECTED -> when (health) {
                TunnelHealthStatus.VERIFIED -> "عبور واقعی ترافیک تایید و رمزگذاری شد"
                TunnelHealthStatus.VERIFYING, TunnelHealthStatus.IDLE -> "در حال راستی‌آزمایی واقعی تونل..."
                TunnelHealthStatus.DEGRADED -> "تونل متصل است اما کیفیت/سرعت ناپایدار است"
                TunnelHealthStatus.NO_INTERNET -> "اتصال برقرار شد ولی داده‌ای عبور نمی‌کند — سرور را عوض کنید"
            }
            VpnConnectionState.CONNECTING -> "در حال برقراری تونل امن sing-box..."
            VpnConnectionState.DISCONNECTING -> "در حال بستن امن تونل..."
            VpnConnectionState.ERROR -> "برقراری اتصال ناموفق بود"
            VpnConnectionState.DISCONNECTED -> if (hasServerReady) "برای فعال‌سازی سپر امنیتی لمس کنید" else "ابتدا سرورها را همگام‌سازی کنید"
        }

        Text(
            text = headline,
            color = when (state) {
                VpnConnectionState.CONNECTED -> primaryColor
                VpnConnectionState.ERROR -> AppleRed
                VpnConnectionState.CONNECTING -> AppleTeal
                else -> AppleTextPrimary
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(7.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (state == VpnConnectionState.CONNECTED) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(primaryColor.copy(alpha = 0.16f))
                        .border(0.7.dp, primaryColor.copy(alpha = 0.50f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = VpnStateHolder.formatDuration(elapsedMs),
                        color = primaryColor,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = HivaMonoFontFamily
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            if (engineBadge.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF0A111C))
                        .border(0.6.dp, primaryColor.copy(alpha = 0.30f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = engineBadge,
                        color = AppleTextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = HivaMonoFontFamily
                    )
                }
            }
        }
    }
}
