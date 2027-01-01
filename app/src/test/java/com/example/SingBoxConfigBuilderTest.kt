package com.example

import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import com.example.vpn.SingBoxConfigBuilder
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class SingBoxConfigBuilderTest {

    private fun findOutboundByType(root: JSONObject, type: String): JSONObject {
        val arr = root.getJSONArray("outbounds")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("type") == type) return o
        }
        error("Outbound with type=$type not found in $arr")
    }

    private fun findInboundByType(root: JSONObject, type: String): JSONObject {
        val arr = root.getJSONArray("inbounds")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("type") == type) return o
        }
        error("Inbound with type=$type not found in $arr")
    }

    @Test
    fun vlessRealityConfigProducesValidJsonWithLoopbackAndSelector() {
        val cfg = ProxyConfig(
            id = "1",
            name = "DE Reality",
            protocol = ProtocolType.VLESS,
            server = "1.2.3.4",
            port = 443,
            rawUri = "vless://11111111-1111-1111-1111-111111111111@1.2.3.4:443?security=reality&flow=xtls-rprx-vision&sni=www.microsoft.com&fp=chrome&pbk=abc123pbk&sid=deadbeef&type=tcp#DE",
            uuidOrPassword = "11111111-1111-1111-1111-111111111111",
            security = "reality",
            network = "tcp"
        )
        val root = JSONObject(SingBoxConfigBuilder.buildConfigJson(cfg, includeTun = true))
        assertEquals("selector", root.getJSONArray("outbounds").getJSONObject(0).getString("type"))
        val out = findOutboundByType(root, "vless")
        assertEquals("vless", out.getString("type"))
        assertEquals("1.2.3.4", out.getString("server"))
        assertEquals(443, out.getInt("server_port"))
        assertEquals("xtls-rprx-vision", out.getString("flow"))

        val tls = out.getJSONObject("tls")
        assertTrue(tls.getBoolean("enabled"))
        assertEquals("www.microsoft.com", tls.getString("server_name"))
        assertTrue(tls.getJSONObject("reality").getBoolean("enabled"))
        assertEquals("abc123pbk", tls.getJSONObject("reality").getString("public_key"))
        assertEquals("deadbeef", tls.getJSONObject("reality").getString("short_id"))
        assertFalse(tls.optBoolean("insecure", false))

        val dns = root.getJSONObject("dns")
        assertFalse(dns.has("independent_cache"))
        assertEquals("https", dns.getJSONArray("servers").getJSONObject(0).getString("type"))
        assertEquals("local", dns.getJSONArray("servers").getJSONObject(1).getString("type"))
        assertEquals("dns-local", root.getJSONObject("route").getJSONObject("default_domain_resolver").getString("server"))

        val loopback = findInboundByType(root, "mixed")
        assertEquals(SingBoxConfigBuilder.INBOUND_LOOPBACK_TAG, loopback.getString("tag"))
        assertEquals(SingBoxConfigBuilder.LOOPBACK_PROXY_HOST, loopback.getString("listen"))
        assertEquals(SingBoxConfigBuilder.LOOPBACK_PROXY_PORT, loopback.getInt("listen_port"))
        assertEquals("tun", findInboundByType(root, "tun").getString("type"))
    }

    @Test
    fun vmessWsTlsDecodesProperly() {
        val vmessJson = """{"v":"2","ps":"NL WS","add":"nl.example.com","port":"443","id":"22222222-2222-2222-2222-222222222222","aid":"0","scy":"auto","net":"ws","host":"cdn.example.com","path":"/vless-ws","tls":"tls","sni":"cdn.example.com"}"""
        val b64 = Base64.getEncoder().encodeToString(vmessJson.toByteArray(Charsets.UTF_8))
        val cfg = ProxyConfig(
            id = "2",
            name = "NL WS",
            protocol = ProtocolType.VMESS,
            server = "nl.example.com",
            port = 443,
            rawUri = "vmess://$b64"
        )
        val root = JSONObject(SingBoxConfigBuilder.buildConfigJson(cfg))
        val out = findOutboundByType(root, "vmess")
        assertEquals("vmess", out.getString("type"))
        assertEquals("ws", out.getJSONObject("transport").getString("type"))
        assertEquals("/vless-ws", out.getJSONObject("transport").getString("path"))
        assertEquals("cdn.example.com", out.getJSONObject("tls").getString("server_name"))
    }

    @Test
    fun trojanGrpcConfigWorks() {
        val cfg = ProxyConfig(
            id = "3",
            name = "FI Trojan",
            protocol = ProtocolType.TROJAN,
            server = "fi.example.com",
            port = 443,
            rawUri = "trojan://secretpass@fi.example.com:443?security=tls&type=grpc&serviceName=mygrpc&sni=fi.example.com#FI"
        )
        val root = JSONObject(SingBoxConfigBuilder.buildConfigJson(cfg))
        val out = findOutboundByType(root, "trojan")
        assertEquals("trojan", out.getString("type"))
        assertEquals("secretpass", out.getString("password"))
        assertEquals("grpc", out.getJSONObject("transport").getString("type"))
        assertEquals("mygrpc", out.getJSONObject("transport").getString("service_name"))
    }

    @Test
    fun shadowsocksSip002ConfigWorks() {
        val user = Base64.getEncoder().encodeToString("aes-256-gcm:mypassword".toByteArray(Charsets.UTF_8))
        val cfg = ProxyConfig(
            id = "4",
            name = "SS Node",
            protocol = ProtocolType.SHADOWSOCKS,
            server = "ss.example.com",
            port = 8388,
            rawUri = "ss://$user@ss.example.com:8388#SS"
        )
        val root = JSONObject(SingBoxConfigBuilder.buildConfigJson(cfg))
        val out = findOutboundByType(root, "shadowsocks")
        assertEquals("shadowsocks", out.getString("type"))
        assertEquals("aes-256-gcm", out.getString("method"))
        assertEquals("mypassword", out.getString("password"))
    }

    @Test
    fun hysteria2AndTuicConfigsWork() {
        val hy2 = ProxyConfig(
            id = "5",
            name = "Hy2",
            protocol = ProtocolType.HYSTERIA2,
            server = "hy.example.com",
            port = 443,
            rawUri = "hysteria2://hyPass@hy.example.com:443?sni=hy.example.com&obfs=salamander&obfs-password=obfsPass&insecure=1#Hy2"
        )
        val hyOut = findOutboundByType(JSONObject(SingBoxConfigBuilder.buildConfigJson(hy2)), "hysteria2")
        assertEquals("hysteria2", hyOut.getString("type"))
        assertEquals("salamander", hyOut.getJSONObject("obfs").getString("type"))
        assertTrue(hyOut.getJSONObject("tls").getBoolean("insecure"))

        val tuic = ProxyConfig(
            id = "6",
            name = "TUIC",
            protocol = ProtocolType.TUIC,
            server = "tuic.example.com",
            port = 8443,
            rawUri = "tuic://33333333-3333-3333-3333-333333333333:tuicPass@tuic.example.com:8443?sni=tuic.example.com&congestion_control=bbr#TUIC"
        )
        val tuicOut = findOutboundByType(JSONObject(SingBoxConfigBuilder.buildConfigJson(tuic)), "tuic")
        assertEquals("tuic", tuicOut.getString("type"))
        assertEquals("33333333-3333-3333-3333-333333333333", tuicOut.getString("uuid"))
        assertEquals("tuicPass", tuicOut.getString("password"))
    }

    @Test
    fun turboDefaultsEnableMixedMtu9000FakeIpSmartBypassAndNoIndependentCache() {
        val cfg = ProxyConfig(
            id = "10",
            name = "Turbo Node",
            protocol = ProtocolType.VLESS,
            server = "turbo.example.com",
            port = 443,
            rawUri = "vless://11111111-1111-1111-1111-111111111111@turbo.example.com:443?security=tls&type=ws&path=/ws&sni=turbo.example.com#Turbo"
        )
        val settings = com.example.vpn.VpnSettings(
            stackMode = com.example.vpn.TunStackMode.MIXED,
            dnsMode = com.example.vpn.DnsMode.FAKE_IP,
            routingMode = com.example.vpn.RoutingMode.SMART_BYPASS,
            mtu = 9000,
            tcpFastOpen = true,
            enableMultiplex = true,
            enableTlsFragment = true
        )
        val legacyCore = com.example.vpn.CoreVersionInfo.SemVer(1, 13, 0)
        val root = JSONObject(
            SingBoxConfigBuilder.buildConfigJson(
                cfg,
                includeTun = true,
                settings = settings,
                coreVersionOverride = legacyCore
            )
        )

        val tun = findInboundByType(root, "tun")
        assertEquals("mixed", tun.getString("stack"))
        assertEquals(9000, tun.getInt("mtu"))

        val dns = root.getJSONObject("dns")
        assertEquals("dns-remote", dns.getString("final"))
        val dnsRules = dns.getJSONArray("rules")
        var hasFakeIpRule = false
        for (i in 0 until dnsRules.length()) {
            val r = dnsRules.getJSONObject(i)
            if (r.optString("server") == "dns-fakeip") hasFakeIpRule = true
        }
        assertTrue(hasFakeIpRule)
        assertFalse(dns.has("independent_cache"))
        assertTrue(root.getJSONObject("experimental").getJSONObject("cache_file").getBoolean("store_fakeip"))

        val out = findOutboundByType(root, "vless")
        assertTrue(out.getBoolean("tcp_fast_open"))
        assertEquals("h2mux", out.getJSONObject("multiplex").getString("protocol"))
        assertTrue(out.getJSONObject("tls").getBoolean("fragment"))
        assertEquals("500ms", out.getJSONObject("tls").getString("fragment_fallback_delay"))

        val rules = root.getJSONObject("route").getJSONArray("rules")
        var hasIrBypass = false
        for (i in 0 until rules.length()) {
            val r = rules.getJSONObject(i)
            val suffixes = r.optJSONArray("domain_suffix")
            if (suffixes != null && suffixes.toString().contains(".ir") && r.optString("outbound") == "direct") {
                hasIrBypass = true
            }
        }
        assertTrue(hasIrBypass)
    }

    @Test
    fun core115UsesRecordFragmentAndOmitsTunStack() {
        val cfg = ProxyConfig(
            id = "12",
            name = "Modern Node",
            protocol = ProtocolType.VLESS,
            server = "mod.example.com",
            port = 443,
            rawUri = "vless://11111111-1111-1111-1111-111111111111@mod.example.com:443?security=tls&type=ws&path=/ws&sni=mod.example.com#Mod"
        )
        val settings = com.example.vpn.VpnSettings(enableTlsFragment = true)
        val root = JSONObject(
            SingBoxConfigBuilder.buildConfigJson(
                cfg,
                includeTun = true,
                settings = settings,
                coreVersionOverride = com.example.vpn.CoreVersionInfo.SemVer(1, 15, 0)
            )
        )
        val tun = findInboundByType(root, "tun")
        assertFalse(tun.has("stack"))

        val tls = findOutboundByType(root, "vless").getJSONObject("tls")
        assertTrue(tls.getBoolean("record_fragment"))
        assertFalse(tls.has("fragment_fallback_delay"))
    }

    @Test
    fun lanShareRequiresAuthenticatedUsersAndAvoidsLoopbackPort() {
        val cfg = ProxyConfig(
            id = "13",
            name = "LAN Node",
            protocol = ProtocolType.TROJAN,
            server = "lan.example.com",
            port = 443,
            rawUri = "trojan://pass@lan.example.com:443?security=tls&sni=lan.example.com#LAN"
        )
        val settings = com.example.vpn.VpnSettings(
            enableLanShare = true,
            lanProxyUser = "hiva",
            lanProxyPass = "StrongPass1234",
            lanProxyPort = 25678
        )
        val root = JSONObject(SingBoxConfigBuilder.buildConfigJson(cfg, includeTun = true, settings = settings))
        val inbounds = root.getJSONArray("inbounds")
        var foundLan = false
        for (i in 0 until inbounds.length()) {
            val ib = inbounds.getJSONObject(i)
            if (ib.optString("tag") == "lan-in") {
                foundLan = true
                assertEquals(25678, ib.getInt("listen_port"))
                val users = ib.getJSONArray("users")
                assertEquals(1, users.length())
                assertEquals("hiva", users.getJSONObject(0).getString("username"))
                assertEquals("StrongPass1234", users.getJSONObject(0).getString("password"))
            }
        }
        assertTrue(foundLan)
    }

    @Test
    fun multiplexIsSkippedForXtlsVisionAndSafeFallbackDisablesOptionalFeatures() {
        val visionCfg = ProxyConfig(
            id = "11",
            name = "Vision Node",
            protocol = ProtocolType.VLESS,
            server = "vision.example.com",
            port = 443,
            rawUri = "vless://11111111-1111-1111-1111-111111111111@vision.example.com:443?security=reality&flow=xtls-rprx-vision&sni=www.microsoft.com&pbk=pbk123&type=tcp#Vision"
        )
        val turbo = com.example.vpn.VpnSettings(enableMultiplex = true, enableTlsFragment = true, tcpFastOpen = true)
        val out = findOutboundByType(
            JSONObject(SingBoxConfigBuilder.buildConfigJson(visionCfg, settings = turbo)),
            "vless"
        )
        assertFalse(out.has("multiplex"))
        assertFalse(out.getJSONObject("tls").has("fragment"))

        val safe = SingBoxConfigBuilder.safeFallbackSettings(turbo)
        assertEquals(com.example.vpn.TunStackMode.GVISOR, safe.stackMode)
        assertEquals(com.example.vpn.DnsMode.DOH, safe.dnsMode)
        assertEquals(1380, safe.effectiveMtu)
        assertFalse(safe.tcpFastOpen)
        assertFalse(safe.enableMultiplex)
        assertFalse(safe.enableTlsFragment)
    }

    @Test
    fun autoGroupConfigBuildsSelectorAndUrlTestGroup() {
        val node1 = ProxyConfig(
            id = "21",
            name = "Node 1",
            protocol = ProtocolType.TROJAN,
            server = "n1.example.com",
            port = 443,
            rawUri = "trojan://pass1@n1.example.com:443?security=tls&sni=n1.example.com#N1"
        )
        val node2 = ProxyConfig(
            id = "22",
            name = "Node 2",
            protocol = ProtocolType.TROJAN,
            server = "n2.example.com",
            port = 443,
            rawUri = "trojan://pass2@n2.example.com:443?security=tls&sni=n2.example.com#N2"
        )
        val (json, count) = SingBoxConfigBuilder.buildAutoGroupConfigJson(listOf(node1, node2))
        assertEquals(2, count)
        val outbounds = JSONObject(json).getJSONArray("outbounds")
        assertEquals("selector", outbounds.getJSONObject(0).getString("type"))
        assertEquals("proxy", outbounds.getJSONObject(0).getString("tag"))
        assertEquals("auto-best", outbounds.getJSONObject(0).getString("default"))
        assertEquals("urltest", outbounds.getJSONObject(1).getString("type"))
        assertEquals("auto-best", outbounds.getJSONObject(1).getString("tag"))
        assertEquals(2, outbounds.getJSONObject(1).getJSONArray("outbounds").length())
    }

    @Test
    fun anyTlsSocksSshAndWireGuardEndpointBuildProperly() {
        val anyTls = ProxyConfig(
            id = "31",
            name = "AnyTLS",
            protocol = ProtocolType.ANYTLS,
            server = "any.example.com",
            port = 443,
            rawUri = "anytls://anyPass@any.example.com:443?sni=any.example.com&fp=chrome#AnyTLS"
        )
        val anyOut = findOutboundByType(JSONObject(SingBoxConfigBuilder.buildConfigJson(anyTls)), "anytls")
        assertEquals("anyPass", anyOut.getString("password"))
        assertEquals("any.example.com", anyOut.getJSONObject("tls").getString("server_name"))

        val socks = ProxyConfig(
            id = "32",
            name = "SOCKS5",
            protocol = ProtocolType.SOCKS,
            server = "socks.example.com",
            port = 1080,
            rawUri = "socks5://alice:bobPass@socks.example.com:1080#SOCKS5"
        )
        val socksOut = findOutboundByType(JSONObject(SingBoxConfigBuilder.buildConfigJson(socks)), "socks")
        assertEquals("5", socksOut.getString("version"))
        assertEquals("alice", socksOut.getString("username"))
        assertEquals("bobPass", socksOut.getString("password"))

        val ssh = ProxyConfig(
            id = "33",
            name = "SSH",
            protocol = ProtocolType.SSH,
            server = "ssh.example.com",
            port = 22,
            rawUri = "ssh://ops:sshSecret@ssh.example.com:22#SSH"
        )
        val sshOut = findOutboundByType(JSONObject(SingBoxConfigBuilder.buildConfigJson(ssh)), "ssh")
        assertEquals("ops", sshOut.getString("user"))
        assertEquals("sshSecret", sshOut.getString("password"))

        val wg = ProxyConfig(
            id = "34",
            name = "WG",
            protocol = ProtocolType.WIREGUARD,
            server = "162.159.192.1",
            port = 2408,
            rawUri = "wg://privKey123=@162.159.192.1:2408?publickey=pubKey456=&address=172.16.0.2/32&reserved=1,2,3#WG"
        )
        val wgRoot = JSONObject(SingBoxConfigBuilder.buildConfigJson(wg))
        val endpoints = wgRoot.getJSONArray("endpoints")
        assertEquals(1, endpoints.length())
        val ep = endpoints.getJSONObject(0)
        assertEquals("wireguard", ep.getString("type"))
        assertEquals("privKey123=", ep.getString("private_key"))
        assertEquals("pubKey456=", ep.getJSONArray("peers").getJSONObject(0).getString("public_key"))
    }

    @Test
    fun rawOutboundJsonIsPreservedInBuiltConfig() {
        val raw = """{"type":"vless","tag":"ignored","server":"edge.example.com","server_port":443,"uuid":"44444444-4444-4444-4444-444444444444","tls":{"enabled":true,"server_name":"sni.example.com"},"transport":{"type":"ws","path":"/custom","headers":{"Host":"cdn.example.com"}}}"""
        val cfg = ProxyConfig(
            id = "40",
            name = "Raw",
            protocol = ProtocolType.VLESS,
            server = "edge.example.com",
            port = 443,
            rawUri = "vless://44444444-4444-4444-4444-444444444444@edge.example.com:443#Raw",
            rawOutboundJson = raw
        )
        val out = findOutboundByType(JSONObject(SingBoxConfigBuilder.buildConfigJson(cfg)), "vless")
        assertEquals("edge.example.com", out.getString("server"))
        assertEquals("sni.example.com", out.getJSONObject("tls").getString("server_name"))
        assertEquals("/custom", out.getJSONObject("transport").getString("path"))
    }
}
