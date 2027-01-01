package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ProxyConfig
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaTheme
import com.example.vpn.TunnelHealthStatus
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStateHolder
import com.example.vpn.VpnTelemetry
import kotlinx.coroutines.delay

/**
 * iOS 26 Liquid Glass VPN Power Control Card.
 * Displays real connection state, live elapsed duration, and real traffic telemetry from sing-box.
 */
@Composable
fun VpnControlCard(
    telemetry: VpnTelemetry,
    selectedConfig: ProxyConfig?,
    onPowerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val interactionSource = remember { MutableInteractionSource() }

    val state = telemetry.state
    val isConnected = state == VpnConnectionState.CONNECTED
    val isConnecting = state == VpnConnectionState.CONNECTING || state == VpnConnectionState.DISCONNECTING
    val isError = state == VpnConnectionState.ERROR

    var elapsedMs by remember(telemetry.connectedSinceMs, isConnected) {
        mutableLongStateOf(
            if (isConnected && telemetry.connectedSinceMs > 0L) {
                (System.currentTimeMillis() - telemetry.connectedSinceMs).coerceAtLeast(0L)
            } else 0L
        )
    }
    LaunchedEffect(isConnected, telemetry.connectedSinceMs) {
        if (isConnected && telemetry.connectedSinceMs > 0L) {
            while (true) {
                elapsedMs = (System.currentTimeMillis() - telemetry.connectedSinceMs).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            elapsedMs = 0L
        }
    }

    val accentColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> AppleGreen
            VpnConnectionState.CONNECTING, VpnConnectionState.DISCONNECTING -> AppleOrange
            VpnConnectionState.ERROR -> AppleRed
            VpnConnectionState.DISCONNECTED -> paletteColors.accent
        },
        animationSpec = tween(350),
        label = "vpnAccentColor"
    )

    val pulseAlpha: Float
    val spinAngle: Float
    if (isConnected || isConnecting) {
        val infiniteTransition = rememberInfiniteTransition(label = "vpnRingAnim")
        val aPulse by infiniteTransition.animateFloat(
            initialValue = 0.22f,
            targetValue = 0.62f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "vpnPulseAlpha"
        )
        val aSpin by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1300, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vpnSpinAngle"
        )
        pulseAlpha = aPulse
        spinAngle = aSpin
    } else {
        pulseAlpha = 0.28f
        spinAngle = 0f
    }

    val statusTitle = when (state) {
        VpnConnectionState.CONNECTED -> when (telemetry.healthStatus) {
            TunnelHealthStatus.VERIFIED -> "متصل — تأییدشده"
            TunnelHealthStatus.DEGRADED -> "متصل — ناپایدار"
            TunnelHealthStatus.NO_INTERNET -> "متصل — بدون اینترنت"
            TunnelHealthStatus.VERIFYING, TunnelHealthStatus.IDLE -> "متصل — در حال بررسی..."
        }
        VpnConnectionState.CONNECTING -> "در حال برقراری تونل..."
        VpnConnectionState.DISCONNECTING -> "در حال قطع اتصال..."
        VpnConnectionState.ERROR -> "خطا در اتصال"
        VpnConnectionState.DISCONNECTED -> "آماده اتصال"
    }

    val targetFlag = when {
        telemetry.state != VpnConnectionState.DISCONNECTED && telemetry.activeFlag.isNotBlank() -> telemetry.activeFlag
        selectedConfig != null -> selectedConfig.flagEmoji.ifBlank { "🌐" }
        else -> "🌐"
    }

    val targetSubtitle = when {
        telemetry.state != VpnConnectionState.DISCONNECTED && telemetry.activeName.isNotBlank() -> {
            listOfNotNull(
                telemetry.activeProtocol.takeIf { it.isNotBlank() },
                telemetry.activeName.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
        }
        selectedConfig != null -> {
            val country = when {
                selectedConfig.countryCode == "CDN" -> "کلادفلر CDN"
                selectedConfig.countryName.isNotBlank() -> selectedConfig.countryName.substringBefore(" (")
                else -> selectedConfig.server
            }
            val pingPart = if (selectedConfig.isAlive && selectedConfig.pingMs > 0) "${selectedConfig.pingMs}ms" else null
            listOfNotNull(country, selectedConfig.protocol.label, pingPart).joinToString(" · ")
        }
        else -> "یک سرور را برای اتصال انتخاب کنید"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 0.8.dp,
                color = accentColor.copy(alpha = if (isConnected || isConnecting) 0.42f else 0.16f),
                shape = RoundedCornerShape(24.dp)
            )
            .gyroMetallicSheen(
                sheenColor = accentColor,
                cornerRadius = 24.dp,
                intensity = 0.14f,
                showRim = false
            ),
        color = paletteColors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Big Liquid Glass Power Button
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .minimumInteractiveComponentSize()
                        .liquidSpringScale(interactionSource, pressedScale = 0.91f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true, color = accentColor.copy(alpha = 0.35f)),
                            onClick = {
                                if (isConnected) haptics.confirm() else haptics.tap()
                                onPowerClick()
                            }
                        )
                        .testTag("vpn_power_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 3.2.dp.toPx()
                        if (isConnected) {
                            drawCircle(
                                color = accentColor.copy(alpha = pulseAlpha * 0.45f),
                                radius = size.minDimension / 2f
                            )
                            drawCircle(
                                color = accentColor.copy(alpha = 0.7f),
                                radius = (size.minDimension / 2f) - strokeW,
                                style = Stroke(width = strokeW)
                            )
                        } else if (isConnecting) {
                            rotate(spinAngle) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(
                                            Color.Transparent,
                                            accentColor.copy(alpha = 0.2f),
                                            accentColor
                                        )
                                    ),
                                    startAngle = 0f,
                                    sweepAngle = 290f,
                                    useCenter = false,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                )
                            }
                        } else {
                            drawCircle(
                                color = accentColor.copy(alpha = 0.28f),
                                radius = (size.minDimension / 2f) - strokeW,
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        accentColor.copy(alpha = if (isConnected) 0.95f else 0.24f),
                                        accentColor.copy(alpha = if (isConnected) 0.75f else 0.12f)
                                    )
                                )
                            )
                            .border(
                                0.8.dp,
                                if (isConnected) Color.White.copy(alpha = 0.38f) else accentColor.copy(alpha = 0.45f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.4.dp,
                                color = accentColor
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = if (isConnected) "قطع اتصال VPN" else "اتصال VPN",
                                tint = if (isConnected) Color.White else accentColor,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                // Status & Selected Server Summary
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                    .background(accentColor.copy(alpha = 0.75f))
                            )
                        }
                        Text(
                            text = statusTitle,
                            color = AppleTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = targetFlag, fontSize = 14.sp)
                        Text(
                            text = targetSubtitle,
                            color = AppleTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }

                    Text(
                        text = when (state) {
                            VpnConnectionState.CONNECTED -> "تونل رمزگذاری‌شده sing-box فعال است"
                            VpnConnectionState.CONNECTING -> "در حال ساخت رابط TUN و اتصال..."
                            VpnConnectionState.DISCONNECTING -> "در حال بستن اتصال..."
                            VpnConnectionState.ERROR -> "برای تلاش مجدد یا تغییر سرور لمس کنید"
                            VpnConnectionState.DISCONNECTED -> "لمس دکمه برای اتصال واقعی سیستمی"
                        },
                        color = AppleTextTertiary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Live Real Telemetry Strip when Connected
            AnimatedVisibility(
                visible = isConnected,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(paletteColors.surfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VpnTelemetryPill(
                        icon = Icons.Rounded.ArrowDownward,
                        label = VpnStateHolder.formatRate(telemetry.downlinkBytesPerSec),
                        subLabel = VpnStateHolder.formatBytes(telemetry.downlinkTotalBytes),
                        tint = AppleGreen
                    )
                    VpnTelemetryPill(
                        icon = Icons.Rounded.ArrowUpward,
                        label = VpnStateHolder.formatRate(telemetry.uplinkBytesPerSec),
                        subLabel = VpnStateHolder.formatBytes(telemetry.uplinkTotalBytes),
                        tint = paletteColors.accent
                    )
                    VpnTelemetryPill(
                        icon = Icons.Rounded.Schedule,
                        label = VpnStateHolder.formatDuration(elapsedMs),
                        subLabel = "زمان اتصال",
                        tint = AppleTextPrimary
                    )
                }
            }

            // Error notice strip
            AnimatedVisibility(
                visible = isError && !telemetry.errorMessage.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppleRed.copy(alpha = 0.14f))
                        .border(0.5.dp, AppleRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = AppleRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = telemetry.errorMessage.orEmpty(),
                        color = AppleTextPrimary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VpnTelemetryPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subLabel: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Column {
            Text(
                text = label,
                color = AppleTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
            Text(
                text = subLabel,
                color = AppleTextTertiary,
                fontSize = 9.5.sp,
                maxLines = 1
            )
        }
    }
}
