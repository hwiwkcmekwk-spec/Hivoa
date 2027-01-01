package com.example.vpn

import android.util.Base64
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * sing-box configuration engine with dynamic core-version compatibility.
 *
 * Supports:
 * - Single-node connection AND Auto-Failover `urltest` groups (up to 16 fastest nodes)
 * - Mixed / System / gVisor TUN stacks (auto-omits deprecated `stack` on core >= 1.15)
 * - FakeIP DNS (with persistent cache.db) OR DoH / DoT / DoQ
 * - Permanent loopback mixed inbound (127.0.0.1:10811) for genuine in-tunnel self-checks
 * - Authenticated optional LAN share inbound
 * - Smart Bypass routing (.ir domains & private LAN direct)
 * - Preservation of full parsed outbounds via [ProxyConfig.rawOutboundJson]
 */
object SingBoxConfigBuilder {

    const val OUTBOUND_PROXY_TAG = "proxy"
    const val OUTBOUND_AUTO_TAG = "auto-best"
    const val OUTBOUND_DIRECT_TAG = "direct"
    const val OUTBOUND_RELAY_TAG = "relay"
    const val INBOUND_LOOPBACK_TAG = "loopback-in"
    const val LOOPBACK_PROXY_HOST = "127.0.0.1"
    const val LOOPBACK_PROXY_PORT = 10811

    private val ADBLOCK_DOMAIN_SUFFIXES = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "ads.youtube.com",
        "adnxs.com",
        "adsrvr.org",
        "advertising.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "scorecardresearch.com",
        "quantserve.com",
        "popads.net",
        "propellerads.com",
        "exoclick.com",
        "unityads.unity3d.com",
        "applovin.com",
        "vungle.com",
        "ironsrc.com",
        "chartboost.com",
        "inmobi.com",
        "mopub.com",
        "adcolony.com",
        "adjust.com",
        "appsflyer.com",
        "branch.io",
        "mixpanel.com",
        "amplitude.com",
        "segment.io",
        "hotjar.com",
        "yektanet.com",
        "tapsell.ir",
        "mediaad.org",
        "sabavision.com"
    )

    /**
     * Backward-compatible single-node builder (uses safe defaults or passed [settings]).
     */
    fun buildConfigJson(
        config: ProxyConfig,
        includeTun: Boolean = true,
        settings: VpnSettings = VpnSettings(),
        chainRelayConfig: ProxyConfig? = null,
        coreVersionOverride: CoreVersionInfo.SemVer? = null
    ): String {
        val relayOutbound = if (settings.multiHopEnabled && chainRelayConfig != null && chainRelayConfig.id != config.id && chainRelayConfig.protocol != ProtocolType.WIREGUARD) {
            runCatching {
                buildOutbound(
                    config = chainRelayConfig,
                    tag = OUTBOUND_RELAY_TAG,
                    settings = settings.copy(multiHopEnabled = false, enableMultiplex = false),
                    coreVersionOverride = coreVersionOverride
                )
            }.getOrNull()
        } else {
            null
        }
        return if (config.protocol == ProtocolType.WIREGUARD) {
            val endpoint = buildWireGuardEndpoint(config, OUTBOUND_PROXY_TAG)
            assembleConfigJson(
                proxyOutbounds = emptyList(),
                autoTags = emptyList(),
                relayOutbound = null,
                endpoints = listOf(endpoint),
                includeTun = includeTun,
                settings = settings,
                coreVersionOverride = coreVersionOverride
            )
        } else {
            val outbound = buildOutbound(config, "node_1", settings, coreVersionOverride)
            if (relayOutbound != null) {
                outbound.put("detour", OUTBOUND_RELAY_TAG)
            }
            assembleConfigJson(
                proxyOutbounds = listOf(outbound),
                autoTags = emptyList(),
                relayOutbound = relayOutbound,
                endpoints = emptyList(),
                includeTun = includeTun,
                settings = settings,
                coreVersionOverride = coreVersionOverride
            )
        }
    }

    /**
     * Builds a real sing-box `urltest` auto-failover group across up to 12 valid nodes.
     * sing-box continuously probes latency inside the tunnel and routes traffic through the fastest alive node.
     */
    fun buildAutoGroupConfigJson(
        candidates: List<ProxyConfig>,
        includeTun: Boolean = true,
        settings: VpnSettings = VpnSettings(),
        chainRelayConfig: ProxyConfig? = null,
        coreVersionOverride: CoreVersionInfo.SemVer? = null
    ): Pair<String, Int> {
        val relayOutbound = if (settings.multiHopEnabled && chainRelayConfig != null) {
            runCatching {
                buildOutbound(
                    config = chainRelayConfig,
                    tag = OUTBOUND_RELAY_TAG,
                    settings = settings.copy(multiHopEnabled = false, enableMultiplex = false),
                    coreVersionOverride = coreVersionOverride
                )
            }.getOrNull()
        } else {
            null
        }

        val built = mutableListOf<JSONObject>()
        val tags = mutableListOf<String>()

        for (cfg in candidates) {
            if (built.size >= 16) break
            if (relayOutbound != null && cfg.id == chainRelayConfig?.id) continue
            if (cfg.protocol == ProtocolType.WIREGUARD) continue
            if (cfg.network.equals("xhttp", ignoreCase = true) || cfg.network.equals("splithttp", ignoreCase = true)) continue
            val tag = "node_${built.size + 1}"
            val out = try {
                buildOutbound(cfg, tag, settings, coreVersionOverride)
            } catch (_: Throwable) {
                null
            }
            if (out != null) {
                if (relayOutbound != null) {
                    out.put("detour", OUTBOUND_RELAY_TAG)
                }
                built.add(out)
                tags.add(tag)
            }
        }

        if (built.isEmpty()) {
            throw IllegalArgumentException("هیچ سرور سازگاری برای اتصال هوشمند یافت نشد.")
        }

        if (built.size == 1) {
            val json = assembleConfigJson(
                proxyOutbounds = built,
                autoTags = emptyList(),
                relayOutbound = relayOutbound,
                endpoints = emptyList(),
                includeTun = includeTun,
                settings = settings,
                coreVersionOverride = coreVersionOverride
            )
            return json to 1
        }

        val json = assembleConfigJson(
            proxyOutbounds = built,
            autoTags = tags,
            relayOutbound = relayOutbound,
            endpoints = emptyList(),
            includeTun = includeTun,
            settings = settings,
            coreVersionOverride = coreVersionOverride
        )
        return json to built.size
    }

    /**
     * Safe fallback config (gVisor + DoH + MTU 1380 + no FakeIP/cache.db/mux/fragment/ech/adblock/lan/chain).
     * Intentionally switches away from FakeIP so a corrupted cache.db can never take down recovery.
     */
    fun safeFallbackSettings(base: VpnSettings): VpnSettings {
        return base.copy(
            stackMode = TunStackMode.GVISOR,
            dnsMode = DnsMode.DOH,
            mtu = 1380,
            tcpFastOpen = false,
            enableMultiplex = false,
            enableTlsFragment = false,
            enableEch = false,
            enableAdBlock = false,
            enableLanShare = false,
            multiHopEnabled = false,
            customDnsUrl = "https://1.1.1.1/dns-query"
        )
    }

    private fun assembleConfigJson(
        proxyOutbounds: List<JSONObject>,
        autoTags: List<String>,
        relayOutbound: JSONObject?,
        endpoints: List<JSONObject> = emptyList(),
        includeTun: Boolean,
        settings: VpnSettings,
        coreVersionOverride: CoreVersionInfo.SemVer? = null
    ): String {
        val root = JSONObject()
        val isCore115OrNewer = CoreVersionInfo.isAtLeast(1, 15, coreVersionOverride)

        root.put(
            "log",
            JSONObject()
                .put("level", "warn")
                .put("timestamp", true)
        )

        // DNS Configuration: no independent_cache (deprecated/removed in newer sing-box cores)
        // IMPORTANT: Do NOT set "detour": "direct" on type "local" (causes loopback/deadlock!)
        val dnsServers = JSONArray()
            .put(buildCustomRemoteDnsServer(settings.customDnsUrl))
            .put(
                JSONObject()
                    .put("tag", "dns-local")
                    .put("type", "local")
            )

        val dnsRules = JSONArray()

        // DNS-level ad & tracker sinkhole via predefined NOERROR action
        if (settings.enableAdBlock) {
            val adArray = JSONArray()
            ADBLOCK_DOMAIN_SUFFIXES.forEach { adArray.put(it) }
            dnsRules.put(
                JSONObject()
                    .put("domain_suffix", adArray)
                    .put("action", "predefined")
                    .put("rcode", "NOERROR")
            )
        }

        // Bypass DNS for Iranian domestic TLDs when Smart Bypass is active
        if (settings.routingMode == RoutingMode.SMART_BYPASS) {
            dnsRules.put(
                JSONObject()
                    .put("domain_suffix", JSONArray().put(".ir").put(".xn--mgba3a4f16a"))
                    .put("action", "route")
                    .put("server", "dns-local")
            )
        }

        val finalDnsTag = if (settings.dnsMode == DnsMode.FAKE_IP) {
            val fakeIpObj = JSONObject()
                .put("tag", "dns-fakeip")
                .put("type", "fakeip")
                .put("inet4_range", "198.18.0.0/15")
            if (settings.enableIpv6) {
                fakeIpObj.put("inet6_range", "fc00::/18")
            }
            dnsServers.put(fakeIpObj)
            // Prevent HTTPS/SVCB (type 64/65) records from bypassing FakeIP and leaking real endpoints
            dnsRules.put(
                JSONObject()
                    .put("query_type", JSONArray().put("HTTPS").put("SVCB"))
                    .put("action", "reject")
            )
            dnsRules.put(
                JSONObject()
                    .put("query_type", JSONArray().put("A").put("AAAA"))
                    .put("action", "route")
                    .put("server", "dns-fakeip")
            )
            "dns-remote"
        } else {
            "dns-remote"
        }

        root.put(
            "dns",
            JSONObject()
                .put("servers", dnsServers)
                .put("rules", dnsRules)
                .put("final", finalDnsTag)
                .put("strategy", if (settings.enableIpv6) "prefer_ipv4" else "ipv4_only")
        )

        val inbounds = JSONArray()

        // Always include local loopback mixed inbound so in-app exit-IP/GeoIP/Gemini checks traverse the tunnel
        val loopbackInbound = JSONObject()
            .put("type", "mixed")
            .put("tag", INBOUND_LOOPBACK_TAG)
            .put("listen", LOOPBACK_PROXY_HOST)
            .put("listen_port", LOOPBACK_PROXY_PORT)
        inbounds.put(loopbackInbound)

        if (includeTun) {
            val addresses = JSONArray().put("172.19.0.1/30")
            if (settings.enableIpv6) {
                addresses.put("fdfe:dcba:9876::1/126")
            }
            val tunInbound = JSONObject()
                .put("type", "tun")
                .put("tag", "tun-in")
                .put("address", addresses)
                .put("mtu", settings.effectiveMtu)
                .put("auto_route", true)
                .put("strict_route", false)
                .put("endpoint_independent_nat", true)
            // `stack` is deprecated in sing-box 1.15 and removed in 1.17
            if (!isCore115OrNewer) {
                tunInbound.put("stack", settings.stackMode.id)
            }
            inbounds.put(tunInbound)

            if (settings.enableLanShare) {
                val lanUser = settings.lanProxyUser.trim().ifBlank { "hiva" }
                val lanPass = settings.lanProxyPass.ifBlank { VpnSettings.generateRandomPassword() }
                val users = JSONArray().put(
                    JSONObject()
                        .put("username", lanUser)
                        .put("password", lanPass)
                )
                val lanInbound = JSONObject()
                    .put("type", "mixed")
                    .put("tag", "lan-in")
                    .put("listen", "0.0.0.0")
                    .put("listen_port", settings.effectiveLanPort)
                    .put("users", users)
                inbounds.put(lanInbound)
            }
        }
        root.put("inbounds", inbounds)

        if (endpoints.isNotEmpty()) {
            val epArr = JSONArray()
            endpoints.forEach { epArr.put(it) }
            root.put("endpoints", epArr)
        }

        val outbounds = JSONArray()
        if (autoTags.size > 1) {
            val tagsArr = JSONArray()
            autoTags.forEach { tagsArr.put(it) }

            // Main proxy selector delegates to auto-best so users/UI always use tag "proxy"
            outbounds.put(
                JSONObject()
                    .put("type", "selector")
                    .put("tag", OUTBOUND_PROXY_TAG)
                    .put("outbounds", JSONArray().put(OUTBOUND_AUTO_TAG).apply {
                        autoTags.forEach { put(it) }
                    })
                    .put("default", OUTBOUND_AUTO_TAG)
            )
            outbounds.put(
                JSONObject()
                    .put("type", "urltest")
                    .put("tag", OUTBOUND_AUTO_TAG)
                    .put("outbounds", tagsArr)
                    .put("url", "https://cp.cloudflare.com/generate_204")
                    .put("interval", "2m")
                    .put("tolerance", 150)
                    .put("idle_timeout", "30m")
                    .put("interrupt_exist_connections", false)
            )
        } else if (proxyOutbounds.size == 1 && endpoints.isEmpty()) {
            // Wrap single node in a 1-item selector so CommandClient.urlTest("proxy") works natively!
            val nodeTag = proxyOutbounds[0].optString("tag").ifBlank { "node_1" }
            outbounds.put(
                JSONObject()
                    .put("type", "selector")
                    .put("tag", OUTBOUND_PROXY_TAG)
                    .put("outbounds", JSONArray().put(nodeTag))
                    .put("default", nodeTag)
            )
        }
        proxyOutbounds.forEach { outbounds.put(it) }
        if (relayOutbound != null) {
            outbounds.put(relayOutbound)
        }
        outbounds.put(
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

        if (settings.enableAdBlock) {
            val adArray = JSONArray()
            ADBLOCK_DOMAIN_SUFFIXES.forEach { adArray.put(it) }
            routeRules.put(
                JSONObject()
                    .put("domain_suffix", adArray)
                    .put("action", "reject")
            )
        }

        if (settings.routingMode == RoutingMode.SMART_BYPASS) {
            routeRules.put(
                JSONObject()
                    .put("domain_suffix", JSONArray().put(".ir").put(".xn--mgba3a4f16a"))
                    .put("outbound", OUTBOUND_DIRECT_TAG)
            )
        }

        // Explicit priority routing for Telegram, Instagram, WhatsApp, YouTube & AI (matches Karing/Hiddify profiles)
        routeRules.put(
            JSONObject()
                .put(
                    "domain_keyword",
                    JSONArray()
                        .put("telegram")
                        .put("t.me")
                        .put("telegra.ph")
                        .put("instagram")
                        .put("cdninstagram")
                        .put("fbcdn")
                        .put("whatsapp")
                        .put("youtube")
                        .put("googlevideo")
                        .put("ytimg")
                        .put("openai")
                        .put("chatgpt")
                )
                .put("outbound", OUTBOUND_PROXY_TAG)
        )

        root.put(
            "route",
            JSONObject()
                .put("auto_detect_interface", true)
                .put("default_domain_resolver", JSONObject().put("server", "dns-local"))
                .put("rules", routeRules)
                .put("final", OUTBOUND_PROXY_TAG)
        )

        root.put(
            "experimental",
            JSONObject().put(
                "cache_file",
                JSONObject()
                    .put("enabled", true)
                    .put("path", "cache.db")
                    .put("store_fakeip", settings.dnsMode == DnsMode.FAKE_IP)
            )
        )

        return root.toString(2)
    }

    internal fun buildOutbound(
        config: ProxyConfig,
        tag: String = OUTBOUND_PROXY_TAG,
        settings: VpnSettings = VpnSettings(),
        coreVersionOverride: CoreVersionInfo.SemVer? = null
    ): JSONObject {
        if (config.rawOutboundJson.isNotBlank()) {
            val rawObj = runCatching { JSONObject(config.rawOutboundJson) }.getOrNull()
            if (rawObj != null && rawObj.optString("type").isNotBlank()) {
                rawObj.put("tag", tag)
                if (settings.enableTlsFragment) {
                    rawObj.optJSONObject("tls")?.let { tls ->
                        if (tls.optBoolean("enabled", false) && !tls.has("reality")) {
                            applyTlsFragment(tls, coreVersionOverride)
                        }
                    }
                }
                return rawObj
            }
        }
        if (config.server.isBlank() || config.port !in 1..65535) {
            throw IllegalArgumentException("آدرس سرور یا پورت نامعتبر است.")
        }
        return when (config.protocol) {
            ProtocolType.VLESS -> buildVlessOutbound(config, tag, settings, coreVersionOverride)
            ProtocolType.VMESS -> buildVmessOutbound(config, tag, settings, coreVersionOverride)
            ProtocolType.TROJAN -> buildTrojanOutbound(config, tag, settings, coreVersionOverride)
            ProtocolType.SHADOWSOCKS -> buildShadowsocksOutbound(config, tag, settings)
            ProtocolType.HYSTERIA2 -> buildHysteria2Outbound(config, tag)
            ProtocolType.TUIC -> buildTuicOutbound(config, tag)
            ProtocolType.ANYTLS -> buildAnyTlsOutbound(config, tag, settings, coreVersionOverride)
            ProtocolType.WIREGUARD -> buildWireGuardOutbound(config, tag)
            ProtocolType.SOCKS -> buildSocksOutbound(config, tag)
            ProtocolType.SSH -> buildSshOutbound(config, tag)
            ProtocolType.OTHER -> throw IllegalArgumentException("این پروتکل پشتیبانی نمی‌شود.")
        }
    }

    private fun applyTlsFragment(tls: JSONObject, coreVersionOverride: CoreVersionInfo.SemVer?) {
        if (CoreVersionInfo.isAtLeast(1, 15, coreVersionOverride)) {
            tls.remove("fragment")
            tls.remove("fragment_fallback_delay")
            tls.put("record_fragment", true)
        } else {
            tls.put("fragment", true)
            tls.put("fragment_fallback_delay", "500ms")
        }
    }

    private fun buildVlessOutbound(
        config: ProxyConfig,
        tag: String,
        settings: VpnSettings,
        coreVersionOverride: CoreVersionInfo.SemVer?
    ): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val uuid = extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }.trim()
        if (uuid.isBlank()) {
            throw IllegalArgumentException("شناسه UUID برای کانفیگ VLESS خالی است.")
        }

        val out = JSONObject()
            .put("type", "vless")
            .put("tag", tag)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("uuid", uuid)
            .put("packet_encoding", params["packetencoding"]?.trim()?.ifBlank { "xudp" } ?: "xudp")

        val flow = params["flow"].orEmpty().trim()
        if (flow.isNotBlank()) {
            out.put("flow", flow)
        }

        val security = (params["security"] ?: config.security).lowercase().trim()
        if (security == "tls" || security == "reality") {
            out.put(
                "tls",
                buildTlsObject(
                    serverFallback = config.server,
                    params = params,
                    forceEnabled = true,
                    isReality = (security == "reality"),
                    settings = settings,
                    coreVersionOverride = coreVersionOverride
                )
            )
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

        if (settings.tcpFastOpen) {
            out.put("tcp_fast_open", true)
        }

        // Never enable multiplex on xtls-rprx-vision flows (incompatible in sing-box)
        if (settings.enableMultiplex && flow.isBlank()) {
            out.put("multiplex", buildMultiplexObject())
        }

        return out
    }

    private fun buildVmessOutbound(
        config: ProxyConfig,
        tag: String,
        settings: VpnSettings,
        coreVersionOverride: CoreVersionInfo.SemVer?
    ): JSONObject {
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
        val fp = json.optString("fp").ifBlank { settings.utlsFingerprint }
        val alpn = json.optString("alpn")
        val headerType = json.optString("type")

        val out = JSONObject()
            .put("type", "vmess")
            .put("tag", tag)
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
            if (settings.enableTlsFragment) {
                applyTlsFragment(tls, coreVersionOverride)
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

        if (settings.tcpFastOpen) {
            out.put("tcp_fast_open", true)
        }
        if (settings.enableMultiplex) {
            out.put("multiplex", buildMultiplexObject())
        }

        return out
    }

    private fun buildTrojanOutbound(
        config: ProxyConfig,
        tag: String,
        settings: VpnSettings,
        coreVersionOverride: CoreVersionInfo.SemVer?
    ): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val password = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        if (password.isBlank()) {
            throw IllegalArgumentException("رمز عبور برای کانفیگ Trojan خالی است.")
        }

        val out = JSONObject()
            .put("type", "trojan")
            .put("tag", tag)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("password", password)

        val security = (params["security"] ?: config.security.ifBlank { "tls" }).lowercase().trim()
        if (security != "none") {
            out.put(
                "tls",
                buildTlsObject(
                    serverFallback = config.server,
                    params = params,
                    forceEnabled = true,
                    isReality = (security == "reality"),
                    settings = settings,
                    coreVersionOverride = coreVersionOverride
                )
            )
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

        if (settings.tcpFastOpen) {
            out.put("tcp_fast_open", true)
        }
        if (settings.enableMultiplex) {
            out.put("multiplex", buildMultiplexObject())
        }

        return out
    }

    private fun buildShadowsocksOutbound(config: ProxyConfig, tag: String, settings: VpnSettings): JSONObject {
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
            .put("tag", tag)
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

        if (settings.tcpFastOpen) {
            out.put("tcp_fast_open", true)
        }
        if (settings.enableMultiplex && pluginParam.isBlank()) {
            out.put("multiplex", buildMultiplexObject())
        }

        return out
    }

    private fun buildHysteria2Outbound(config: ProxyConfig, tag: String): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val password = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        if (password.isBlank()) {
            throw IllegalArgumentException("رمز عبور برای کانفیگ Hysteria2 خالی است.")
        }

        val out = JSONObject()
            .put("type", "hysteria2")
            .put("tag", tag)
            .put("server", config.server.trim())
            .put("password", password)

        // Native Hysteria2 port-hopping support (never send both server_port and server_ports!)
        val mport = params["mport"].orEmpty().trim()
        if (mport.isNotBlank()) {
            val portsArr = JSONArray()
            mport.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { range ->
                val normalized = range.replace("-", ":")
                portsArr.put(if (normalized.contains(":")) normalized else "$normalized:$normalized")
            }
            if (portsArr.length() > 0) {
                out.put("server_ports", portsArr)
                out.put("hop_interval", "30s")
            } else {
                out.put("server_port", config.port)
            }
        } else {
            out.put("server_port", config.port)
        }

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

        val tls = buildTlsObject(config.server, params, forceEnabled = true, isReality = false, settings = VpnSettings(enableTlsFragment = false, utlsFingerprint = ""))
        if (!tls.has("alpn")) {
            tls.put("alpn", JSONArray().put("h3"))
        }
        out.put("tls", tls)

        return out
    }

    private fun buildTuicOutbound(config: ProxyConfig, tag: String): JSONObject {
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
            .put("tag", tag)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("uuid", uuid)
            .put("password", password)
            .put("congestion_control", congestion)
            .put("udp_relay_mode", udpRelayMode)

        val tls = buildTlsObject(config.server, params, forceEnabled = true, isReality = false, settings = VpnSettings(enableTlsFragment = false, utlsFingerprint = ""))
        if (!tls.has("alpn")) {
            tls.put("alpn", JSONArray().put("h3"))
        }
        out.put("tls", tls)

        return out
    }

    private fun buildAnyTlsOutbound(
        config: ProxyConfig,
        tag: String,
        settings: VpnSettings,
        coreVersionOverride: CoreVersionInfo.SemVer?
    ): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val password = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        if (password.isBlank()) {
            throw IllegalArgumentException("رمز عبور برای کانفیگ AnyTLS خالی است.")
        }

        val out = JSONObject()
            .put("type", "anytls")
            .put("tag", tag)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("password", password)

        out.put(
            "tls",
            buildTlsObject(
                serverFallback = config.server,
                params = params,
                forceEnabled = true,
                isReality = false,
                settings = settings,
                coreVersionOverride = coreVersionOverride
            )
        )
        return out
    }

    private fun buildWireGuardEndpoint(config: ProxyConfig, tag: String): JSONObject {
        val params = extractQueryParams(config.rawUri)
        val privateKey = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        val peerPublicKey = params["publickey"].orEmpty().ifBlank { params["pbk"].orEmpty() }.ifBlank { config.sni }.trim()
        if (privateKey.isBlank() || peerPublicKey.isBlank()) {
            throw IllegalArgumentException("کلید خصوصی یا عمومی WireGuard ناقص است.")
        }
        val rawAddr = params["address"].orEmpty().ifBlank { config.path }.ifBlank { "172.16.0.2/32" }
        val localAddresses = JSONArray()
        rawAddr.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { addr ->
            localAddresses.put(if (addr.contains("/")) addr else if (addr.contains(":")) "$addr/128" else "$addr/32")
        }
        val peer = JSONObject()
            .put("address", config.server.trim())
            .put("port", config.port)
            .put("public_key", peerPublicKey)
            .put("allowed_ips", JSONArray().put("0.0.0.0/0").put("::/0"))

        val psk = params["presharedkey"].orEmpty().ifBlank { params["psk"].orEmpty() }.trim()
        if (psk.isNotBlank()) peer.put("pre_shared_key", psk)

        val reservedStr = params["reserved"].orEmpty().ifBlank { config.hostHeader }.trim()
        if (reservedStr.isNotBlank()) {
            val nums = reservedStr.split(",").mapNotNull { it.trim().toIntOrNull() }
            if (nums.size == 3) {
                peer.put("reserved", JSONArray().apply { nums.forEach { put(it) } })
            }
        }

        return JSONObject()
            .put("type", "wireguard")
            .put("tag", tag)
            .put("system", false)
            .put("address", localAddresses)
            .put("private_key", privateKey)
            .put("mtu", params["mtu"]?.toIntOrNull()?.coerceIn(1280, 1420) ?: 1280)
            .put("peers", JSONArray().put(peer))
    }

    private fun buildWireGuardOutbound(config: ProxyConfig, tag: String): JSONObject {
        return buildWireGuardEndpoint(config, tag)
    }

    private fun buildSocksOutbound(config: ProxyConfig, tag: String): JSONObject {
        val userInfo = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        val out = JSONObject()
            .put("type", "socks")
            .put("tag", tag)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("version", "5")
        if (userInfo.contains(":")) {
            val user = userInfo.substringBefore(":").trim()
            val pass = userInfo.substringAfter(":").trim()
            if (user.isNotBlank()) out.put("username", user)
            if (pass.isNotBlank()) out.put("password", pass)
        }
        return out
    }

    private fun buildSshOutbound(config: ProxyConfig, tag: String): JSONObject {
        val userInfo = decodeUrlSafe(extractUserInfo(config.rawUri).ifBlank { config.uuidOrPassword }).trim()
        val user = userInfo.substringBefore(":").trim().ifBlank { "root" }
        val pass = userInfo.substringAfter(":", "").trim()
        val out = JSONObject()
            .put("type", "ssh")
            .put("tag", tag)
            .put("server", config.server.trim())
            .put("server_port", config.port)
            .put("user", user)
        if (pass.isNotBlank()) out.put("password", pass)
        return out
    }

    private fun buildCustomRemoteDnsServer(rawUrl: String): JSONObject {
        val trimmed = rawUrl.trim()
        val obj = JSONObject()
            .put("tag", "dns-remote")
            .put("detour", OUTBOUND_PROXY_TAG)

        return try {
            when {
                trimmed.startsWith("tls://", ignoreCase = true) -> {
                    val hostPort = trimmed.substringAfter("://").substringBefore("/")
                    val host = hostPort.substringBefore(":").ifBlank { "1.1.1.1" }
                    val port = hostPort.substringAfter(":", "853").toIntOrNull()?.takeIf { it in 1..65535 } ?: 853
                    obj.put("type", "tls").put("server", host).put("server_port", port)
                    if (host.any { it.isLetter() }) obj.put("domain_resolver", "dns-local")
                    obj
                }
                trimmed.startsWith("quic://", ignoreCase = true) -> {
                    val hostPort = trimmed.substringAfter("://").substringBefore("/")
                    val host = hostPort.substringBefore(":").ifBlank { "dns.adguard-dns.com" }
                    val port = hostPort.substringAfter(":", "853").toIntOrNull()?.takeIf { it in 1..65535 } ?: 853
                    obj.put("type", "quic").put("server", host).put("server_port", port)
                    if (host.any { it.isLetter() }) obj.put("domain_resolver", "dns-local")
                    obj
                }
                trimmed.startsWith("https://", ignoreCase = true) -> {
                    val afterScheme = trimmed.substringAfter("://")
                    val authority = afterScheme.substringBefore("/")
                    val path = if (afterScheme.contains("/")) "/" + afterScheme.substringAfter("/") else "/dns-query"
                    val host = authority.substringBefore(":").ifBlank { "1.1.1.1" }
                    val port = authority.substringAfter(":", "443").toIntOrNull()?.takeIf { it in 1..65535 } ?: 443
                    obj.put("type", "https").put("server", host).put("server_port", port)
                    if (path != "/dns-query" && path.isNotBlank()) {
                        obj.put("path", path)
                    }
                    if (host.any { it.isLetter() }) obj.put("domain_resolver", "dns-local")
                    obj
                }
                else -> obj.put("type", "https").put("server", "1.1.1.1").put("server_port", 443)
            }
        } catch (_: Throwable) {
            obj.put("type", "https").put("server", "1.1.1.1").put("server_port", 443)
        }
    }

    private fun buildMultiplexObject(): JSONObject {
        return JSONObject()
            .put("enabled", true)
            .put("protocol", "h2mux")
            .put("max_connections", 4)
            .put("min_streams", 4)
            .put("padding", false)
    }

    private fun buildTlsObject(
        serverFallback: String,
        params: Map<String, String>,
        forceEnabled: Boolean,
        isReality: Boolean,
        settings: VpnSettings,
        coreVersionOverride: CoreVersionInfo.SemVer? = null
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

        val fp = params["fp"].orEmpty().trim().ifBlank { settings.utlsFingerprint.trim() }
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

        if (!isReality && settings.enableTlsFragment) {
            applyTlsFragment(tls, coreVersionOverride)
        }

        if (!isReality && settings.enableEch) {
            val ech = JSONObject().put("enabled", true)
            val queryDomain = settings.echQueryDomain.trim()
            if (queryDomain.isNotBlank()) {
                ech.put("query_server_name", queryDomain)
            }
            tls.put("ech", ech)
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
                var cleanPath = normalizeWsPath(path)
                var maxEarlyData = 0
                val edMatch = Regex("""[?&]ed=(\d+)""").find(cleanPath)
                if (edMatch != null) {
                    maxEarlyData = edMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 8192) ?: 0
                    cleanPath = cleanPath.replace(edMatch.value, "").trimEnd('?', '&').ifBlank { "/" }
                }
                val ws = JSONObject()
                    .put("type", "ws")
                    .put("path", cleanPath)
                if (host.isNotBlank()) {
                    ws.put("headers", JSONObject().put("Host", host.trim()))
                }
                if (maxEarlyData > 0) {
                    ws.put("max_early_data", maxEarlyData)
                    ws.put("early_data_header_name", "Sec-WebSocket-Protocol")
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
                throw IllegalArgumentException("ترنسپورت XHTTP در هسته sing-box این نسخه پشتیبانی نمی‌شود.")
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
