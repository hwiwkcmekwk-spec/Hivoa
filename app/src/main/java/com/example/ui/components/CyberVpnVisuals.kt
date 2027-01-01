package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.HivaTheme
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnSettings
import com.example.vpn.VpnTelemetry

/**
 * Live 4-node Encrypted Tunnel Pipeline strip:
 * DEVICE -> TUN STACK -> CIPHER -> EXIT NODE
 * All labels come strictly from real VpnSettings, VpnTelemetry, and IpLocationInfo.
 * Traveling light packets animate continuously while CONNECTED or CONNECTING.
 */
@Composable
fun TunnelPipelineStrip(
    telemetry: VpnTelemetry,
    settings: VpnSettings,
    myIpInfo: IpLocationInfo?,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val state = telemetry.state
    val isLive = state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING

    val linkColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> AppleGreen
            VpnConnectionState.CONNECTING -> AppleTeal
            VpnConnectionState.DISCONNECTING -> AppleOrange
            VpnConnectionState.ERROR -> AppleRed
            VpnConnectionState.DISCONNECTED -> paletteColors.accent.copy(alpha = 0.55f)
        },
        animationSpec = tween(420),
        label = "pipelineLinkColor"
    )

    val packetT: Float
    if (isLive) {
        val infiniteTransition = rememberInfiniteTransition(label = "pipelinePackets")
        val aPacket by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == VpnConnectionState.CONNECTING) 1100 else 2200,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "pipelinePacketT"
        )
        packetT = aPacket
    } else {
        packetT = 0f
    }

    val tunLabel = settings.stackMode.name
    val cipherLabel = if (isLive) {
        telemetry.activeProtocol
            .takeIf { it.isNotBlank() }
            ?.substringBefore(" ")
            ?.uppercase()
            ?: "--"
    } else {
        "--"
    }
    val exitLabel = if (isLive) {
        telemetry.exitCountryCode
            .takeIf { it.isNotBlank() }
            ?.uppercase()
            ?: "نامشخص"
    } else {
        myIpInfo?.countryCode
            ?.takeIf { it.isNotBlank() }
            ?.uppercase()
            ?: "DIRECT"
    }
    val exitFlag = if (isLive) {
        telemetry.activeFlag.takeIf { it.isNotBlank() && it != "🌐" && it != "⚡" }
    } else {
        myIpInfo?.flagEmoji?.takeIf { it.isNotBlank() && it != "🌐" }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF04080D).copy(alpha = 0.94f))
            .border(
                width = 0.8.dp,
                color = if (isLive) linkColor.copy(alpha = 0.44f) else Color.White.copy(alpha = 0.09f),
                shape = RoundedCornerShape(20.dp)
            )
            .testTag("home_tunnel_pipeline")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(
                color = linkColor.copy(alpha = if (isLive) 0.72f else 0.30f),
                cornerLength = 10.dp,
                strokeWidth = 1.4.dp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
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
                    BreathingStatusDot(color = linkColor, size = 6.dp, isActive = isLive)
                    Text(
                        text = when (state) {
                            VpnConnectionState.CONNECTED -> "ROUTE // ENCRYPTED"
                            VpnConnectionState.CONNECTING -> "ROUTE // HANDSHAKE"
                            VpnConnectionState.DISCONNECTING -> "ROUTE // CLOSING"
                            VpnConnectionState.ERROR -> "ROUTE // FAULT"
                            VpnConnectionState.DISCONNECTED -> "ROUTE // STANDBY"
                        },
                        color = linkColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.8.sp
                    )
                }
                Text(
                    text = if (settings.enableTlsFragment) "FRAG: ON • ${settings.dnsMode.name}" else "DNS: ${settings.dnsMode.name}",
                    color = AppleTextTertiary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 4-Node horizontal schematic with animated fiber-optic connectors
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PipelineNodeBadge(
                    icon = Icons.Rounded.Smartphone,
                    title = "DEVICE",
                    accent = if (isLive) linkColor else AppleTextSecondary,
                    isActive = isLive
                )
                PipelineConnector(
                    color = linkColor,
                    isLive = isLive,
                    phase = packetT,
                    modifier = Modifier.weight(1f)
                )
                PipelineNodeBadge(
                    icon = Icons.Rounded.Memory,
                    title = tunLabel,
                    accent = if (isLive) linkColor else paletteColors.accent,
                    isActive = isLive
                )
                PipelineConnector(
                    color = linkColor,
                    isLive = isLive,
                    phase = (packetT + 0.33f) % 1f,
                    modifier = Modifier.weight(1f)
                )
                PipelineNodeBadge(
                    icon = Icons.Rounded.Lock,
                    title = cipherLabel,
                    accent = if (isLive) linkColor else AppleTeal,
                    isActive = isLive
                )
                PipelineConnector(
                    color = linkColor,
                    isLive = isLive,
                    phase = (packetT + 0.66f) % 1f,
                    modifier = Modifier.weight(1f)
                )
                PipelineNodeBadge(
                    icon = Icons.Rounded.Public,
                    title = exitLabel,
                    accent = if (isLive) linkColor else AppleTextSecondary,
                    isActive = isLive,
                    flagEmoji = exitFlag
                )
            }
        }
    }
}

/**
 * Prominent Dark-OLED active exit country identity banner rendered right below the reactor orb when connected.
 * Displays the real verified exit country flag logo, code pill, city/ISP, public IP, and a pulsing beacon.
 */
@Composable
fun ActiveExitCountryBanner(
    telemetry: VpnTelemetry,
    myIpInfo: IpLocationInfo?,
    onRefreshIp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val flagEmoji = telemetry.activeFlag.takeIf { it.isNotBlank() && it != "⚡" && it != "🌐" }
        ?: "🌐"
    val countryName = telemetry.exitCountryName.ifBlank {
        if (telemetry.exitFlagVerified) telemetry.exitCountryCode else "نامشخص"
    }
    val countryCode = telemetry.exitCountryCode.uppercase()
    val cityText = telemetry.exitCity
    val ispText = telemetry.exitIsp
    val ipText = telemetry.exitIp.ifBlank { "" }
    val metaLine = buildString {
        if (cityText.isNotBlank()) append(cityText)
        if (ispText.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(ispText)
        }
        if (isEmpty()) {
            append(if (telemetry.exitFlagVerified) "مسیر خروجی تونل تأییدشده" else "در انتظار تأیید IP خروجی از داخل تونل...")
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF050E14).copy(alpha = 0.96f))
            .gyroMetallicSheen(
                sheenColor = AppleGreen,
                cornerRadius = 22.dp,
                intensity = 0.22f
            )
            .border(0.9.dp, AppleGreen.copy(alpha = 0.52f), RoundedCornerShape(22.dp))
            .testTag("home_active_exit_country_banner")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(
                color = AppleGreen.copy(alpha = 0.78f),
                cornerLength = 12.dp,
                strokeWidth = 1.6.dp
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Glowing Circular Country Flag Crest
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(AppleGreen.copy(alpha = 0.28f), Color(0xFF07131D))
                        )
                    )
                    .border(1.2.dp, AppleGreen.copy(alpha = 0.72f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = flagEmoji, fontSize = 30.sp)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BreathingStatusDot(color = AppleGreen, size = 6.dp, isActive = true)
                    Text(
                        text = if (telemetry.exitFlagVerified) "EXIT // VERIFIED" else "EXIT // ACTIVE",
                        color = AppleGreen,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.7.sp
                    )
                    if (countryCode.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(AppleGreen.copy(alpha = 0.18f))
                                .border(0.5.dp, AppleGreen.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = countryCode,
                                color = AppleGreen,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
                Text(
                    text = countryName,
                    color = AppleTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metaLine,
                    color = AppleTextSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (ipText.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = AppleTeal,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = ipText,
                            color = AppleTeal,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(
                onClick = onRefreshIp,
                modifier = Modifier.testTag("refresh_exit_country_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "به‌روزرسانی کشور خروجی",
                    tint = AppleGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PipelineNodeBadge(
    icon: ImageVector,
    title: String,
    accent: Color,
    isActive: Boolean,
    flagEmoji: String? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isActive) accent.copy(alpha = 0.16f) else Color(0xFF0B121D))
                .border(
                    width = 0.7.dp,
                    color = if (isActive) accent.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(9.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!flagEmoji.isNullOrBlank()) {
                Text(text = flagEmoji, fontSize = 15.sp)
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isActive) accent else AppleTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Text(
            text = title,
            color = if (isActive) AppleTextPrimary else AppleTextTertiary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PipelineConnector(
    color: Color,
    isLive: Boolean,
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .height(30.dp)
            .padding(bottom = 11.dp, start = 2.dp, end = 2.dp)
    ) {
        val y = size.height / 2f
        val w = size.width

        drawLine(
            color = if (isLive) color.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.12f),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round
        )

        if (isLive) {
            val px = w * phase
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, color, Color.Transparent),
                    startX = (px - 14.dp.toPx()).coerceAtLeast(0f),
                    endX = (px + 14.dp.toPx()).coerceAtMost(w)
                ),
                start = Offset((px - 14.dp.toPx()).coerceAtLeast(0f), y),
                end = Offset((px + 14.dp.toPx()).coerceAtMost(w), y),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = color.copy(alpha = 0.42f),
                radius = 4.2.dp.toPx(),
                center = Offset(px, y)
            )
            drawCircle(
                color = Color.White,
                radius = 1.5.dp.toPx(),
                center = Offset(px, y)
            )
        }
    }
}
