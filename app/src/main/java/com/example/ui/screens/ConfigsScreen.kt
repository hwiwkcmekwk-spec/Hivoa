package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GeminiStatus
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import com.example.ui.ConfigHubViewModel
import com.example.ui.SortOption
import com.example.ui.components.AppleSearchBar
import com.example.ui.components.ClusterHealthHeroCard
import com.example.ui.components.ClusterProtocolSegment
import com.example.ui.components.ConfigCard
import com.example.ui.components.CyberRadarHud
import com.example.ui.components.ExtractingSkeletonStrip
import com.example.ui.components.LiveTunnelActiveStrip
import com.example.ui.components.LuxuryButton
import com.example.ui.components.LuxuryProtocolChip
import com.example.ui.components.MatrixGlyphRainBackdrop
import com.example.ui.components.drawHudCorners
import com.example.ui.components.liquidSpringScale
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleOrange
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.AppleTextTertiary
import com.example.ui.theme.GeminiPurple
import com.example.ui.theme.HivaTheme
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnTelemetry

/**
 * Cyber-Ops Dark-OLED Global Proxy Cluster Node Matrix (`سرورها`).
 * Cohesive with `اتصال`, `استخراج`, `تست`, and `پروفایل`:
 * - Subtle atmospheric MatrixGlyphRainBackdrop
 * - Live active VPN telemetry strip when tunnel is up
 * - ClusterHealthHeroCard with rotating radar sweep & real protocol distribution bar
 * - HUD-framed tactical filter & quick-action deck
 * - Fast 60fps Holographic Node Cards with all real actions and testTags preserved
 */
@Composable
fun ConfigsScreen(
    viewModel: ConfigHubViewModel,
    onNavigateToExtractor: () -> Unit = {},
    onOpenDetail: ((ProxyConfig) -> Unit)? = null,
    vpnTelemetry: VpnTelemetry = VpnTelemetry(),
    pinnedIds: Set<String> = emptySet(),
    onTogglePin: ((String) -> Unit)? = null,
    onOpenPowerTools: (() -> Unit)? = null,
    onToggleVpnConfig: ((ProxyConfig) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val configs by viewModel.configs.collectAsState()
    val allSources by viewModel.allSources.collectAsState()
    val filteredConfigs by viewModel.filteredConfigs.collectAsState()
    val isTestingPing by viewModel.isTestingPing.collectAsState()
    val isExtracting by viewModel.isExtracting.collectAsState()
    val isDetectingCountry by viewModel.isDetectingCountry.collectAsState()
    val activeTestLabel by viewModel.activeTestLabel.collectAsState()
    val testingProgress by viewModel.testingProgress.collectAsState()
    val testedCount by viewModel.testedCount.collectAsState()
    val totalToTest by viewModel.totalToTest.collectAsState()
    val selectedProtocol by viewModel.selectedProtocol.collectAsState()
    val filterAliveOnly by viewModel.filterAliveOnly.collectAsState()
    val filterGeminiOnly by viewModel.filterGeminiOnly.collectAsState()
    val filterPinnedOnly by viewModel.filterPinnedOnly.collectAsState()
    val selectedCountry by viewModel.selectedCountry.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val context = LocalContext.current

    val protocols = remember { listOf(null) + ProtocolType.entries }
    val countryChips = remember(configs) {
        configs
            .filter { it.countryCode.isNotBlank() }
            .groupBy { it.countryCode.uppercase() }
            .map { (code, list) ->
                Triple(code, list.first().flagEmoji.ifBlank { "🌐" }, list.size)
            }
            .sortedByDescending { it.third }
            .take(10)
    }

    val stats by remember(configs) {
        derivedStateOf {
            val alive = configs.filter { it.isAlive }
            val bestPing = alive.mapNotNull { it.pingMs.takeIf { ms -> ms > 0 } }.minOrNull() ?: -1L
            val gemini = configs.count { it.geminiStatus == GeminiStatus.SUPPORTED }
            val ratio = if (configs.isNotEmpty()) alive.size.toFloat() / configs.size else 0f
            val segments = ProtocolType.entries.map { proto ->
                ClusterProtocolSegment(
                    label = proto.label.uppercase(),
                    count = configs.count { it.protocol == proto },
                    color = Color(proto.badgeColorHex)
                )
            }
            TelemetrySummary(
                total = configs.size,
                alive = alive.size,
                bestPingMs = bestPing,
                geminiReady = gemini,
                healthRatio = ratio,
                protocolSegments = segments
            )
        }
    }

    val isTunnelActive = vpnTelemetry.state == VpnConnectionState.CONNECTED ||
        vpnTelemetry.state == VpnConnectionState.CONNECTING

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(paletteColors.background)
    ) {
        // Subtle 60fps atmospheric cyber matrix backdrop
        MatrixGlyphRainBackdrop(
            accentColor = paletteColors.accent,
            secondaryColor = AppleTeal,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.38f)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp)
        ) {
            // 0. Live Active Tunnel Banner (real speed & latency when connected)
            item(key = "live_tunnel_strip") {
                AnimatedVisibility(
                    visible = isTunnelActive,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    LiveTunnelActiveStrip(telemetry = vpnTelemetry)
                }
            }

            // 1. Live Activity Scan Banner
            item(key = "radar_hud") {
                AnimatedVisibility(
                    visible = isTestingPing,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    CyberRadarHud(
                        isTesting = isTestingPing,
                        progress = testingProgress,
                        testedCount = testedCount,
                        totalCount = totalToTest.coerceAtLeast(configs.size),
                        aliveCount = stats.alive,
                        label = activeTestLabel,
                        onCancelTesting = { viewModel.cancelPingTest() }
                    )
                }
            }

            // 2. Centerpiece Cluster Health Matrix Hero Card
            item(key = "hero_deck") {
                ClusterHealthHeroCard(
                    total = stats.total,
                    alive = stats.alive,
                    bestPingMs = stats.bestPingMs,
                    geminiReady = stats.geminiReady,
                    healthRatio = stats.healthRatio,
                    protocolSegments = stats.protocolSegments,
                    isExtracting = isExtracting,
                    isTesting = isTestingPing,
                    sourceCount = allSources.size,
                    onSmartSync = { viewModel.extractAllSourcesSmart() },
                    onOpenExtractor = onNavigateToExtractor
                )
            }

            // 2.5 Shimmer Skeleton strip while syncing live repositories
            item(key = "extract_shimmer") {
                AnimatedVisibility(
                    visible = isExtracting,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ExtractingSkeletonStrip()
                }
            }

            // 3. Tactical Search Bar
            item(key = "search_bar") {
                AppleSearchBar(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = "جستجوی سرور، کشور، IP یا پروتکل...",
                    modifier = Modifier.testTag("search_field")
                )
            }

            // 4. Capsule Protocol Filter Strip
            item(key = "protocol_strip") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    protocols.forEach { proto ->
                        val isSelected = selectedProtocol == proto
                        val count = if (proto == null) configs.size else configs.count { it.protocol == proto }
                        val label = if (proto == null) "همه ($count)" else "${proto.label} ($count)"
                        val accent = if (proto == null) paletteColors.accent else Color(proto.badgeColorHex)
                        LuxuryProtocolChip(
                            protocol = label,
                            isSelected = isSelected,
                            accentColor = accent,
                            onClick = { viewModel.setProtocol(proto) },
                            modifier = Modifier.testTag("protocol_filter_${proto?.name ?: "ALL"}")
                        )
                    }
                }
            }

            // 4.5 Country Quick Filter Strip (real verified countries)
            if (countryChips.isNotEmpty()) {
                item(key = "country_strip") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        countryChips.forEach { (code, flag, count) ->
                            val isSelected = selectedCountry.equals(code, ignoreCase = true)
                            LuxuryProtocolChip(
                                protocol = "$flag $code ($count)",
                                isSelected = isSelected,
                                accentColor = AppleTeal,
                                onClick = { viewModel.setSelectedCountry(code) },
                                modifier = Modifier.testTag("country_filter_$code")
                            )
                        }
                    }
                }
            }

            // 5. HUD-Framed Filter & Quick Action Deck
            item(key = "filter_deck") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF060B12).copy(alpha = 0.92f))
                        .border(0.7.dp, paletteColors.accent.copy(alpha = 0.24f), RoundedCornerShape(20.dp))
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawHudCorners(
                            color = paletteColors.accent.copy(alpha = 0.45f),
                            cornerLength = 10.dp,
                            strokeWidth = 1.4.dp
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterTogglePill(
                                label = "فقط سالم‌ها (${stats.alive})",
                                isActive = filterAliveOnly,
                                activeColor = AppleGreen,
                                icon = Icons.Rounded.Bolt,
                                onClick = {
                                    haptics.tick()
                                    viewModel.toggleFilterAliveOnly()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alive_only_switch")
                            )
                            FilterTogglePill(
                                label = "فقط Gemini (${stats.geminiReady})",
                                isActive = filterGeminiOnly,
                                activeColor = GeminiPurple,
                                icon = Icons.Rounded.AutoAwesome,
                                onClick = {
                                    haptics.tick()
                                    viewModel.toggleFilterGeminiOnly()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gemini_only_switch")
                            )
                            FilterTogglePill(
                                label = "محبوب‌ها (${pinnedIds.size})",
                                isActive = filterPinnedOnly,
                                activeColor = AppleOrange,
                                icon = Icons.Rounded.Star,
                                onClick = {
                                    haptics.tick()
                                    viewModel.toggleFilterPinnedOnly()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pinned_only_switch")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onOpenPowerTools != null) {
                                QuickActionPill(
                                    label = "ابزارهای پیشرفته",
                                    icon = Icons.Rounded.AutoAwesome,
                                    accent = AppleTeal,
                                    onClick = {
                                        haptics.tap()
                                        onOpenPowerTools()
                                    },
                                    modifier = Modifier.testTag("configs_power_tools_button")
                                )
                            }
                            QuickActionPill(
                                label = "مرتب‌سازی: ${sortOption.title}",
                                icon = Icons.Rounded.Tune,
                                accent = AppleTeal,
                                onClick = {
                                    haptics.tick()
                                    val next = when (sortOption) {
                                        SortOption.LOWEST_PING -> SortOption.NEWEST
                                        SortOption.NEWEST -> SortOption.PROTOCOL
                                        SortOption.PROTOCOL -> SortOption.COUNTRY
                                        SortOption.COUNTRY -> SortOption.LOWEST_PING
                                    }
                                    viewModel.setSortOption(next)
                                },
                                modifier = Modifier.testTag("sort_button")
                            )
                            QuickActionPill(
                                label = if (isDetectingCountry) "در حال استعلام..." else "استعلام IP واقعی",
                                icon = Icons.Rounded.Public,
                                accent = AppleGreen,
                                isLoading = isDetectingCountry,
                                onClick = {
                                    haptics.tap()
                                    viewModel.detectAllCountries()
                                },
                                modifier = Modifier.testTag("detect_countries_button")
                            )
                            QuickActionPill(
                                label = "حذف تکراری",
                                icon = Icons.Rounded.LayersClear,
                                accent = paletteColors.accent,
                                onClick = {
                                    haptics.tap()
                                    viewModel.deduplicateNow()
                                },
                                modifier = Modifier.testTag("deduplicate_button")
                            )
                            QuickActionPill(
                                label = "نام‌گذاری Hiva",
                                icon = Icons.Rounded.Tag,
                                accent = AppleOrange,
                                onClick = {
                                    haptics.tap()
                                    viewModel.renameAllConfigsToAppName()
                                },
                                modifier = Modifier.testTag("rename_app_name_button")
                            )
                            QuickActionPill(
                                label = "کپی Gemini",
                                icon = Icons.Rounded.AutoAwesome,
                                accent = GeminiPurple,
                                onClick = {
                                    haptics.confirm()
                                    viewModel.copyAllGeminiReady(context)
                                },
                                modifier = Modifier.testTag("copy_gemini_configs_button")
                            )
                        }
                    }
                }
            }

            // 6. Tactical Monospace Section Header
            item(key = "list_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (filteredConfigs.isNotEmpty()) AppleTeal else AppleTextTertiary)
                        )
                        Text(
                            text = "NODE MATRIX",
                            color = AppleTeal,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "• لیست سرورها (${filteredConfigs.size})",
                            color = AppleTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = if (filteredConfigs.size != configs.size) "فیلتر فعال" else sortOption.title,
                        color = if (filteredConfigs.size != configs.size) paletteColors.accent else AppleTextTertiary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 7. Holographic Node Cards or HUD Empty State
            if (filteredConfigs.isEmpty()) {
                item(key = "empty_state") {
                    EmptyConfigsState(
                        hasAnyConfigs = configs.isNotEmpty(),
                        isExtracting = isExtracting,
                        sourceCount = allSources.size,
                        onSmartSync = { viewModel.extractAllSourcesSmart() },
                        onClearFilters = {
                            viewModel.setSearchQuery("")
                            viewModel.setProtocol(null)
                            viewModel.setSelectedCountry(null)
                            if (filterAliveOnly) viewModel.toggleFilterAliveOnly()
                            if (filterGeminiOnly) viewModel.toggleFilterGeminiOnly()
                            if (filterPinnedOnly) viewModel.toggleFilterPinnedOnly()
                        }
                    )
                }
            } else {
                items(
                    items = filteredConfigs,
                    key = { it.id }
                ) { config ->
                    val isNodeConnected = vpnTelemetry.state == VpnConnectionState.CONNECTED && vpnTelemetry.activeConfigId == config.id
                    val isNodeConnecting = vpnTelemetry.state == VpnConnectionState.CONNECTING && vpnTelemetry.activeConfigId == config.id
                    ConfigCard(
                        config = config,
                        onDelete = { viewModel.removeConfig(it) },
                        onTestSingle = { viewModel.testSingleConfig(it, realDelay = true) },
                        onTestGemini = { viewModel.testSingleConfigGemini(it) },
                        onOpenDetail = onOpenDetail,
                        isTesting = isTestingPing,
                        isVpnConnected = isNodeConnected,
                        isVpnConnecting = isNodeConnecting,
                        isPinned = config.id in pinnedIds,
                        onTogglePin = onTogglePin,
                        onToggleConnect = onToggleVpnConfig
                    )
                }
            }
        }
    }
}

private data class TelemetrySummary(
    val total: Int,
    val alive: Int,
    val bestPingMs: Long,
    val geminiReady: Int,
    val healthRatio: Float,
    val protocolSegments: List<ClusterProtocolSegment>
)

@Composable
private fun FilterTogglePill(
    label: String,
    isActive: Boolean,
    activeColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.18f) else Color(0xFF0D1420),
        label = "toggleBg"
    )
    val border by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
        label = "toggleBorder"
    )
    val tint by animateColorAsState(
        targetValue = if (isActive) activeColor else AppleTextSecondary,
        label = "toggleTint"
    )

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.95f)
            .clip(CircleShape)
            .background(bg)
            .border(0.7.dp, border, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (isActive) AppleTextPrimary else AppleTextSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = !isLoading,
        shape = CircleShape,
        color = Color(0xFF0C131E),
        interactionSource = interactionSource,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.94f, enabled = !isLoading)
            .height(38.dp)
            .border(0.6.dp, accent.copy(alpha = 0.28f), CircleShape)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.8.dp,
                    color = accent
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = AppleTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EmptyConfigsState(
    hasAnyConfigs: Boolean,
    isExtracting: Boolean,
    sourceCount: Int,
    onSmartSync: () -> Unit,
    onClearFilters: () -> Unit
) {
    val paletteColors = HivaTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF050A11).copy(alpha = 0.94f))
            .border(0.8.dp, paletteColors.accent.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawHudCorners(
                color = paletteColors.accent.copy(alpha = 0.65f),
                cornerLength = 15.dp,
                strokeWidth = 1.8.dp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                paletteColors.accent.copy(alpha = 0.28f),
                                paletteColors.accent.copy(alpha = 0.05f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(0.8.dp, paletteColors.accent.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasAnyConfigs) Icons.Rounded.Tune else Icons.Rounded.CloudSync,
                    contentDescription = null,
                    tint = paletteColors.accent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (hasAnyConfigs) "NO MATCHING NODES" else "MATRIX EMPTY // STANDBY",
                color = paletteColors.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasAnyConfigs) "سروری با فیلتر فعلی پیدا نشد" else "هنوز سروری ذخیره نشده؛ از منابع عمومی دریافت کن",
                color = AppleTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasAnyConfigs) "فیلترها را پاک کنید تا همه سرورها نمایش داده شوند" else "با یک لمس از $sourceCount منبع عمومی کانفیگ تازه دریافت کنید",
                color = AppleTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            if (hasAnyConfigs) {
                LuxuryButton(
                    text = "پاکسازی فیلترها",
                    onClick = onClearFilters,
                    containerColor = paletteColors.accent,
                    contentColor = paletteColors.onAccent,
                    modifier = Modifier.testTag("empty_clear_filters_button")
                )
            } else {
                LuxuryButton(
                    text = if (isExtracting) "در حال دریافت..." else "دریافت هوشمند کانفیگ‌ها",
                    onClick = onSmartSync,
                    isLoading = isExtracting,
                    containerColor = paletteColors.accent,
                    contentColor = paletteColors.onAccent,
                    modifier = Modifier.testTag("empty_smart_sync_button")
                )
            }
        }
    }
}
