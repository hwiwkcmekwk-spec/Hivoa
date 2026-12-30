package com.example.vpn

import android.util.Base64
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Converts a [ProxyConfig] URI into a valid sing-box 1.12+ JSON configuration
 * ready for [io.nekohasekai.libbox.CommandServer.startOrReloadService].
 *
 * Supports: VLESS (TCP / Reality / WS / gRPC / HTTPUpgrade / HTTP),
 * VMess, Trojan, Shadowsocks, Hysteria2, and TUIC.
 */
object SingBoxConfigBuilder {

    const val OUTBOUND_PROXY_TAG = "proxy"
    const val OUTBOUND_DIRECT_TAG = "direct"

    /**
     * Builds the complete sing-box TUN VPN configuration JSON string.
     * Throws [IllegalArgumentException] with a clear Persian explanation if the node is unsupported/invalid.
     */
    fun buildConfigJson(config: ProxyConfig, includeTun: Boolean = true): String {
        val outbound = buildOutbound(config)

        val root = JSONObject()

        root.put(
            "log",
            JSONObject()
                .put("level", "warn")
                .put("timestamp", true)
        )

        // Modern sing-box 1.12+ DNS configuration (no deprecated string address format)
        val dnsServers = JSONArray()
            .put(
                JSONObject()
                    .put("tag", "remote_dns")
                    .put("type", "https")
                    .put("server", "1.1.1.1")
                    .put("server_port", 443)
                    .put("detour", OUTBOUND_PROXY_TAG)
            )
            .put(
                JSONObject()
                    .put("tag", "local_dns")
                    .put("type", "local")
            )

        root.put(
            "dns",
            JSONObject()
                .put("servers", dnsServers)
                .put("rules", JSONArray())
                .put("final", "remote_dns")
                .put("strategy", "prefer_ipv4")
        )

        if (includeTun) {
            val tunInbound = JSONObject()
                .put("type", "tun")
                .put("tag", "tun-in")
                .put("address", JSONArray().put("172.19.0.1/30"))
                .put("mtu", 1400)
                .put("auto_route", true)
                .put("strict_route", false)
                .put("stack", "gvisor")
                .put("endpoint_independent_nat", true)
            root.put("inbounds", JSONArray().put(tunInbound))
        } else {
            root.put("inbounds", JSONArray())
        }

        val outbounds = JSONArray()
            .put(outbound)
            .put(
                JSONObject()
                    .put("type", "direct")
                    .put("tag", OUTBOUND_DIRECT_TAG)
            )
        root.put("outbounds", outbounds)

        val routeRules = JSONArray()
            .put(JSONObject().put("action", "sniff"))
            .put(
                JSONObject()
                    .put("protocol", "dns")
                    .put("action", "hijack-dns")
            )
            .put(
                JSONObject()
                    .put("ip_is_private", true)
                    .put("outbound", OUTBOUND_DIRECT_TAG)
            )

        root.put(
            "route",
            JSONObject()
                .put("auto_detect_interface", true)
                .put("default_domain_resolver", "local_dns")
                .put("rules", routeRules)
                .put("final", OUTBOUND_PROXY_TAG)
        )

        return root.toString(2)
    }

    internal fun buildOutbound(config: ProxyConfig): JSONObject {
        if (config.server.isBlank() || config.port !in 1..65535) {
            throw IllegalArgumentException("آدرس سرور یا پورت نامعتبر است.")
        }
        return when (config.protocol) {
            ProtocolType.VLESS -> buildVlessOutbound(config)
            ProtocolType.VMESS -> buildVmessOutbound(config)
            ProtocolType.TROJAN -> buildTrojanOutbound(config)
            ProtocolType.SHADOWSOCKS -> buildShadowsocksOutbound(config)
            ProtocolType.HYSTERIA2 -> buildHysteria2Outbound(config)
            ProtocolType.TUIC -> buildTuicOutbound(config)
            ProtocolType.OTHER -> throw IllegalArgumentException("این پروتکل پشتیبانی نمی‌شود.")
        }
    }

    private fun buildVlessOutbound(config: ProxyConfig): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val uuid = extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }.trim()
        if (uuid.isBlank()) {
            throw IllegalArgumentException("شناسه UUID برای کانفیگ VLESS خالی است.")
        }

        val out = JSONObject()
            .put("type", "vless")
            .put("tag", OUTBOUND_PROXY_TAG)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("uuid", uuid)

        val flow = params["flow"].orEmpty().trim()
        if (flow.isNotBlank()) {
            out.put("flow", flow)
        }

        val security = (params["security"] ?: config.security).lowercase().trim()
        if (security == "tls" || security == "reality") {
            out.put("tls", buildTlsObject(config.server, params, forceEnabled = true, isReality = (security == "reality")))
        }

        val network = (params["type"] ?: params["transport"] ?: config.network).lowercase().trim()
        val transport = buildTransportObject(
            network = network,
            path = params["path"].orEmpty().ifBlank { config.path },
            host = params["host"].orEmpty().ifBlank { config.hostHeader },
            serviceName = params["servicename"].orEmpty().ifBlank { params["serviceName"].orEmpty() },
            headerType = params["headertype"].orEmpty().ifBlank { params["type"].orEmpty() }
        )
        if (transport != null) {
            out.put("transport", transport)
        }

        return out
    }

    private fun buildVmessOutbound(config: ProxyConfig): JSONObject {
        val b64 = config.rawUri.substringAfter("://", "").substringBefore("#").trim()
        val decoded = decodeBase64Flexible(b64)
            ?: throw IllegalArgumentException("ساختار لینک VMess نامعتبر است.")
        val json = try {
            JSONObject(decoded)
        } catch (_: Exception) {
            throw IllegalArgumentException("کد JSON داخل کانفیگ VMess قابل خواندن نیست.")
        }

        val server = json.optString("add").ifBlank { config.server }.trim()
        val port = json.optString("port").toIntOrNull() ?: json.optInt("port", config.port)
        val uuid = json.optString("id").ifBlank { config.uuidOrPassword }.trim()
        if (server.isBlank() || port !in 1..65535 || uuid.isBlank()) {
            throw IllegalArgumentException("اطلاعات سرور یا UUID در کانفیگ VMess ناقص است.")
        }

        val alterId = json.optString("aid").toIntOrNull() ?: json.optInt("aid", 0)
        val cipher = json.optString("scy").ifBlank { "auto" }.lowercase()
        val net = json.optString("net", config.network).ifBlank { "tcp" }.lowercase()
        val tlsFlag = json.optString("tls", config.security).lowercase()
        val sni = json.optString("sni").ifBlank { json.optString("host") }.ifBlank { server }
        val host = json.optString("host")
        val path = json.optString("path")
        val fp = json.optString("fp")
        val alpn = json.optString("alpn")
        val headerType = json.optString("type")

        val out = JSONObject()
            .put("type", "vmess")
            .put("tag", OUTBOUND_PROXY_TAG)
            .put("server", server)
            .put("server_port", port)
            .put("uuid", uuid)
            .put("security", cipher)
            .put("alter_id", alterId.coerceAtLeast(0))

        if (tlsFlag == "tls" || tlsFlag == "1" || tlsFlag == "true") {
            val tls = JSONObject()
                .put("enabled", true)
                .put("server_name", sni.trim())
            if (fp.isNotBlank()) {
                tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", fp.trim()))
            }
            if (alpn.isNotBlank()) {
                val arr = JSONArray()
                alpn.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { arr.put(it) }
                if (arr.length() > 0) tls.put("alpn", arr)
            }
            if (isExplicitInsecure(json.optString("allowInsecure")) || isExplicitInsecure(json.optString("insecure"))) {
                tls.put("insecure", true)
            }
            out.put("tls", tls)
        }

        val transport = buildTransportObject(
            network = net,
            path = path,
            host = host,
            serviceName = path,
            headerType = headerType
        )
        if (transport != null) {
            out.put("transport", transport)
        }

        return out
    }

    private fun buildTrojanOutbound(config: ProxyConfig): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val password = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        if (password.isBlank()) {
            throw IllegalArgumentException("رمز عبور برای کانفیگ Trojan خالی است.")
        }

        val out = JSONObject()
            .put("type", "trojan")
            .put("tag", OUTBOUND_PROXY_TAG)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("password", password)

        val security = (params["security"] ?: config.security.ifBlank { "tls" }).lowercase().trim()
        if (security != "none") {
            out.put("tls", buildTlsObject(config.server, params, forceEnabled = true, isReality = (security == "reality")))
        }

        val network = (params["type"] ?: params["transport"] ?: config.network).lowercase().trim()
        val transport = buildTransportObject(
            network = network,
            path = params["path"].orEmpty().ifBlank { config.path },
            host = params["host"].orEmpty().ifBlank { config.hostHeader },
            serviceName = params["servicename"].orEmpty(),
            headerType = params["headertype"].orEmpty()
        )
        if (transport != null) {
            out.put("transport", transport)
        }

        return out
    }

    private fun buildShadowsocksOutbound(config: ProxyConfig): JSONObject {
        var methodAndPass = config.uuidOrPassword.trim()
        if (!methodAndPass.contains(":")) {
            val rawMain = config.rawUri.substringAfter("://", "").substringBefore("#").substringBefore("?")
            val userPart = if (rawMain.contains("@")) {
                rawMain.substringBeforeLast("@")
            } else {
                decodeBase64Flexible(rawMain)?.substringBeforeLast("@").orEmpty()
            }
            val decodedUser = decodeBase64Flexible(userPart) ?: decodeUrlSafe(userPart)
            if (decodedUser.contains(":")) {
                methodAndPass = decodedUser
            }
        }

        val colonIdx = methodAndPass.indexOf(':')
        if (colonIdx <= 0 || colonIdx >= methodAndPass.length - 1) {
            throw IllegalArgumentException("متد یا رمز کانفیگ Shadowsocks نامعتبر است.")
        }
        val method = methodAndPass.substring(0, colonIdx).trim()
        val password = methodAndPass.substring(colonIdx + 1)

        val out = JSONObject()
            .put("type", "shadowsocks")
            .put("tag", OUTBOUND_PROXY_TAG)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("method", method)
            .put("password", password)

        val params = extractQueryParams(config.rawUri)
        val pluginParam = params["plugin"].orEmpty().trim()
        if (pluginParam.isNotBlank()) {
            val pluginParts = pluginParam.split(";", limit = 2)
            val pluginName = pluginParts[0].trim()
            if (pluginName == "obfs-local" || pluginName == "v2ray-plugin") {
                out.put("plugin", pluginName)
                if (pluginParts.size > 1 && pluginParts[1].isNotBlank()) {
                    out.put("plugin_opts", pluginParts[1].trim())
                }
            }
        }

        return out
    }

    private fun buildHysteria2Outbound(config: ProxyConfig): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val password = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        if (password.isBlank()) {
            throw IllegalArgumentException("رمز عبور برای کانفیگ Hysteria2 خالی است.")
        }

        val out = JSONObject()
            .put("type", "hysteria2")
            .put("tag", OUTBOUND_PROXY_TAG)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("password", password)

        val upMbps = params["upmbps"]?.toIntOrNull()
        val downMbps = params["downmbps"]?.toIntOrNull()
        if (upMbps != null && upMbps > 0) out.put("up_mbps", upMbps)
        if (downMbps != null && downMbps > 0) out.put("down_mbps", downMbps)

        val obfs = params["obfs"].orEmpty().trim()
        val obfsPass = params["obfs-password"].orEmpty().trim()
        if (obfs.equals("salamander", ignoreCase = true) && obfsPass.isNotBlank()) {
            out.put(
                "obfs",
                JSONObject()
                    .put("type", "salamander")
                    .put("password", obfsPass)
            )
        }

        val tls = buildTlsObject(config.server, params, forceEnabled = true, isReality = false)
        if (!tls.has("alpn")) {
            tls.put("alpn", JSONArray().put("h3"))
        }
        out.put("tls", tls)

        return out
    }

    private fun buildTuicOutbound(config: ProxyConfig): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val userInfo = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        val colonIdx = userInfo.indexOf(':')
        val uuid = if (colonIdx > 0) userInfo.substring(0, colonIdx).trim() else userInfo
        val password = if (colonIdx > 0) userInfo.substring(colonIdx + 1).trim() else ""

        if (uuid.isBlank()) {
            throw IllegalArgumentException("شناسه UUID برای کانفیگ TUIC خالی است.")
        }

        val congestion = params["congestion_control"].orEmpty().ifBlank { "bbr" }.lowercase()
        val udpRelayMode = params["udp_relay_mode"].orEmpty().ifBlank { "native" }.lowercase()

        val out = JSONObject()
            .put("type", "tuic")
            .put("tag", OUTBOUND_PROXY_TAG)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("uuid", uuid)
            .put("password", password)
            .put("congestion_control", congestion)
            .put("udp_relay_mode", udpRelayMode)

        val tls = buildTlsObject(config.server, params, forceEnabled = true, isReality = false)
        if (!tls.has("alpn")) {
            tls.put("alpn", JSONArray().put("h3"))
        }
        out.put("tls", tls)

        return out
    }

    private fun buildTlsObject(
        serverFallback: String,
        params: Map<String, String>,
        forceEnabled: Boolean,
        isReality: Boolean
    ): JSONObject {
        val sni = params["sni"]
            ?: params["peer"]
            ?: params["servername"]
            ?: params["host"]
            ?: serverFallback

        val tls = JSONObject()
            .put("enabled", forceEnabled)
            .put("server_name", sni.trim().ifBlank { serverFallback.trim() })

        val alpn = params["alpn"].orEmpty().trim()
        if (alpn.isNotBlank() && !isReality) {
            val arr = JSONArray()
            alpn.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { arr.put(it) }
            if (arr.length() > 0) tls.put("alpn", arr)
        }

        val insecureFlag = params["allowinsecure"]
            ?: params["allow_insecure"]
            ?: params["insecure"]
            ?: ""
        if (!isReality && isExplicitInsecure(insecureFlag)) {
            tls.put("insecure", true)
        }

        val fp = params["fp"].orEmpty().trim()
        val pbk = params["pbk"].orEmpty().trim()
        val sid = params["sid"].orEmpty().trim()

        if (isReality) {
            if (pbk.isBlank()) {
                throw IllegalArgumentException("کلید عمومی Reality (pbk) در لینک یافت نشد.")
            }
            tls.put(
                "utls",
                JSONObject()
                    .put("enabled", true)
                    .put("fingerprint", fp.ifBlank { "chrome" })
            )
            val reality = JSONObject()
                .put("enabled", true)
                .put("public_key", pbk)
            if (sid.isNotBlank()) {
                reality.put("short_id", sid)
            }
            tls.put("reality", reality)
        } else if (fp.isNotBlank()) {
            tls.put(
                "utls",
                JSONObject()
                    .put("enabled", true)
                    .put("fingerprint", fp)
            )
        }

        return tls
    }

    private fun buildTransportObject(
        network: String,
        path: String,
        host: String,
        serviceName: String,
        headerType: String
    ): JSONObject? {
        return when (network.lowercase().trim()) {
            "ws", "websocket" -> {
                val ws = JSONObject()
                    .put("type", "ws")
                    .put("path", normalizeWsPath(path))
                if (host.isNotBlank()) {
                    ws.put("headers", JSONObject().put("Host", host.trim()))
                }
                ws
            }
            "grpc" -> {
                val sn = serviceName.ifBlank { path.trimStart('/') }.trim()
                if (sn.isBlank()) return null
                JSONObject()
                    .put("type", "grpc")
                    .put("service_name", sn)
            }
            "httpupgrade" -> {
                val hu = JSONObject()
                    .put("type", "httpupgrade")
                    .put("path", normalizeWsPath(path))
                if (host.isNotBlank()) {
                    hu.put("host", host.trim())
                }
                hu
            }
            "h2", "http" -> {
                val http = JSONObject()
                    .put("type", "http")
                    .put("path", normalizeWsPath(path))
                if (host.isNotBlank()) {
                    http.put("host", JSONArray().put(host.trim()))
                }
                http
            }
            "xhttp", "splithttp" -> {
                throw IllegalArgumentException("ترنسپورت XHTTP هنوز در هسته sing-box این نسخه پشتیبانی نمی‌شود. یک سرور TCP/Reality/WS/gRPC/Hy2 انتخاب کنید.")
            }
            "tcp", "raw", "udp", "quic", "" -> {
                if (headerType.equals("http", ignoreCase = true)) {
                    val http = JSONObject()
                        .put("type", "http")
                        .put("path", normalizeWsPath(path))
                    if (host.isNotBlank()) {
                        http.put("host", JSONArray().put(host.trim()))
                    }
                    http
                } else {
                    null
                }
            }
            else -> null
        }
    }

    private fun normalizeWsPath(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return "/"
        return if (cleaned.startsWith("/")) cleaned else "/$cleaned"
    }

    private fun isExplicitInsecure(flag: String): Boolean {
        val f = flag.trim().lowercase()
        return f == "1" || f == "true"
    }

    private fun extractUserInfo(rawUri: String): String {
        val withoutScheme = rawUri.substringAfter("://", "")
        val beforeHash = withoutScheme.substringBefore("#")
        val beforeQuery = beforeHash.substringBefore("?")
        if (!beforeQuery.contains("@")) return ""
        return beforeQuery.substringBeforeLast("@")
    }

    private fun extractQueryParams(rawUri: String): Map<String, String> {
        val withoutScheme = rawUri.substringAfter("://", "")
        val beforeHash = withoutScheme.substringBefore("#")
        if (!beforeHash.contains("?")) return emptyMap()
        val query = beforeHash.substringAfter("?")
        val map = mutableMapOf<String, String>()
        for (pair in query.split("&")) {
            if (pair.isBlank()) continue
            val kv = pair.split("=", limit = 2)
            val key = kv[0].trim().lowercase()
            val value = if (kv.size > 1) decodeUrlSafe(kv[1]) else ""
            if (key.isNotBlank()) map[key] = value
        }
        return map
    }

    private fun decodeUrlSafe(value: String): String {
        if (value.isBlank()) return ""
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }

    internal fun decodeBase64Flexible(input: String): String? {
        val clean = input.replace("\r", "").replace("\n", "").replace(" ", "").trim()
        if (clean.isEmpty()) return null
        val padded = when (clean.length % 4) {
            2 -> "$clean=="
            3 -> "$clean="
            else -> clean
        }
        return try {
            val std = padded.replace('-', '+').replace('_', '/')
            val bytes = try {
                Base64.decode(std, Base64.DEFAULT)
            } catch (_: Throwable) {
                java.util.Base64.getDecoder().decode(std)
            }
            if (bytes.isNotEmpty()) String(bytes, StandardCharsets.UTF_8) else null
        } catch (_: Throwable) {
            null
        }
    }
}
