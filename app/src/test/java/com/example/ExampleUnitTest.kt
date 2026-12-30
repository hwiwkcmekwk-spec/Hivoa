package com.example

import com.example.model.ProtocolType
import com.example.parser.ConfigParser
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun testConfigParser_Vless() {
        val vlessUri = "vless://12345678-1234-1234-1234-1234567890ab@example.com:443?security=reality&type=grpc&path=grpc-path#TestVless"
        val config = ConfigParser.parseUri(vlessUri)
        assertNotNull(config)
        assertEquals(ProtocolType.VLESS, config?.protocol)
        assertEquals("example.com", config?.server)
        assertEquals(443, config?.port)
        assertEquals("TestVless", config?.name)
        assertEquals("reality", config?.security)
    }

    @Test
    fun testConfigParser_Trojan() {
        val trojanUri = "trojan://secretpassword@trojan.example.com:443?security=tls&type=ws#TestTrojan"
        val config = ConfigParser.parseUri(trojanUri)
        assertNotNull(config)
        assertEquals(ProtocolType.TROJAN, config?.protocol)
        assertEquals("trojan.example.com", config?.server)
        assertEquals("secretpassword", config?.uuidOrPassword)
    }

    @Test
    fun testConfigParser_EmbeddedInPersianTelegramText() {
        val mixedText = """
            🔥 کانفیگ جدید ریالیتی بدون فیلتر:
            vless://a8e3155b-ceb1-4fcb-bc0c-2e77ec005401@files.noneok.com:443?mode=gun&security=reality&encryption=none&pbk=q3kOYHdjmqWLLYj8oikvna1bTjofk45ktegGaJE611g&fp=firefox&type=grpc&serviceName=api.v1.StreamService&sni=files.noneok.com&sid=d3b394558cfe0266#EPODONIOS
            
            کانفیگ دوم تروجان:
            trojan://humanity@188.42.145.180:443?security=tls&sni=www.volumeroot.com&type=ws#MyTrojan
            
            کانال ما: @FreeNet
        """.trimIndent()

        val extracted = ConfigParser.parseContent(mixedText)
        assertEquals(2, extracted.size)
        assertEquals(ProtocolType.VLESS, extracted[0].protocol)
        assertEquals("files.noneok.com", extracted[0].server)
        assertEquals(ProtocolType.TROJAN, extracted[1].protocol)
        assertEquals("188.42.145.180", extracted[1].server)
    }

    @Test
    fun testConfigParser_MultipleUrisSameLine() {
        val singleLineMultiple = "کانفیگ1 vless://uuid1@server1.com:443?security=none#S1 و کانفیگ2 trojan://pass@server2.com:8443?security=tls#S2"
        val extracted = ConfigParser.parseContent(singleLineMultiple)
        assertEquals(2, extracted.size)
        assertEquals("server1.com", extracted[0].server)
        assertEquals("server2.com", extracted[1].server)
    }
}
