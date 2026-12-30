package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import com.example.ui.theme.GeminiPurple
import com.example.ui.theme.HivaTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Morphing Liquid Glass Server Detail Sheet with a REAL scannable ZXing QR Code.
 * Zero changes to underlying repository/testing logic — wires strictly to existing callbacks.
 */
@Composable
fun ConfigDetailSheetOverlay(
    config: ProxyConfig?,
    isTesting: Boolean,
    onDismiss: () -> Unit,
    onTestSingle: (String) -> Unit,
    onTestGemini: (String) -> Unit,
    onDelete: (String) -> Unit,
    isVpnConnected: Boolean = false,
    isVpnConnecting: Boolean = false,
    onToggleConnect: ((ProxyConfig) -> Unit)? = null
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val historyMap by PingHistoryTracker.history.collectAsState()

    // Keep last non-null config during exit animation
    var cachedConfig by remember { mutableStateOf(config) }
    LaunchedEffect(config) {
        if (config != null) cachedConfig = config
    }

    val visible = config != null
    BackHandler(enabled = visible) {
        haptics.tick()
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(180))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    }
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.88f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f)
                ) + slideInVertically(
                    initialOffsetY = { it / 8 },
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f)
                ),
                exit = scaleOut(targetScale = 0.92f, animationSpec = tween(160)) +
                    slideOutVertically(targetOffsetY = { it / 10 }, animationSpec = tween(160))
            ) {
                val active = config ?: cachedConfig
                if (active != null) {
                    var copied by remember(active.id) { mutableStateOf(false) }
                    var qrBitmap by remember(active.rawUri) { mutableStateOf<Bitmap?>(null) }

                    LaunchedEffect(active.rawUri) {
                        qrBitmap = withContext(Dispatchers.Default) {
                            generateQrBitmap(active.rawUri, 512)
                        }
                    }

                    val samples = historyMap[active.id].orEmpty().ifEmpty {
                        if (active.isAlive && active.pingMs > 0) listOf(active.pingMs) else emptyList()
                    }
                    val statusColor = when {
                        active.pingStatus == PingStatus.TESTING -> paletteColors.accent
                        active.isAlive -> when {
                            active.pingMs in 1..180 -> AppleGreen
                            active.pingMs in 181..380 -> AppleTeal
                            else -> AppleOrange
                        }
                        active.pingStatus == PingStatus.IDLE -> AppleTextSecondary
                        else -> AppleRed
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp)
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(paletteColors.surface)
                            .agslLiquidGlass(
                                tintColor = paletteColors.accent,
                                cornerRadius = 28.dp,
                                borderWidth = 0.8.dp,
                                interactiveTouch = false
                            )
                            .gyroMetallicSheen(
                                sheenColor = paletteColors.sheenColor,
                                cornerRadius = 28.dp,
                                intensity = 0.16f,
                                showRim = false
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { /* consume click inside sheet */ }
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp)
                            .testTag("config_detail_sheet"),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top header bar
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
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(paletteColors.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = active.flagEmoji.ifBlank { "🌐" }, fontSize = 23.sp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val countryLabel = when {
                                            active.countryCode == "CDN" -> "کلادفلر CDN"
                                            active.countryName.isNotBlank() -> active.countryName.substringBefore(" (")
                                            else -> "نامشخص"
                                        }
                                        Text(
                                            text = countryLabel,
                                            color = AppleTextPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (active.ipVerified && active.countryCode.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Verified,
                                                contentDescription = "تایید شده",
                                                tint = if (active.countryCode == "CDN") AppleTeal else paletteColors.accent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${active.protocol.label.uppercase()} · ${active.transportTag}",
                                        color = AppleTextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("detail_close_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(paletteColors.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "بستن",
                                        tint = AppleTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Real Scannable Glass QR Code Card
                        Box(
                            modifier = Modifier
                                .size(196.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White)
                                .border(1.dp, paletteColors.accent.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = qrBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "QR Code کانفیگ",
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFEAECEF))
                                        .liquidShimmer(baseAlpha = 0.1f, highlightAlpha = 0.4f)
                                )
                            }
                        }

                        Text(
                            text = "اسکن مستقیم با v2rayNG / Hiddify / Streisand",
                            color = AppleTextSecondary,
                            fontSize = 11.5.sp
                        )

                        // Ping & Sparkline Panel
                        if (active.isAlive && active.pingMs > 0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(paletteColors.surfaceElevated)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "تاخیر فعلی",
                                        color = AppleTextSecondary,
                                        fontSize = 11.sp
                                    )
                                    ScrambleNumberText(
                                        text = "${active.pingMs} ms",
                                        color = statusColor,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                InlinePingSparkline(
                                    samples = samples,
                                    accentColor = statusColor,
                                    modifier = Modifier
                                        .width(126.dp)
                                        .height(26.dp)
                                )
                            }
                        }

                        // Metadata Inset Group
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(paletteColors.surfaceElevated)
                        ) {
                            DetailMetaRow(label = "سرور", value = "${active.server}:${active.port}", scramble = true)
                            if (active.isp.isNotBlank()) {
                                HorizontalDivider(thickness = 0.5.dp, color = paletteColors.separator)
                                DetailMetaRow(label = "ISP / دیتاسنتر", value = active.isp)
                            }
                            if (active.city.isNotBlank()) {
                                HorizontalDivider(thickness = 0.5.dp, color = paletteColors.separator)
                                DetailMetaRow(label = "شهر", value = active.city)
                            }
                            if (active.security.isNotBlank()) {
                                HorizontalDivider(thickness = 0.5.dp, color = paletteColors.separator)
                                DetailMetaRow(label = "امنیت", value = active.security.uppercase())
                            }
                            if (active.geminiStatus == GeminiStatus.SUPPORTED) {
                                HorizontalDivider(thickness = 0.5.dp, color = paletteColors.separator)
                                DetailMetaRow(
                                    label = "Gemini AI",
                                    value = if (active.geminiLatencyMs > 0) "آماده • ${active.geminiLatencyMs}ms" else "پشتیبانی می‌شود",
                                    valueColor = GeminiPurple
                                )
                            }
                        }

                        // Primary VPN Connect Action
                        if (onToggleConnect != null) {
                            LuxuryButton(
                                text = when {
                                    isVpnConnected -> "قطع اتصال VPN"
                                    isVpnConnecting -> "در حال اتصال..."
                                    else -> "اتصال با VPN واقعی"
                                },
                                icon = Icons.Rounded.PowerSettingsNew,
                                isLoading = isVpnConnecting,
                                enabled = !isVpnConnecting,
                                containerColor = when {
                                    isVpnConnected -> AppleRed
                                    else -> AppleGreen
                                },
                                contentColor = Color.White,
                                onClick = {
                                    if (isVpnConnected) haptics.confirm() else haptics.tap()
                                    onToggleConnect(active)
                                },
                                height = 48.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_connect_vpn_button")
                            )
                        }

                        // Secondary Copy / Share Actions Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LuxuryButton(
                                text = if (copied) "کپی شد!" else "کپی کانفیگ",
                                icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                containerColor = if (copied) AppleGreen else paletteColors.accent,
                                contentColor = if (copied) Color.White else paletteColors.onAccent,
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Proxy Config", active.rawUri))
                                    haptics.confirm()
                                    copied = true
                                    Toast.makeText(context, "کانفیگ کپی شد", Toast.LENGTH_SHORT).show()
                                    scope.launch {
                                        delay(1500)
                                        copied = false
                                    }
                                },
                                height = 46.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_copy_button")
                            )

                            LuxuryOutlinedButton(
                                text = "اشتراک",
                                icon = Icons.Rounded.Share,
                                accentColor = paletteColors.accent,
                                onClick = {
                                    haptics.tap()
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, active.rawUri)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری کانفیگ"))
                                },
                                height = 46.dp,
                                modifier = Modifier.testTag("detail_share_button")
                            )
                        }

                        // Secondary Actions Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LuxuryOutlinedButton(
                                text = "تست واقعی",
                                icon = Icons.Rounded.PlayArrow,
                                accentColor = AppleGreen,
                                enabled = !isTesting && active.pingStatus != PingStatus.TESTING,
                                onClick = {
                                    haptics.tap()
                                    onTestSingle(active.id)
                                },
                                height = 42.dp,
                                modifier = Modifier.weight(1f)
                            )
                            LuxuryOutlinedButton(
                                text = "Gemini",
                                icon = Icons.Rounded.AutoAwesome,
                                accentColor = GeminiPurple,
                                enabled = !isTesting && active.geminiStatus != GeminiStatus.TESTING,
                                onClick = {
                                    haptics.tap()
                                    onTestGemini(active.id)
                                },
                                height = 42.dp,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                onClick = {
                                    haptics.reject()
                                    onDelete(active.id)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = AppleRed.copy(alpha = 0.14f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "حذف کانفیگ",
                                        tint = AppleRed,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(
    label: String,
    value: String,
    valueColor: Color = AppleTextPrimary,
    scramble: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = AppleTextSecondary,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.width(12.dp))
        if (scramble) {
            ScrambleText(
                text = value,
                color = valueColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f, fill = false)
            )
        } else {
            Text(
                text = value,
                color = valueColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
    return try {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        val dark = android.graphics.Color.rgb(12, 16, 24)
        val light = android.graphics.Color.WHITE
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) dark else light
            }
        }
        Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    } catch (_: Throwable) {
        null
    }
}
