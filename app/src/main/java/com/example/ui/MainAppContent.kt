package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.GeminiStatus
import com.example.model.ProxyConfig
import com.example.ui.components.AmbientBackdrop2027
import com.example.ui.components.AppTopBar
import com.example.ui.components.ConfigDetailSheetOverlay
import com.example.ui.components.CyberPowerToolsSheetOverlay
import com.example.ui.components.NetworkAuraState
import com.example.ui.components.PingHistoryTracker
import com.example.ui.components.VpnSettingsSheetOverlay
import com.example.ui.components.agslLiquidGlass
import com.example.ui.components.liquidSpringScale
import com.example.ui.components.rememberLuxuryHaptics
import com.example.ui.screens.CommunityProfileScreen
import com.example.ui.screens.ConfigsScreen
import com.example.ui.screens.ExtractorScreen
import com.example.ui.screens.NetworkDiagnosticScreen
import com.example.ui.screens.VpnHomeScreen
import com.example.ui.theme.AppleTextPrimary
import com.example.ui.theme.AppleTextSecondary
import com.example.ui.theme.HivaTheme
import com.example.vpn.ConnectionPreset
import com.example.vpn.DnsMode
import com.example.vpn.HivaVpnService
import com.example.vpn.RoutingMode
import com.example.vpn.SubscriptionSyncJobService
import com.example.vpn.TunStackMode
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnSettings
import com.example.vpn.VpnSettingsStore
import com.example.vpn.VpnStateHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppTab(val title: String) {
    HOME("اتصال"),
    CONFIGS("سرورها"),
    EXTRACTOR("استخراج"),
    DIAGNOSTICS("تست"),
    COMMUNITY("پروفایل")
}

private sealed interface PendingVpnRequest {
    data class Single(val config: ProxyConfig) : PendingVpnRequest
    data class Auto(val candidates: List<ProxyConfig>) : PendingVpnRequest
}

@Composable
fun MainAppContent(
    viewModel: ConfigHubViewModel = viewModel()
) {
    val context = LocalContext.current
    val haptics = rememberLuxuryHaptics()
    val paletteColors = HivaTheme.colors
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var selectedDetailConfigId by remember { mutableStateOf<String?>(null) }
    var showVpnSettings by remember { mutableStateOf(false) }
    var showPowerTools by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onAppBackground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(context) {
        viewModel.attachContext(context)
        VpnSettingsStore.load(context)
    }

    val configs by viewModel.configs.collectAsState()
    val isTestingPing by viewModel.isTestingPing.collectAsState()
    val isExtracting by viewModel.isExtracting.collectAsState()
    val testingProgress by viewModel.testingProgress.collectAsState()
    val testedCount by viewModel.testedCount.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val myIpInfo by viewModel.myIpInfo.collectAsState()
    val vpnTelemetry by VpnStateHolder.telemetry.collectAsState()
    val vpnSettings by VpnSettingsStore.settings.collectAsState()
    val uiScope = rememberCoroutineScope()

    var selectedVpnConfigId by remember { mutableStateOf<String?>(null) }
    var pendingRequest by remember { mutableStateOf<PendingVpnRequest?>(null) }

    fun buildAutoCandidates(): List<ProxyConfig> {
        val aliveSorted = configs
            .filter { it.isAlive && it.pingMs > 0 }
            .sortedBy { it.pingMs }
        return if (aliveSorted.isNotEmpty()) aliveSorted else configs
    }

    fun launchPendingNow(req: PendingVpnRequest) {
        val currentSettings = VpnSettingsStore.settings.value
        val relayConfig = if (currentSettings.multiHopEnabled && currentSettings.chainRelayConfigId.isNotBlank()) {
            configs.firstOrNull { it.id == currentSettings.chainRelayConfigId }
        } else null
        val err = when (req) {
            is PendingVpnRequest.Single -> {
                selectedVpnConfigId = req.config.id
                HivaVpnService.start(context, req.config, currentSettings, chainRelayConfig = relayConfig)
            }
            is PendingVpnRequest.Auto -> {
                HivaVpnService.startAuto(context, req.candidates, currentSettings, chainRelayConfig = relayConfig)
            }
        }
        if (err != null) {
            uiScope.launch { snackbarHostState.showSnackbar(err) }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val pending = pendingRequest
        pendingRequest = null
        if (pending != null) {
            launchPendingNow(pending)
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingRequest
        if (result.resultCode == Activity.RESULT_OK && pending != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                pendingRequest = null
                launchPendingNow(pending)
            }
        } else {
            pendingRequest = null
            if (result.resultCode != Activity.RESULT_OK) {
                uiScope.launch {
                    snackbarHostState.showSnackbar("اجازه ساخت VPN توسط سیستم لغو شد.")
                }
            }
        }
    }

    fun dispatchVpnRequest(req: PendingVpnRequest) {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            pendingRequest = req
            vpnPermissionLauncher.launch(prepareIntent)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingRequest = req
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchPendingNow(req)
        }
    }

    fun requestVpnConnect(config: ProxyConfig) {
        selectedVpnConfigId = config.id
        VpnSettingsStore.update(context) { it.copy(autoBestMode = false) }
        dispatchVpnRequest(PendingVpnRequest.Single(config))
    }

    fun requestSmartConnect() {
        val candidates = buildAutoCandidates()
        if (candidates.isEmpty()) {
            uiScope.launch {
                snackbarHostState.showSnackbar("در حال دریافت کانفیگ‌های تازه از ۱۱ منبع...")
            }
            viewModel.extractAllSourcesSmart()
            return
        }
        dispatchVpnRequest(PendingVpnRequest.Auto(candidates))
    }

    fun toggleVpnForConfig(config: ProxyConfig) {
        val isSameActive = vpnTelemetry.activeConfigId == config.id &&
            !vpnTelemetry.isAutoMode &&
            (vpnTelemetry.state == VpnConnectionState.CONNECTED || vpnTelemetry.state == VpnConnectionState.CONNECTING)
        if (isSameActive) {
            HivaVpnService.stop(context)
        } else {
            requestVpnConnect(config)
            currentTab = AppTab.HOME
        }
    }

    val selectedVpnConfig: ProxyConfig? = remember(configs, selectedVpnConfigId, vpnTelemetry.activeConfigId) {
        val preferredId = selectedVpnConfigId ?: vpnTelemetry.activeConfigId
        preferredId?.let { id -> configs.firstOrNull { it.id == id } }
            ?: configs.filter { it.isAlive && it.pingMs > 0 }.minByOrNull { it.pingMs }
            ?: configs.firstOrNull()
    }

    fun handlePrimaryPowerClick() {
        if (vpnTelemetry.state == VpnConnectionState.CONNECTED ||
            vpnTelemetry.state == VpnConnectionState.CONNECTING
        ) {
            HivaVpnService.stop(context)
            return
        }
        if (configs.isEmpty()) {
            requestSmartConnect()
            return
        }
        if (vpnSettings.autoBestMode) {
            requestSmartConnect()
        } else {
            val target = selectedVpnConfig
            if (target != null) {
                requestVpnConnect(target)
            } else {
                requestSmartConnect()
            }
        }
    }

    // Auto-refresh real exit IP shortly after tunnel connects
    LaunchedEffect(vpnTelemetry.state) {
        if (vpnTelemetry.state == VpnConnectionState.CONNECTED) {
            delay(1400L)
            viewModel.fetchMyIp()
            delay(3100L)
            viewModel.fetchMyIp()
        }
    }

    // Pure UI-side ping history observer for inline sparklines
    LaunchedEffect(configs) {
        PingHistoryTracker.observe(configs)
    }

    // Keep ViewModel pinned IDs in sync with persistent VpnSettingsStore
    LaunchedEffect(vpnSettings.pinnedConfigIds) {
        viewModel.syncPinnedIds(vpnSettings.pinnedConfigIds)
    }

    // Keep native JobScheduler periodic auto-sync in sync with user setting
    LaunchedEffect(vpnSettings.autoSyncHours) {
        SubscriptionSyncJobService.schedule(context, vpnSettings.autoSyncHours)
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
                // Real GPU AGSL Liquid Glass 5-Tab Floating Pill Dock
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                .padding(horizontal = 5.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IosDockTabItem(
                                tab = AppTab.HOME,
                                icon = Icons.Rounded.Shield,
                                isSelected = currentTab == AppTab.HOME,
                                badgeCount = null,
                                testTag = "tab_home",
                                onClick = {
                                    if (currentTab != AppTab.HOME) haptics.tick()
                                    currentTab = AppTab.HOME
                                },
                                modifier = Modifier.weight(1f)
                            )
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
                        AppTab.HOME -> VpnHomeScreen(
                            telemetry = vpnTelemetry,
                            settings = vpnSettings,
                            myIpInfo = myIpInfo,
                            selectedConfig = selectedVpnConfig,
                            aliveCount = aliveCount,
                            totalCount = configs.size,
                            isExtracting = isExtracting,
                            onPowerClick = { handlePrimaryPowerClick() },
                            onSelectAutoMode = { auto ->
                                VpnSettingsStore.update(context) { it.copy(autoBestMode = auto) }
                            },
                            onOpenServers = {
                                haptics.tap()
                                currentTab = AppTab.CONFIGS
                            },
                            onOpenSettings = {
                                showVpnSettings = true
                            },
                            onOpenPowerTools = {
                                showPowerTools = true
                            },
                            onRefreshIp = {
                                viewModel.fetchMyIp()
                            },
                            onTestTunnelPing = {
                                HivaVpnService.requestUrlTest(context)
                            },
                            onCycleStack = {
                                val next = when (vpnSettings.stackMode) {
                                    TunStackMode.MIXED -> TunStackMode.SYSTEM
                                    TunStackMode.SYSTEM -> TunStackMode.GVISOR
                                    TunStackMode.GVISOR -> TunStackMode.MIXED
                                }
                                VpnSettingsStore.update(context) { it.copy(stackMode = next) }
                            },
                            onToggleDns = {
                                val next = if (vpnSettings.dnsMode == DnsMode.FAKE_IP) DnsMode.DOH else DnsMode.FAKE_IP
                                VpnSettingsStore.update(context) { it.copy(dnsMode = next) }
                            },
                            onToggleRouting = {
                                val next = if (vpnSettings.routingMode == RoutingMode.SMART_BYPASS) RoutingMode.GLOBAL else RoutingMode.SMART_BYPASS
                                VpnSettingsStore.update(context) { it.copy(routingMode = next) }
                            },
                            onToggleFragment = {
                                VpnSettingsStore.update(context) { it.copy(enableTlsFragment = !it.enableTlsFragment) }
                            },
                            onSelectPreset = { preset: ConnectionPreset ->
                                VpnSettingsStore.update(context) { it.applyPreset(preset) }
                                uiScope.launch {
                                    snackbarHostState.showSnackbar("حالت «${preset.label}» فعال شد")
                                }
                            },
                            onAutoSwitchNext = {
                                val currentId = vpnTelemetry.activeConfigId
                                val candidates = configs.filter { it.id != currentId }
                                val nextNode = candidates
                                    .filter { it.isAlive && it.pingMs > 0 }
                                    .minByOrNull { it.pingMs }
                                    ?: candidates.firstOrNull()
                                if (nextNode != null) {
                                    selectedVpnConfigId = nextNode.id
                                    VpnSettingsStore.update(context) { it.copy(autoBestMode = false) }
                                    requestVpnConnect(nextNode)
                                    uiScope.launch {
                                        snackbarHostState.showSnackbar("در حال تعویض به: ${nextNode.displayTitle}")
                                    }
                                } else {
                                    requestSmartConnect()
                                }
                            }
                        )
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
                            pinnedIds = vpnSettings.pinnedConfigIds,
                            onTogglePin = { id ->
                                VpnSettingsStore.update(context) { cur ->
                                    val next = cur.pinnedConfigIds.toMutableSet()
                                    if (!next.add(id)) next.remove(id)
                                    cur.copy(pinnedConfigIds = next)
                                }
                            },
                            onOpenPowerTools = { showPowerTools = true },
                            onToggleVpnConfig = { cfg -> toggleVpnForConfig(cfg) }
                        )
                        AppTab.EXTRACTOR -> ExtractorScreen(viewModel = viewModel)
                        AppTab.DIAGNOSTICS -> NetworkDiagnosticScreen(
                            viewModel = viewModel,
                            telemetry = vpnTelemetry
                        )
                        AppTab.COMMUNITY -> CommunityProfileScreen(
                            telemetry = vpnTelemetry,
                            settings = vpnSettings,
                            myIpInfo = myIpInfo,
                            aliveCount = aliveCount,
                            totalCount = configs.size,
                            onRefreshIp = { viewModel.fetchMyIp() }
                        )
                    }
                }
            }
        }

        // Morphing Liquid Glass Detail Sheet Overlay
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
            onToggleConnect = { cfg ->
                selectedDetailConfigId = null
                toggleVpnForConfig(cfg)
            }
        )

        // Flagship Turbo Engine Settings Sheet Overlay
        VpnSettingsSheetOverlay(
            visible = showVpnSettings,
            settings = vpnSettings,
            isVpnConnected = vpnTelemetry.state == VpnConnectionState.CONNECTED || vpnTelemetry.state == VpnConnectionState.CONNECTING,
            configs = configs,
            onUpdate = { transform -> VpnSettingsStore.update(context, transform) },
            onResetTurbo = {
                VpnSettingsStore.update(context) { VpnSettings(autoBestMode = it.autoBestMode) }
            },
            onApplyAndReconnect = {
                showVpnSettings = false
                if (vpnSettings.autoBestMode) {
                    requestSmartConnect()
                } else {
                    val target = selectedVpnConfig
                    if (target != null) requestVpnConnect(target) else requestSmartConnect()
                }
            },
            onDismiss = { showVpnSettings = false }
        )

        // v4.0 Cyber-Ops Power Tools Overlay (CF Clean IP, Leak Guard, LAN Share QR, Logs, Backup/Auto-Sync)
        CyberPowerToolsSheetOverlay(
            visible = showPowerTools,
            settings = vpnSettings,
            configs = configs,
            isVpnConnected = vpnTelemetry.state == VpnConnectionState.CONNECTED,
            onUpdateSettings = { transform -> VpnSettingsStore.update(context, transform) },
            onApplyCleanIp = { cleanIp -> viewModel.applyCleanIpToCdnNodes(cleanIp) },
            onRestoreBackup = { payload ->
                payload.settings?.let { restored ->
                    VpnSettingsStore.update(context) { restored }
                }
                if (payload.configs.isNotEmpty()) {
                    viewModel.importRestoredConfigs(payload.configs)
                }
            },
            onDismiss = { showPowerTools = false }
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
            .padding(vertical = 8.dp, horizontal = 2.dp)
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
                    modifier = Modifier.size(20.dp)
                )
                if (badgeCount != null && badgeCount > 0 && isSelected) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "$badgeCount",
                        color = contentColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tab.title,
                color = contentColor,
                fontSize = 9.5.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
