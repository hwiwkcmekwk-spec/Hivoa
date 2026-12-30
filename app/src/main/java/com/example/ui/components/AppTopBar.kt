package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiGradientEnd
import com.example.ui.theme.GeminiGradientStart
import com.example.ui.theme.HivaTheme

/**
 * Authentic iOS 26 Large-Title Navigation Header for the Configs tab.
 * Calm pure OLED black background, clean frosted IP capsule, restrained action bar.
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
    val infiniteTransition = rememberInfiniteTransition(label = "iosTopPulse")
    val dotScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iosStatusDot"
    )

    val paletteColors = HivaTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(paletteColors.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Row 1: iOS Large Title + Live IP Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "کانفیگ‌ها",
                    color = AppleTextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (aliveCount > 0 || isTesting) {
                        BreathingStatusDot(
                            color = if (isTesting) paletteColors.accent else AppleGreen,
                            size = 6.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(AppleTextTertiary)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isTesting) {
                            "در حال اسکن ($testedCount از $totalCount)"
                        } else {
                            "$aliveCount سالم از $totalCount سرور"
                        },
                        color = AppleTextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Clean iOS frosted IP capsule with Scramble IP decryption
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(paletteColors.surface)
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    .clickable(onClick = onRefreshIp)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("refresh_ip_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = myIpInfo?.flagEmoji ?: "🌐",
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    ScrambleText(
                        text = myIpInfo?.ip?.takeIf { it.isNotBlank() } ?: "بررسی IP",
                        color = if (!myIpInfo?.ip.isNullOrBlank()) AppleTextPrimary else AppleTextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "بروزرسانی IP",
                        tint = paletteColors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Row 2: Sleek iOS Control Action Bar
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
                    color = paletteColors.surface,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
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
                                color = paletteColors.accent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$testedCount / $totalCount • ${(progress * 100).toInt()}%",
                                color = AppleTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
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
                        .background(paletteColors.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "کپی سالم‌ها",
                        tint = if (aliveCount > 0) paletteColors.accent else AppleTextTertiary,
                        modifier = Modifier.size(17.dp)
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
                        .background(paletteColors.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "حذف ناموفق‌ها",
                        tint = if (totalCount > 0) AppleRed else AppleTextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(paletteColors.separator.copy(alpha = 0.7f))
        )
    }
}
