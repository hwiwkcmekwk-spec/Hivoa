package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.IpLocationInfo
import com.example.model.ProxyConfig
import com.example.ui.components.LiveTrafficWaveChart
import com.example.ui.components.VpnOrbHero
import com.example.ui.components.agslLiquidGlass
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
import com.example.ui.theme.HivaTheme
import com.example.vpn.DnsMode
import com.example.vpn.RoutingMode
import com.example.vpn.TunStackMode
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnSettings

/**
 * Flagship Spatial Liquid Glass VPN Home Screen (Proton × iOS 26 × Hiddify Next fusion).
 * Designed from the ground up with pure OLED breathing room, interactive Energy Orb hero,
 * smart auto-best mode switch, active node deck, real oscilloscope traffic chart, and turbo pills.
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
    onRefreshIp: () -> Unit,
    onTestTunnelPing: () -> Unit,
    onCycleStack: () -> Unit,
    onToggleDns: () -> Unit,
    onToggleRouting: () -> Unit,
    onToggleFragment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val state = telemetry.state
    val isConnected = state == VpnConnectionState.CONNECTED

    val statusColor by animateColorAsState(
        targetValue = when (state) {
            VpnConnectionState.CONNECTED -> AppleGreen
            VpnConnectionState.CONNECTING -> AppleTeal
            VpnConnectionState.ERROR -> AppleRed
            VpnConnectionState.DISCONNECTING -> AppleOrange
            VpnConnectionState.DISCONNECTED -> AppleTextSecondary
        },
        animationSpec = tween(400),
        label = "homeStatusColor"
    )

    val engineBadge = telemetry.activeEngineLabel.ifBlank { settings.engineSummary }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 10.dp, bottom = 108.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Flagship Status Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Shield Status Brand Pill
            Surface(
                shape = CircleShape,
                color = paletteColors.surface.copy(alpha = 0.88f),
                modifier = Modifier
                    .clip(CircleShape)
                    .border(
                        width = 0.7.dp,
                        color = if (isConnected) AppleGreen.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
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
                            text = "Hiva VPN",
                            color = AppleTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when (state) {
                                VpnConnectionState.CONNECTED -> "محافظت فعال"
                                VpnConnectionState.CONNECTING -> "در حال اتصال"
                                VpnConnectionState.DISCONNECTING -> "در حال قطع"
                                VpnConnectionState.ERROR -> "نیاز به بررسی"
                                VpnConnectionState.DISCONNECTED -> "محافظت خاموش"
                            },
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Live Exit IP + Flag Capsule
                val ipInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = paletteColors.surface.copy(alpha = 0.88f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidSpringScale(ipInteraction, pressedScale = 0.94f)
                        .clip(CircleShape)
                        .border(0.7.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                        .clickable(
                            interactionSource = ipInteraction,
                            indication = ripple(color = paletteColors.accent.copy(alpha = 0.2f)),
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
                        Text(
                            text = myIpInfo?.flagEmoji?.ifBlank { "🌐" } ?: "🌐",
                            fontSize = 14.sp
                        )
                        Text(
                            text = myIpInfo?.ip?.takeIf { it.isNotBlank() } ?: "استعلام IP",
                            color = AppleTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Turbo Settings Gear Button (48.dp touch target)
                Surface(
                    shape = CircleShape,
                    color = paletteColors.surface.copy(alpha = 0.88f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(0.7.dp, Color.White.copy(alpha = 0.10f), CircleShape)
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

        // 2. Centerpiece Spatial Energy Orb + 3D Globe
        VpnOrbHero(
            telemetry = telemetry,
            engineBadge = engineBadge,
            hasServerReady = totalCount > 0,
            onPowerClick = onPowerClick,
            modifier = Modifier.padding(top = 2.dp)
        )

        // 3. Error Banner (only visible on real failure)
        AnimatedVisibility(
            visible = state == VpnConnectionState.ERROR && !telemetry.errorMessage.isNullOrBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = AppleRed.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, AppleRed.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
            ) {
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

        // 4. Sliding Glass Segmented Switch: Auto-Best vs Selected Server
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .agslLiquidGlass(
                    tintColor = paletteColors.accent,
                    cornerRadius = 32.dp,
                    borderWidth = 0.7.dp,
                    interactiveTouch = false
                )
                .background(paletteColors.surface.copy(alpha = 0.72f))
                .padding(4.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                ModeSegmentTab(
                    label = "هوشمند (خودکار)",
                    icon = Icons.Rounded.AutoAwesome,
                    selected = settings.autoBestMode,
                    accent = paletteColors.accent,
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
                    accent = paletteColors.accent,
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

        // 5. Active Location / Auto-Failover Group Card
        val serverInteraction = remember { MutableInteractionSource() }
        val groupCount = aliveCount.coerceAtLeast(totalCount).coerceAtMost(12)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = paletteColors.surface.copy(alpha = 0.90f),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .liquidSpringScale(serverInteraction, pressedScale = 0.97f)
                .clip(RoundedCornerShape(22.dp))
                .gyroMetallicSheen(
                    sheenColor = if (isConnected) AppleGreen else paletteColors.sheenColor,
                    cornerRadius = 22.dp,
                    intensity = 0.14f
                )
                .border(
                    width = 0.7.dp,
                    color = if (isConnected) AppleGreen.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(22.dp)
                )
                .clickable(
                    interactionSource = serverInteraction,
                    indication = ripple(color = paletteColors.accent.copy(alpha = 0.2f)),
                    onClick = {
                        haptics.tap()
                        onOpenServers()
                    }
                )
                .testTag("home_active_server_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            if (settings.autoBestMode) paletteColors.accentSoft
                            else paletteColors.surfaceElevated
                        )
                        .border(0.6.dp, Color.White.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isExtracting && totalCount == 0) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = paletteColors.accent
                        )
                    } else if (settings.autoBestMode) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "اتصال هوشمند",
                            tint = paletteColors.accent,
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
                    tint = AppleTextTertiary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // 6. Real-time Traffic Oscilloscope & KPIs
        LiveTrafficWaveChart(
            telemetry = telemetry,
            onTestTunnelPing = onTestTunnelPing
        )

        // 7. Quick Turbo Engine Pills Strip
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
                width = if (selected) 0.7.dp else 0.dp,
                color = if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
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
    val paletteColors = HivaTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.16f) else paletteColors.surface.copy(alpha = 0.9f),
        interactionSource = interactionSource,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.94f)
            .height(40.dp)
            .border(
                width = 0.7.dp,
                color = if (active) accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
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
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
