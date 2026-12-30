package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GeminiStatus
import com.example.model.PingStatus
import com.example.model.ProxyConfig
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiGradientEnd
import com.example.ui.theme.GeminiGradientStart
import com.example.ui.theme.GeminiPurple
import com.example.ui.theme.HivaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Clean, minimal Apple iOS 26 proxy node card with:
 * - Spring press physics + synchronized micro-haptics
 * - Inline live ping sparkline (real ping history!)
 * - Scramble numeric latency readout
 * - Tap card to morph open the Liquid Glass Detail Sheet with real QR code
 * - Palette-aware OLED tokens
 */
@Composable
fun ConfigCard(
    config: ProxyConfig,
    onDelete: (String) -> Unit,
    onTestSingle: (String) -> Unit,
    onTestGemini: ((String) -> Unit)? = null,
    onOpenDetail: ((ProxyConfig) -> Unit)? = null,
    isTesting: Boolean = false,
    isVpnConnected: Boolean = false,
    isVpnConnecting: Boolean = false,
    onToggleConnect: ((ProxyConfig) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val historyMap by PingHistoryTracker.history.collectAsState()
    var isCopied by remember { mutableStateOf(false) }

    val interactionSource = remember { MutableInteractionSource() }
    val protocolAccent = remember(config.protocol) { Color(config.protocol.badgeColorHex) }

    val statusColor = when {
        config.pingStatus == PingStatus.TESTING -> paletteColors.accent
        config.isAlive -> when {
            config.pingMs in 1..180 -> AppleGreen
            config.pingMs in 181..380 -> AppleTeal
            else -> AppleOrange
        }
        config.pingStatus == PingStatus.DEAD ||
            config.pingStatus == PingStatus.TIMEOUT ||
            config.pingStatus == PingStatus.ERROR -> AppleRed
        else -> AppleTextTertiary
    }

    val samples = historyMap[config.id].orEmpty().ifEmpty {
        if (config.isAlive && config.pingMs > 0) listOf(config.pingMs) else emptyList()
    }

    fun copyToClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Proxy Config", config.rawUri))
        haptics.confirm()
        isCopied = true
        Toast.makeText(context, "کانفیگ کپی شد", Toast.LENGTH_SHORT).show()
        scope.launch {
            delay(1500)
            isCopied = false
        }
    }

    fun shareConfig() {
        haptics.tap()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, config.rawUri)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری کانفیگ"))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .liquidSpringScale(interactionSource, pressedScale = 0.975f)
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = if (isVpnConnected) 1.dp else 0.5.dp,
                color = when {
                    isVpnConnected -> AppleGreen.copy(alpha = 0.72f)
                    isVpnConnecting -> AppleOrange.copy(alpha = 0.65f)
                    config.geminiStatus == GeminiStatus.SUPPORTED -> GeminiPurple.copy(alpha = 0.45f)
                    else -> Color.White.copy(alpha = 0.06f)
                },
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = paletteColors.accent.copy(alpha = 0.14f)),
                onClick = {
                    if (onOpenDetail != null) onOpenDetail(config) else copyToClipboard()
                }
            )
            .testTag("config_card_${config.id}"),
        color = paletteColors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 8.dp, top = 14.dp, bottom = 6.dp)
        ) {
            // Row 1: Flag + Country + Verified IP dot + Signal, Sparkline & Latency
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(paletteColors.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = config.flagEmoji.ifBlank { "🌐" },
                            fontSize = 18.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val countryLabel = when {
                                config.countryCode == "CDN" -> "کلادفلر CDN"
                                config.countryName.isNotBlank() && config.countryName != "نامشخص" ->
                                    config.countryName.substringBefore(" (")
                                else -> "در حال بررسی IP"
                            }
                            Text(
                                text = countryLabel,
                                color = AppleTextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (config.ipVerified && config.countryCode.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "IP تایید شده",
                                    tint = if (config.countryCode == "CDN") AppleTeal else paletteColors.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        val subMeta = listOfNotNull(
                            config.protocol.label.uppercase(),
                            config.transportTag,
                            config.city.takeIf { it.isNotBlank() && it != "Anycast Edge" }
                        ).joinToString(" · ")
                        Text(
                            text = subMeta,
                            color = AppleTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Latency / Status capsule + compact sparkline
                Box(modifier = Modifier.padding(end = 6.dp)) {
                    when {
                        config.pingStatus == PingStatus.TESTING -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 1.8.dp,
                                    color = paletteColors.accent
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "تست",
                                    color = paletteColors.accent,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        config.isAlive && config.pingMs > 0 -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                InlinePingSparkline(
                                    samples = samples,
                                    accentColor = statusColor,
                                    modifier = Modifier.width(26.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                SignalStrengthBars(bars = config.signalBars, activeColor = statusColor)
                                Spacer(modifier = Modifier.width(5.dp))
                                ScrambleNumberText(
                                    text = "${config.pingMs} ms",
                                    color = statusColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        config.pingStatus != PingStatus.IDLE -> {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = config.statusDetail.ifBlank { config.formattedPing },
                                    color = statusColor,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(protocolAccent.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = config.protocol.label.uppercase(),
                                    color = protocolAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Server Endpoint + ISP
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Text(
                    text = "${config.server}:${config.port}",
                    color = AppleTextTertiary,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (config.isp.isNotBlank() && config.isp != "Offline DB") {
                    Text(
                        text = "  •  ${config.isp}",
                        color = AppleTextTertiary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (config.geminiStatus == GeminiStatus.SUPPORTED) {
                Spacer(modifier = Modifier.height(8.dp))
                GeminiVerifiedBadge(latencyMs = config.geminiLatencyMs)
            } else if (config.geminiStatus == GeminiStatus.TESTING) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(paletteColors.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.5.dp,
                        color = GeminiPurple
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "بررسی Gemini...",
                        color = GeminiPurple,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp)
                    .height(0.5.dp)
                    .background(paletteColors.separator.copy(alpha = 0.7f))
            )

            // Calm iOS Action Row (48dp touch targets on every IconButton!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onOpenDetail != null) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = if (isCopied) AppleGreen else AppleTextTertiary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (isCopied) "کپی شد" else if (onOpenDetail != null) "جزئیات و QR" else "لمس برای کپی",
                        color = if (isCopied) AppleGreen else AppleTextTertiary,
                        fontSize = 11.sp,
                        fontWeight = if (isCopied) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleConnect != null) {
                        IconButton(
                            onClick = {
                                if (isVpnConnected) haptics.confirm() else haptics.tap()
                                onToggleConnect(config)
                            },
                            modifier = Modifier.testTag("connect_vpn_${config.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isVpnConnected -> AppleGreen.copy(alpha = 0.22f)
                                            isVpnConnecting -> AppleOrange.copy(alpha = 0.20f)
                                            else -> paletteColors.surfaceElevated
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isVpnConnecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 1.8.dp,
                                        color = AppleOrange
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PowerSettingsNew,
                                        contentDescription = if (isVpnConnected) "قطع اتصال" else "اتصال VPN",
                                        tint = if (isVpnConnected) AppleGreen else paletteColors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            haptics.tap()
                            onTestSingle(config.id)
                        },
                        enabled = !isTesting && config.pingStatus != PingStatus.TESTING,
                        modifier = Modifier.testTag("test_single_${config.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "تست تاخیر واقعی",
                            tint = paletteColors.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    if (onTestGemini != null) {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onTestGemini(config.id)
                            },
                            enabled = !isTesting && config.geminiStatus != GeminiStatus.TESTING,
                            modifier = Modifier.testTag("test_gemini_${config.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "تست Gemini",
                                tint = if (config.geminiStatus == GeminiStatus.SUPPORTED) GeminiPurple else AppleTextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { shareConfig() },
                        modifier = Modifier.testTag("share_config_${config.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "اشتراک‌گذاری",
                            tint = AppleTextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = { copyToClipboard() },
                        modifier = Modifier.testTag("copy_config_${config.id}")
                    ) {
                        Icon(
                            imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "کپی کانفیگ",
                            tint = if (isCopied) AppleGreen else AppleTextPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            haptics.reject()
                            onDelete(config.id)
                        },
                        modifier = Modifier.testTag("delete_config_${config.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف کانفیگ",
                            tint = AppleTextTertiary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalStrengthBars(bars: Int, activeColor: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(11.dp)
    ) {
        val heights = listOf(3.dp, 5.5.dp, 8.dp, 10.5.dp)
        heights.forEachIndexed { index, barHeight ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (index < bars) activeColor else Color.White.copy(alpha = 0.16f))
            )
        }
    }
}

@Composable
private fun GeminiVerifiedBadge(latencyMs: Long) {
    val infiniteTransition = rememberInfiniteTransition(label = "iosGeminiBadge")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iosGeminiGlow"
    )

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    listOf(GeminiGradientStart.copy(alpha = 0.20f), GeminiGradientEnd.copy(alpha = 0.16f))
                )
            )
            .border(0.6.dp, GeminiPurple.copy(alpha = glowAlpha), CircleShape)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Gemini Verified",
                tint = GeminiPurple,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (latencyMs > 0) "Gemini آماده • ${latencyMs}ms" else "سازگار با Gemini",
                color = AppleTextPrimary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
