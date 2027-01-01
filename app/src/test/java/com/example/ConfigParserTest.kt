package com.example

import com.example.model.ProtocolType
import com.example.parser.ConfigParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConfigParserTest {

    @Test
    fun testParseTrojanConfig() {
        val uri = "trojan://humanity@104.16.174.36:443?security=tls&sni=www.ignitelimit.com&fp=chrome&type=ws&path=%2Fassignment#US-Fast"
        val config = ConfigParser.parseUri(uri)
        assertNotNull(config)
        assertEquals(ProtocolType.TROJAN, config!!.protocol)
        assertEquals("104.16.174.36", config.server)
        assertEquals(443, config.port)
        assertEquals("humanity", config.uuidOrPassword)
        assertEquals("tls", config.security)
        assertEquals("ws", config.network)
        assertEquals("US-Fast", config.name)
    }

    @Test
    fun testParseVlessConfig() {
        val uri = "vless://e4514801-0d5a-42ba-869f-39bd605aef9e@16.60.81.16:22222?encryption=none&security=none&type=tcp#UK-Server"
        val config = ConfigParser.parseUri(uri)
        assertNotNull(config)
        assertEquals(ProtocolType.VLESS, config!!.protocol)
        assertEquals("16.60.81.16", config.server)
        assertEquals(22222, config.port)
        assertEquals("e4514801-0d5a-42ba-869f-39bd605aef9e", config.uuidOrPassword)
        assertEquals("UK-Server", config.name)
    }

    @Test
    fun testParseShadowsocksConfig() {
        val uri = "ss://YWVzLTEyOC1nY206c2hhZG93c29ja3M=@173.244.56.6:443#US-Direct"
        val config = ConfigParser.parseUri(uri)
        assertNotNull(config)
        assertEquals(ProtocolType.SHADOWSOCKS, config!!.protocol)
        assertEquals("173.244.56.6", config.server)
        assertEquals(443, config.port)
        assertEquals("US-Direct", config.name)
    }

    @Test
    fun testParseContentBatch() {
        val content = """
            trojan://humanity@104.16.174.36:443?security=tls#Node1
            vless://uuid-123@1.1.1.1:443#Node2
            # Comment line
            
        """.trimIndent()
        val list = ConfigParser.parseContent(content)
        assertEquals(2, list.size)
    }

    @Test
    fun testSingBoxJsonPreservesRawOutboundJsonMetadata() {
        val json = """
            {
              "outbounds": [
                {
                  "type": "vless",
                  "tag": "de-reality",
                  "server": "198.51.100.10",
                  "server_port": 443,
                  "uuid": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                  "flow": "xtls-rprx-vision",
                  "tls": {
                    "enabled": true,
                    "server_name": "www.microsoft.com",
                    "utls": { "enabled": true, "fingerprint": "chrome" },
                    "reality": { "enabled": true, "public_key": "pubXYZ", "short_id": "abcd" }
                  }
                }
              ]
            }
        """.trimIndent()
        val parsed = ConfigParser.parseContent(json)
        assertEquals(1, parsed.size)
        val cfg = parsed.first()
        assertEquals(ProtocolType.VLESS, cfg.protocol)
        assertTrue(cfg.rawOutboundJson.contains("www.microsoft.com"))
        assertTrue(cfg.rawOutboundJson.contains("pubXYZ"))
        assertTrue(cfg.rawOutboundJson.contains("xtls-rprx-vision"))
    }

    @Test
    fun testClashYamlPreservesTransportAndTlsMetadata() {
        val yaml = """
            proxies:
              - name: "FI-gRPC"
                type: trojan
                server: fi.example.com
                port: 443
                password: "secret"
                sni: fi.example.com
                network: grpc
                grpc-opts:
                  grpc-service-name: "svc-grpc"
              - name: "NL-WS"
                type: vmess
                server: nl.example.com
                port: 443
                uuid: "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"
                tls: true
                servername: ws.example.com
                network: ws
                ws-opts:
                  path: "/edge-ws"
                  headers:
                    Host: ws.example.com
        """.trimIndent()
        val parsed = ConfigParser.parseContent(yaml)
        assertEquals(2, parsed.size)
        val grpc = parsed.first { it.name == "FI-gRPC" }
        assertTrue(grpc.rawOutboundJson.contains("grpc"))
        assertTrue(grpc.rawOutboundJson.contains("svc-grpc"))
        assertTrue(grpc.rawOutboundJson.contains("fi.example.com"))

        val ws = parsed.first { it.name == "NL-WS" }
        assertTrue(ws.rawOutboundJson.contains("/edge-ws"))
        assertTrue(ws.rawOutboundJson.contains("ws.example.com"))
    }
}
