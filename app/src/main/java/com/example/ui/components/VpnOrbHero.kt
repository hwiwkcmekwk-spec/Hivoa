package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import com.example.ui.theme.HivaTheme
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStateHolder
import com.example.vpn.VpnTelemetry
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Flagship Spatial Liquid Glass VPN Power Orb.
 * Combines a lightweight rotating 3D globe backdrop, counter-rotating orbital rings,
 * traveling data-packet particles, breathing volumetric aura, specular glass orb core,
 * and live session timer.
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

    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> AppleGreen
            VpnConnectionState.CONNECTING -> AppleTeal
            VpnConnectionState.DISCONNECTING -> AppleOrange
            VpnConnectionState.ERROR -> AppleRed
            VpnConnectionState.DISCONNECTED -> paletteColors.accent
        },
        animationSpec = tween(550),
        label = "orbPrimaryColor"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> Color(0xFF00E5A0)
            VpnConnectionState.CONNECTING -> paletteColors.accent
            VpnConnectionState.DISCONNECTING -> Color(0xFFFFB74D)
            VpnConnectionState.ERROR -> Color(0xFFFF7A6B)
            VpnConnectionState.DISCONNECTED -> paletteColors.secondaryAccent
        },
        animationSpec = tween(550),
        label = "orbSecondaryColor"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "vpnOrbMotion")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    VpnConnectionState.CONNECTING -> 2200
                    VpnConnectionState.CONNECTED -> 9000
                    else -> 24000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )
    val counterOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == VpnConnectionState.CONNECTING) 3200 else 16000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "counterOrbitAngle"
    )
    val globePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "globePhase"
    )
    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == VpnConnectionState.CONNECTING) 950 else 2800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbBreathe"
    )
    val rippleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == VpnConnectionState.CONNECTING) 1400 else 2600,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbRipple"
    )

    val orbScale by animateFloatAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> 1.03f
            VpnConnectionState.CONNECTING -> 0.98f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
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
            modifier = Modifier.size(268.dp),
            contentAlignment = Alignment.Center
        ) {
            // Ambient rotating 3D globe wireframe + orbital arcs + volumetric glow
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                val orbR = 76.dp.toPx()

                // 1. Volumetric breathing radial aura
                val auraR = maxR * (if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) 0.98f else 0.85f) * breathe
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(
                                alpha = when (state) {
                                    VpnConnectionState.CONNECTED -> 0.28f
                                    VpnConnectionState.CONNECTING -> 0.24f
                                    VpnConnectionState.ERROR -> 0.20f
                                    else -> 0.14f
                                }
                            ),
                            secondaryColor.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = auraR
                    ),
                    radius = auraR,
                    center = center
                )

                // 2. Subtle 3D global latitude/longitude sphere behind orb
                val globeR = maxR * 0.90f
                val gridAlpha = when (state) {
                    VpnConnectionState.CONNECTED -> 0.16f
                    VpnConnectionState.CONNECTING -> 0.14f
                    else -> 0.08f
                }
                drawCircle(
                    color = primaryColor.copy(alpha = gridAlpha * 0.7f),
                    radius = globeR,
                    center = center,
                    style = Stroke(width = 0.8.dp.toPx())
                )
                // Latitude ellipses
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
                // Rotating meridians
                for (i in 0 until 4) {
                    val lon = globePhase + i * (PI.toFloat() / 4f)
                    val rx = kotlin.math.abs(cos(lon)) * globeR
                    if (rx > 4f) {
                        drawOval(
                            color = secondaryColor.copy(alpha = gridAlpha * 0.5f),
                            topLeft = Offset(center.x - rx, center.y - globeR),
                            size = Size(rx * 2f, globeR * 2f),
                            style = Stroke(width = 0.65.dp.toPx())
                        )
                    }
                }
                // Orbiting subtle globe node dots
                for (i in 0 until 6) {
                    val a = globePhase * 1.4f + i * (2f * PI.toFloat() / 6f)
                    val lat = sin(i * 1.3f) * 0.55f
                    val ringR = kotlin.math.sqrt((1f - lat * lat).coerceAtLeast(0f)) * globeR
                    val px = center.x + cos(a) * ringR
                    val py = center.y + lat * globeR + sin(a) * ringR * 0.14f
                    val frontFactor = ((sin(a) + 1f) / 2f).coerceIn(0.2f, 1f)
                    drawCircle(
                        color = primaryColor.copy(alpha = gridAlpha * 2.4f * frontFactor),
                        radius = 2.dp.toPx() * (0.7f + 0.5f * frontFactor),
                        center = Offset(px, py)
                    )
                }

                // 3. Expanding concentric ripple rings when connecting/connected
                if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
                    for (wave in 0..1) {
                        val p = (rippleProgress + wave * 0.5f) % 1f
                        val r = orbR + p * (maxR - orbR) * 0.96f
                        val alpha = (1f - p) * if (state == VpnConnectionState.CONNECTING) 0.42f else 0.25f
                        drawCircle(
                            color = primaryColor.copy(alpha = alpha),
                            radius = r,
                            center = center,
                            style = Stroke(width = (1.6f * (1f - p * 0.5f)).dp.toPx())
                        )
                    }
                }

                // 4. Outer counter-rotating precision dashed ring
                val outerRingR = orbR + 30.dp.toPx()
                rotate(degrees = counterOrbitAngle, pivot = center) {
                    drawCircle(
                        color = Color.White.copy(alpha = if (state == VpnConnectionState.CONNECTED) 0.16f else 0.09f),
                        radius = outerRingR,
                        center = center,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 14f), 0f)
                        )
                    )
                }

                // 5. Inner rotating luminous energy arc + traveling data packet dots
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
                        VpnConnectionState.CONNECTED -> 290f
                        VpnConnectionState.CONNECTING -> 120f
                        VpnConnectionState.DISCONNECTING -> 95f
                        VpnConnectionState.ERROR -> 60f
                        VpnConnectionState.DISCONNECTED -> 165f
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
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Bright packet head dot
                    val headRad = Math.toRadians(sweep.toDouble())
                    val hx = center.x + cos(headRad).toFloat() * arcRingR
                    val hy = center.y + sin(headRad).toFloat() * arcRingR
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.35f),
                        radius = 7.dp.toPx(),
                        center = Offset(hx, hy)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.8.dp.toPx(),
                        center = Offset(hx, hy)
                    )
                }

                // Secondary subtle arc when connected
                if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
                    rotate(degrees = counterOrbitAngle * 1.4f, pivot = center) {
                        drawArc(
                            color = secondaryColor.copy(alpha = 0.6f),
                            startAngle = 15f,
                            sweepAngle = 62f,
                            useCenter = false,
                            topLeft = Offset(center.x - outerRingR, center.y - outerRingR),
                            size = Size(outerRingR * 2f, outerRingR * 2f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        val r2 = Math.toRadians(77.0)
                        drawCircle(
                            color = secondaryColor,
                            radius = 3.dp.toPx(),
                            center = Offset(
                                center.x + cos(r2).toFloat() * outerRingR,
                                center.y + sin(r2).toFloat() * outerRingR
                            )
                        )
                    }
                }
            }

            // 6. Tactile Spatial Liquid Glass Orb Button
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidSpringScale(interactionSource, pressedScale = 0.91f)
                    .scale(orbScale)
                    .size(152.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(
                                    alpha = when (state) {
                                        VpnConnectionState.CONNECTED -> 0.48f
                                        VpnConnectionState.CONNECTING -> 0.40f
                                        VpnConnectionState.ERROR -> 0.34f
                                        else -> 0.24f
                                    }
                                ),
                                paletteColors.surfaceElevated.copy(alpha = 0.92f),
                                paletteColors.surface.copy(alpha = 0.98f)
                            ),
                            center = Offset(120f, 100f),
                            radius = 340f
                        )
                    )
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.42f),
                                primaryColor.copy(alpha = 0.55f),
                                secondaryColor.copy(alpha = 0.25f)
                            )
                        ),
                        shape = CircleShape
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
                // Specular top glass highlight crescent
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawOval(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent
                            )
                        ),
                        topLeft = Offset(size.width * 0.16f, size.height * 0.06f),
                        size = Size(size.width * 0.68f, size.height * 0.36f)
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
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when (st) {
                                VpnConnectionState.CONNECTED -> Icons.Rounded.VerifiedUser
                                VpnConnectionState.CONNECTING -> Icons.Rounded.Lock
                                VpnConnectionState.DISCONNECTING -> Icons.Rounded.PowerSettingsNew
                                VpnConnectionState.ERROR -> Icons.Rounded.Refresh
                                VpnConnectionState.DISCONNECTED -> Icons.Rounded.PowerSettingsNew
                            },
                            contentDescription = when (st) {
                                VpnConnectionState.CONNECTED -> "قطع اتصال VPN"
                                VpnConnectionState.CONNECTING -> "در حال اتصال"
                                else -> "اتصال VPN"
                            },
                            tint = when (st) {
                                VpnConnectionState.CONNECTED -> Color.White
                                VpnConnectionState.ERROR -> AppleRed
                                else -> Color.White
                            },
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when (st) {
                                VpnConnectionState.CONNECTED -> "متصل"
                                VpnConnectionState.CONNECTING -> "صبر کنید"
                                VpnConnectionState.DISCONNECTING -> "در حال قطع"
                                VpnConnectionState.ERROR -> "تلاش مجدد"
                                VpnConnectionState.DISCONNECTED -> if (hasServerReady) "اتصال" else "دریافت سرور"
                            },
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Crisp status headline & timer
        val headline = when (state) {
            VpnConnectionState.CONNECTED -> "اتصال شما کاملاً رمزگذاری و امن است"
            VpnConnectionState.CONNECTING -> "در حال برقراری تونل امن sing-box..."
            VpnConnectionState.DISCONNECTING -> "در حال بستن امن تونل..."
            VpnConnectionState.ERROR -> "برقراری اتصال ناموفق بود"
            VpnConnectionState.DISCONNECTED -> if (hasServerReady) "برای شروع حفاظت لمس کنید" else "ابتدا سرورها را همگام‌سازی کنید"
        }

        Text(
            text = headline,
            color = when (state) {
                VpnConnectionState.CONNECTED -> AppleGreen
                VpnConnectionState.ERROR -> AppleRed
                VpnConnectionState.CONNECTING -> AppleTeal
                else -> AppleTextPrimary
            },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (state == VpnConnectionState.CONNECTED) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(AppleGreen.copy(alpha = 0.16f))
                        .border(0.6.dp, AppleGreen.copy(alpha = 0.42f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = VpnStateHolder.formatDuration(elapsedMs),
                        color = AppleGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            if (engineBadge.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(paletteColors.surfaceElevated.copy(alpha = 0.85f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = engineBadge,
                        color = AppleTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
