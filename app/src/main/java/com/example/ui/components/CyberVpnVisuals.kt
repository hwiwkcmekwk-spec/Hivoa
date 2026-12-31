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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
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

    val infiniteTransition = rememberInfiniteTransition(label = "pipelinePackets")
    val packetT by infiniteTransition.animateFloat(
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

    val tunLabel = settings.stackMode.name
    val cipherLabel = telemetry.activeProtocol
        .takeIf { it.isNotBlank() && isLive }
        ?.substringBefore(" ")
        ?.uppercase()
        ?: if (settings.enableTlsFragment) "TLS+FRAG" else "TLS"
    val exitLabel = myIpInfo?.countryCode
        ?.takeIf { it.isNotBlank() }
        ?.uppercase()
        ?: if (isLive) "RELAY" else "DIRECT"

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
                    BreathingStatusDot(color = linkColor, size = 6.dp)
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
                    isActive = isLive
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
    isActive: Boolean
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
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isActive) accent else AppleTextSecondary,
                modifier = Modifier.size(15.dp)
            )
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
