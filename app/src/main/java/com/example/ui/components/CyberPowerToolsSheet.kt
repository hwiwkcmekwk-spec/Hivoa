package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BackupManager
import com.example.data.BackupPayload
import com.example.model.ProxyConfig
import com.example.network.CleanIpResult
import com.example.network.CloudflareCleanIpScanner
import com.example.network.DnsLeakTester
import com.example.network.LanShareHelper
import com.example.network.LeakTestReport
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaTheme
import com.example.vpn.CoreLogBuffer
import com.example.vpn.CoreLogLevel
import com.example.vpn.VpnSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PowerToolTab(val label: String, val code: String, val icon: ImageVector) {
    CF_SCAN("CF IP", "CF SCAN", Icons.Rounded.Radar),
    LEAK("نشت DNS", "LEAK", Icons.Rounded.Shield),
    LAN("اشتراک LAN", "LAN", Icons.Rounded.Router),
    LOGS("ترمینال", "LOGS", Icons.Rounded.Terminal),
    BACKUP("بکاپ/سینک", "BACKUP", Icons.Rounded.Backup)
}

/**
 * Flagship Cyber-Ops Dark-OLED Power Tools Modal Sheet:
 * - Tab 1: Real concurrent Cloudflare Clean IP Scanner (port 443 RTT + one-tap apply to CDN nodes)
 * - Tab 2: Real IPv4 / IPv6 & Exit-ISP Leak Guard Tester
 * - Tab 3: LAN / Hotspot Proxy Sharing (`0.0.0.0:port` mixed inbound) + Local IPv4 + QR Code
 * - Tab 4: Live sing-box Core Log Terminal console
 * - Tab 5: Full JSON Backup / Restore + Native JobScheduler Periodic Auto-Sync
 */
@Composable
fun CyberPowerToolsSheetOverlay(
    visible: Boolean,
    settings: VpnSettings,
    configs: List<ProxyConfig>,
    isVpnConnected: Boolean,
    onUpdateSettings: ((VpnSettings) -> VpnSettings) -> Unit,
    onApplyCleanIp: (String) -> Int,
    onRestoreBackup: (BackupPayload) -> Unit,
    onDismiss: () -> Unit,
    initialTab: PowerToolTab = PowerToolTab.CF_SCAN
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    var activeTab by remember(visible, initialTab) { mutableStateOf(initialTab) }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(tween(280)) { it },
                exit = slideOutVertically(tween(220)) { it }
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                    color = Color(0xFF050A12),
                    shadowElevation = 28.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.86f)
                        .border(
                            width = 0.9.dp,
                            color = paletteColors.accent.copy(alpha = 0.34f),
                            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        // Drag handle
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(42.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(paletteColors.accent.copy(alpha = 0.35f))
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(paletteColors.accent.copy(alpha = 0.16f))
                                        .border(0.8.dp, paletteColors.accent.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = paletteColors.accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "ابزارهای پیشرفته v7.0",
                                        color = AppleTextPrimary,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "CYBER OPS SUITE // 2026–2027",
                                        color = AppleTeal,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("close_power_tools_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "بستن ابزارها",
                                    tint = AppleTextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 5-Tab Cyber Pill Switcher
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PowerToolTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) paletteColors.accent.copy(alpha = 0.22f)
                                            else Color(0xFF0A1220)
                                        )
                                        .border(
                                            width = if (selected) 1.dp else 0.6.dp,
                                            color = if (selected) paletteColors.accent else Color.White.copy(alpha = 0.10f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            haptics.tick()
                                            activeTab = tab
                                        }
                                        .padding(horizontal = 13.dp, vertical = 9.dp)
                                        .testTag("power_tab_${tab.name}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        tint = if (selected) paletteColors.accent else AppleTextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = tab.label,
                                        color = if (selected) AppleTextPrimary else AppleTextSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Body
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            when (activeTab) {
                                PowerToolTab.CF_SCAN -> CfScannerTabContent(
                                    onApplyCleanIp = onApplyCleanIp
                                )
                                PowerToolTab.LEAK -> LeakGuardTabContent(
                                    isVpnConnected = isVpnConnected
                                )
                                PowerToolTab.LAN -> LanShareTabContent(
                                    settings = settings,
                                    onUpdateSettings = onUpdateSettings
                                )
                                PowerToolTab.LOGS -> CoreLogsTabContent()
                                PowerToolTab.BACKUP -> BackupAndSyncTabContent(
                                    settings = settings,
                                    configs = configs,
                                    onUpdateSettings = onUpdateSettings,
                                    onRestoreBackup = onRestoreBackup
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CfScannerTabContent(onApplyCleanIp: (String) -> Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()

    var isScanning by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var checkedCount by remember { mutableIntStateOf(0) }
    var totalCount by remember { mutableIntStateOf(36) }
    var results by remember { mutableStateOf<List<CleanIpResult>>(emptyList()) }

    val pulse: Float
    if (isScanning) {
        val infiniteTransition = rememberInfiniteTransition(label = "cfRadar")
        val aPulse by infiniteTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
            label = "cfPulse"
        )
        pulse = aPulse
    } else {
        pulse = 0f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HUD Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF071626), Color(0xFF040B14))
                    )
                )
                .border(0.8.dp, AppleTeal.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .padding(14.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawHudCorners(color = AppleTeal.copy(alpha = 0.55f), cornerLength = 12.dp, strokeWidth = 1.5.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            drawCircle(color = AppleTeal.copy(alpha = 0.22f), radius = r, style = Stroke(2f))
                            if (isScanning) {
                                drawCircle(
                                    color = AppleTeal.copy(alpha = 1f - pulse),
                                    radius = r * pulse,
                                    style = Stroke(3f)
                                )
                            }
                            drawCircle(color = AppleTeal, radius = 6f, center = Offset(center.x, center.y))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اسکنر واقعی IP تمیز کلادفلر",
                            color = AppleTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "اتصال واقعی TCP/443 به رنج‌های رسمی Cloudflare و اندازه‌گیری RTT واقعی",
                            color = AppleTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                if (isScanning) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = AppleTeal,
                        trackColor = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = "بررسی‌شده: $checkedCount / $totalCount • یافت‌شده: ${results.size}",
                        color = AppleTeal,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                LuxuryButton(
                    text = if (isScanning) "در حال اسکن رنج‌های کلادفلر..." else "شروع اسکن IP تمیز",
                    isLoading = isScanning,
                    icon = Icons.Rounded.Radar,
                    containerColor = AppleTeal,
                    contentColor = Color(0xFF031318),
                    height = 46.dp,
                    onClick = {
                        if (isScanning) return@LuxuryButton
                        haptics.tap()
                        isScanning = true
                        results = emptyList()
                        checkedCount = 0
                        progress = 0f
                        scope.launch {
                            val foundLive = mutableListOf<CleanIpResult>()
                            val finalResults = CloudflareCleanIpScanner.scan(
                                sampleCount = 36,
                                onProgress = { checked, total, latest ->
                                    checkedCount = checked
                                    totalCount = total
                                    progress = checked.toFloat() / total.coerceAtLeast(1)
                                    if (latest != null) {
                                        foundLive.add(latest)
                                        results = foundLive.sortedBy { it.rttMs }.take(14)
                                    }
                                }
                            )
                            results = finalResults.take(14)
                            isScanning = false
                            haptics.confirm()
                        }
                    },
                    modifier = Modifier.testTag("start_cf_scan_button")
                )
            }
        }

        if (results.isEmpty() && !isScanning) {
            Text(
                text = "هنوز اسکنی انجام نشده. دکمه بالا را بزنید تا سریع‌ترین IP کلادفلر برای اپراتور شما پیدا شود.",
                color = AppleTextTertiary,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        } else {
            results.forEachIndexed { idx, item ->
                val color = when {
                    item.rttMs <= 160 -> AppleGreen
                    item.rttMs <= 340 -> AppleTeal
                    else -> AppleOrange
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF09111E))
                        .border(0.7.dp, color.copy(alpha = if (idx == 0) 0.65f else 0.25f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.ip,
                            color = AppleTextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "${item.rangeLabel} • ${item.rttMs} ms",
                            color = color,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Clean IP", item.ip))
                                haptics.confirm()
                                Toast.makeText(context, "IP کپی شد: ${item.ip}", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "کپی IP",
                                tint = AppleTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                val updated = onApplyCleanIp(item.ip)
                                haptics.confirm()
                                val msg = if (updated > 0) {
                                    "روی $updated سرور کلادفلر اعمال شد"
                                } else {
                                    "سرور کلادفلر برای اعمال یافت نشد (IP کپی شد)"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                if (updated == 0) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Clean IP", item.ip))
                                }
                            },
                            shape = CircleShape,
                            color = color.copy(alpha = 0.18f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(0.7.dp, color.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Text(
                                text = "اعمال",
                                color = color,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun LeakGuardTabContent(isVpnConnected: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberLuxuryHaptics()
    var isTesting by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<LeakTestReport?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF071322))
                .border(0.8.dp, AppleGreen.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawHudCorners(color = AppleGreen.copy(alpha = 0.5f), cornerLength = 12.dp, strokeWidth = 1.5.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = AppleGreen,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = "بررسی IP و IPv6",
                            color = AppleTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "بررسی واقعی IP خروجی IPv4، کشور، اپراتور و وضعیت IPv6 از داخل تونل",
                            color = AppleTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                LuxuryButton(
                    text = if (isTesting) "در حال بررسی..." else "اجرای بررسی IP و IPv6",
                    isLoading = isTesting,
                    icon = Icons.Rounded.Shield,
                    containerColor = AppleGreen,
                    contentColor = Color(0xFF041911),
                    height = 46.dp,
                    onClick = {
                        if (isTesting) return@LuxuryButton
                        haptics.tap()
                        isTesting = true
                        scope.launch {
                            report = DnsLeakTester.runTest(isVpnConnected)
                            isTesting = false
                            haptics.confirm()
                        }
                    },
                    modifier = Modifier.testTag("run_leak_test_button")
                )
                LuxuryOutlinedButton(
                    text = "تست کامل نشت DNS در مرورگر",
                    icon = Icons.Rounded.Public,
                    accentColor = AppleTeal,
                    height = 44.dp,
                    onClick = {
                        haptics.tap()
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(DnsLeakTester.EXTERNAL_DNS_LEAK_URL))
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier.testTag("open_external_dns_leak_button")
                )
            }
        }

        report?.let { r ->
            if (r.errorMessage.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppleRed.copy(alpha = 0.14f))
                        .border(0.7.dp, AppleRed.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AppleRed)
                    Text(r.errorMessage, color = AppleTextPrimary, fontSize = 12.sp)
                }
            } else {
                val accent = if (r.ipCheckPassed) AppleGreen else AppleOrange
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF08101C))
                        .border(0.9.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = r.verdictTitle,
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = r.verdictDetail,
                        color = AppleTextSecondary,
                        fontSize = 11.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LeakMetricRow("IPv4 عمومی", r.publicIp.ifBlank { "—" })
                    LeakMetricRow("مسیر درخواست", if (r.routedThroughTunnel) "از داخل تونل" else "مستقیم")
                    LeakMetricRow("موقعیت", "${r.countryName} (${r.countryCode})".trim())
                    LeakMetricRow("ISP / سازمان", r.isp.ifBlank { "—" })
                    LeakMetricRow(
                        "وضعیت IPv6",
                        if (r.ipv6Exposed) "نشت: ${r.ipv6Address}" else "امن / بدون نشت"
                    )
                }
            }
        }
    }
}

@Composable
private fun LeakMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = AppleTextTertiary, fontSize = 11.sp)
        Text(
            text = value,
            color = AppleTextPrimary,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LanShareTabContent(
    settings: VpnSettings,
    onUpdateSettings: ((VpnSettings) -> VpnSettings) -> Unit
) {
    val context = LocalContext.current
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()

    val localIp = remember(settings.enableLanShare) { LanShareHelper.findLocalIpv4() }
    val proxyUri = remember(localIp, settings.effectiveLanPort) {
        if (!localIp.isNullOrBlank()) "socks5://$localIp:${settings.effectiveLanPort}" else ""
    }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(proxyUri) {
        qrBitmap = if (proxyUri.isNotBlank()) {
            withContext(Dispatchers.Default) {
                LanShareHelper.generateQrBitmap(proxyUri, 440)
            }
        } else {
            null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF081220))
                .border(0.8.dp, paletteColors.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "اشتراک‌گذاری VPN روی Wi-Fi / Hotspot",
                    color = AppleTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "گوش‌دادن mixed proxy روی 0.0.0.0:${settings.effectiveLanPort}",
                    color = AppleTextSecondary,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Switch(
                checked = settings.enableLanShare,
                onCheckedChange = { enabled ->
                    haptics.tick()
                    onUpdateSettings { it.copy(enableLanShare = enabled) }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = paletteColors.accent
                ),
                modifier = Modifier.testTag("lan_share_toggle")
            )
        }

        if (!localIp.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF060E1A))
                    .border(0.8.dp, AppleTeal.copy(alpha = 0.32f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = AppleTeal, modifier = Modifier.size(18.dp))
                    Text(
                        text = "آدرس پراکسی شبکه محلی",
                        color = AppleTeal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                qrBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "QR کد اشتراک‌گذاری پراکسی LAN",
                        modifier = Modifier
                            .size(188.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(8.dp)
                    )
                }

                LeakMetricRow("HTTP / SOCKS5 Host", localIp)
                LeakMetricRow("Port", "${settings.effectiveLanPort}")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LuxuryButton(
                        text = "کپی HTTP",
                        icon = Icons.Rounded.ContentCopy,
                        containerColor = AppleTeal,
                        contentColor = Color(0xFF03141A),
                        height = 44.dp,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("LAN HTTP Proxy", "http://$localIp:${settings.effectiveLanPort}"))
                            haptics.confirm()
                            Toast.makeText(context, "آدرس HTTP کپی شد", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    LuxuryButton(
                        text = "کپی SOCKS5",
                        icon = Icons.Rounded.ContentCopy,
                        containerColor = paletteColors.accent,
                        contentColor = paletteColors.onAccent,
                        height = 44.dp,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("LAN SOCKS5 Proxy", proxyUri))
                            haptics.confirm()
                            Toast.makeText(context, "آدرس SOCKS5 کپی شد", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "پس از فعال‌سازی، یک‌بار VPN را قطع و مجدداً وصل کنید تا پورت محلی باز شود.",
                    color = AppleTextTertiary,
                    fontSize = 10.5.sp
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF09111E))
                    .border(0.7.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "برای نمایش IP محلی و QR کد، به Wi-Fi متصل شوید یا Hotspot گوشی را روشن کنید.",
                    color = AppleTextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun CoreLogsTabContent() {
    val context = LocalContext.current
    val haptics = rememberLuxuryHaptics()
    val entries by CoreLogBuffer.entries.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SING-BOX LIVE LOGS (${entries.size})",
                color = AppleTeal,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Row {
                IconButton(
                    onClick = {
                        val txt = CoreLogBuffer.exportText()
                        if (txt.isNotBlank()) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Hiva Core Logs", txt))
                            haptics.confirm()
                            Toast.makeText(context, "لاگ‌ها کپی شدند", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("copy_logs_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی لاگ", tint = AppleTextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = {
                        haptics.tick()
                        CoreLogBuffer.clear()
                    },
                    modifier = Modifier.testTag("clear_logs_button")
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "پاکسازی لاگ", tint = AppleRed, modifier = Modifier.size(18.dp))
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF02060B))
                .border(0.8.dp, AppleTeal.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                .padding(12.dp)
        ) {
            if (entries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "// منتظر رویدادهای هسته sing-box...",
                        color = AppleTextTertiary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                val reversedEntries = remember(entries) { entries.asReversed() }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        items = reversedEntries,
                        key = { idx, entry -> "${entry.formattedTime}_${entry.tag}_$idx" }
                    ) { _, entry ->
                        val color = when (entry.level) {
                            CoreLogLevel.OK -> AppleGreen
                            CoreLogLevel.WARN -> AppleOrange
                            CoreLogLevel.ERROR -> AppleRed
                            CoreLogLevel.INFO -> AppleTeal
                        }
                        Text(
                            text = "[${entry.formattedTime}] [${entry.tag}] ${entry.message}",
                            color = color,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupAndSyncTabContent(
    settings: VpnSettings,
    configs: List<ProxyConfig>,
    onUpdateSettings: ((VpnSettings) -> VpnSettings) -> Unit,
    onRestoreBackup: (BackupPayload) -> Unit
) {
    val context = LocalContext.current
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val scope = rememberCoroutineScope()
    var restoreInput by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Auto-sync interval selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF081220))
                .border(0.8.dp, AppleTeal.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Sync, contentDescription = null, tint = AppleTeal, modifier = Modifier.size(18.dp))
                Text(
                    text = "بروزرسانی خودکار پس‌زمینه (JobScheduler)",
                    color = AppleTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to "خاموش", 6 to "۶ ساعته", 12 to "۱۲ ساعته", 24 to "روزانه").forEach { (hours, label) ->
                    val selected = settings.autoSyncHours == hours
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) AppleTeal.copy(alpha = 0.22f) else Color(0xFF0D1728))
                            .border(
                                width = if (selected) 1.dp else 0.6.dp,
                                color = if (selected) AppleTeal else Color.White.copy(alpha = 0.09f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                haptics.tick()
                                onUpdateSettings { it.copy(autoSyncHours = hours) }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) AppleTeal else AppleTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Export JSON
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF081220))
                .border(0.8.dp, paletteColors.accent.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = paletteColors.accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "بکاپ کامل (${configs.size} سرور + تنظیمات)",
                    color = AppleTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LuxuryButton(
                    text = "کپی JSON",
                    icon = Icons.Rounded.ContentCopy,
                    containerColor = paletteColors.accent,
                    contentColor = paletteColors.onAccent,
                    height = 44.dp,
                    onClick = {
                        val json = BackupManager.exportJson(configs, settings)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Hiva Backup JSON", json))
                        haptics.confirm()
                        Toast.makeText(context, "بکاپ کامل JSON کپی شد", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_backup_copy_button")
                )
                LuxuryButton(
                    text = "اشتراک‌گذاری",
                    icon = Icons.Rounded.Share,
                    containerColor = Color(0xFF14243B),
                    contentColor = AppleTextPrimary,
                    height = 44.dp,
                    onClick = {
                        val json = BackupManager.exportJson(configs, settings)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, json)
                        }
                        context.startActivity(Intent.createChooser(intent, "ذخیره یا ارسال بکاپ Hiva"))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Restore JSON
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF081220))
                .border(0.8.dp, AppleGreen.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = AppleGreen, modifier = Modifier.size(18.dp))
                    Text(
                        text = "بازیابی از JSON یا لینک‌ها",
                        color = AppleTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clipText.isNotBlank()) {
                            restoreInput = clipText
                            haptics.tick()
                        }
                    }
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = "چسباندن از کلیپ‌بورد", tint = AppleGreen, modifier = Modifier.size(18.dp))
                }
            }

            OutlinedTextField(
                value = restoreInput,
                onValueChange = { restoreInput = it },
                placeholder = { Text("JSON بکاپ یا لینک کانفیگ‌ها را اینجا جای‌گذاری کنید...", fontSize = 11.sp, color = AppleTextTertiary) },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AppleGreen,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                    focusedTextColor = AppleTextPrimary,
                    unfocusedTextColor = AppleTextPrimary
                )
            )

            LuxuryButton(
                text = if (isImporting) "در حال بازیابی..." else "بازیابی و ادغام",
                icon = Icons.Rounded.Restore,
                isLoading = isImporting,
                enabled = !isImporting,
                containerColor = AppleGreen,
                contentColor = Color(0xFF041911),
                height = 44.dp,
                onClick = {
                    if (isImporting) return@LuxuryButton
                    val raw = restoreInput
                    isImporting = true
                    scope.launch {
                        val result = withContext(Dispatchers.Default) {
                            BackupManager.importJson(raw, settings)
                        }
                        isImporting = false
                        result.onSuccess { payload ->
                            onRestoreBackup(payload)
                            restoreInput = ""
                            haptics.confirm()
                            Toast.makeText(context, "بازیابی موفق: ${payload.configs.size} سرور", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "خطا در بازیابی بکاپ", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                modifier = Modifier.testTag("restore_backup_button")
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}
