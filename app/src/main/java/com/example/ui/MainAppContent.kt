package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.core.content.ContextCompat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.GeminiStatus
import com.example.model.ProxyConfig
import com.example.ui.components.AmbientBackdrop2027
import com.example.ui.components.AppTopBar
import com.example.ui.components.ConfigDetailSheetOverlay
import com.example.ui.components.NetworkAuraState
import com.example.ui.components.PingHistoryTracker
import com.example.ui.components.agslLiquidGlass
import com.example.ui.components.liquidSpringScale
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.screens.CommunityProfileScreen
import com.example.ui.screens.ConfigsScreen
import com.example.ui.screens.ExtractorScreen
import com.example.ui.screens.NetworkDiagnosticScreen
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.HivaTheme
import com.example.vpn.HivaVpnService
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStateHolder
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

enum class AppTab(val title: String) {
    CONFIGS("کانفیگ‌ها"),
    EXTRACTOR("استخراج"),
    DIAGNOSTICS("تست شبکه"),
    COMMUNITY("پروفایل")
}

@Composable
fun MainAppContent(
    viewModel: ConfigHubViewModel = viewModel()
) {
    val context = LocalContext.current
    val haptics = rememberLuxuryHaptics()
    val paletteColors = HivaTheme.colors
    var currentTab by remember { mutableStateOf(AppTab.CONFIGS) }
    var selectedDetailConfigId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(context) {
        viewModel.attachContext(context)
    }

    val configs by viewModel.configs.collectAsState()
    val isTestingPing by viewModel.isTestingPing.collectAsState()
    val isExtracting by viewModel.isExtracting.collectAsState()
    val testingProgress by viewModel.testingProgress.collectAsState()
    val testedCount by viewModel.testedCount.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val myIpInfo by viewModel.myIpInfo.collectAsState()
    val vpnTelemetry by VpnStateHolder.telemetry.collectAsState()
    val uiScope = rememberCoroutineScope()

    var selectedVpnConfigId by remember { mutableStateOf<String?>(null) }
    var pendingVpnConfig by remember { mutableStateOf<ProxyConfig?>(null) }

    fun launchVpnServiceNow(config: ProxyConfig) {
        val err = HivaVpnService.start(context, config)
        if (err != null) {
            uiScope.launch { snackbarHostState.showSnackbar(err) }
        } else {
            selectedVpnConfigId = config.id
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val pending = pendingVpnConfig
        pendingVpnConfig = null
        if (pending != null) {
            launchVpnServiceNow(pending)
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingVpnConfig
        if (result.resultCode == Activity.RESULT_OK && pending != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                pendingVpnConfig = null
                launchVpnServiceNow(pending)
            }
        } else {
            pendingVpnConfig = null
            if (result.resultCode != Activity.RESULT_OK) {
                uiScope.launch {
                    snackbarHostState.showSnackbar("اجازه ساخت VPN توسط سیستم لغو شد.")
                }
            }
        }
    }

    fun requestVpnConnect(config: ProxyConfig) {
        selectedVpnConfigId = config.id
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            pendingVpnConfig = config
            vpnPermissionLauncher.launch(prepareIntent)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingVpnConfig = config
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchVpnServiceNow(config)
        }
    }

    fun toggleVpnForConfig(config: ProxyConfig) {
        val isSameActive = vpnTelemetry.activeConfigId == config.id &&
            (vpnTelemetry.state == VpnConnectionState.CONNECTED || vpnTelemetry.state == VpnConnectionState.CONNECTING)
        if (isSameActive) {
            HivaVpnService.stop(context)
        } else {
            requestVpnConnect(config)
        }
    }

    val selectedVpnConfig: ProxyConfig? = remember(configs, selectedVpnConfigId, vpnTelemetry.activeConfigId) {
        val preferredId = vpnTelemetry.activeConfigId ?: selectedVpnConfigId
        preferredId?.let { id -> configs.firstOrNull { it.id == id } }
            ?: configs.filter { it.isAlive && it.pingMs > 0 }.minByOrNull { it.pingMs }
            ?: configs.firstOrNull()
    }

    // Pure UI-side ping history observer for inline sparklines (never mutates repository!)
    LaunchedEffect(configs) {
        PingHistoryTracker.observe(configs)
    }

    val aliveCount = configs.count { it.isAlive }
    val geminiCount = configs.count { it.geminiStatus == GeminiStatus.SUPPORTED }
    val selectedDetailConfig: ProxyConfig? = remember(configs, selectedDetailConfigId) {
        selectedDetailConfigId?.let { id -> configs.firstOrNull { it.id == id } }
    }
    val auraState = when {
        vpnTelemetry.state == VpnConnectionState.CONNECTED -> NetworkAuraState.HEALTHY
        vpnTelemetry.state == VpnConnectionState.CONNECTING || isTestingPing || isExtracting -> NetworkAuraState.SCANNING
        aliveCount > 0 -> NetworkAuraState.HEALTHY
        else -> NetworkAuraState.IDLE
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(paletteColors.background),
            containerColor = paletteColors.background,
            topBar = {
                if (currentTab == AppTab.CONFIGS) {
                    AppTopBar(
                        totalCount = configs.size,
                        aliveCount = aliveCount,
                        isTesting = isTestingPing,
                        progress = testingProgress,
                        testedCount = testedCount,
                        myIpInfo = myIpInfo,
                        onRefreshIp = {
                            haptics.tick()
                            viewModel.fetchMyIp()
                        },
                        onTestTcpAll = {
                            haptics.tap()
                            viewModel.testAllTcpPings()
                        },
                        onTestRealDelayAlive = {
                            haptics.tap()
                            viewModel.testRealDelayOnAliveConfigs()
                        },
                        onTestGeminiAll = {
                            haptics.tap()
                            viewModel.testGeminiAiAll()
                        },
                        onCancelTesting = {
                            haptics.tick()
                            viewModel.cancelPingTest()
                        },
                        onRemoveDead = {
                            haptics.reject()
                            viewModel.removeDeadConfigs()
                        },
                        onCopyAllAlive = {
                            haptics.confirm()
                            viewModel.copyAllAlive(context)
                        },
                        geminiReadyCount = geminiCount
                    )
                }
            },
            bottomBar = {
                // Real GPU AGSL Liquid Glass Floating Pill Dock
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = paletteColors.dockGlass,
                        shadowElevation = 20.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .agslLiquidGlass(
                                tintColor = paletteColors.accent,
                                cornerRadius = 36.dp,
                                borderWidth = 0.8.dp,
                                interactiveTouch = true
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IosDockTabItem(
                                tab = AppTab.CONFIGS,
                                icon = Icons.Rounded.Bolt,
                                isSelected = currentTab == AppTab.CONFIGS,
                                badgeCount = if (aliveCount > 0) aliveCount else null,
                                testTag = "tab_configs",
                                onClick = {
                                    if (currentTab != AppTab.CONFIGS) haptics.tick()
                                    currentTab = AppTab.CONFIGS
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IosDockTabItem(
                                tab = AppTab.EXTRACTOR,
                                icon = Icons.Rounded.CloudDownload,
                                isSelected = currentTab == AppTab.EXTRACTOR,
                                badgeCount = null,
                                testTag = "tab_extractor",
                                onClick = {
                                    if (currentTab != AppTab.EXTRACTOR) haptics.tick()
                                    currentTab = AppTab.EXTRACTOR
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IosDockTabItem(
                                tab = AppTab.DIAGNOSTICS,
                                icon = Icons.Rounded.Speed,
                                isSelected = currentTab == AppTab.DIAGNOSTICS,
                                badgeCount = null,
                                testTag = "tab_diagnostics",
                                onClick = {
                                    if (currentTab != AppTab.DIAGNOSTICS) haptics.tick()
                                    currentTab = AppTab.DIAGNOSTICS
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IosDockTabItem(
                                tab = AppTab.COMMUNITY,
                                icon = Icons.Rounded.Person,
                                isSelected = currentTab == AppTab.COMMUNITY,
                                badgeCount = null,
                                testTag = "tab_community",
                                onClick = {
                                    if (currentTab != AppTab.COMMUNITY) haptics.tick()
                                    currentTab = AppTab.COMMUNITY
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = paletteColors.surfaceElevated,
                        contentColor = AppleTextPrimary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(paletteColors.background)
            ) {
                AmbientBackdrop2027(auraState = auraState)

                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enter = fadeIn(tween(220)) +
                            slideInHorizontally(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) {
                                if (forward) it / 16 else -it / 16
                            } +
                            scaleIn(initialScale = 0.985f, animationSpec = tween(220))
                        val exit = fadeOut(tween(150)) +
                            slideOutHorizontally(tween(170)) {
                                if (forward) -it / 20 else it / 20
                            }
                        enter.togetherWith(exit)
                    },
                    label = "iosTabTransition"
                ) { tab ->
                    when (tab) {
                        AppTab.CONFIGS -> ConfigsScreen(
                            viewModel = viewModel,
                            onNavigateToExtractor = {
                                haptics.tick()
                                currentTab = AppTab.EXTRACTOR
                            },
                            onOpenDetail = { cfg ->
                                haptics.tap()
                                selectedDetailConfigId = cfg.id
                            },
                            vpnTelemetry = vpnTelemetry,
                            selectedVpnConfig = selectedVpnConfig,
                            onVpnPowerClick = {
                                if (vpnTelemetry.state == VpnConnectionState.CONNECTED ||
                                    vpnTelemetry.state == VpnConnectionState.CONNECTING
                                ) {
                                    HivaVpnService.stop(context)
                                } else {
                                    val target = selectedVpnConfig
                                    if (target != null) {
                                        requestVpnConnect(target)
                                    } else {
                                        uiScope.launch {
                                            snackbarHostState.showSnackbar("ابتدا از بخش استخراج کانفیگ اضافه کنید.")
                                        }
                                    }
                                }
                            },
                            onToggleVpnConfig = { cfg -> toggleVpnForConfig(cfg) }
                        )
                        AppTab.EXTRACTOR -> ExtractorScreen(viewModel = viewModel)
                        AppTab.DIAGNOSTICS -> NetworkDiagnosticScreen(viewModel = viewModel)
                        AppTab.COMMUNITY -> CommunityProfileScreen()
                    }
                }
            }
        }

        // Morphing Liquid Glass Detail Sheet Overlay (above Scaffold & dock!)
        ConfigDetailSheetOverlay(
            config = selectedDetailConfig,
            isTesting = isTestingPing,
            onDismiss = { selectedDetailConfigId = null },
            onTestSingle = { viewModel.testSingleConfig(it, realDelay = true) },
            onTestGemini = { viewModel.testSingleConfigGemini(it) },
            onDelete = { viewModel.removeConfig(it) },
            isVpnConnected = selectedDetailConfig != null &&
                vpnTelemetry.state == VpnConnectionState.CONNECTED &&
                vpnTelemetry.activeConfigId == selectedDetailConfig.id,
            isVpnConnecting = selectedDetailConfig != null &&
                vpnTelemetry.state == VpnConnectionState.CONNECTING &&
                vpnTelemetry.activeConfigId == selectedDetailConfig.id,
            onToggleConnect = { cfg -> toggleVpnForConfig(cfg) }
        )
    }
}

@Composable
private fun IosDockTabItem(
    tab: AppTab,
    icon: ImageVector,
    isSelected: Boolean,
    badgeCount: Int?,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val paletteColors = HivaTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) paletteColors.accent else AppleTextSecondary,
        label = "iosDockColor"
    )
    val capsuleBg by animateColorAsState(
        targetValue = if (isSelected) Color.White.copy(alpha = 0.13f) else Color.Transparent,
        label = "iosDockCapsule"
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "iosDockScale"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidSpringScale(interactionSource, pressedScale = 0.92f)
            .scale(scale)
            .clip(CircleShape)
            .background(capsuleBg)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = paletteColors.accent.copy(alpha = 0.22f)),
                onClick = onClick
            )
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.title,
                    tint = contentColor,
                    modifier = Modifier.size(21.dp)
                )
                if (badgeCount != null && badgeCount > 0 && isSelected) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "$badgeCount",
                        color = contentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tab.title,
                color = contentColor,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
