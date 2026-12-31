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
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
 * Tactical Holographic Dark-OLED Proxy Node Card.
 * - Zero idle infinite transitions so scrolling 200+ nodes stays buttery 60fps
 * - Glowing edge accent stripe + HUD targeting corners on connected/alive/Gemini nodes
 * - Monospace endpoint & protocol tags + inline live ping sparkline
 * - Tap card to open QR-code Liquid Glass Detail Sheet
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
    isPinned: Boolean = false,
    onTogglePin: ((String) -> Unit)? = null,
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
        config.pingStatus == PingStatus.TESTING -> AppleTeal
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

    val edgeAccent = when {
        isVpnConnected -> AppleGreen
        isVpnConnecting -> AppleOrange
        config.geminiStatus == GeminiStatus.SUPPORTED -> GeminiPurple
        config.isAlive -> statusColor
        config.pingStatus == PingStatus.DEAD ||
            config.pingStatus == PingStatus.TIMEOUT ||
            config.pingStatus == PingStatus.ERROR -> AppleRed.copy(alpha = 0.7f)
        else -> protocolAccent.copy(alpha = 0.65f)
    }

    val showHudCorners = isVpnConnected || isVpnConnecting || config.isAlive || config.geminiStatus == GeminiStatus.SUPPORTED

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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidSpringScale(interactionSource, pressedScale = 0.975f)
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (isVpnConnected) {
                    Brush.horizontalGradient(
                        colors = listOf(
                            AppleGreen.copy(alpha = 0.14f),
                            Color(0xFF060C13).copy(alpha = 0.96f)
                        )
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF070C14).copy(alpha = 0.95f),
                            Color(0xFF04080E).copy(alpha = 0.95f)
                        )
                    )
                }
            )
            .border(
                width = if (isVpnConnected || isVpnConnecting) 1.dp else 0.7.dp,
                color = when {
                    isVpnConnected -> AppleGreen.copy(alpha = 0.70f)
                    isVpnConnecting -> AppleOrange.copy(alpha = 0.62f)
                    config.geminiStatus == GeminiStatus.SUPPORTED -> GeminiPurple.copy(alpha = 0.45f)
                    config.isAlive -> statusColor.copy(alpha = 0.28f)
                    else -> Color.White.copy(alpha = 0.08f)
                },
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = edgeAccent.copy(alpha = 0.18f)),
                onClick = {
                    if (onOpenDetail != null) onOpenDetail(config) else copyToClipboard()
                }
            )
            .testTag("config_card_${config.id}")
    ) {
        // Optional tactical HUD targeting corners + glowing vertical beacon bar
        if (showHudCorners) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawHudCorners(
                    color = edgeAccent.copy(alpha = if (isVpnConnected) 0.85f else 0.42f),
                    cornerLength = 10.dp,
                    strokeWidth = if (isVpnConnected) 1.8.dp else 1.2.dp
                )
            }
        }

        // Left glowing accent edge bar
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 5.dp)
                .width(3.dp)
                .height(44.dp)
                .clip(CircleShape)
                .background(edgeAccent)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 8.dp, top = 13.dp, bottom = 5.dp)
        ) {
            // Row 1: Flag Emblem + Node Identity + Live Latency Telemetry Capsule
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
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color(0xFF0D1521))
                            .border(0.6.dp, edgeAccent.copy(alpha = 0.30f), RoundedCornerShape(11.dp)),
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
                            if (isVpnConnected || isVpnConnecting) {
                                BreathingStatusDot(
                                    color = if (isVpnConnected) AppleGreen else AppleOrange,
                                    size = 6.dp
                                )
                            }
                            val countryLabel = when {
                                config.countryCode == "CDN" -> "کلادفلر CDN"
                                config.countryName.isNotBlank() && config.countryName != "نامشخص" ->
                                    config.countryName.substringBefore(" (")
                                else -> "در حال بررسی IP"
                            }
                            Text(
                                text = countryLabel,
                                color = AppleTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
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

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(protocolAccent.copy(alpha = 0.14f))
                                    .border(0.5.dp, protocolAccent.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = config.protocol.label.uppercase(),
                                    color = protocolAccent,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            val extraMeta = listOfNotNull(
                                config.transportTag.takeIf { it.isNotBlank() },
                                config.city.takeIf { it.isNotBlank() && it != "Anycast Edge" }
                            ).joinToString(" · ")
                            if (extraMeta.isNotBlank()) {
                                Text(
                                    text = extraMeta,
                                    color = AppleTextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Latency / Status Telemetry Pill
                Box(modifier = Modifier.padding(end = 6.dp)) {
                    when {
                        config.pingStatus == PingStatus.TESTING -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(AppleTeal.copy(alpha = 0.14f))
                                    .border(0.5.dp, AppleTeal.copy(alpha = 0.38f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.6.dp,
                                    color = AppleTeal
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "PING",
                                    color = AppleTeal,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        config.isAlive && config.pingMs > 0 -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.13f))
                                    .border(0.6.dp, statusColor.copy(alpha = 0.38f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                InlinePingSparkline(
                                    samples = samples,
                                    accentColor = statusColor,
                                    modifier = Modifier.width(24.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                SignalStrengthBars(bars = config.signalBars, activeColor = statusColor)
                                Spacer(modifier = Modifier.width(5.dp))
                                ScrambleNumberText(
                                    text = "${config.pingMs}ms",
                                    color = statusColor,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                        config.pingStatus != PingStatus.IDLE -> {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.12f))
                                    .border(0.5.dp, statusColor.copy(alpha = 0.32f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = config.statusDetail.ifBlank { config.formattedPing },
                                    color = statusColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                            }
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "IDLE",
                                    color = AppleTextTertiary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            // Monospace Endpoint + ISP Readout
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${config.server}:${config.port}",
                    color = AppleTextSecondary,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (config.isp.isNotBlank() && config.isp != "Offline DB") {
                    Text(
                        text = "  •  ${config.isp}",
                        color = AppleTextTertiary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (config.geminiStatus == GeminiStatus.SUPPORTED) {
                Spacer(modifier = Modifier.height(7.dp))
                GeminiVerifiedBadge(latencyMs = config.geminiLatencyMs)
            } else if (config.geminiStatus == GeminiStatus.TESTING) {
                Spacer(modifier = Modifier.height(7.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(GeminiPurple.copy(alpha = 0.12f))
                        .border(0.5.dp, GeminiPurple.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.5.dp),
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
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp)
                    .height(0.6.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                edgeAccent.copy(alpha = 0.32f),
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Tactical Action Row (48dp touch targets on every IconButton!)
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
                            tint = if (isCopied) AppleGreen else edgeAccent.copy(alpha = 0.78f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = when {
                            isCopied -> "کپی شد"
                            isVpnConnected -> "متصل • فعال"
                            onOpenDetail != null -> "جزئیات و QR"
                            else -> "لمس برای کپی"
                        },
                        color = when {
                            isCopied -> AppleGreen
                            isVpnConnected -> AppleGreen
                            else -> AppleTextTertiary
                        },
                        fontSize = 10.5.sp,
                        fontWeight = if (isCopied || isVpnConnected) FontWeight.Bold else FontWeight.Normal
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
                                            isVpnConnected -> AppleGreen.copy(alpha = 0.24f)
                                            isVpnConnecting -> AppleOrange.copy(alpha = 0.22f)
                                            else -> paletteColors.accent.copy(alpha = 0.14f)
                                        }
                                    )
                                    .border(
                                        0.7.dp,
                                        when {
                                            isVpnConnected -> AppleGreen.copy(alpha = 0.75f)
                                            isVpnConnecting -> AppleOrange.copy(alpha = 0.65f)
                                            else -> paletteColors.accent.copy(alpha = 0.40f)
                                        },
                                        CircleShape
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
                                        modifier = Modifier.size(15.dp)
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

                    if (onTogglePin != null) {
                        IconButton(
                            onClick = {
                                haptics.tick()
                                onTogglePin(config.id)
                            },
                            modifier = Modifier.testTag("pin_config_${config.id}")
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = if (isPinned) "حذف از محبوب‌ها" else "افزودن به محبوب‌ها",
                                tint = if (isPinned) AppleOrange else AppleTextTertiary,
                                modifier = Modifier.size(18.dp)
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
                            modifier = Modifier.size(16.dp)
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
                            modifier = Modifier.size(16.dp)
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
        horizontalArrangement = Arrangement.spacedBy(1.8.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(10.dp)
    ) {
        val heights = listOf(3.dp, 5.dp, 7.5.dp, 10.dp)
        heights.forEachIndexed { index, barHeight ->
            Box(
                modifier = Modifier
                    .width(2.2.dp)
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
        initialValue = 0.30f,
        targetValue = 0.68f,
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
                    listOf(GeminiGradientStart.copy(alpha = 0.22f), GeminiGradientEnd.copy(alpha = 0.18f))
                )
            )
            .border(0.7.dp, GeminiPurple.copy(alpha = glowAlpha), CircleShape)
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
                text = if (latencyMs > 0) "GEMINI READY • ${latencyMs}ms" else "GEMINI COMPATIBLE",
                color = AppleTextPrimary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
