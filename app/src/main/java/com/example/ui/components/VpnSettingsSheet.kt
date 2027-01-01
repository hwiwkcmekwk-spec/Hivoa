package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.HivaTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import com.example.model.ProxyConfig
import com.example.vpn.CoreVersionInfo
import com.example.vpn.DNS_PRESETS
import com.example.vpn.DnsMode
import com.example.vpn.POPULAR_BYPASS_APPS
import com.example.vpn.RoutingMode
import com.example.vpn.TunStackMode
import com.example.vpn.VpnSettings

/**
 * Spatial Liquid Glass modal sheet configuring every sing-box v3.0 turbo & anti-censorship option.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VpnSettingsSheetOverlay(
    visible: Boolean,
    settings: VpnSettings,
    isVpnConnected: Boolean,
    configs: List<ProxyConfig> = emptyList(),
    onUpdate: ((VpnSettings) -> VpnSettings) -> Unit,
    onResetTurbo: () -> Unit,
    onApplyAndReconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()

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
                .background(Color.Black.copy(alpha = 0.68f))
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
                    color = paletteColors.surface,
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 0.8.dp,
                            color = Color.White.copy(alpha = 0.14f),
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
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        // Drag handle
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(40.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f))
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
                                        .background(paletteColors.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = paletteColors.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "تنظیمات هسته",
                                        color = AppleTextPrimary,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${CoreVersionInfo.displayVersion()} • ${settings.engineSummary} • MTU ${settings.effectiveMtu}",
                                        color = AppleTextSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("close_vpn_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "بستن تنظیمات",
                                    tint = AppleTextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Scrollable Body
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // 1. TUN Stack (Advanced)
                            SettingsSection(
                                icon = Icons.Rounded.Memory,
                                iconTint = paletteColors.accent,
                                title = "پشته تونل (پیشرفته)"
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TunStackMode.entries.forEach { mode ->
                                        SelectableOptionRow(
                                            title = mode.label,
                                            subtitle = mode.subtitle,
                                            selected = settings.stackMode == mode,
                                            accent = paletteColors.accent,
                                            onClick = {
                                                haptics.tick()
                                                onUpdate { it.copy(stackMode = mode) }
                                            }
                                        )
                                    }
                                }
                            }

                            // 2. DNS Engine
                            SettingsSection(
                                icon = Icons.Rounded.Dns,
                                iconTint = AppleTeal,
                                title = "موتور DNS"
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DnsMode.entries.forEach { mode ->
                                        SelectableOptionRow(
                                            title = mode.label,
                                            subtitle = mode.subtitle,
                                            selected = settings.dnsMode == mode,
                                            accent = AppleTeal,
                                            onClick = {
                                                haptics.tick()
                                                onUpdate { it.copy(dnsMode = mode) }
                                            }
                                        )
                                    }
                                }
                            }

                            // 3. Routing Mode
                            SettingsSection(
                                icon = Icons.Rounded.Route,
                                iconTint = AppleGreen,
                                title = "مسیریابی هوشمند"
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RoutingMode.entries.forEach { mode ->
                                        SelectableOptionRow(
                                            title = mode.label,
                                            subtitle = mode.subtitle,
                                            selected = settings.routingMode == mode,
                                            accent = AppleGreen,
                                            onClick = {
                                                haptics.tick()
                                                onUpdate { it.copy(routingMode = mode) }
                                            }
                                        )
                                    }
                                }
                            }

                            // 4. MTU Selector
                            SettingsSection(
                                icon = Icons.Rounded.Tune,
                                iconTint = AppleOrange,
                                title = "اندازه بسته (MTU)"
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(1400, 1500, 4096, 9000).forEach { value ->
                                        val selected = settings.mtu == value
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (selected) AppleOrange.copy(alpha = 0.2f) else paletteColors.surfaceElevated)
                                                .border(
                                                    width = if (selected) 1.dp else 0.5.dp,
                                                    color = if (selected) AppleOrange else Color.White.copy(alpha = 0.08f),
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .clickable {
                                                    haptics.tick()
                                                    onUpdate { it.copy(mtu = value) }
                                                }
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$value",
                                                color = if (selected) AppleOrange else AppleTextPrimary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }
                            }

                            // 5. Speed & Anti-Censorship Switches
                            SettingsSection(
                                icon = Icons.Rounded.Security,
                                iconTint = paletteColors.accent,
                                title = "شتاب‌دهنده و ضد فیلتر"
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = paletteColors.surfaceElevated.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.5.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        SettingsToggleRow(
                                            title = "TCP Fast Open",
                                            subtitle = "کاهش تاخیر شروع اتصال‌های وب و تلگرام",
                                            checked = settings.tcpFastOpen,
                                            onCheckedChange = { v -> onUpdate { it.copy(tcpFastOpen = v) } }
                                        )
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "TLS Fragment (ضد فیلتر)",
                                            subtitle = "تکه‌تکه کردن SNI روی TLS برای عبور از فیلترینگ شدید",
                                            checked = settings.enableTlsFragment,
                                            onCheckedChange = { v -> onUpdate { it.copy(enableTlsFragment = v) } }
                                        )
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "Multiplex (h2mux)",
                                            subtitle = "تجمیع درخواست‌ها (خودکار روی Vision غیرفعال است)",
                                            checked = settings.enableMultiplex,
                                            onCheckedChange = { v -> onUpdate { it.copy(enableMultiplex = v) } }
                                        )
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "پشتیبانی IPv6",
                                            subtitle = "در صورت پشتیبانی سرور و اپراتور فعال کنید",
                                            checked = settings.enableIpv6,
                                            onCheckedChange = { v -> onUpdate { it.copy(enableIpv6 = v) } }
                                        )
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "ECH (TLS 1.3 رمزنگاری SNI)",
                                            subtitle = "مخفی‌سازی کامل دامنه مقصد در TLS 1.3 (کلادفلر)",
                                            checked = settings.enableEch,
                                            onCheckedChange = { v -> onUpdate { it.copy(enableEch = v) } }
                                        )
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "سپر تبلیغات و ردیاب (AdBlock)",
                                            subtitle = "مسدودسازی مستقیم شبکه‌های تبلیغاتی در هسته",
                                            checked = settings.enableAdBlock,
                                            onCheckedChange = { v -> onUpdate { it.copy(enableAdBlock = v) } }
                                        )
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "اشتراک‌گذاری LAN / Hotspot",
                                            subtitle = "پراکسی mixed با رمز عبور روی پورت ${settings.effectiveLanPort}",
                                            checked = settings.enableLanShare,
                                            onCheckedChange = { v ->
                                                onUpdate { cur ->
                                                    val pass = if (v && cur.lanProxyPass.isBlank()) {
                                                        VpnSettings.generateRandomPassword()
                                                    } else cur.lanProxyPass
                                                    val port = if (v && cur.lanProxyPort == 0) {
                                                        VpnSettings.generateRandomLanPort()
                                                    } else cur.lanProxyPort
                                                    cur.copy(enableLanShare = v, lanProxyPass = pass, lanProxyPort = port)
                                                }
                                            }
                                        )
                                        if (settings.enableLanShare) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(AppleOrange.copy(alpha = 0.12f))
                                                    .border(0.6.dp, AppleOrange.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "هشدار امنیتی: فقط روی شبکه محلی مطمئن فعال کنید.",
                                                    color = AppleOrange,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "نام کاربری: ${settings.lanProxyUser}  |  رمز: ${settings.lanProxyPass.ifBlank { "تنظیم‌نشده" }}  |  پورت: ${settings.effectiveLanPort}",
                                                    color = AppleTextPrimary,
                                                    fontSize = 10.5.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                                LuxuryOutlinedButton(
                                                    text = "تولید رمز و پورت جدید",
                                                    accentColor = AppleOrange,
                                                    height = 38.dp,
                                                    onClick = {
                                                        haptics.tick()
                                                        onUpdate {
                                                            it.copy(
                                                                lanProxyPass = VpnSettings.generateRandomPassword(),
                                                                lanProxyPort = VpnSettings.generateRandomLanPort()
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "Kill Switch (مسدودسازی نشت)",
                                            subtitle = "جلوگیری از خروج ترافیک بدون تونل؛ برای مسدودسازی کامل Always-on VPN سیستم را هم فعال کنید",
                                            checked = settings.enableKillSwitch,
                                            onCheckedChange = { v -> onUpdate { it.copy(enableKillSwitch = v) } }
                                        )
                                        if (settings.enableKillSwitch) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                LuxuryOutlinedButton(
                                                    text = "باز کردن تنظیمات VPN سیستم",
                                                    accentColor = AppleTeal,
                                                    height = 40.dp,
                                                    onClick = {
                                                        haptics.tap()
                                                        runCatching {
                                                            context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "اتصال چندپرشی (Multi-Hop)",
                                            subtitle = "عبور زنجیره‌ای ترافیک از یک سرور رله قبل از خروج",
                                            checked = settings.multiHopEnabled,
                                            onCheckedChange = { v -> onUpdate { it.copy(multiHopEnabled = v) } }
                                        )
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "تغییر نام کانفیگ‌ها به نام برنامه",
                                            subtitle = "در صورت خاموش بودن، نام اصلی سرور حفظ می‌شود",
                                            checked = settings.renameConfigsToAppName,
                                            onCheckedChange = { v -> onUpdate { it.copy(renameConfigsToAppName = v) } }
                                        )
                                        HorizontalHairline()
                                        SettingsToggleRow(
                                            title = "استفاده از آینه برای سابسکریپشن شخصی",
                                            subtitle = "خاموش به‌صورت پیش‌فرض تا آدرس سابسکریپشن خصوصی به سرویس‌های واسط ارسال نشود",
                                            checked = settings.useMirrorsForCustomSub,
                                            onCheckedChange = { v -> onUpdate { it.copy(useMirrorsForCustomSub = v) } }
                                        )
                                    }
                                }

                                // Custom DNS Presets + Field
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "سرور DNS دلخواه (DoH / DoT / DoQ)",
                                    color = AppleTextSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DNS_PRESETS.forEach { preset ->
                                        val selected = settings.customDnsUrl.equals(preset.url, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(CircleShape)
                                                .background(if (selected) AppleTeal.copy(alpha = 0.22f) else paletteColors.surfaceElevated)
                                                .border(
                                                    width = if (selected) 1.dp else 0.5.dp,
                                                    color = if (selected) AppleTeal else Color.White.copy(alpha = 0.08f),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    haptics.tick()
                                                    onUpdate { it.copy(customDnsUrl = preset.url, dnsMode = DnsMode.DOH) }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = preset.label,
                                                color = if (selected) AppleTeal else AppleTextPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = settings.customDnsUrl,
                                    onValueChange = { url -> onUpdate { it.copy(customDnsUrl = url) } },
                                    singleLine = true,
                                    label = { Text("آدرس DNS (https://, tls://, quic://)", fontSize = 10.5.sp) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AppleTeal,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                                        focusedTextColor = AppleTextPrimary,
                                        unfocusedTextColor = AppleTextPrimary
                                    )
                                )

                                // Multi-Hop Relay Selector
                                if (settings.multiHopEnabled && configs.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "انتخاب سرور رله (Hop 1)",
                                        color = AppleOrange,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val relayCandidates = remember(configs) {
                                        configs.sortedBy { if (it.isAlive && it.pingMs > 0) it.pingMs else Long.MAX_VALUE }.take(10)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        relayCandidates.forEach { cfg ->
                                            val selected = settings.chainRelayConfigId == cfg.id
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .background(if (selected) AppleOrange.copy(alpha = 0.22f) else paletteColors.surfaceElevated)
                                                    .border(
                                                        width = if (selected) 1.dp else 0.5.dp,
                                                        color = if (selected) AppleOrange else Color.White.copy(alpha = 0.08f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        haptics.tick()
                                                        onUpdate { it.copy(chainRelayConfigId = if (selected) "" else cfg.id) }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${cfg.flagEmoji} ${cfg.displayTitle.take(14)}",
                                                    color = if (selected) AppleOrange else AppleTextPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 6. uTLS Fingerprint
                            SettingsSection(
                                icon = Icons.Rounded.Security,
                                iconTint = AppleTeal,
                                title = "اثر انگشت مرورگر (uTLS)"
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("chrome", "firefox", "safari", "randomized").forEach { fp ->
                                        val selected = settings.utlsFingerprint.equals(fp, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(CircleShape)
                                                .background(if (selected) AppleTeal.copy(alpha = 0.2f) else paletteColors.surfaceElevated)
                                                .border(
                                                    width = if (selected) 1.dp else 0.5.dp,
                                                    color = if (selected) AppleTeal else Color.White.copy(alpha = 0.08f),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    haptics.tick()
                                                    onUpdate { it.copy(utlsFingerprint = fp) }
                                                }
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = fp,
                                                color = if (selected) AppleTeal else AppleTextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }
                            }

                            // 7. Split Tunneling (Curated Play-Compliant Presets)
                            SettingsSection(
                                icon = Icons.Rounded.Splitscreen,
                                iconTint = AppleGreen,
                                title = "برنامه‌های مستثناء (عبور مستقیم بدون VPN)"
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    POPULAR_BYPASS_APPS.forEach { app ->
                                        val excluded = app.packageName in settings.excludedPackages
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(CircleShape)
                                                .background(
                                                    if (excluded) AppleGreen.copy(alpha = 0.18f) else paletteColors.surfaceElevated
                                                )
                                                .border(
                                                    width = if (excluded) 1.dp else 0.5.dp,
                                                    color = if (excluded) AppleGreen.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    haptics.tick()
                                                    onUpdate { cur ->
                                                        val next = cur.excludedPackages.toMutableSet()
                                                        if (!next.add(app.packageName)) next.remove(app.packageName)
                                                        cur.copy(excludedPackages = next)
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                AppBrandLogo(packageName = app.packageName, size = 20.dp)
                                                Text(
                                                    text = app.label,
                                                    color = if (excluded) AppleGreen else AppleTextPrimary,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (excluded) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Footer Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    haptics.tap()
                                    onResetTurbo()
                                },
                                shape = CircleShape,
                                color = paletteColors.surfaceElevated,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .border(0.5.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                    .testTag("reset_vpn_settings_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = "پیش‌فرض توربو",
                                        tint = AppleTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "پیش‌فرض",
                                        color = AppleTextPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            LuxuryButton(
                                text = if (isVpnConnected) "اعمال و اتصال مجدد" else "ذخیره و بستن",
                                onClick = {
                                    haptics.confirm()
                                    if (isVpnConnected) {
                                        onApplyAndReconnect()
                                    } else {
                                        onDismiss()
                                    }
                                },
                                icon = if (isVpnConnected) Icons.Rounded.Refresh else Icons.Rounded.Tune,
                                containerColor = paletteColors.accent,
                                contentColor = paletteColors.onAccent,
                                height = 48.dp,
                                fontSize = 13.5.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("apply_vpn_settings_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                color = AppleTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        content()
    }
}

@Composable
private fun SelectableOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val paletteColors = HivaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else paletteColors.surfaceElevated.copy(alpha = 0.68f))
            .border(
                width = if (selected) 1.dp else 0.5.dp,
                color = if (selected) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.07f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (selected) accent else AppleTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = AppleTextSecondary,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (selected) accent else Color.Transparent)
                .border(1.5.dp, if (selected) accent else AppleTextTertiary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val paletteColors = HivaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = AppleTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = AppleTextSecondary,
                fontSize = 10.5.sp,
                maxLines = 2
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = paletteColors.accent,
                uncheckedThumbColor = AppleTextSecondary,
                uncheckedTrackColor = paletteColors.surface
            )
        )
    }
}

@Composable
private fun HorizontalHairline() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(0.5.dp)
            .background(Color.White.copy(alpha = 0.08f))
    )
}
