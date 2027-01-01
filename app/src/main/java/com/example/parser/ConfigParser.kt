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
     * Extracts proxies from sing-box JSON outbounds, Xray JSON outbounds, OR Clash YAML `proxies:` blocks,
     * preserving TLS/transport/SNI/path/Reality metadata inside [ProxyConfig.rawOutboundJson].
     */
    private fun extractFromYamlOrJson(text: String, output: MutableList<ProxyConfig>) {
        // 1. sing-box & Xray JSON outbounds
        try {
            val trimmed = text.trim()
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                val json = JSONObject(trimmed)
                val outbounds = json.optJSONArray("outbounds")
                if (outbounds != null) {
                    for (i in 0 until outbounds.length()) {
                        val outbound = outbounds.optJSONObject(i) ?: continue
                        val parsed = parseJsonOutboundToProxy(outbound) ?: continue
                        output.add(parsed)
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. Clash YAML parser (both inline flow `{...}` and standard multi-line block `- ...` entries)
        if (output.isEmpty() && text.contains("proxies:")) {
            try {
                val flowRegex = Regex("""\{[^}]*server\s*:\s*[^,}]+[^}]*}""")
                val blocks = flowRegex.findAll(text).map { it.value }.toList().ifEmpty {
                    extractClashYamlProxyBlocks(text)
                }
                for (block in blocks) {
                    val type = extractYamlField(block, "type")?.lowercase() ?: continue
                    val server = extractYamlField(block, "server") ?: continue
                    val port = extractYamlField(block, "port")?.toIntOrNull() ?: continue
                    if (server.isBlank() || port !in 1..65535) continue
                    val name = extractYamlField(block, "name") ?: "$type-$server"
                    val pass = extractYamlField(block, "uuid") ?: extractYamlField(block, "password") ?: ""
                    val cipher = extractYamlField(block, "cipher") ?: extractYamlField(block, "encryption") ?: "auto"
                    val net = (extractYamlField(block, "network") ?: "tcp").lowercase()
                    val tlsField = extractYamlField(block, "tls")
                    val tlsEnabled = tlsField.equals("true", true) ||
                        (!tlsField.equals("false", true) && (type == "trojan" || type == "hysteria2" || type == "hy2" || type == "tuic" || type == "anytls"))
                    val sni = extractYamlField(block, "servername") ?: extractYamlField(block, "sni") ?: ""
                    val fp = extractYamlField(block, "client-fingerprint") ?: extractYamlField(block, "fp") ?: ""
                    val flow = extractYamlField(block, "flow") ?: ""
                    val skipCert = extractYamlField(block, "skip-cert-verify").equals("true", true)
                    val path = extractYamlField(block, "path") ?: ""
                    val hostHeader = extractYamlField(block, "Host") ?: extractYamlField(block, "host") ?: ""
                    val serviceName = extractYamlField(block, "grpc-service-name") ?: ""
                    val pbk = extractYamlField(block, "public-key") ?: ""
                    val sid = extractYamlField(block, "short-id") ?: ""
                    val security = when {
                        pbk.isNotBlank() -> "reality"
                        tlsEnabled -> "tls"
                        else -> "none"
                    }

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

                    val sb = JSONObject()
                        .put("type", protocolType.singBoxType())
                        .put("tag", "proxy")
                        .put("server", server)
                        .put("server_port", port)

                    when (protocolType) {
                        ProtocolType.VLESS -> {
                            if (pass.isBlank()) continue
                            sb.put("uuid", pass)
                            if (flow.isNotBlank()) sb.put("flow", flow)
                        }
                        ProtocolType.VMESS -> {
                            if (pass.isBlank()) continue
                            sb.put("uuid", pass)
                            sb.put("security", cipher)
                            sb.put("alter_id", extractYamlField(block, "alterId")?.toIntOrNull() ?: 0)
                        }
                        ProtocolType.TROJAN, ProtocolType.HYSTERIA2, ProtocolType.ANYTLS -> {
                            if (pass.isBlank()) continue
                            sb.put("password", pass)
                        }
                        ProtocolType.SHADOWSOCKS -> {
                            if (pass.isBlank() || cipher == "auto") continue
                            sb.put("method", cipher)
                            sb.put("password", pass)
                        }
                        ProtocolType.TUIC -> {
                            if (pass.isBlank()) continue
                            val uuid = extractYamlField(block, "uuid") ?: pass
                            val pwd = extractYamlField(block, "password") ?: ""
                            sb.put("uuid", uuid)
                            sb.put("password", pwd)
                            sb.put("congestion_control", extractYamlField(block, "congestion-controller") ?: "bbr")
                            sb.put("udp_relay_mode", extractYamlField(block, "udp-relay-mode") ?: "native")
                        }
                        else -> continue
                    }

                    if (security == "tls" || security == "reality") {
                        val tlsObj = JSONObject().put("enabled", true)
                        if (sni.isNotBlank()) tlsObj.put("server_name", sni)
                        if (skipCert && security != "reality") tlsObj.put("insecure", true)
                        if (fp.isNotBlank()) {
                            tlsObj.put("utls", JSONObject().put("enabled", true).put("fingerprint", fp))
                        }
                        if (security == "reality") {
                            val realityObj = JSONObject()
                                .put("enabled", true)
                                .put("public_key", pbk)
                            if (sid.isNotBlank()) realityObj.put("short_id", sid)
                            tlsObj.put("reality", realityObj)
                        }
                        sb.put("tls", tlsObj)
                    }

                    val transportObj = buildSingBoxTransportFromFields(net, path, hostHeader, serviceName)
                    if (transportObj != null) {
                        sb.put("transport", transportObj)
                    }

                    val (code, countryName, flag) = inferGeo(name, server, sni, "")
                    val uri = "$type://$pass@$server:$port?security=$security&type=$net" +
                        (if (sni.isNotBlank()) "&sni=$sni" else "") +
                        (if (path.isNotBlank()) "&path=${java.net.URLEncoder.encode(path, "UTF-8")}" else "") +
                        (if (pbk.isNotBlank()) "&pbk=$pbk" else "") +
                        (if (sid.isNotBlank()) "&sid=$sid" else "") +
                        "#$name"

                    output.add(
                        ProxyConfig(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            protocol = protocolType,
                            server = server,
                            port = port,
                            rawUri = uri,
                            uuidOrPassword = pass,
                            security = security,
                            network = net,
                            path = path,
                            sni = sni,
                            hostHeader = hostHeader,
                            countryCode = code,
                            countryName = countryName,
                            flagEmoji = flag,
                            rawOutboundJson = sb.toString()
                        )
                    )
                }
            } catch (_: Exception) {}
        }
    }

    private fun parseJsonOutboundToProxy(outbound: JSONObject): ProxyConfig? {
        val rawType = outbound.optString("type").ifBlank { outbound.optString("protocol") }.lowercase()
        val protocolType = when (rawType) {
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
            else -> return null
        }

        // Case A: Native sing-box outbound JSON (has `server` + `server_port`)
        if (outbound.has("server") && (outbound.has("server_port") || outbound.has("port"))) {
            val server = outbound.optString("server").trim()
            val port = outbound.optInt("server_port", outbound.optInt("port", 443))
            if (server.isBlank() || port !in 1..65535) return null
            val tag = outbound.optString("tag").ifBlank { "$rawType-$server" }
            val uuid = outbound.optString("uuid").ifBlank { outbound.optString("password") }
            val tlsObj = outbound.optJSONObject("tls")
            val isReality = tlsObj?.optJSONObject("reality")?.optBoolean("enabled", false) == true
            val security = when {
                isReality -> "reality"
                tlsObj?.optBoolean("enabled", false) == true -> "tls"
                else -> "none"
            }
            val sni = tlsObj?.optString("server_name").orEmpty()
            val transObj = outbound.optJSONObject("transport")
            val network = transObj?.optString("type").orEmpty().ifBlank { "tcp" }
            val path = transObj?.optString("path").orEmpty().ifBlank { transObj?.optString("service_name").orEmpty() }
            val hostHeader = transObj?.optJSONObject("headers")?.optString("Host").orEmpty()
                .ifBlank { transObj?.optString("host").orEmpty() }
            val (code, name, flag) = inferGeo(tag, server, sni, "")
            val uri = if (uuid.isNotBlank()) "$rawType://$uuid@$server:$port#$tag" else "$rawType://$server:$port#$tag"
            return ProxyConfig(
                id = UUID.randomUUID().toString(),
                name = tag,
                protocol = protocolType,
                server = server,
                port = port,
                rawUri = uri,
                uuidOrPassword = uuid,
                security = security,
                network = network,
                path = path,
                sni = sni,
                hostHeader = hostHeader,
                countryCode = code,
                countryName = name,
                flagEmoji = flag,
                rawOutboundJson = outbound.toString()
            )
        }

        // Case B: Xray outbound JSON (uses `settings.vnext` or `settings.servers` + `streamSettings`)
        val settingsObj = outbound.optJSONObject("settings") ?: return null
        val stream = outbound.optJSONObject("streamSettings")
        val tag = outbound.optString("tag").ifBlank { "$rawType-xray" }
        var server = ""
        var port = 0
        var credential = ""
        val sb = JSONObject().put("type", protocolType.singBoxType()).put("tag", "proxy")

        when (protocolType) {
            ProtocolType.VLESS, ProtocolType.VMESS -> {
                val vnext = settingsObj.optJSONArray("vnext")?.optJSONObject(0) ?: return null
                server = vnext.optString("address").trim()
                port = vnext.optInt("port", 0)
                val user = vnext.optJSONArray("users")?.optJSONObject(0) ?: return null
                credential = user.optString("id").trim()
                if (server.isBlank() || port !in 1..65535 || credential.isBlank()) return null
                sb.put("server", server).put("server_port", port).put("uuid", credential)
                if (protocolType == ProtocolType.VLESS) {
                    val flow = user.optString("flow").trim()
                    if (flow.isNotBlank()) sb.put("flow", flow)
                } else {
                    sb.put("security", user.optString("security").ifBlank { "auto" })
                    sb.put("alter_id", user.optInt("alterId", 0))
                }
            }
            ProtocolType.TROJAN, ProtocolType.SHADOWSOCKS -> {
                val srv = settingsObj.optJSONArray("servers")?.optJSONObject(0) ?: return null
                server = srv.optString("address").trim()
                port = srv.optInt("port", 0)
                credential = srv.optString("password").trim()
                if (server.isBlank() || port !in 1..65535 || credential.isBlank()) return null
                sb.put("server", server).put("server_port", port).put("password", credential)
                if (protocolType == ProtocolType.SHADOWSOCKS) {
                    val method = srv.optString("method").trim()
                    if (method.isBlank()) return null
                    sb.put("method", method)
                }
            }
            else -> return null
        }

        val net = stream?.optString("network").orEmpty().lowercase().ifBlank { "tcp" }
        val rawSec = stream?.optString("security").orEmpty().lowercase().ifBlank { "none" }
        var sni = ""
        var path = ""
        var hostHeader = ""

        if (rawSec == "tls" || rawSec == "reality") {
            val secCfg = stream?.optJSONObject(if (rawSec == "reality") "realitySettings" else "tlsSettings")
            sni = secCfg?.optString("serverName").orEmpty()
            val fp = secCfg?.optString("fingerprint").orEmpty()
            val tlsObj = JSONObject().put("enabled", true)
            if (sni.isNotBlank()) tlsObj.put("server_name", sni)
            if (fp.isNotBlank()) tlsObj.put("utls", JSONObject().put("enabled", true).put("fingerprint", fp))
            if (rawSec == "reality") {
                val pbk = secCfg?.optString("publicKey").orEmpty()
                if (pbk.isBlank()) return null
                val sid = secCfg?.optString("shortId").orEmpty()
                val realityObj = JSONObject().put("enabled", true).put("public_key", pbk)
                if (sid.isNotBlank()) realityObj.put("short_id", sid)
                tlsObj.put("reality", realityObj)
            } else if (secCfg?.optBoolean("allowInsecure", false) == true) {
                tlsObj.put("insecure", true)
            }
            sb.put("tls", tlsObj)
        }

        when (net) {
            "ws" -> {
                val ws = stream?.optJSONObject("wsSettings")
                path = ws?.optString("path").orEmpty()
                hostHeader = ws?.optJSONObject("headers")?.optString("Host").orEmpty()
            }
            "grpc" -> {
                val grpc = stream?.optJSONObject("grpcSettings")
                path = grpc?.optString("serviceName").orEmpty()
            }
            "httpupgrade" -> {
                val hu = stream?.optJSONObject("httpupgradeSettings")
                path = hu?.optString("path").orEmpty()
                hostHeader = hu?.optString("host").orEmpty()
            }
        }
        buildSingBoxTransportFromFields(net, path, hostHeader, path)?.let { sb.put("transport", it) }

        val (code, name, flag) = inferGeo(tag, server, sni, "")
        val uri = "$rawType://$credential@$server:$port?security=$rawSec&type=$net" +
            (if (sni.isNotBlank()) "&sni=$sni" else "") +
            "#$tag"
        return ProxyConfig(
            id = UUID.randomUUID().toString(),
            name = tag,
            protocol = protocolType,
            server = server,
            port = port,
            rawUri = uri,
            uuidOrPassword = credential,
            security = rawSec,
            network = net,
            path = path,
            sni = sni,
            hostHeader = hostHeader,
            countryCode = code,
            countryName = name,
            flagEmoji = flag,
            rawOutboundJson = sb.toString()
        )
    }

    private fun buildSingBoxTransportFromFields(
        network: String,
        path: String,
        hostHeader: String,
        serviceName: String
    ): JSONObject? {
        return when (network.lowercase().trim()) {
            "ws", "websocket" -> JSONObject()
                .put("type", "ws")
                .put("path", if (path.startsWith("/")) path else "/${path.trim()}")
                .apply {
                    if (hostHeader.isNotBlank()) put("headers", JSONObject().put("Host", hostHeader.trim()))
                }
            "grpc" -> {
                val sn = serviceName.ifBlank { path.trimStart('/') }.trim()
                if (sn.isBlank()) null else JSONObject().put("type", "grpc").put("service_name", sn)
            }
            "httpupgrade" -> JSONObject()
                .put("type", "httpupgrade")
                .put("path", if (path.startsWith("/")) path else "/${path.trim()}")
                .apply {
                    if (hostHeader.isNotBlank()) put("host", hostHeader.trim())
                }
            else -> null
        }
    }

    private fun ProtocolType.singBoxType(): String = when (this) {
        ProtocolType.VLESS -> "vless"
        ProtocolType.VMESS -> "vmess"
        ProtocolType.TROJAN -> "trojan"
        ProtocolType.SHADOWSOCKS -> "shadowsocks"
        ProtocolType.HYSTERIA2 -> "hysteria2"
        ProtocolType.TUIC -> "tuic"
        ProtocolType.ANYTLS -> "anytls"
        ProtocolType.WIREGUARD -> "wireguard"
        ProtocolType.SOCKS -> "socks"
        ProtocolType.SSH -> "ssh"
        ProtocolType.OTHER -> "direct"
    }

    private fun extractClashYamlProxyBlocks(text: String): List<String> {
        val lines = text.lines()
        val startIndex = lines.indexOfFirst { it.trimStart().startsWith("proxies:") }
        if (startIndex == -1) return emptyList()
        val blocks = mutableListOf<String>()
        val current = StringBuilder()
        var entryIndent = -1
        for (i in (startIndex + 1) until lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val indent = line.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            // Next top-level YAML section ends `proxies:`
            if (indent == 0 && !trimmed.startsWith("-")) break
            if (trimmed.startsWith("- ") && (entryIndent == -1 || indent == entryIndent)) {
                entryIndent = indent
                if (current.isNotEmpty()) blocks.add(current.toString())
                current.clear()
                current.append(trimmed.removePrefix("- ").trim()).append('\n')
            } else if (current.isNotEmpty()) {
                current.append(line).append('\n')
            }
        }
        if (current.isNotEmpty()) blocks.add(current.toString())
        return blocks
    }

    private fun extractYamlField(block: String, key: String): String? {
        val regex = Regex("""(?<![\w-])${Regex.escape(key)}\s*:\s*("([^"]*)"|'([^']*)'|([^,}\r\n]+))""")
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
