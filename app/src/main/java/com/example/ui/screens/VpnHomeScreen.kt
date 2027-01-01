package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.IpLocationInfo
import com.example.model.ProxyConfig
import com.example.ui.components.ActiveExitCountryBanner
import com.example.ui.components.AppBrandLogo
import com.example.ui.components.BreathingStatusDot
import com.example.ui.components.LiveTrafficWaveChart
import com.example.ui.components.MatrixGlyphRainBackdrop
import com.example.ui.components.TunnelHealthMatrixCard
import com.example.ui.components.TunnelPipelineStrip
import com.example.ui.components.VpnOrbHero
import com.example.ui.components.WorldExitArcMapCard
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
import com.example.ui.theme.HivaTheme
import com.example.vpn.ConnectionPreset
import com.example.vpn.DnsMode
import com.example.vpn.RoutingMode
import com.example.vpn.TunStackMode
import com.example.vpn.TunnelHealthStatus
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnSettings

/**
 * Flagship Cyber-Ops Dark-OLED VPN Command Core (`اتصال`).
 * Cohesive with `پروفایل`, `تست`, `استخراج`, and `سرورها`:
 * - State-reactive MatrixGlyphRainBackdrop
 * - Quantum Reactor VpnOrbHero with 3D globe, calibrated ticks, sonar beam & particles
 * - Real-time 4-node TunnelPipelineStrip (DEVICE -> TUN -> CIPHER -> EXIT)
 * - Cyber Oscilloscope LiveTrafficWaveChart fed strictly by real sing-box telemetry
 */
@Composable
fun VpnHomeScreen(
    telemetry: com.example.vpn.VpnTelemetry,
    settings: VpnSettings,
    myIpInfo: IpLocationInfo?,
    selectedConfig: ProxyConfig?,
    aliveCount: Int,
    totalCount: Int,
    isExtracting: Boolean,
    onPowerClick: () -> Unit,
    onSelectAutoMode: (Boolean) -> Unit,
    onOpenServers: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPowerTools: () -> Unit = {},
    onRefreshIp: () -> Unit,
    onTestTunnelPing: () -> Unit,
    onCycleStack: () -> Unit,
    onToggleDns: () -> Unit,
    onToggleRouting: () -> Unit,
    onToggleFragment: () -> Unit,
    onSelectPreset: (ConnectionPreset) -> Unit = {},
    onAutoSwitchNext: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val homeContext = LocalContext.current
    val state = telemetry.state
    val isConnected = state == VpnConnectionState.CONNECTED

    val statusColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> when (telemetry.healthStatus) {
                TunnelHealthStatus.VERIFIED -> AppleGreen
                TunnelHealthStatus.VERIFYING, TunnelHealthStatus.IDLE -> AppleTeal
                TunnelHealthStatus.DEGRADED -> AppleOrange
                TunnelHealthStatus.NO_INTERNET -> AppleRed
            }
            VpnConnectionState.CONNECTING -> AppleTeal
            VpnConnectionState.ERROR -> AppleRed
            VpnConnectionState.DISCONNECTING -> AppleOrange
            VpnConnectionState.DISCONNECTED -> paletteColors.accent
        },
        animationSpec = tween(420),
        label = "homeStatusColor"
    )

    val engineBadge = telemetry.activeEngineLabel.ifBlank { settings.engineSummary }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(paletteColors.background)
    ) {
        // State-reactive 60fps digital matrix rain atmosphere
        MatrixGlyphRainBackdrop(
            accentColor = statusColor,
            secondaryColor = if (isConnected) AppleTeal else paletteColors.secondaryAccent,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isConnected) 0.48f else 0.36f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 108.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            // 1. Cyber-Ops Command Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // HUD Shield Brand Pill
                val headerA11yStatus = when (state) {
                    VpnConnectionState.CONNECTED -> "متصل"
                    VpnConnectionState.CONNECTING -> "در حال اتصال"
                    VpnConnectionState.DISCONNECTING -> "در حال قطع"
                    VpnConnectionState.ERROR -> "خطا در اتصال"
                    VpnConnectionState.DISCONNECTED -> "قطع"
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF060B12).copy(alpha = 0.94f),
                    modifier = Modifier
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            stateDescription = headerA11yStatus
                            contentDescription = "وضعیت اتصال هیوا وی‌پی‌ان: $headerA11yStatus"
                        }
                        .clip(CircleShape)
                        .border(
                            width = 0.8.dp,
                            color = statusColor.copy(alpha = if (isConnected) 0.58f else 0.28f),
                            shape = CircleShape
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "HIVA VPN",
                                color = AppleTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.8.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                BreathingStatusDot(color = statusColor, size = 5.dp)
                                Text(
                                    text = when (state) {
                                        VpnConnectionState.CONNECTED -> when (telemetry.healthStatus) {
                                            TunnelHealthStatus.VERIFIED -> "SHIELD // VERIFIED"
                                            TunnelHealthStatus.VERIFYING, TunnelHealthStatus.IDLE -> "SHIELD // CHECKING"
                                            TunnelHealthStatus.DEGRADED -> "SHIELD // DEGRADED"
                                            TunnelHealthStatus.NO_INTERNET -> "SHIELD // NO DATA"
                                        }
                                        VpnConnectionState.CONNECTING -> "TUNNEL // SYNC"
                                        VpnConnectionState.DISCONNECTING -> "TUNNEL // CLOSE"
                                        VpnConnectionState.ERROR -> "SHIELD // FAULT"
                                        VpnConnectionState.DISCONNECTED -> "SHIELD // READY"
                                    },
                                    color = statusColor,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // HUD Exit IP + Flag Capsule
                    val ipInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF060B12).copy(alpha = 0.94f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidSpringScale(ipInteraction, pressedScale = 0.94f)
                            .clip(CircleShape)
                            .border(
                                width = 0.8.dp,
                                color = if (!myIpInfo?.ip.isNullOrBlank()) statusColor.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.14f),
                                shape = CircleShape
                            )
                            .clickable(
                                interactionSource = ipInteraction,
                                indication = ripple(color = statusColor.copy(alpha = 0.22f)),
                                onClick = {
                                    haptics.tick()
                                    onRefreshIp()
                                }
                            )
                            .testTag("home_ip_capsule")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val capsuleFlag = if (isConnected && telemetry.activeFlag.isNotBlank() && telemetry.activeFlag != "⚡") {
                                telemetry.activeFlag
                            } else {
                                myIpInfo?.flagEmoji?.ifBlank { "🌐" } ?: "🌐"
                            }
                            val capsuleLabel = if (isConnected) {
                                telemetry.exitIp.ifBlank { myIpInfo?.ip.orEmpty() }.ifBlank { "متصل" }
                            } else {
                                myIpInfo?.ip?.takeIf { it.isNotBlank() } ?: "استعلام IP"
                            }
                            Text(
                                text = capsuleFlag,
                                fontSize = 14.sp
                            )
                            Text(
                                text = capsuleLabel,
                                color = AppleTextPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // v6.0 Cyber Power Tools Button (48.dp touch target)
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF060B12).copy(alpha = 0.94f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.8.dp, AppleTeal.copy(alpha = 0.42f), CircleShape)
                    ) {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onOpenPowerTools()
                            },
                            modifier = Modifier.testTag("home_power_tools_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "ابزارهای پیشرفته v7.1",
                                tint = AppleTeal,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Turbo Settings Gear Button (48.dp touch target)
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF060B12).copy(alpha = 0.94f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.8.dp, statusColor.copy(alpha = 0.30f), CircleShape)
                    ) {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "تنظیمات توربو VPN",
                                tint = AppleTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. Centerpiece Quantum Reactor Energy Core + 3D Globe
            VpnOrbHero(
                telemetry = telemetry,
                engineBadge = engineBadge,
                hasServerReady = totalCount > 0,
                onPowerClick = onPowerClick
            )

            // 2.5 Active Connected Exit Country Flag, Honest Health Matrix & Geodesic World Arc Map
            AnimatedVisibility(
                visible = isConnected,
                enter = fadeIn(tween(320)) + expandVertically(),
                exit = fadeOut(tween(200)) + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActiveExitCountryBanner(
                        telemetry = telemetry,
                        myIpInfo = myIpInfo,
                        onRefreshIp = onRefreshIp
                    )
                    TunnelHealthMatrixCard(
                        telemetry = telemetry,
                        onReprobe = onTestTunnelPing,
                        onAutoSwitchNext = onAutoSwitchNext
                    )
                    WorldExitArcMapCard(
                        telemetry = telemetry,
                        myIpInfo = myIpInfo
                    )
                }
            }

            // 3. Live 4-Node Encrypted Tunnel Pipeline Schematic
            TunnelPipelineStrip(
                telemetry = telemetry,
                settings = settings,
                myIpInfo = myIpInfo
            )

            // 4. Error Banner (only visible on real failure)
            AnimatedVisibility(
                visible = state == VpnConnectionState.ERROR && !telemetry.errorMessage.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AppleRed.copy(alpha = 0.14f))
                        .border(0.9.dp, AppleRed.copy(alpha = 0.50f), RoundedCornerShape(18.dp))
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawHudCorners(
                            color = AppleRed.copy(alpha = 0.8f),
                            cornerLength = 10.dp,
                            strokeWidth = 1.6.dp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = AppleRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = telemetry.errorMessage.orEmpty(),
                            color = AppleTextPrimary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onPowerClick()
                            },
                            modifier = Modifier.testTag("home_error_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "تلاش مجدد",
                                tint = AppleRed
                            )
                        }
                    }
                }
            }

            // 5. Cyber Segmented Switch: Auto-Best vs Selected Server
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(Color(0xFF050A11).copy(alpha = 0.94f))
                    .border(0.8.dp, statusColor.copy(alpha = 0.28f), CircleShape)
                    .padding(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    ModeSegmentTab(
                        label = "هوشمند (خودکار)",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = settings.autoBestMode,
                        accent = statusColor,
                        onClick = {
                            haptics.tick()
                            onSelectAutoMode(true)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_auto_tab")
                    )
                    ModeSegmentTab(
                        label = "سرور منتخب",
                        icon = Icons.Rounded.Public,
                        selected = !settings.autoBestMode,
                        accent = statusColor,
                        onClick = {
                            haptics.tick()
                            onSelectAutoMode(false)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_manual_tab")
                    )
                }
            }

            // 6. HUD-Framed Active Location / Auto-Failover Node Card
            val serverInteraction = remember { MutableInteractionSource() }
            val groupCount = aliveCount.coerceAtLeast(totalCount).coerceAtMost(12)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .liquidSpringScale(serverInteraction, pressedScale = 0.97f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF04080D).copy(alpha = 0.94f))
                    .gyroMetallicSheen(
                        sheenColor = statusColor,
                        cornerRadius = 22.dp,
                        intensity = 0.16f
                    )
                    .border(
                        width = 0.8.dp,
                        color = if (isConnected) statusColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .clickable(
                        interactionSource = serverInteraction,
                        indication = ripple(color = statusColor.copy(alpha = 0.22f)),
                        onClick = {
                            haptics.tap()
                            onOpenServers()
                        }
                    )
                    .testTag("home_active_server_card")
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawHudCorners(
                        color = statusColor.copy(alpha = if (isConnected) 0.72f else 0.36f),
                        cornerLength = 12.dp,
                        strokeWidth = 1.5.dp
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(0.7.dp, statusColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isExtracting && totalCount == 0) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = statusColor
                            )
                        } else if (settings.autoBestMode) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "اتصال هوشمند",
                                tint = statusColor,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Text(
                                text = selectedConfig?.flagEmoji?.ifBlank { "🌐" } ?: "🌐",
                                fontSize = 22.sp
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = when {
                                settings.autoBestMode && totalCount == 0 ->
                                    if (isExtracting) "در حال دریافت سرورهای تازه..." else "آماده همگام‌سازی سرورها"
                                settings.autoBestMode -> "اتصال هوشمند ($groupCount سرور برتر)"
                                selectedConfig != null -> selectedConfig.displayTitle
                                else -> "انتخاب سرور از لیست"
                            },
                            color = AppleTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                settings.autoBestMode && totalCount > 0 ->
                                    "سوئیچ خودکار به سریع‌ترین نود • $aliveCount سالم از $totalCount"
                                settings.autoBestMode ->
                                    "برای شروع دکمه اتصال یا این کارت را لمس کنید"
                                selectedConfig != null -> {
                                    val pingLabel = if (selectedConfig.pingMs > 0) "${selectedConfig.pingMs} ms" else "تست‌نشده"
                                    "${selectedConfig.protocol.label} • ${selectedConfig.server} • $pingLabel"
                                }
                                else -> "برای انتخاب سرور ضربه بزنید"
                            },
                            color = AppleTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "تغییر سرور",
                        tint = statusColor.copy(alpha = 0.72f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // 7. Real-time Cyber Oscilloscope & KPIs
            LiveTrafficWaveChart(
                telemetry = telemetry,
                onTestTunnelPing = onTestTunnelPing
            )

            // 7.5 1-Tap Carrier & Use-Case Preset Profiles Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConnectionPreset.entries.forEach { preset ->
                    val isSelected = settings.activePresetId == preset.id
                    val presetAccent = when (preset) {
                        ConnectionPreset.SAFE_MOBILE -> AppleGreen
                        ConnectionPreset.TURBO_SPEED -> AppleTeal
                        ConnectionPreset.STEALTH_DPI -> AppleOrange
                        ConnectionPreset.GAMING -> Color(0xFF9C7CFF)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) presetAccent.copy(alpha = 0.18f) else Color(0xFF060B12).copy(alpha = 0.92f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (isSelected) 1.dp else 0.7.dp,
                                color = if (isSelected) presetAccent.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                haptics.tap()
                                onSelectPreset(preset)
                            }
                            .testTag("preset_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = preset.badge,
                                color = if (isSelected) Color.White else presetAccent,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) presetAccent else presetAccent.copy(alpha = 0.16f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                            Text(
                                text = preset.label,
                                color = if (isSelected) Color.White else AppleTextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 8. Quick Turbo Engine Pills Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TurboQuickPill(
                    icon = Icons.Rounded.Memory,
                    label = when (settings.stackMode) {
                        TunStackMode.MIXED -> "Stack: Mixed"
                        TunStackMode.SYSTEM -> "Stack: System"
                        TunStackMode.GVISOR -> "Stack: gVisor"
                    },
                    accent = paletteColors.accent,
                    active = settings.stackMode != TunStackMode.GVISOR,
                    onClick = {
                        haptics.tick()
                        onCycleStack()
                    },
                    modifier = Modifier.testTag("quick_pill_stack")
                )
                TurboQuickPill(
                    icon = Icons.Rounded.Dns,
                    label = if (settings.dnsMode == DnsMode.FAKE_IP) "DNS: FakeIP" else "DNS: DoH",
                    accent = AppleTeal,
                    active = settings.dnsMode == DnsMode.FAKE_IP,
                    onClick = {
                        haptics.tick()
                        onToggleDns()
                    },
                    modifier = Modifier.testTag("quick_pill_dns")
                )
                TurboQuickPill(
                    icon = Icons.Rounded.Route,
                    label = if (settings.routingMode == RoutingMode.SMART_BYPASS) ".ir مستقیم" else "Global",
                    accent = AppleGreen,
                    active = settings.routingMode == RoutingMode.SMART_BYPASS,
                    onClick = {
                        haptics.tick()
                        onToggleRouting()
                    },
                    modifier = Modifier.testTag("quick_pill_routing")
                )
                TurboQuickPill(
                    icon = Icons.Rounded.Security,
                    label = if (settings.enableTlsFragment) "Fragment: روشن" else "Fragment: خاموش",
                    accent = AppleOrange,
                    active = settings.enableTlsFragment,
                    onClick = {
                        haptics.tick()
                        onToggleFragment()
                    },
                    modifier = Modifier.testTag("quick_pill_fragment")
                )
                TurboQuickPill(
                    icon = Icons.Rounded.Tune,
                    label = "تنظیمات کامل",
                    accent = AppleTextPrimary,
                    active = false,
                    onClick = {
                        haptics.tap()
                        onOpenSettings()
                    },
                    modifier = Modifier.testTag("quick_pill_more")
                )
            }

            // 9. Clean Branded Official Channels Row (Authentic Telegram & Rubika Logos)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF060D16).copy(alpha = 0.94f),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .border(0.8.dp, Color(0xFF2AABEE).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .clickable {
                            haptics.tap()
                            runCatching {
                                homeContext.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/By_Hiva"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                        .testTag("home_telegram_channel_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        AppBrandLogo(packageName = "org.telegram.messenger", size = 26.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "کانال تلگرام",
                                color = AppleTextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "@By_Hiva",
                                color = Color(0xFF2AABEE),
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0A100D).copy(alpha = 0.94f),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .border(0.8.dp, Color(0xFF68B82E).copy(alpha = 0.48f), RoundedCornerShape(16.dp))
                        .clickable {
                            haptics.tap()
                            runCatching {
                                homeContext.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://rubika.ir/By_Hiva"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                        .testTag("home_rubika_channel_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        AppBrandLogo(packageName = "ir.resaneh1.iptv", size = 26.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "کانال روبیکا",
                                color = AppleTextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "@By_Hiva",
                                color = Color(0xFF68B82E),
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(220),
        label = "modeSegBg"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) Color.White else AppleTextSecondary,
        animationSpec = tween(220),
        label = "modeSegTint"
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (selected) 0.8.dp else 0.dp,
                color = if (selected) accent.copy(alpha = 0.58f) else Color.Transparent,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accent else AppleTextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TurboQuickPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.16f) else Color(0xFF070C14),
        interactionSource = interactionSource,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.94f)
            .height(40.dp)
            .border(
                width = 0.7.dp,
                color = if (active) accent.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.10f),
                shape = CircleShape
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) accent else AppleTextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                color = if (active) AppleTextPrimary else AppleTextSecondary,
                fontSize = 11.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
