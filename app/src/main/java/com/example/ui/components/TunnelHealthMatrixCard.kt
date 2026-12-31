package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.vpn.TunnelHealthStatus
import com.example.vpn.VpnTelemetry

/**
 * Honest real-time Tunnel Health Verification & Stability Matrix.
 * Displays real measured Jitter (ms), Packet-Loss (%), Stability Score (0..100),
 * and provides a 1-tap Re-Probe and Auto-Switch button when the active tunnel stops passing traffic.
 */
@Composable
fun TunnelHealthMatrixCard(
    telemetry: VpnTelemetry,
    onReprobe: () -> Unit,
    onAutoSwitchNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (accent, badgeText, titleText) = when (telemetry.healthStatus) {
        TunnelHealthStatus.VERIFIED -> Triple(AppleGreen, "VERIFIED", "عبور واقعی ترافیک تایید شد")
        TunnelHealthStatus.VERIFYING -> Triple(AppleTeal, "VERIFYING", "در حال بررسی واقعی اتصال...")
        TunnelHealthStatus.DEGRADED -> Triple(AppleOrange, "DEGRADED", "اتصال ناپایدار یا کند است")
        TunnelHealthStatus.NO_INTERNET -> Triple(AppleRed, "NO DATA", "سرور پکتی عبور نمی‌دهد — تعویض پیشنهاد می‌شود")
        TunnelHealthStatus.IDLE -> Triple(AppleTeal, "STANDBY", "آماده ارزیابی تونل")
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF050B12).copy(alpha = 0.95f))
            .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .testTag("home_tunnel_health_matrix")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(
                color = accent.copy(alpha = 0.72f),
                cornerLength = 10.dp,
                strokeWidth = 1.4.dp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (telemetry.healthStatus == TunnelHealthStatus.VERIFYING || telemetry.isTestingTunnel) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 1.8.dp,
                            color = accent
                        )
                    } else {
                        Icon(
                            imageVector = if (telemetry.healthStatus == TunnelHealthStatus.NO_INTERNET || telemetry.healthStatus == TunnelHealthStatus.DEGRADED) {
                                Icons.Rounded.WarningAmber
                            } else {
                                Icons.Rounded.NetworkCheck
                            },
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "TUNNEL HEALTH // $badgeText",
                            color = accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = titleText,
                            color = AppleTextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onReprobe,
                    enabled = !telemetry.isTestingTunnel,
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(0.6.dp, accent.copy(alpha = 0.45f), CircleShape)
                        .testTag("health_reprobe_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تست مجدد تونل",
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "تست",
                            color = accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3 Real Measured Stability KPIs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HealthMetricPill(
                    label = "ثبات",
                    value = if (telemetry.probesSent > 0) "${telemetry.stabilityScore}%" else "--",
                    color = when {
                        telemetry.probesSent == 0 -> AppleTextSecondary
                        telemetry.stabilityScore >= 75 -> AppleGreen
                        telemetry.stabilityScore >= 45 -> AppleOrange
                        else -> AppleRed
                    },
                    modifier = Modifier.weight(1f)
                )
                HealthMetricPill(
                    label = "جیتر",
                    value = if (telemetry.rttSamples.size >= 2) "${telemetry.jitterMs} ms" else "--",
                    color = if (telemetry.jitterMs in 0..80) AppleTeal else AppleOrange,
                    modifier = Modifier.weight(1f)
                )
                HealthMetricPill(
                    label = "پکت‌لاس",
                    value = if (telemetry.probesSent > 0) "${telemetry.packetLossPercent}%" else "--",
                    color = when {
                        telemetry.probesSent == 0 -> AppleTextSecondary
                        telemetry.packetLossPercent == 0 -> AppleGreen
                        telemetry.packetLossPercent < 40 -> AppleOrange
                        else -> AppleRed
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Show prominent 1-tap Auto-Switch action when tunnel is failing or degraded
            if (telemetry.healthStatus == TunnelHealthStatus.NO_INTERNET || telemetry.healthStatus == TunnelHealthStatus.DEGRADED) {
                Surface(
                    onClick = onAutoSwitchNext,
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .border(0.7.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(14.dp))
                        .testTag("health_auto_switch_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "پرش خودکار به سریع‌ترین سرور بعدی",
                            color = AppleTextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthMetricPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A121D))
            .border(0.6.dp, color.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = AppleTextTertiary,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = color,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}
