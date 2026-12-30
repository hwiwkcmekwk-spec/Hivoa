package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GeminiStatus
import com.example.model.IpLocationInfo
import com.example.network.IpGeoResolver
import com.example.network.PingResult
import com.example.network.PingTester
import com.example.ui.ConfigHubViewModel
import com.example.ui.components.InteractiveLatencySparkline
import com.example.ui.components.InteractiveWireframeGlobe
import com.example.ui.components.IpStatusSkeleton
import com.example.ui.components.LuxuryButton
import com.example.ui.components.LuxuryOutlinedButton
import com.example.ui.components.ScrambleNumberText
import com.example.ui.components.ScrambleText
import com.example.ui.components.SparklineServerPoint
import com.example.ui.components.gyroMetallicSheen
import com.example.ui.components.liquidSpringScale
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiPurple
import com.example.ui.theme.HivaTheme
import com.example.util.OperatorUtils
import kotlinx.coroutines.launch

/**
 * iOS 26 / Liquid Glass Network Diagnostic Screen upgraded with:
 * - Interactive 3D Wireframe Globe plotting real resolved countries & connection arcs
 * - Interactive drag-scrubbable Live Latency Sparkline with Liquid Glass tooltip & haptic ticks
 * - Shimmer IP status skeleton placeholder while loading
 * - Cryptographic Scramble IP & numeric latency readouts
 * - Gyroscope metallic sheen & dynamic OLED palette support
 */
@Composable
fun NetworkDiagnosticScreen(
    viewModel: ConfigHubViewModel,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val myIpInfo by viewModel.myIpInfo.collectAsState()
    val configs by viewModel.configs.collectAsState()
    val scope = rememberCoroutineScope()

    var testHost by remember { mutableStateOf("1.1.1.1") }
    var testPort by remember { mutableStateOf("443") }
    var isCustomTesting by remember { mutableStateOf(false) }
    var customTestResult by remember { mutableStateOf<PingResult?>(null) }
    var customHostLocation by remember { mutableStateOf<String?>(null) }
    var customTestType by remember { mutableStateOf("TCP") }

    val aliveConfigs = remember(configs) { configs.filter { it.isAlive && it.pingMs > 0 } }
    val excellentCount = aliveConfigs.count { it.pingMs in 1..250 }
    val goodCount = aliveConfigs.count { it.pingMs in 251..500 }
    val mediumCount = aliveConfigs.count { it.pingMs in 501..999 }
    val deadCount = configs.count { !it.isAlive && it.lastTestedMs > 0 }
    val geminiCount = configs.count { it.geminiStatus == GeminiStatus.SUPPORTED }

    val sparklinePoints = remember(aliveConfigs) {
        aliveConfigs.map { cfg ->
            SparklineServerPoint(
                id = cfg.id,
                label = if (cfg.countryCode == "CDN") "CDN" else cfg.countryName.substringBefore(" (").ifBlank { cfg.server },
                flag = cfg.flagEmoji.ifBlank { "🌐" },
                pingMs = cfg.pingMs
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 112.dp)
    ) {
        // Authentic iOS Large Title Header
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(
                    text = "تست شبکه",
                    color = AppleTextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
                Text(
                    text = "کره زنده سرورها، IP واقعی و تحلیل تاخیر",
                    color = AppleTextSecondary,
                    fontSize = 13.sp
                )
            }
        }

        // Section 1: Interactive 3D Dot-Matrix Wireframe Globe
        item {
            InteractiveWireframeGlobe(
                configs = configs,
                myIpInfo = myIpInfo
            )
        }

        // Section 2: Calm iOS IP & Connection Card (with Shimmer Skeleton + Scramble IP)
        item {
            NetworkStatusHeroCard(
                myIpInfo = myIpInfo,
                onRefresh = {
                    haptics.tick()
                    viewModel.fetchMyIp()
                }
            )
        }

        // Section 3: Latency Spectrum + Interactive Scrubbable Sparkline
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "طیف کیفیت سرورها",
                        color = AppleTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "کل: ${configs.size} سرور",
                        color = AppleTextTertiary,
                        fontSize = 12.sp
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(0.5.dp, paletteColors.separator, RoundedCornerShape(22.dp)),
                    color = paletteColors.surface
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppleQualityCell("عالی (<250ms)", "$excellentCount", AppleGreen, Modifier.weight(1f))
                            AppleQualityCell("خوب (250-500)", "$goodCount", paletteColors.accent, Modifier.weight(1f))
                            AppleQualityCell("متوسط (>500)", "$mediumCount", AppleOrange, Modifier.weight(1f))
                            AppleQualityCell("قطعی", "$deadCount", AppleRed, Modifier.weight(1f))
                        }

                        InteractiveLatencySparkline(points = sparklinePoints)

                        if (geminiCount > 0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GeminiPurple.copy(alpha = 0.12f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = GeminiPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "سرورهای سازگار با Gemini AI",
                                        color = AppleTextPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                ScrambleNumberText(
                                    text = "$geminiCount سرور",
                                    color = GeminiPurple,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Default
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Quick DNS Benchmark Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "انتخاب سریع سرور DNS",
                    color = AppleTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DnsQuickChip(
                        name = "Cloudflare",
                        host = "1.1.1.1",
                        isSelected = testHost == "1.1.1.1",
                        onClick = {
                            haptics.tick()
                            testHost = "1.1.1.1"
                            testPort = "443"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    DnsQuickChip(
                        name = "Google",
                        host = "8.8.8.8",
                        isSelected = testHost == "8.8.8.8",
                        onClick = {
                            haptics.tick()
                            testHost = "8.8.8.8"
                            testPort = "443"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    DnsQuickChip(
                        name = "Quad9",
                        host = "9.9.9.9",
                        isSelected = testHost == "9.9.9.9",
                        onClick = {
                            haptics.tick()
                            testHost = "9.9.9.9"
                            testPort = "443"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    DnsQuickChip(
                        name = "Gemini",
                        host = "generativelanguage.googleapis.com",
                        isSelected = testHost == "generativelanguage.googleapis.com",
                        onClick = {
                            haptics.tick()
                            testHost = "generativelanguage.googleapis.com"
                            testPort = "443"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Section 5: Host & Port Lab
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "آزمایشگاه پورت و هاست",
                    color = AppleTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(0.5.dp, paletteColors.separator, RoundedCornerShape(22.dp)),
                    color = paletteColors.surface
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = testHost,
                                onValueChange = { testHost = it },
                                label = { Text("سرور / دامنه", color = AppleTextTertiary, fontSize = 11.5.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = paletteColors.accent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = paletteColors.surfaceElevated,
                                    unfocusedContainerColor = paletteColors.surfaceElevated,
                                    focusedTextColor = AppleTextPrimary,
                                    unfocusedTextColor = AppleTextPrimary
                                ),
                                modifier = Modifier
                                    .weight(2.2f)
                                    .testTag("custom_test_host_input")
                            )

                            OutlinedTextField(
                                value = testPort,
                                onValueChange = { testPort = it },
                                label = { Text("پورت", color = AppleTextTertiary, fontSize = 11.5.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = paletteColors.accent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = paletteColors.surfaceElevated,
                                    unfocusedContainerColor = paletteColors.surfaceElevated,
                                    focusedTextColor = AppleTextPrimary,
                                    unfocusedTextColor = AppleTextPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_test_port_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LuxuryButton(
                                text = if (isCustomTesting && customTestType == "TCP") "در حال تست..." else "تست TCP سریع",
                                onClick = {
                                    val port = testPort.toIntOrNull() ?: 443
                                    isCustomTesting = true
                                    customTestType = "TCP"
                                    customTestResult = null
                                    customHostLocation = null
                                    scope.launch {
                                        val res = PingTester.testTcpPing(testHost.trim(), port)
                                        customTestResult = res
                                        if (res.isAlive) haptics.confirm() else haptics.reject()
                                        try {
                                            val loc = IpGeoResolver.resolveLocationForIp(testHost.trim())
                                            customHostLocation = "${loc.flagEmoji} ${loc.countryName}" +
                                                if (loc.city.isNotBlank()) " • ${loc.city}" else ""
                                        } catch (_: Exception) {}
                                        isCustomTesting = false
                                    }
                                },
                                enabled = !isCustomTesting && testHost.isNotBlank(),
                                containerColor = paletteColors.accent,
                                contentColor = paletteColors.onAccent,
                                height = 46.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("run_custom_tcp_test")
                            )

                            LuxuryOutlinedButton(
                                text = if (isCustomTesting && customTestType == "RealDelay") "در حال سنجش..." else "تاخیر واقعی",
                                onClick = {
                                    val port = testPort.toIntOrNull() ?: 443
                                    isCustomTesting = true
                                    customTestType = "RealDelay"
                                    customTestResult = null
                                    customHostLocation = null
                                    scope.launch {
                                        val res = PingTester.testRealDelay(testHost.trim(), port)
                                        customTestResult = res
                                        if (res.isAlive) haptics.confirm() else haptics.reject()
                                        try {
                                            val loc = IpGeoResolver.resolveLocationForIp(testHost.trim())
                                            customHostLocation = "${loc.flagEmoji} ${loc.countryName}" +
                                                if (loc.city.isNotBlank()) " • ${loc.city}" else ""
                                        } catch (_: Exception) {}
                                        isCustomTesting = false
                                    }
                                },
                                enabled = !isCustomTesting && testHost.isNotBlank(),
                                accentColor = AppleGreen,
                                height = 46.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("run_custom_real_delay_test")
                            )
                        }

                        customTestResult?.let { res ->
                            val isAlive = res.isAlive
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(paletteColors.surfaceElevated)
                                    .border(
                                        0.5.dp,
                                        if (isAlive) AppleGreen.copy(alpha = 0.45f) else AppleRed.copy(alpha = 0.45f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (isAlive) AppleGreen else AppleRed)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isAlive) "پورت باز است ($customTestType)" else "پورت پاسخ نداد",
                                            color = if (isAlive) AppleGreen else AppleRed,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    if (isAlive) {
                                        ScrambleNumberText(
                                            text = "${res.latencyMs} ms",
                                            color = AppleGreen,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                customHostLocation?.let { loc ->
                                    Text(
                                        text = "موقعیت سرور: $loc",
                                        color = AppleTextSecondary,
                                        fontSize = 12.sp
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
private fun NetworkStatusHeroCard(
    myIpInfo: IpLocationInfo?,
    onRefresh: () -> Unit
) {
    val paletteColors = HivaTheme.colors
    val transition = rememberInfiniteTransition(label = "iosNetworkPulse")
    val wave by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseWave"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .gyroMetallicSheen(
                sheenColor = paletteColors.sheenColor,
                cornerRadius = 22.dp,
                intensity = 0.14f
            ),
        color = paletteColors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(paletteColors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(40.dp)) {
                            val r = size.minDimension / 2f
                            drawCircle(
                                color = paletteColors.accent.copy(alpha = 0.35f * (1f - wave)),
                                radius = r * wave,
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            drawCircle(
                                color = paletteColors.accent,
                                radius = 5.dp.toPx()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "وضعیت لحظه‌ای اتصال",
                            color = AppleTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "شناسایی خودکار اپراتور و IP واقعی",
                            color = AppleTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(paletteColors.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "بروزرسانی شبکه",
                            tint = paletteColors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (myIpInfo != null) {
                val opInfo = OperatorUtils.parseOperator(myIpInfo)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(paletteColors.surfaceElevated)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(text = myIpInfo.flagEmoji, fontSize = 26.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = opInfo.persianName,
                                    color = AppleTextPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                ScrambleText(
                                    text = myIpInfo.ip,
                                    color = paletteColors.accent,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = (if (opInfo.isVpnActive) AppleGreen else AppleOrange).copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (opInfo.isVpnActive) AppleGreen else AppleOrange)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (opInfo.isVpnActive) "VPN فعال" else "مستقیم",
                                    color = if (opInfo.isVpnActive) AppleGreen else AppleOrange,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Text(
                        text = opInfo.guidanceText,
                        color = AppleTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            } else {
                IpStatusSkeleton()
            }
        }
    }
}

@Composable
private fun DnsQuickChip(
    name: String,
    host: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) paletteColors.accentSoft else paletteColors.surface,
        interactionSource = interactionSource,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.94f)
            .border(
                0.5.dp,
                if (isSelected) paletteColors.accent.copy(alpha = 0.6f) else paletteColors.separator,
                RoundedCornerShape(14.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = name,
                color = if (isSelected) paletteColors.accent else AppleTextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = host.take(10),
                color = AppleTextTertiary,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AppleQualityCell(
    label: String,
    count: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(paletteColors.surfaceElevated)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScrambleNumberText(
            text = count,
            color = color,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = AppleTextSecondary,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
