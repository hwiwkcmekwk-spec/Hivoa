package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.ConfigSource
import com.example.data.SourceFetchResult
import com.example.data.SourceFetchState
import com.example.model.IpLocationInfo
import com.example.model.PingStatus
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import com.example.ui.components.ClusterHealthHeroCard
import com.example.ui.components.ClusterProtocolSegment
import com.example.ui.components.ConfigCard
import com.example.ui.components.CyberBentoStatTile
import com.example.ui.components.HolographicBadgeCard
import com.example.ui.components.InteractiveWireframeGlobe
import com.example.ui.components.LiveOpsTerminalCard
import com.example.ui.components.LivePayloadScannerBar
import com.example.ui.components.LiveTrafficWaveChart
import com.example.ui.components.MatrixGlyphRainBackdrop
import com.example.ui.components.NeuralHarvesterTopologyCard
import com.example.ui.components.SocThreatSonarRadar
import com.example.ui.components.TunnelPipelineStrip
import com.example.ui.components.VpnOrbHero
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.HivaPalette
import com.example.ui.theme.HivaTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.vpn.CoreVersionInfo
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnSettings
import com.example.vpn.VpnTelemetry
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class HivaScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleNodes = listOf(
        ProxyConfig(
            id = "sample-de",
            name = "DE-Node",
            protocol = ProtocolType.VLESS,
            server = "198.51.100.10",
            port = 443,
            rawUri = "vless://11111111-1111-1111-1111-111111111111@198.51.100.10:443?security=reality#DE",
            countryCode = "DE",
            countryName = "آلمان",
            flagEmoji = "🇩🇪",
            pingMs = 142L,
            isAlive = true,
            pingStatus = PingStatus.ALIVE,
            lastTestedMs = 1_700_000_000_000L
        ),
        ProxyConfig(
            id = "sample-nl",
            name = "NL-Edge",
            protocol = ProtocolType.TROJAN,
            server = "198.51.100.22",
            port = 443,
            rawUri = "trojan://pass@198.51.100.22:443?sni=example.com#NL",
            countryCode = "NL",
            countryName = "هلند",
            flagEmoji = "🇳🇱",
            pingMs = 188L,
            isAlive = true,
            pingStatus = PingStatus.ALIVE,
            lastTestedMs = 1_700_000_000_000L
        ),
        ProxyConfig(
            id = "sample-fr",
            name = "FR-Backup",
            protocol = ProtocolType.SHADOWSOCKS,
            server = "198.51.100.35",
            port = 8443,
            rawUri = "ss://YWVzLTEyOC1nY206dGVzdA==@198.51.100.35:8443#FR",
            countryCode = "FR",
            countryName = "فرانسه",
            flagEmoji = "🇫🇷",
            pingMs = -1L,
            isAlive = false,
            pingStatus = PingStatus.DEAD,
            lastTestedMs = 1_700_000_000_000L
        )
    )

    private val sampleSources = listOf(
        ConfigSource("src-1", "Source A", "Mirror 1", "https://example.com/a"),
        ConfigSource("src-2", "Source B", "Mirror 2", "https://example.com/b"),
        ConfigSource("src-3", "Source C", "Mirror 3", "https://example.com/c")
    )

    private val sampleSourceResults = mapOf(
        "src-1" to SourceFetchResult("src-1", "Source A", SourceFetchState.SUCCESS, count = 12),
        "src-2" to SourceFetchResult("src-2", "Source B", SourceFetchState.SUCCESS, count = 8),
        "src-3" to SourceFetchResult("src-3", "Source C", SourceFetchState.IDLE)
    )

    private val sampleOrigin = IpLocationInfo(
        ip = "203.0.113.10",
        countryCode = "TR",
        countryName = "ترکیه",
        city = "Istanbul",
        isp = "Sample ISP",
        flagEmoji = "🇹🇷"
    )

    private fun captureScreen(
        screenName: String,
        palette: HivaPalette,
        content: @androidx.compose.runtime.Composable () -> Unit
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme(palette = palette) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(HivaTheme.colors.background)
                    ) {
                        MatrixGlyphRainBackdrop(
                            accentColor = HivaTheme.colors.accent,
                            secondaryColor = HivaTheme.colors.secondaryAccent,
                            modifier = Modifier.matchParentSize()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            content()
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/${screenName}_${palette.id}.png"
        )
    }

    // ---- HOME (3 palettes) ----
    @Test fun home_sapphire() = captureHome(HivaPalette.SAPPHIRE)
    @Test fun home_terminal_emerald() = captureHome(HivaPalette.TERMINAL_EMERALD)
    @Test fun home_titanium_mono() = captureHome(HivaPalette.TITANIUM_MONO)

    private fun captureHome(palette: HivaPalette) {
        val telemetry = VpnTelemetry(state = VpnConnectionState.DISCONNECTED)
        val settings = VpnSettings()
        captureScreen("home", palette) {
            VpnOrbHero(
                telemetry = telemetry,
                engineBadge = settings.engineSummary,
                hasServerReady = true,
                onPowerClick = {}
            )
            TunnelPipelineStrip(
                telemetry = telemetry,
                settings = settings,
                myIpInfo = sampleOrigin
            )
            LiveTrafficWaveChart(
                telemetry = telemetry,
                onTestTunnelPing = {}
            )
        }
    }

    // ---- CONFIGS (3 palettes) ----
    @Test fun configs_sapphire() = captureConfigs(HivaPalette.SAPPHIRE)
    @Test fun configs_terminal_emerald() = captureConfigs(HivaPalette.TERMINAL_EMERALD)
    @Test fun configs_titanium_mono() = captureConfigs(HivaPalette.TITANIUM_MONO)

    private fun captureConfigs(palette: HivaPalette) {
        captureScreen("configs", palette) {
            ClusterHealthHeroCard(
                total = sampleNodes.size,
                alive = sampleNodes.count { it.isAlive },
                bestPingMs = 142L,
                geminiReady = 0,
                healthRatio = 2f / 3f,
                protocolSegments = listOf(
                    ClusterProtocolSegment("VLESS", 1, HivaTheme.colors.accent),
                    ClusterProtocolSegment("TROJAN", 1, AppleGreen),
                    ClusterProtocolSegment("SS", 1, AppleTeal)
                ),
                isExtracting = false,
                isTesting = false,
                sourceCount = 11,
                onSmartSync = {},
                onOpenExtractor = {}
            )
            sampleNodes.take(2).forEach { node ->
                ConfigCard(
                    config = node,
                    onDelete = {},
                    onTestSingle = {}
                )
            }
        }
    }

    // ---- EXTRACTOR (3 palettes) ----
    @Test fun extractor_sapphire() = captureExtractor(HivaPalette.SAPPHIRE)
    @Test fun extractor_terminal_emerald() = captureExtractor(HivaPalette.TERMINAL_EMERALD)
    @Test fun extractor_titanium_mono() = captureExtractor(HivaPalette.TITANIUM_MONO)

    private fun captureExtractor(palette: HivaPalette) {
        captureScreen("extractor", palette) {
            NeuralHarvesterTopologyCard(
                sources = sampleSources,
                sourceResults = sampleSourceResults,
                isExtracting = false,
                onSmartSync = {}
            )
            LivePayloadScannerBar(
                rawText = sampleNodes.joinToString("\n") { it.rawUri }
            )
        }
    }

    // ---- DIAGNOSTICS (3 palettes) ----
    @Test fun diagnostics_sapphire() = captureDiagnostics(HivaPalette.SAPPHIRE)
    @Test fun diagnostics_terminal_emerald() = captureDiagnostics(HivaPalette.TERMINAL_EMERALD)
    @Test fun diagnostics_titanium_mono() = captureDiagnostics(HivaPalette.TITANIUM_MONO)

    private fun captureDiagnostics(palette: HivaPalette) {
        captureScreen("diagnostics", palette) {
            SocThreatSonarRadar(
                configs = sampleNodes,
                isScanning = false,
                originCountryCode = sampleOrigin.countryCode,
                onRunQuickScan = {}
            )
            InteractiveWireframeGlobe(
                configs = sampleNodes,
                myIpInfo = sampleOrigin
            )
        }
    }

    // ---- PROFILE (3 palettes) ----
    @Test fun profile_sapphire() = captureProfile(HivaPalette.SAPPHIRE)
    @Test fun profile_terminal_emerald() = captureProfile(HivaPalette.TERMINAL_EMERALD)
    @Test fun profile_titanium_mono() = captureProfile(HivaPalette.TITANIUM_MONO)

    private fun captureProfile(palette: HivaPalette) {
        val coreLabel = CoreVersionInfo.displayVersion()
        captureScreen("profile", palette) {
            HolographicBadgeCard(
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                fingerprintShort = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}) • $coreLabel",
                isTunnelLive = false,
                isFingerprintCopied = false,
                onCopyFingerprint = {}
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CyberBentoStatTile("سرور سالم", "2/3", AppleGreen, Modifier.weight(1f))
                CyberBentoStatTile("پشته فعال", "MIXED", AppleTeal, Modifier.weight(1f))
                CyberBentoStatTile("بسته MTU", "1400", HivaTheme.colors.accent, Modifier.weight(1f))
            }
            LiveOpsTerminalCard(
                lines = listOf(
                    "core: $coreLabel • API 36",
                    "state: DISCONNECTED | conns=0",
                    "stack: mixed | dns=doh | mtu=1400",
                    "nodes: 2/3 alive | route=bypass_ir"
                ),
                isTunnelLive = false,
                onRescan = {}
            )
        }
    }
}
