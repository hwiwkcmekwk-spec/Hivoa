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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Radar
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.HivaMonoFontFamily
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
import com.example.ui.components.DnsRaceBattleCard
import com.example.ui.components.DnsRaceTarget
import com.example.ui.components.InteractiveLatencySparkline
import com.example.ui.components.InteractiveWireframeGlobe
import com.example.ui.components.IpStatusSkeleton
import com.example.ui.components.JitterOscilloscopeResult
import com.example.ui.components.JitterProbeSummary
import com.example.ui.components.LuxuryButton
import com.example.ui.components.LuxuryOutlinedButton
import com.example.ui.components.MatrixGlyphRainBackdrop
import com.example.ui.components.SocThreatSonarRadar
import com.example.ui.components.SparklineServerPoint
import com.example.ui.components.drawHudCorners
import com.example.ui.components.gyroMetallicSheen
import com.example.ui.components.liquidSpringScale
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaMonoFontFamily
import com.example.ui.theme.HivaTheme
import com.example.util.OperatorUtils
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnTelemetry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Dream-grade SOC Cyber-Radar & Deep Telemetry Lab (`تست شبکه` v3.2).
 *
 * Features 100% real network diagnostics:
 * - Subtle Matrix/Grid cyber atmosphere matching the Profile Vault
 * - Interactive 3D Dot-Matrix Wireframe Globe framed with HUD reticles
 * - Tactical SOC Sonar Radar plotting real servers by latency ring
 * - Live Operator & Exit IP Vault Card
 * - Concurrent Global DNS Race Arena (Cloudflare, Google, Quad9, OpenDNS, Gemini API)
 * - Latency Spectrum Bento Grid + scrubbable sparkline
 * - Advanced Host/Port Lab with real TCP, RealDelay, AND 3-Sample Jitter + Packet Loss Oscilloscope
 */
@Composable
fun NetworkDiagnosticScreen(
    viewModel: ConfigHubViewModel,
    telemetry: VpnTelemetry = VpnTelemetry(),
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val myIpInfo by viewModel.myIpInfo.collectAsState()
    val configs by viewModel.configs.collectAsState()
    val isTestingPing by viewModel.isTestingPing.collectAsState()
    val scope = rememberCoroutineScope()

    var testHost by remember { mutableStateOf("1.1.1.1") }
    var testPort by remember { mutableStateOf("443") }
    var isCustomTesting by remember { mutableStateOf(false) }
    var customTestResult by remember { mutableStateOf<PingResult?>(null) }
    var customHostLocation by remember { mutableStateOf<String?>(null) }
    var customTestType by remember { mutableStateOf("TCP") }
    var jitterSummary by remember { mutableStateOf<JitterProbeSummary?>(null) }

    var probeSampleCount by remember { mutableStateOf(10) }
    var isDnsRacing by remember { mutableStateOf(false) }
    var dnsRaceTargets by remember {
        mutableStateOf(
            listOf(
                DnsRaceTarget("Cloudflare", "1.1.1.1", AppleOrange),
                DnsRaceTarget("Google", "8.8.8.8", AppleTeal),
                DnsRaceTarget("Quad9", "9.9.9.9", AppleGreen),
                DnsRaceTarget("OpenDNS", "208.67.222.222", Color(0xFF64A8FF))
            )
        )
    }

    val aliveConfigs = remember(configs) { configs.filter { it.isAlive && it.pingMs > 0 } }
    val excellentCount = aliveConfigs.count { it.pingMs in 1..250 }
    val goodCount = aliveConfigs.count { it.pingMs in 251..500 }
    val mediumCount = aliveConfigs.count { it.pingMs in 501..999 }
    val deadCount = configs.count { !it.isAlive && it.lastTestedMs > 0 }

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

    fun startDnsRace() {
        if (isDnsRacing) return
        isDnsRacing = true
        dnsRaceTargets = dnsRaceTargets.map { it.copy(latencyMs = -1L, status = "در حال تست...") }
        scope.launch {
            val updated = coroutineScope {
                dnsRaceTargets.map { t ->
                    async {
                        val res = PingTester.testTcpPing(t.host, 443, timeoutMs = 2400)
                        if (res.isAlive && res.latencyMs > 0) {
                            t.copy(latencyMs = res.latencyMs, status = "${res.latencyMs} ms")
                        } else {
                            t.copy(latencyMs = -1L, status = res.detail.ifBlank { "تایم‌اوت" })
                        }
                    }
                }.awaitAll()
            }
            dnsRaceTargets = updated.sortedBy { if (it.latencyMs > 0) it.latencyMs else Long.MAX_VALUE }
            if (updated.any { it.latencyMs > 0 }) haptics.confirm() else haptics.reject()
            isDnsRacing = false
        }
    }

    fun runJitterProbe() {
        val port = testPort.toIntOrNull() ?: 443
        val host = testHost.trim()
        if (host.isBlank()) return
        isCustomTesting = true
        customTestType = "Jitter"
        customTestResult = null
        jitterSummary = null
        customHostLocation = null
        scope.launch {
            val totalSamples = probeSampleCount.coerceAtLeast(10)
            val samples = mutableListOf<Long>()
            for (i in 0 until totalSamples) {
                val res = PingTester.testTcpPing(host, port, timeoutMs = 2200)
                samples.add(if (res.isAlive && res.latencyMs > 0) res.latencyMs else -1L)
                if (i < totalSamples - 1) delay(120L)
            }
            val valid = samples.filter { it > 0 }
            val loss = (((totalSamples - valid.size).toFloat() / totalSamples.toFloat()) * 100f).toInt()
            val avg = if (valid.isNotEmpty()) valid.average().toLong() else -1L
            val min = valid.minOrNull() ?: -1L
            val max = valid.maxOrNull() ?: -1L
            val jitter = if (valid.size >= 2) {
                var sumDiff = 0L
                for (i in 1 until valid.size) {
                    sumDiff += abs(valid[i] - valid[i - 1])
                }
                sumDiff / (valid.size - 1)
            } else if (valid.size == 1) 0L else -1L

            jitterSummary = JitterProbeSummary(
                samplesMs = samples,
                avgMs = avg,
                minMs = min,
                maxMs = max,
                jitterMs = jitter,
                lossPercent = loss
            )
            if (valid.isNotEmpty()) haptics.confirm() else haptics.reject()
            try {
                val loc = IpGeoResolver.resolveLocationForIp(host)
                customHostLocation = "${loc.flagEmoji} ${loc.countryName}" +
                    if (loc.city.isNotBlank()) " • ${loc.city}" else ""
            } catch (_: Exception) {}
            isCustomTesting = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle cyber atmosphere behind diagnostic console
        MatrixGlyphRainBackdrop(
            accentColor = paletteColors.accent,
            secondaryColor = AppleTeal,
            modifier = Modifier.alpha(0.55f)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 114.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "تست شبکه",
                            color = AppleTextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.6).sp
                        )
                        Text(
                            text = "رادار سرورها، تأخیر سرویس‌ها و تحلیل Jitter واقعی",
                            color = AppleTextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = AppleTeal.copy(alpha = 0.14f),
                        modifier = Modifier.border(0.7.dp, AppleTeal.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = null,
                                tint = AppleTeal,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "آزمایشگاه شبکه",
                                color = AppleTeal,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = HivaMonoFontFamily
                            )
                        }
                    }
                }
            }

            // Section 1: Tactical Geo-Azimuth Radar (real bearings only)
            item {
                SocThreatSonarRadar(
                    configs = configs,
                    isScanning = isTestingPing,
                    originCountryCode = myIpInfo?.countryCode.orEmpty(),
                    onRunQuickScan = { viewModel.testAllTcpPings() }
                )
            }

            // Section 2: Interactive 3D Dot-Matrix Wireframe Globe framed with HUD corners
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .border(0.7.dp, paletteColors.accent.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
                ) {
                    InteractiveWireframeGlobe(
                        configs = configs,
                        myIpInfo = myIpInfo
                    )
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawHudCorners(
                            color = paletteColors.accent.copy(alpha = 0.55f),
                            cornerLength = 12.dp,
                            strokeWidth = 1.4.dp
                        )
                    }
                }
            }

            // Section 3: Separate Device Network vs Tunnel Exit (honest loopback probe)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NetworkStatusHeroCard(
                        myIpInfo = myIpInfo,
                        onRefresh = {
                            haptics.tick()
                            viewModel.fetchMyIp()
                        }
                    )
                    if (telemetry.state == VpnConnectionState.CONNECTED) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = paletteColors.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.7.dp, AppleGreen.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = telemetry.activeFlag.ifBlank { "🌐" },
                                        fontSize = 24.sp
                                    )
                                    Column {
                                        Text(
                                            text = "خروجی تونل (از داخل لوپ‌بک)",
                                            color = AppleGreen,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = telemetry.exitCountryName.ifBlank { "نامشخص" } +
                                                if (telemetry.exitIp.isNotBlank()) " • ${telemetry.exitIp}" else " • تست‌نشده",
                                            color = AppleTextPrimary,
                                            fontSize = 11.5.sp,
                                            fontFamily = HivaMonoFontFamily
                                        )
                                    }
                                }
                                Text(
                                    text = if (telemetry.tunnelLatencyMs > 0L) "${telemetry.tunnelLatencyMs} ms" else "--",
                                    color = if (telemetry.tunnelLatencyMs > 0L) AppleGreen else AppleTextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = HivaMonoFontFamily
                                )
                            }
                        }
                    }
                }
            }

            // Section 4: Global DNS Race Arena
            item {
                DnsRaceBattleCard(
                    targets = dnsRaceTargets,
                    isRacing = isDnsRacing,
                    onStartRace = { startDnsRace() }
                )
            }

            // Section 5: Latency Spectrum + Interactive Scrubbable Sparkline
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
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "کل: ${configs.size} سرور",
                            color = AppleTextTertiary,
                            fontSize = 11.5.sp,
                            fontFamily = HivaMonoFontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(paletteColors.surface.copy(alpha = 0.92f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppleQualityCell("عالی <250", "$excellentCount", AppleGreen, Modifier.weight(1f))
                                AppleQualityCell("خوب <500", "$goodCount", AppleTeal, Modifier.weight(1f))
                                AppleQualityCell("متوسط", "$mediumCount", AppleOrange, Modifier.weight(1f))
                                AppleQualityCell("قطعی", "$deadCount", AppleRed, Modifier.weight(1f))
                            }

                            InteractiveLatencySparkline(points = sparklinePoints)
                        }
                    }
                }
            }

            // Section 6: Advanced Host, Port & Jitter Lab
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "آزمایشگاه پورت، تاخیر واقعی و Jitter",
                        color = AppleTextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DnsQuickChip("Cloudflare", "1.1.1.1", testHost == "1.1.1.1", {
                            haptics.tick(); testHost = "1.1.1.1"; testPort = "443"
                        }, Modifier.weight(1f))
                        DnsQuickChip("Google", "8.8.8.8", testHost == "8.8.8.8", {
                            haptics.tick(); testHost = "8.8.8.8"; testPort = "443"
                        }, Modifier.weight(1f))
                        DnsQuickChip("Quad9", "9.9.9.9", testHost == "9.9.9.9", {
                            haptics.tick(); testHost = "9.9.9.9"; testPort = "443"
                        }, Modifier.weight(1f))
                        DnsQuickChip("Gemini", "generativelanguage.googleapis.com", testHost == "generativelanguage.googleapis.com", {
                            haptics.tick(); testHost = "generativelanguage.googleapis.com"; testPort = "443"
                        }, Modifier.weight(1f))
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(paletteColors.surface.copy(alpha = 0.92f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawHudCorners(
                                color = paletteColors.accent.copy(alpha = 0.42f),
                                cornerLength = 12.dp,
                                strokeWidth = 1.4.dp
                            )
                        }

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
                                    text = if (isCustomTesting && customTestType == "TCP") "در حال تست..." else "TCP سریع",
                                    onClick = {
                                        val port = testPort.toIntOrNull() ?: 443
                                        isCustomTesting = true
                                        customTestType = "TCP"
                                        customTestResult = null
                                        jitterSummary = null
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
                                    text = if (isCustomTesting && customTestType == "RealDelay") "سنجش..." else "تاخیر واقعی",
                                    onClick = {
                                        val port = testPort.toIntOrNull() ?: 443
                                        isCustomTesting = true
                                        customTestType = "RealDelay"
                                        customTestResult = null
                                        jitterSummary = null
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

                            // Configurable sample count for Jitter & Connection Failure Rate (min 10)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تعداد نمونه:",
                                    color = AppleTextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                listOf(10, 20, 30).forEach { count ->
                                    val selected = probeSampleCount == count
                                    Surface(
                                        onClick = {
                                            haptics.tick()
                                            probeSampleCount = count
                                        },
                                        shape = CircleShape,
                                        color = if (selected) AppleTeal.copy(alpha = 0.22f) else paletteColors.surfaceElevated,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .border(
                                                width = if (selected) 1.dp else 0.5.dp,
                                                color = if (selected) AppleTeal else Color.White.copy(alpha = 0.08f),
                                                shape = CircleShape
                                            )
                                    ) {
                                        Text(
                                            text = "$count",
                                            color = if (selected) AppleTeal else AppleTextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = HivaMonoFontFamily,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            // Configurable Jitter & Connection Failure Rate Trigger
                            LuxuryOutlinedButton(
                                text = if (isCustomTesting && customTestType == "Jitter") {
                                    "در حال ارسال $probeSampleCount پالس..."
                                } else {
                                    "تست Jitter و نرخ خطای اتصال ($probeSampleCount پالس)"
                                },
                                onClick = { runJitterProbe() },
                                icon = Icons.Rounded.GraphicEq,
                                enabled = !isCustomTesting && testHost.isNotBlank(),
                                accentColor = AppleTeal,
                                height = 46.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("run_custom_jitter_test")
                            )

                            jitterSummary?.let { summary ->
                                JitterOscilloscopeResult(summary = summary)
                            }

                            customTestResult?.let { res ->
                                val isAlive = res.isAlive
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(paletteColors.surfaceElevated)
                                        .border(
                                            0.6.dp,
                                            if (isAlive) AppleGreen.copy(alpha = 0.5f) else AppleRed.copy(alpha = 0.5f),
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
                                                text = if (isAlive) "پورت باز است ($customTestType)" else res.detail.ifBlank { "پورت پاسخ نداد" },
                                                color = if (isAlive) AppleGreen else AppleRed,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        if (isAlive) {
                                            Text(
                                                text = "${res.latencyMs} ms",
                                                color = AppleGreen,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = HivaMonoFontFamily,
                                                maxLines = 1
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

                            if (jitterSummary != null && customHostLocation != null) {
                                Text(
                                    text = "موقعیت هدف: $customHostLocation",
                                    color = AppleTextSecondary,
                                    fontSize = 11.5.sp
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
private fun NetworkStatusHeroCard(
    myIpInfo: IpLocationInfo?,
    onRefresh: () -> Unit
) {
    val paletteColors = HivaTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .gyroMetallicSheen(
                sheenColor = paletteColors.sheenColor,
                cornerRadius = 22.dp,
                intensity = 0.16f
            )
            .background(paletteColors.surface.copy(alpha = 0.92f))
            .border(0.7.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(
                color = paletteColors.accent.copy(alpha = 0.42f),
                cornerLength = 12.dp,
                strokeWidth = 1.4.dp
            )
        }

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
                                color = paletteColors.accent.copy(alpha = 0.30f),
                                radius = r * 0.72f,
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
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "شناسایی خودکار اپراتور و IP واقعی",
                            color = AppleTextSecondary,
                            fontSize = 11.5.sp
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
                        .background(paletteColors.surfaceElevated.copy(alpha = 0.85f))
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
                                Text(
                                    text = myIpInfo.ip,
                                    color = paletteColors.accent,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = HivaMonoFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text(
                        text = opInfo.guidanceText,
                        color = AppleTextSecondary,
                        fontSize = 11.5.sp,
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
        color = if (isSelected) paletteColors.accentSoft else paletteColors.surface.copy(alpha = 0.9f),
        interactionSource = interactionSource,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.94f)
            .border(
                0.7.dp,
                if (isSelected) paletteColors.accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(14.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = name,
                color = if (isSelected) paletteColors.accent else AppleTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = host.take(10),
                color = AppleTextTertiary,
                fontSize = 8.5.sp,
                fontFamily = HivaMonoFontFamily,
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
            .background(paletteColors.surfaceElevated.copy(alpha = 0.76f))
            .border(0.6.dp, color.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count,
            color = color,
            fontSize = 17.sp,
            fontWeight = FontWeight.Black,
            fontFamily = HivaMonoFontFamily,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = AppleTextSecondary,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
