package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GeminiStatus
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import com.example.ui.ConfigHubViewModel
import com.example.ui.SortOption
import com.example.ui.components.AppleSearchBar
import com.example.ui.components.ConfigCard
import com.example.ui.components.CyberRadarHud
import com.example.ui.components.ExtractingSkeletonStrip
import com.example.ui.components.LuxuryButton
import com.example.ui.components.LuxuryProtocolChip
import com.example.ui.components.ScrambleNumberText
import com.example.ui.components.VpnControlCard
import com.example.ui.components.gyroMetallicSheen
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnTelemetry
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

/**
 * iOS 26 / Liquid Glass Configs Screen upgraded with:
 * - Gyroscope metallic sheen on Hero summary card
 * - Cryptographic scramble numeric KPIs (%, best ping, alive count, Gemini)
 * - Liquid Shimmer skeleton strip during repository sync
 * - Physics spring + micro-haptics on every control
 * - Card tap morphs into QR-code Liquid Glass Detail Sheet
 * - Dynamic OLED palette support
 */
@Composable
fun ConfigsScreen(
    viewModel: ConfigHubViewModel,
    onNavigateToExtractor: () -> Unit = {},
    onOpenDetail: ((ProxyConfig) -> Unit)? = null,
    vpnTelemetry: VpnTelemetry = VpnTelemetry(),
    selectedVpnConfig: ProxyConfig? = null,
    onVpnPowerClick: () -> Unit = {},
    onToggleVpnConfig: ((ProxyConfig) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val configs by viewModel.configs.collectAsState()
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
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val context = LocalContext.current

    val protocols = remember { listOf(null) + ProtocolType.entries }

    val stats by remember(configs) {
        derivedStateOf {
            val alive = configs.filter { it.isAlive }
            val bestPing = alive.mapNotNull { it.pingMs.takeIf { ms -> ms > 0 } }.minOrNull() ?: -1L
            val gemini = configs.count { it.geminiStatus == GeminiStatus.SUPPORTED }
            val ratio = if (configs.isNotEmpty()) alive.size.toFloat() / configs.size else 0f
            TelemetrySummary(
                total = configs.size,
                alive = alive.size,
                bestPingMs = bestPing,
                geminiReady = gemini,
                healthRatio = ratio
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp)
    ) {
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

        // 1.5 Real VPN Power Control Deck (sing-box gVisor TUN)
        item(key = "vpn_power_card") {
            VpnControlCard(
                telemetry = vpnTelemetry,
                selectedConfig = selectedVpnConfig,
                onPowerClick = onVpnPowerClick
            )
        }

        // 2. Hero Summary Card with Gyroscope Metallic Sheen + Scramble KPIs
        item(key = "hero_deck") {
            ConfigsHeroTelemetryDeck(
                summary = stats,
                isExtracting = isExtracting,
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

        // 3. Borderless UISearchBar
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

        // 5. Two-Row Filter & Quick Action Surface
        item(key = "filter_deck") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(0.5.dp, paletteColors.separator, RoundedCornerShape(20.dp)),
                color = paletteColors.surface
            ) {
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
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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

        // 6. Clean iOS Section Header
        item(key = "list_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "لیست سرورها (${filteredConfigs.size})",
                    color = AppleTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (filteredConfigs.size != configs.size) "فیلتر فعال" else sortOption.title,
                    color = if (filteredConfigs.size != configs.size) paletteColors.accent else AppleTextTertiary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // 7. Server Cards or Minimal Empty State
        if (filteredConfigs.isEmpty()) {
            item(key = "empty_state") {
                EmptyConfigsState(
                    hasAnyConfigs = configs.isNotEmpty(),
                    isExtracting = isExtracting,
                    onSmartSync = { viewModel.extractAllSourcesSmart() },
                    onClearFilters = {
                        viewModel.setSearchQuery("")
                        viewModel.setProtocol(null)
                        if (filterAliveOnly) viewModel.toggleFilterAliveOnly()
                        if (filterGeminiOnly) viewModel.toggleFilterGeminiOnly()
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
                    onToggleConnect = onToggleVpnConfig
                )
            }
        }
    }
}

private data class TelemetrySummary(
    val total: Int,
    val alive: Int,
    val bestPingMs: Long,
    val geminiReady: Int,
    val healthRatio: Float
)

@Composable
private fun ConfigsHeroTelemetryDeck(
    summary: TelemetrySummary,
    isExtracting: Boolean,
    onSmartSync: () -> Unit,
    onOpenExtractor: () -> Unit
) {
    val paletteColors = HivaTheme.colors
    val haptics = rememberLuxuryHaptics()
    val animatedRatio by animateFloatAsState(
        targetValue = summary.healthRatio.coerceIn(0f, 1f),
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "healthArcRatio"
    )
    val ringColor = when {
        summary.alive == 0 -> AppleTextTertiary
        summary.healthRatio >= 0.4f -> AppleGreen
        else -> paletteColors.accent
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .gyroMetallicSheen(
                sheenColor = paletteColors.sheenColor,
                cornerRadius = 22.dp,
                intensity = 0.16f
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Restrained Apple Watch–style Ring
                Box(
                    modifier = Modifier.size(68.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(64.dp)) {
                        val stroke = 5.5.dp.toPx()
                        val inset = stroke / 2f
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = Color.White.copy(alpha = 0.08f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        val sweep = if (summary.total == 0) 0f
                        else (animatedRatio * 360f).coerceAtLeast(if (summary.alive > 0) 14f else 0f)
                        if (sweep > 0f) {
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ScrambleNumberText(
                            text = "${(animatedRatio * 100).toInt()}%",
                            color = AppleTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "سلامت",
                            color = AppleTextSecondary,
                            fontSize = 9.5.sp
                        )
                    }
                }

                // Clean KPI Trio with Cryptographic Number Lock-in
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroMetricTile(
                        label = "بهترین پینگ",
                        value = if (summary.bestPingMs > 0) "${summary.bestPingMs}ms" else "--",
                        accent = if (summary.bestPingMs in 1..250) AppleGreen else AppleTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricTile(
                        label = "سرور سالم",
                        value = "${summary.alive}/${summary.total}",
                        accent = AppleTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricTile(
                        label = "Gemini",
                        value = "${summary.geminiReady}",
                        accent = if (summary.geminiReady > 0) GeminiPurple else AppleTextSecondary,
                        modifier = Modifier.weight(0.82f)
                    )
                }
            }

            // Calm iOS CTA Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LuxuryButton(
                    text = if (isExtracting) "در حال همگام‌سازی..." else "دریافت هوشمند از ۸ منبع",
                    onClick = onSmartSync,
                    icon = Icons.Rounded.CloudSync,
                    isLoading = isExtracting,
                    enabled = !isExtracting,
                    containerColor = paletteColors.accent,
                    contentColor = paletteColors.onAccent,
                    height = 46.dp,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_smart_sync_button")
                )

                val repoInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptics.tap()
                        onOpenExtractor()
                    },
                    shape = CircleShape,
                    color = paletteColors.surfaceElevated,
                    interactionSource = repoInteraction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidSpringScale(repoInteraction, pressedScale = 0.94f)
                        .height(46.dp)
                        .border(0.5.dp, paletteColors.separator, CircleShape)
                        .testTag("hero_open_extractor_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = "مخازن",
                            tint = AppleTextPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "مخازن",
                            color = AppleTextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(paletteColors.surfaceElevated)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScrambleNumberText(
            text = value,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = AppleTextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FilterTogglePill(
    label: String,
    isActive: Boolean,
    activeColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.16f) else paletteColors.surfaceElevated,
        label = "toggleBg"
    )
    val border by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.45f) else Color.Transparent,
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
            .border(0.5.dp, border, CircleShape)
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
            fontSize = 12.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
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
    val paletteColors = HivaTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = !isLoading,
        shape = CircleShape,
        color = paletteColors.surfaceElevated,
        interactionSource = interactionSource,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.94f, enabled = !isLoading)
            .height(40.dp)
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
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = AppleTextPrimary,
                fontSize = 11.5.sp,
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
    onSmartSync: () -> Unit,
    onClearFilters: () -> Unit
) {
    val paletteColors = HivaTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(0.5.dp, paletteColors.separator, RoundedCornerShape(22.dp)),
        color = paletteColors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(paletteColors.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasAnyConfigs) Icons.Rounded.Tune else Icons.Rounded.CloudSync,
                    contentDescription = null,
                    tint = paletteColors.accent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (hasAnyConfigs) "سروری با فیلتر فعلی پیدا نشد" else "هنوز کانفیگی در لیست ندارید",
                color = AppleTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasAnyConfigs) "فیلترها را پاک کنید تا همه سرورها نمایش داده شوند" else "با یک لمس از ۸ منبع بروز گیتهاب با آینه‌های ضدتحریم کانفیگ تازه بگیرید",
                color = AppleTextSecondary,
                fontSize = 12.5.sp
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
