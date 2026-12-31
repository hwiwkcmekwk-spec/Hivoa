package com.example.parser

import android.util.Base64
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import com.example.network.IpGeoResolver
import com.example.network.OfflineGeoDatabase
import com.example.util.FlagUtils
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID

object ConfigParser {

    // Matches any URI starting with supported proxy schemes regardless of surrounding text
    private val PROXY_URI_REGEX = Regex(
        """(?i)(vless|vmess|trojan|ss|hysteria2|hy2|tuic|anytls|wireguard|wg|awg|socks5|socks|ssh)://[^\s\r\n"'<>\u200B\u200C\u200D\uFEFF]+"""
    )

    /**
     * Universal Content Parser:
     * Extracts proxy configurations from:
     * 1. Raw multi-line proxy links (vless://, vmess://, trojan://, ss://, hy2://, tuic://)
     * 2. Formatted chat messages with Persian/Arabic/English text (Telegram, Rubika, WhatsApp)
     * 3. Whole or chunked Base64 subscriptions (standard AND URL-safe!)
     * 4. Clash YAML subscriptions (proxies: list)
     * 5. Sing-box / Xray JSON configurations (outbounds list)
     */
    fun parseContent(rawContent: String): List<ProxyConfig> {
        val cleaned = cleanHiddenCharacters(rawContent.trim())
        if (cleaned.isBlank()) return emptyList()

        // Guard against absurdly huge payloads freezing regex matching on mobile
        val bounded = if (cleaned.length > 2_500_000) cleaned.substring(0, 2_500_000) else cleaned
        val foundConfigs = mutableListOf<ProxyConfig>()

        // Pass 1: Direct Regex extraction from current text
        extractDirectMatches(bounded, foundConfigs)

        // Pass 2: Base64 Decoded Subscription Extraction (only if needed or if content looks encoded)
        val decodedText = trySmartBase64Decode(bounded)
        if (decodedText.isNotBlank() && decodedText != bounded) {
            extractDirectMatches(decodedText, foundConfigs)
        }

        // Pass 3: Line-by-line fallback & individual line base64 decoding
        if (foundConfigs.isEmpty()) {
            for (line in bounded.lineSequence()) {
                val lineTrim = line.trim()
                if (lineTrim.isBlank() || lineTrim.startsWith("#") || lineTrim.startsWith("//")) continue

                val singleConfig = parseUri(lineTrim)
                if (singleConfig != null) {
                    foundConfigs.add(singleConfig)
                } else if (!lineTrim.contains("://") && lineTrim.length >= 16 && isMostlyBase64(lineTrim)) {
                    val lineDecoded = decodeSafeBase64(lineTrim)
                    if (lineDecoded != null && lineDecoded.contains("://")) {
                        extractDirectMatches(lineDecoded, foundConfigs)
                    }
                }
            }
        }

        // Pass 4: Clash YAML / Sing-box JSON Outbound format parser
        if (foundConfigs.isEmpty()) {
            extractFromYamlOrJson(bounded, foundConfigs)
            if (decodedText.isNotBlank() && decodedText != bounded) {
                extractFromYamlOrJson(decodedText, foundConfigs)
            }
        }

        return foundConfigs.distinctBy { it.deduplicationKey }
    }

    private fun extractDirectMatches(text: String, output: MutableList<ProxyConfig>) {
        val matches = PROXY_URI_REGEX.findAll(text)
        for (match in matches) {
            val uriCandidate = match.value.trim().trimEnd(',', ';', '.', ')', ']', '}')
            val parsed = parseUri(uriCandidate)
            if (parsed != null) {
                output.add(parsed)
            }
        }
    }

    private fun isMostlyBase64(s: String): Boolean {
        if (s.length < 16) return false
        for (c in s) {
            if (!(c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '+' || c == '/' || c == '=' || c == '-' || c == '_')) {
                return false
            }
        }
        return true
    }

    /**
     * Decodes Base64 subscriptions handling standard (+/) and URL-safe (-_) variants,
     * plus missing padding and line wraps.
     */
    private fun trySmartBase64Decode(text: String): String {
        val noWhitespace = buildString(text.length.coerceAtMost(2_500_000)) {
            for (c in text) {
                if (c != '\r' && c != '\n' && c != ' ' && c != '\t') append(c)
            }
        }

        if (noWhitespace.length < 12 || !isMostlyBase64(noWhitespace)) return ""

        val decoded = decodeSafeBase64(noWhitespace)
        if (decoded != null && (decoded.contains("://") || decoded.contains("proxies:") || decoded.contains("\"outbounds\""))) {
            return decoded
        }
        return ""
    }

    /**
     * FIXED: Android's Base64.URL_SAFE flag REJECTS '+' and '/' characters!
     * Always attempt standard Base64 first, then fall back to URL-safe after normalizing.
     */
    fun decodeSafeBase64(str: String): String? {
        val clean = str.replace("\r", "")
            .replace("\n", "")
            .replace(" ", "")
            .replace("\t", "")
            .trim()
        if (clean.isEmpty()) return null

        val padded = when (clean.length % 4) {
            2 -> "$clean=="
            3 -> "$clean="
            else -> clean
        }

        // Attempt 1: Standard Base64 (accepts + and /)
        try {
            val stdNormalized = padded.replace('-', '+').replace('_', '/')
            val bytes = Base64.decode(stdNormalized, Base64.DEFAULT)
            if (bytes.isNotEmpty()) {
                return String(bytes, StandardCharsets.UTF_8)
            }
        } catch (_: Exception) {}

        // Attempt 2: URL-safe Base64 (accepts - and _)
        try {
            val urlNormalized = padded.replace('+', '-').replace('/', '_')
            val bytes = Base64.decode(urlNormalized, Base64.URL_SAFE or Base64.NO_WRAP)
            if (bytes.isNotEmpty()) {
                return String(bytes, StandardCharsets.UTF_8)
            }
        } catch (_: Exception) {}

        // Attempt 3: Java Base64 fallback (unpadded tolerant)
        try {
            val std = clean.replace('-', '+').replace('_', '/').trimEnd('=')
            val bytes = Base64.decode(std, Base64.NO_PADDING or Base64.NO_WRAP)
            if (bytes.isNotEmpty()) {
                return String(bytes, StandardCharsets.UTF_8)
            }
        } catch (_: Exception) {}

        return null
    }

    /**
     * Safely updates the remark/title inside a proxy URI WITHOUT corrupting Base64 vmess:// links!
     */
    fun updateRemarkInUri(config: ProxyConfig, newName: String): String {
        val raw = config.rawUri.trim()
        if (raw.isBlank()) return raw

        // VMess stores its remark in the JSON "ps" field; appending #... breaks v2rayNG / Hiddify!
        if (config.protocol == ProtocolType.VMESS && raw.startsWith("vmess://", ignoreCase = true)) {
            val b64Part = raw.substringAfter("vmess://").substringBefore("#").trim()
            val decoded = decodeSafeBase64(b64Part)
            if (!decoded.isNullOrBlank()) {
                try {
                    val json = JSONObject(decoded)
                    json.put("ps", newName)
                    val reEncoded = Base64.encodeToString(
                        json.toString().toByteArray(StandardCharsets.UTF_8),
                        Base64.NO_WRAP
                    )
                    return "vmess://$reEncoded"
                } catch (_: Exception) {}
            }
            return raw
        }

        // For VLESS, Trojan, Shadowsocks, Hysteria2, TUIC: update fragment after #
        val baseUri = if (raw.contains("#")) raw.substringBeforeLast("#") else raw
        val encodedRemark = try {
            URLEncoder.encode(newName, "UTF-8").replace("+", "%20")
        } catch (_: Exception) {
            newName
        }
        return "$baseUri#$encodedRemark"
    }

    fun parseUri(uriString: String): ProxyConfig? {
        val trimmed = uriString.trim()
        return when {
            trimmed.startsWith("vless://", ignoreCase = true) -> parseVless(trimmed)
            trimmed.startsWith("vmess://", ignoreCase = true) -> parseVmess(trimmed)
            trimmed.startsWith("trojan://", ignoreCase = true) -> parseTrojan(trimmed)
            trimmed.startsWith("ss://", ignoreCase = true) -> parseShadowsocks(trimmed)
            trimmed.startsWith("hysteria2://", ignoreCase = true) || trimmed.startsWith("hy2://", ignoreCase = true) -> parseHysteria2(trimmed)
            trimmed.startsWith("tuic://", ignoreCase = true) -> parseTuic(trimmed)
            trimmed.startsWith("anytls://", ignoreCase = true) -> parseAnyTls(trimmed)
            trimmed.startsWith("wireguard://", ignoreCase = true) ||
                trimmed.startsWith("wg://", ignoreCase = true) ||
                trimmed.startsWith("awg://", ignoreCase = true) -> parseWireGuard(trimmed)
            trimmed.startsWith("socks5://", ignoreCase = true) ||
                trimmed.startsWith("socks://", ignoreCase = true) -> parseSocks(trimmed)
            trimmed.startsWith("ssh://", ignoreCase = true) -> parseSsh(trimmed)
            else -> null
        }
    }

    private fun parseWireGuard(rawUri: String): ProxyConfig? {
        return try {
            val scheme = rawUri.substringBefore("://").lowercase()
            val (userInfo, host, port, queryMap, remark) = parseCustomUri(rawUri, scheme, 51820) ?: return null
            if (host.isBlank() || port !in 1..65535) return null
            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, "", "")
            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "WG-$host:$port" },
                protocol = ProtocolType.WIREGUARD,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = userInfo,
                security = if (scheme == "awg") "amneziawg" else "noise",
                network = "udp",
                path = queryMap["address"].orEmpty(),
                sni = queryMap["publickey"].orEmpty().ifBlank { queryMap["pbk"].orEmpty() },
                hostHeader = queryMap["reserved"].orEmpty(),
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseSocks(rawUri: String): ProxyConfig? {
        return try {
            val scheme = rawUri.substringBefore("://").lowercase()
            val (userInfo, host, port, _, remark) = parseCustomUri(rawUri, scheme, 1080) ?: return null
            if (host.isBlank() || port !in 1..65535) return null
            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, "", "")
            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "SOCKS-$host:$port" },
                protocol = ProtocolType.SOCKS,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = userInfo,
                security = "none",
                network = "tcp",
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseSsh(rawUri: String): ProxyConfig? {
        return try {
            val (userInfo, host, port, _, remark) = parseCustomUri(rawUri, "ssh", 22) ?: return null
            if (host.isBlank() || port !in 1..65535) return null
            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, "", "")
            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "SSH-$host:$port" },
                protocol = ProtocolType.SSH,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = userInfo,
                security = "ssh",
                network = "tcp",
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseVless(rawUri: String): ProxyConfig? {
        return try {
            val (userInfo, host, port, queryMap, remark) = parseCustomUri(rawUri, "vless", 443) ?: return null
            if (host.isBlank() || port !in 1..65535) return null

            val security = queryMap["security"] ?: "none"
            val network = queryMap["type"] ?: queryMap["transport"] ?: "tcp"
            val path = queryMap["path"] ?: queryMap["servicename"] ?: ""
            val sni = queryMap["sni"] ?: queryMap["peer"] ?: ""
            val hostHeader = queryMap["host"] ?: ""

            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, sni, hostHeader)

            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "VLESS-$host:$port" },
                protocol = ProtocolType.VLESS,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = userInfo,
                security = security,
                network = network,
                path = path,
                sni = sni,
                hostHeader = hostHeader,
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseVmess(rawUri: String): ProxyConfig? {
        return try {
            val withoutScheme = rawUri.substringAfter("://").trim()
            val b64Part = withoutScheme.substringBefore("#").trim()
            val decodedJson = decodeSafeBase64(b64Part) ?: return null
            val json = JSONObject(decodedJson)

            val host = json.optString("add").ifBlank { json.optString("host") }.trim()
            if (host.isBlank()) return null
            val port = json.optString("port").toIntOrNull() ?: json.optInt("port", 443)
            if (port !in 1..65535) return null

            val fragmentRemark = decodeFragment(withoutScheme.substringAfter("#", ""))
            val remark = json.optString("ps").ifBlank { fragmentRemark }.ifBlank { "VMess-$host:$port" }
            val id = json.optString("id")
            val net = json.optString("net", "tcp").ifBlank { "tcp" }
            val tls = json.optString("tls", "none").ifBlank { "none" }
            val path = json.optString("path", "")
            val sni = json.optString("sni", "")
            val hostHeader = json.optString("host", "")

            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, sni, hostHeader)

            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark,
                protocol = ProtocolType.VMESS,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = id,
                security = tls,
                network = net,
                path = path,
                sni = sni,
                hostHeader = hostHeader,
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseTrojan(rawUri: String): ProxyConfig? {
        return try {
            val (password, host, port, queryMap, remark) = parseCustomUri(rawUri, "trojan", 443) ?: return null
            if (host.isBlank() || port !in 1..65535) return null

            val security = queryMap["security"] ?: "tls"
            val network = queryMap["type"] ?: queryMap["transport"] ?: "tcp"
            val path = queryMap["path"] ?: queryMap["servicename"] ?: ""
            val sni = queryMap["sni"] ?: queryMap["peer"] ?: ""
            val hostHeader = queryMap["host"] ?: ""

            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, sni, hostHeader)

            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "Trojan-$host:$port" },
                protocol = ProtocolType.TROJAN,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = password,
                security = security,
                network = network,
                path = path,
                sni = sni,
                hostHeader = hostHeader,
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseShadowsocks(rawUri: String): ProxyConfig? {
        return try {
            val withoutScheme = rawUri.substringAfter("://")
            val fragment = withoutScheme.substringAfter("#", "")
            val remark = decodeFragment(fragment)
            val mainPart = withoutScheme.substringBefore("#")

            var server = ""
            var port = 8388
            var methodAndPassword = ""

            if (mainPart.contains("@")) {
                val split = mainPart.split("@", limit = 2)
                val userPart = split[0]
                val hostPort = split[1].substringBefore("?").substringBefore("/")
                methodAndPassword = decodeSafeBase64(userPart) ?: decodeFragment(userPart)
                val (parsedHost, parsedPort) = splitHostPort(hostPort, 8388)
                server = parsedHost
                port = parsedPort
            } else {
                val decoded = decodeSafeBase64(mainPart.substringBefore("?"))
                if (decoded != null && decoded.contains("@")) {
                    val split = decoded.split("@", limit = 2)
                    methodAndPassword = split[0]
                    val hostPort = split[1].substringBefore("?").substringBefore("/")
                    val (parsedHost, parsedPort) = splitHostPort(hostPort, 8388)
                    server = parsedHost
                    port = parsedPort
                }
            }

            if (server.isBlank() || port !in 1..65535) return null

            val (finalCode, finalName, finalFlag) = inferGeo(remark, server, "", "")

            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "SS-$server:$port" },
                protocol = ProtocolType.SHADOWSOCKS,
                server = server,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = methodAndPassword,
                security = "ss",
                network = "tcp",
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseHysteria2(rawUri: String): ProxyConfig? {
        return try {
            val prefix = if (rawUri.startsWith("hysteria2://", ignoreCase = true)) "hysteria2" else "hy2"
            val (pass, host, port, queryMap, remark) = parseCustomUri(rawUri, prefix, 443) ?: return null
            if (host.isBlank() || port !in 1..65535) return null

            val sni = queryMap["sni"] ?: ""
            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, sni, "")

            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "Hy2-$host:$port" },
                protocol = ProtocolType.HYSTERIA2,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = pass,
                security = "tls",
                network = "udp",
                sni = sni,
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseTuic(rawUri: String): ProxyConfig? {
        return try {
            val (pass, host, port, queryMap, remark) = parseCustomUri(rawUri, "tuic", 8443) ?: return null
            if (host.isBlank() || port !in 1..65535) return null

            val sni = queryMap["sni"] ?: ""
            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, sni, "")

            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "TUIC-$host:$port" },
                protocol = ProtocolType.TUIC,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = pass,
                security = "tls",
                network = "udp",
                sni = sni,
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseAnyTls(rawUri: String): ProxyConfig? {
        return try {
            val (password, host, port, queryMap, remark) = parseCustomUri(rawUri, "anytls", 443) ?: return null
            if (host.isBlank() || port !in 1..65535) return null

            val sni = queryMap["sni"] ?: queryMap["peer"] ?: ""
            val (finalCode, finalName, finalFlag) = inferGeo(remark, host, sni, "")

            ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = remark.ifBlank { "AnyTLS-$host:$port" },
                protocol = ProtocolType.ANYTLS,
                server = host,
                port = port,
                rawUri = rawUri,
                uuidOrPassword = password,
                security = "tls",
                network = "tcp",
                sni = sni,
                countryCode = finalCode,
                countryName = finalName,
                flagEmoji = finalFlag
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun inferGeo(remark: String, host: String, sni: String, hostHeader: String): Triple<String, String, String> {
        // Never trust fake/random flag emojis from public subscription remarks!
        // Real IP geolocation runs immediately after import and fills verified flag + city + ISP.
        if (OfflineGeoDatabase.isCdnOrAnycast(host)) {
            return Triple("CDN", "کلادفلر CDN", "☁️")
        }
        return Triple("", "", "🌐")
    }

    private data class ParsedUriComponents(
        val userInfo: String,
        val host: String,
        val port: Int,
        val queryParams: Map<String, String>,
        val remark: String
    )

    /**
     * Handles IPv4, domain, AND bracketed IPv6 hosts like `[2606:4700::1]:443`.
     */
    private fun splitHostPort(hostPortRaw: String, defaultPort: Int): Pair<String, Int> {
        val hp = hostPortRaw.trim().substringBefore("/")
        if (hp.startsWith("[")) {
            val closing = hp.indexOf(']')
            if (closing > 1) {
                val host = hp.substring(1, closing).trim()
                val portPart = hp.substring(closing + 1)
                val port = if (portPart.startsWith(":")) portPart.substring(1).toIntOrNull() ?: defaultPort else defaultPort
                return host to port
            }
        }
        val lastColon = hp.lastIndexOf(':')
        return if (lastColon > 0 && hp.indexOf(':') == lastColon) {
            val host = hp.substring(0, lastColon).trim()
            val port = hp.substring(lastColon + 1).toIntOrNull() ?: defaultPort
            host to port
        } else {
            hp.trim() to defaultPort
        }
    }

    private fun parseCustomUri(rawUri: String, scheme: String, defaultPort: Int): ParsedUriComponents? {
        val withoutScheme = rawUri.substringAfter("://", "")
        if (withoutScheme.isBlank()) return null

        val fragment = if (withoutScheme.contains("#")) withoutScheme.substringAfter("#") else ""
        val remark = decodeFragment(fragment)

        val beforeHash = withoutScheme.substringBefore("#")
        val beforeQuery = beforeHash.substringBefore("?")
        val queryString = if (beforeHash.contains("?")) beforeHash.substringAfter("?") else ""

        val queryMap = mutableMapOf<String, String>()
        if (queryString.isNotBlank()) {
            for (param in queryString.split("&")) {
                val kv = param.split("=", limit = 2)
                if (kv.isNotEmpty()) {
                    val k = kv[0].lowercase()
                    val v = if (kv.size > 1) decodeFragment(kv[1]) else ""
                    queryMap[k] = v
                }
            }
        }

        var userInfo = ""
        var hostPort = beforeQuery
        if (beforeQuery.contains("@")) {
            val lastAt = beforeQuery.lastIndexOf('@')
            userInfo = beforeQuery.substring(0, lastAt)
            hostPort = beforeQuery.substring(lastAt + 1)
        }

        val (host, port) = splitHostPort(hostPort, defaultPort)

        return ParsedUriComponents(
            userInfo = userInfo,
            host = host,
            port = port,
            queryParams = queryMap,
            remark = remark
        )
    }

    /**
     * Extracts proxies from Sing-box / Xray JSON outbounds OR Clash YAML `proxies:` blocks.
     */
    private fun extractFromYamlOrJson(text: String, output: MutableList<ProxyConfig>) {
        // 1. JSON outbounds
        try {
            val trimmed = text.trim()
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                val json = JSONObject(trimmed)
                val outbounds = json.optJSONArray("outbounds")
                if (outbounds != null) {
                    for (i in 0 until outbounds.length()) {
                        val outbound = outbounds.optJSONObject(i) ?: continue
                        val proto = outbound.optString("type").ifBlank { outbound.optString("protocol") }
                        val server = outbound.optString("server")
                        val port = outbound.optInt("server_port", outbound.optInt("port", 443))
                        val tag = outbound.optString("tag")
                        if (server.isNotBlank() && port in 1..65535) {
                            val protocolType = when (proto.lowercase()) {
                                "vless" -> ProtocolType.VLESS
                                "vmess" -> ProtocolType.VMESS
                                "trojan" -> ProtocolType.TROJAN
                                "shadowsocks", "ss" -> ProtocolType.SHADOWSOCKS
                                "hysteria2", "hy2" -> ProtocolType.HYSTERIA2
                                "tuic" -> ProtocolType.TUIC
                                "anytls" -> ProtocolType.ANYTLS
                                "wireguard", "wg" -> ProtocolType.WIREGUARD
                                "socks", "socks5" -> ProtocolType.SOCKS
                                "ssh" -> ProtocolType.SSH
                                else -> continue
                            }
                            val (code, name, flag) = inferGeo(tag, server, "", "")
                            val uuid = outbound.optString("uuid").ifBlank { outbound.optString("password") }
                            val uri = if (uuid.isNotBlank()) "${proto.lowercase()}://$uuid@$server:$port#$tag" else "${proto.lowercase()}://$server:$port#$tag"
                            output.add(
                                ProxyConfig(
                                    id = UUID.randomUUID().toString(),
                                    name = tag.ifBlank { "$proto-$server" },
                                    protocol = protocolType,
                                    server = server,
                                    port = port,
                                    rawUri = uri,
                                    uuidOrPassword = uuid,
                                    countryCode = code,
                                    countryName = name,
                                    flagEmoji = flag
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. Clash YAML basic parser (matches inline flow objects `{name: ..., type: ..., server: ..., port: ...}`)
        if (output.isEmpty() && text.contains("proxies:")) {
            try {
                val flowRegex = Regex("""\{[^}]*server\s*:\s*[^,}]+[^}]*}""")
                for (m in flowRegex.findAll(text)) {
                    val block = m.value
                    val type = extractYamlField(block, "type")?.lowercase() ?: continue
                    val server = extractYamlField(block, "server") ?: continue
                    val port = extractYamlField(block, "port")?.toIntOrNull() ?: continue
                    val name = extractYamlField(block, "name") ?: "$type-$server"
                    val pass = extractYamlField(block, "uuid") ?: extractYamlField(block, "password") ?: ""
                    val net = extractYamlField(block, "network") ?: "tcp"
                    val tls = if (extractYamlField(block, "tls").equals("true", true)) "tls" else "none"
                    val sni = extractYamlField(block, "servername") ?: extractYamlField(block, "sni") ?: ""

                    val protocolType = when (type) {
                        "vless" -> ProtocolType.VLESS
                        "vmess" -> ProtocolType.VMESS
                        "trojan" -> ProtocolType.TROJAN
                        "ss", "shadowsocks" -> ProtocolType.SHADOWSOCKS
                        "hysteria2", "hy2" -> ProtocolType.HYSTERIA2
                        "tuic" -> ProtocolType.TUIC
                        "anytls" -> ProtocolType.ANYTLS
                        else -> continue
                    }
                    val (code, countryName, flag) = inferGeo(name, server, sni, "")
                    val uri = "$type://$pass@$server:$port?security=$tls&type=$net${if (sni.isNotBlank()) "&sni=$sni" else ""}#$name"
                    output.add(
                        ProxyConfig(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            protocol = protocolType,
                            server = server,
                            port = port,
                            rawUri = uri,
                            uuidOrPassword = pass,
                            security = tls,
                            network = net,
                            sni = sni,
                            countryCode = code,
                            countryName = countryName,
                            flagEmoji = flag
                        )
                    )
                }
            } catch (_: Exception) {}
        }
    }

    private fun extractYamlField(block: String, key: String): String? {
        val regex = Regex("""\b$key\s*:\s*("([^"]*)"|'([^']*)'|([^,}\r\n]+))""")
        val m = regex.find(block) ?: return null
        return (m.groupValues[2].ifBlank { m.groupValues[3] }.ifBlank { m.groupValues[4] }).trim().takeIf { it.isNotBlank() }
    }

    private fun decodeFragment(fragment: String?): String {
        if (fragment.isNullOrBlank()) return ""
        return try {
            URLDecoder.decode(fragment, "UTF-8")
        } catch (_: Exception) {
            fragment
        }
    }

    private fun cleanHiddenCharacters(str: String): String {
        return str.replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\uFEFF", "")
    }
}
