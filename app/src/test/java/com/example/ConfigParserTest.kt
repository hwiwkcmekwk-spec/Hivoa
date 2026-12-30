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
}
