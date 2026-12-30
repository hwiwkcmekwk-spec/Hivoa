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

    @Test
    fun vlessRealityConfigProducesValidSingBox112Json() {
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
        val out = root.getJSONArray("outbounds").getJSONObject(0)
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

        // Verify modern sing-box 1.12 DNS + TUN structure
        val dns = root.getJSONObject("dns")
        assertEquals("https", dns.getJSONArray("servers").getJSONObject(0).getString("type"))
        assertEquals("local", dns.getJSONArray("servers").getJSONObject(1).getString("type"))
        assertEquals("local_dns", root.getJSONObject("route").getString("default_domain_resolver"))
        assertEquals("tun", root.getJSONArray("inbounds").getJSONObject(0).getString("type"))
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
        val out = root.getJSONArray("outbounds").getJSONObject(0)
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
        val out = root.getJSONArray("outbounds").getJSONObject(0)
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
        val out = root.getJSONArray("outbounds").getJSONObject(0)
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
        val hyOut = JSONObject(SingBoxConfigBuilder.buildConfigJson(hy2)).getJSONArray("outbounds").getJSONObject(0)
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
        val tuicOut = JSONObject(SingBoxConfigBuilder.buildConfigJson(tuic)).getJSONArray("outbounds").getJSONObject(0)
        assertEquals("tuic", tuicOut.getString("type"))
        assertEquals("33333333-3333-3333-3333-333333333333", tuicOut.getString("uuid"))
        assertEquals("tuicPass", tuicOut.getString("password"))
    }
}
