package com.example

import com.example.network.CloudflareCleanIpScanner
import com.example.network.PingTester
import com.example.vpn.TunStackMode
import com.example.vpn.VpnSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Phase1SecurityAndUtilsTest {

    @Test
    fun clampMtuRespectsStackLimits() {
        assertEquals(1500, VpnSettings.clampMtu(9000, TunStackMode.GVISOR))
        assertEquals(1280, VpnSettings.clampMtu(500, TunStackMode.GVISOR))
        assertEquals(1400, VpnSettings.clampMtu(1400, TunStackMode.GVISOR))
        assertEquals(9000, VpnSettings.clampMtu(9500, TunStackMode.MIXED))
        assertEquals(1280, VpnSettings.clampMtu(900, TunStackMode.MIXED))
        assertEquals(1500, VpnSettings.clampMtu(1500, TunStackMode.SYSTEM))
    }

    @Test
    fun effectiveLanPortNeverUsesLoopback10811() {
        val conflict = VpnSettings(lanProxyPort = 10811)
        assertNotEquals(10811, conflict.effectiveLanPort)
        assertEquals(10809, conflict.effectiveLanPort)

        val invalid = VpnSettings(lanProxyPort = 80)
        assertEquals(10809, invalid.effectiveLanPort)

        val valid = VpnSettings(lanProxyPort = 24680)
        assertEquals(24680, valid.effectiveLanPort)

        repeat(20) {
            assertNotEquals(10811, VpnSettings.generateRandomLanPort())
        }
    }

    @Test
    fun isDnsSpoofedDetectsKnownSinkholesAndAllowsPublicIps() {
        assertTrue(PingTester.isDnsSpoofed("10.10.34.34"))
        assertTrue(PingTester.isDnsSpoofed("10.10.34.35"))
        assertTrue(PingTester.isDnsSpoofed("10.10.35.1"))
        assertTrue(PingTester.isDnsSpoofed("10.10.36.99"))
        assertTrue(PingTester.isDnsSpoofed("127.0.0.1"))
        assertTrue(PingTester.isDnsSpoofed("0.0.0.0"))

        assertFalse(PingTester.isDnsSpoofed("1.1.1.1"))
        assertFalse(PingTester.isDnsSpoofed("104.16.132.229"))
        assertFalse(PingTester.isDnsSpoofed("8.8.8.8"))
    }

    @Test
    fun applyCleanIpToUriReplacesOnlyAddressAndPreservesSni() {
        val vless = "vless://11111111-1111-1111-1111-111111111111@cdn.example.com:443?security=tls&sni=cdn.example.com&host=cdn.example.com&type=ws#CF"
        val updated = CloudflareCleanIpScanner.applyCleanIpToUri(vless, "cdn.example.com", "104.16.132.229")
        assertTrue(updated.contains("@104.16.132.229:443"))
        assertTrue(updated.contains("sni=cdn.example.com"))
        assertTrue(updated.contains("host=cdn.example.com"))

        // Unrelated host string should remain untouched
        val unchanged = CloudflareCleanIpScanner.applyCleanIpToUri(vless, "other.example.com", "104.16.132.229")
        assertEquals(vless, unchanged)
    }
}
