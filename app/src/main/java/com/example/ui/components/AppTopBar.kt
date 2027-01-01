package com.example.ui.components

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.IpLocationInfo
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiGradientEnd
import com.example.ui.theme.GeminiGradientStart
import com.example.ui.theme.HivaTheme

/**
 * Cyber-Ops Dark-OLED Command Header for the Servers (`سرورها`) matrix tab.
 * Features live status beacon, HUD-rimmed IP capsule, tactical action bar, and glowing divider.
 */
@Composable
fun AppTopBar(
    totalCount: Int,
    aliveCount: Int,
    isTesting: Boolean,
    progress: Float,
    testedCount: Int,
    myIpInfo: IpLocationInfo?,
    onRefreshIp: () -> Unit,
    onTestTcpAll: () -> Unit,
    onTestRealDelayAlive: () -> Unit,
    onTestGeminiAll: () -> Unit,
    onCancelTesting: () -> Unit,
    onRemoveDead: () -> Unit,
    onCopyAllAlive: () -> Unit,
    geminiReadyCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val liveAccent = when {
        isTesting -> AppleTeal
        aliveCount > 0 -> AppleGreen
        else -> paletteColors.accent
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF03060A).copy(alpha = 0.96f))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Row 1: Cyber Title + Live Status Badge + HUD IP Capsule
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (aliveCount > 0 || isTesting) {
                        BreathingStatusDot(color = liveAccent, size = 6.dp)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AppleTextTertiary)
                        )
                    }
                    Text(
                        text = if (isTesting) "SCAN // ACTIVE" else "CLUSTER // LIVE",
                        color = liveAccent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.9.sp
                    )
                }

                Text(
                    text = "سرورها",
                    color = AppleTextPrimary,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp
                )

                Text(
                    text = if (isTesting) {
                        "در حال اسکن ($testedCount از $totalCount)"
                    } else {
                        "$aliveCount سالم از $totalCount سرور"
                    },
                    color = AppleTextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // HUD-rimmed frosted IP capsule with Scramble IP decryption
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(Color(0xFF09101A))
                    .border(
                        width = 0.8.dp,
                        color = if (!myIpInfo?.ip.isNullOrBlank()) liveAccent.copy(alpha = 0.45f)
                        else Color.White.copy(alpha = 0.14f),
                        shape = CircleShape
                    )
                    .clickable(onClick = onRefreshIp)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("refresh_ip_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = myIpInfo?.flagEmoji ?: "🌐",
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = myIpInfo?.ip?.takeIf { it.isNotBlank() } ?: "بررسی IP",
                        color = if (!myIpInfo?.ip.isNullOrBlank()) AppleTextPrimary else AppleTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "بروزرسانی IP",
                        tint = liveAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(11.dp))

        // Row 2: Tactical Neon Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isTesting) {
                LuxuryButton(
                    text = "تست پینگ",
                    onClick = onTestTcpAll,
                    icon = Icons.Rounded.PlayArrow,
                    containerColor = paletteColors.accent,
                    contentColor = paletteColors.onAccent,
                    height = 40.dp,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_all_tcp_button")
                )

                LuxuryOutlinedButton(
                    text = "تاخیر واقعی",
                    onClick = onTestRealDelayAlive,
                    icon = Icons.Rounded.Speed,
                    accentColor = AppleGreen,
                    height = 40.dp,
                    fontSize = 11.5.sp,
                    enabled = totalCount > 0,
                    modifier = Modifier
                        .weight(1.05f)
                        .testTag("test_real_delay_alive_button")
                )

                LuxuryButton(
                    text = if (geminiReadyCount > 0) "Gemini ($geminiReadyCount)" else "Gemini",
                    onClick = onTestGeminiAll,
                    icon = Icons.Rounded.AutoAwesome,
                    gradientColors = listOf(GeminiGradientStart, GeminiGradientEnd),
                    height = 40.dp,
                    fontSize = 11.5.sp,
                    enabled = totalCount > 0,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("test_gemini_all_button")
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF070F18),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .border(0.8.dp, AppleTeal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = AppleTeal
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$testedCount / $totalCount • ${(progress * 100).toInt()}%",
                                color = AppleTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        IconButton(
                            onClick = onCancelTesting,
                            modifier = Modifier.testTag("top_cancel_test_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "لغو تست",
                                tint = AppleRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onCopyAllAlive,
                enabled = aliveCount > 0,
                modifier = Modifier.testTag("copy_alive_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A111C))
                        .border(
                            0.7.dp,
                            if (aliveCount > 0) paletteColors.accent.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.08f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "کپی سالم‌ها",
                        tint = if (aliveCount > 0) paletteColors.accent else AppleTextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            IconButton(
                onClick = onRemoveDead,
                enabled = totalCount > 0,
                modifier = Modifier.testTag("remove_dead_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A111C))
                        .border(
                            0.7.dp,
                            if (totalCount > 0) AppleRed.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.08f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "حذف ناموفق‌ها",
                        tint = if (totalCount > 0) AppleRed else AppleTextTertiary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(9.dp))

        // Glowing tactical hairline separator
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            liveAccent.copy(alpha = 0.50f),
                            paletteColors.secondaryAccent.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}
