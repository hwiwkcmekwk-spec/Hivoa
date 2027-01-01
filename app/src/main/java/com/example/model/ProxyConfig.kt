package com.example.model

enum class ProtocolType(val label: String, val badgeColorHex: Long) {
    VLESS("VLESS", 0xFF38BDF8),
    VMESS("VMESS", 0xFFC084FC),
    TROJAN("Trojan", 0xFF34D399),
    SHADOWSOCKS("SS", 0xFFFBBF24),
    HYSTERIA2("Hy2", 0xFFFB7185),
    TUIC("TUIC", 0xFFA78BFA),
    ANYTLS("AnyTLS", 0xFF22D3EE),
    WIREGUARD("WG", 0xFF10B981),
    SOCKS("SOCKS", 0xFFF59E0B),
    SSH("SSH", 0xFF818CF8),
    OTHER("Proxy", 0xFF94A3B8)
}

enum class PingStatus {
    IDLE,
    TESTING,
    ALIVE,
    DEAD,
    TIMEOUT,
    ERROR
}

enum class GeminiStatus {
    IDLE,
    TESTING,
    SUPPORTED,
    UNSUPPORTED
}

data class IpLocationInfo(
    val ip: String,
    val countryCode: String = "",
    val countryName: String = "",
    val city: String = "",
    val isp: String = "",
    val flagEmoji: String = "🌐"
)

data class ProxyConfig(
    val id: String,
    val name: String,
    val protocol: ProtocolType,
    val server: String,
    val port: Int,
    val rawUri: String,
    val uuidOrPassword: String = "",
    val security: String = "none",
    val network: String = "tcp",
    val path: String = "",
    val sni: String = "",
    val hostHeader: String = "",
    val pingMs: Long = -1L,
    val pingStatus: PingStatus = PingStatus.IDLE,
    val countryCode: String = "",
    val countryName: String = "",
    val city: String = "",
    val isp: String = "",
    val flagEmoji: String = "🌐",
    val isAlive: Boolean = false,
    val lastTestedMs: Long = 0L,
    val geminiStatus: GeminiStatus = GeminiStatus.IDLE,
    val geminiLatencyMs: Long = -1L,
    val statusDetail: String = "",
    val ipVerified: Boolean = false,
    val rawOutboundJson: String = ""
) {
    val displayTitle: String
        get() = name.ifBlank { "$protocol - $server:$port" }

    val formattedPing: String
        get() = when (pingStatus) {
            PingStatus.IDLE -> "تست‌نشده"
            PingStatus.TESTING -> "در حال تست..."
            PingStatus.ALIVE -> if (pingMs > 0) "${pingMs} ms" else "سالم"
            PingStatus.DEAD -> "پاسخ نداد"
            PingStatus.TIMEOUT -> "تایم‌اوت"
            PingStatus.ERROR -> "خطای شبکه"
        }

    /**
     * Compact transport/security tag for quick visual scanning (e.g. REALITY, WS+TLS, gRPC, QUIC).
     */
    val transportTag: String
        get() {
            val sec = security.lowercase()
            val net = network.lowercase()
            return when {
                protocol == ProtocolType.HYSTERIA2 || protocol == ProtocolType.TUIC -> "QUIC"
                protocol == ProtocolType.ANYTLS -> "ANYTLS"
                sec == "reality" -> "REALITY"
                net == "ws" && sec == "tls" -> "WS+TLS"
                net == "ws" -> "WS"
                net == "grpc" && sec == "tls" -> "gRPC+TLS"
                net == "grpc" -> "gRPC"
                net == "xhttp" || net == "splithttp" -> "XHTTP"
                net == "httpupgrade" -> "HTTPUP"
                sec == "tls" -> "TLS"
                protocol == ProtocolType.SHADOWSOCKS -> "AEAD"
                else -> net.uppercase().ifBlank { "TCP" }
            }
        }

    /**
     * 0..4 signal strength bars derived from real measured latency.
     */
    val signalBars: Int
        get() = when {
            !isAlive || pingMs <= 0L -> 0
            pingMs <= 140L -> 4
            pingMs <= 280L -> 3
            pingMs <= 500L -> 2
            else -> 1
        }

    val effectiveSni: String
        get() {
            if (sni.isNotBlank()) return sni.trim()
            if (hostHeader.isNotBlank()) return hostHeader.trim()
            if (rawUri.contains("sni=")) {
                val s = rawUri.substringAfter("sni=").substringBefore("&").substringBefore("#").trim()
                if (s.isNotBlank()) return s
            }
            if (rawUri.contains("host=")) {
                val h = rawUri.substringAfter("host=").substringBefore("&").substringBefore("#").trim()
                if (h.isNotBlank()) return h
            }
            return server.trim()
        }

    val effectivePath: String
        get() {
            if (path.isNotBlank()) return path.trim()
            if (rawUri.contains("path=")) {
                val p = rawUri.substringAfter("path=").substringBefore("&").substringBefore("#").trim()
                if (p.isNotBlank()) {
                    return try {
                        java.net.URLDecoder.decode(p, "UTF-8")
                    } catch (_: Exception) {
                        p
                    }
                }
            }
            return "/"
        }

    /**
     * Unique network endpoint signature used to strictly deduplicate identical nodes,
     * ignoring remark cosmetic differences or duplicate link entries.
     */
    val deduplicationKey: String
        get() = "${protocol.name}:${server.trim().lowercase()}:$port:${uuidOrPassword.trim()}:${network.trim().lowercase()}:${effectivePath.trim()}"
}
