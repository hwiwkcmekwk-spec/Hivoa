package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.model.PingStatus
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import com.example.ui.components.ClusterHealthHeroCard
import com.example.ui.components.ClusterProtocolSegment
import com.example.ui.components.ConfigCard
import com.example.ui.components.LiveTrafficWaveChart
import com.example.ui.components.TunnelPipelineStrip
import com.example.ui.components.VpnOrbHero
import com.example.ui.theme.AppleGreen
import com.example.ui.theme.AppleTeal
import com.example.ui.theme.HivaTheme
import com.example.ui.theme.MyApplicationTheme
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

    @Test
    fun home_screen_screenshot() {
        val telemetry = VpnTelemetry(state = VpnConnectionState.DISCONNECTED)
        val settings = VpnSettings()

        composeTestRule.setContent {
            MyApplicationTheme {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HivaTheme.colors.background)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VpnOrbHero(
                        telemetry = telemetry,
                        engineBadge = settings.engineSummary,
                        hasServerReady = true,
                        onPowerClick = {}
                    )
                    TunnelPipelineStrip(
                        telemetry = telemetry,
                        settings = settings,
                        myIpInfo = null
                    )
                    LiveTrafficWaveChart(
                        telemetry = telemetry,
                        onTestTunnelPing = {}
                    )
                }
            }
        }

        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/hiva_home.png")
    }

    @Test
    fun configs_list_screenshot() {
        val sampleNode = ProxyConfig(
            id = "sample-1",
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
            pingStatus = PingStatus.ALIVE
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HivaTheme.colors.background)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ClusterHealthHeroCard(
                        total = 24,
                        alive = 9,
                        bestPingMs = 142L,
                        geminiReady = 0,
                        healthRatio = 9f / 24f,
                        protocolSegments = listOf(
                            ClusterProtocolSegment("VLESS", 14, AppleTeal),
                            ClusterProtocolSegment("TROJAN", 10, AppleGreen)
                        ),
                        isExtracting = false,
                        isTesting = false,
                        sourceCount = 11,
                        onSmartSync = {},
                        onOpenExtractor = {}
                    )
                    ConfigCard(
                        config = sampleNode,
                        onDelete = {},
                        onTestSingle = {}
                    )
                }
            }
        }

        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/hiva_configs.png")
    }
}
