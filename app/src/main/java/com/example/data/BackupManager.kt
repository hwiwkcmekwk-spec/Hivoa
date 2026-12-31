package com.example.data

import com.example.model.ProxyConfig
import com.example.parser.ConfigParser
import com.example.vpn.DnsMode
import com.example.vpn.RoutingMode
import com.example.vpn.TunStackMode
import com.example.vpn.VpnSettings
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val configs: List<ProxyConfig>,
    val settings: VpnSettings?
)

/**
 * Full versioned JSON backup & restore for saved configs, pinned favorites, and engine settings.
 * Uses zero storage permissions — works cleanly via Clipboard / Android Share Sheet.
 */
object BackupManager {

    private const val FORMAT_ID = "hiva-config-backup"
    private const val SCHEMA_VERSION = 4

    fun exportJson(configs: List<ProxyConfig>, settings: VpnSettings): String {
        val root = JSONObject()
            .put("format", FORMAT_ID)
            .put("version", SCHEMA_VERSION)
            .put("exportedAtMs", System.currentTimeMillis())

        val cfgArr = JSONArray()
        for (c in configs) {
            if (c.rawUri.isNotBlank()) {
                cfgArr.put(c.rawUri)
            }
        }
        root.put("configs", cfgArr)

        val pinnedArr = JSONArray()
        settings.pinnedConfigIds.forEach { pinnedArr.put(it) }

        val excludedArr = JSONArray()
        settings.excludedPackages.forEach { excludedArr.put(it) }

        val sObj = JSONObject()
            .put("autoBestMode", settings.autoBestMode)
            .put("stackMode", settings.stackMode.id)
            .put("dnsMode", settings.dnsMode.id)
            .put("routingMode", settings.routingMode.id)
            .put("mtu", settings.mtu)
            .put("tcpFastOpen", settings.tcpFastOpen)
            .put("enableMultiplex", settings.enableMultiplex)
            .put("enableTlsFragment", settings.enableTlsFragment)
            .put("utlsFingerprint", settings.utlsFingerprint)
            .put("enableIpv6", settings.enableIpv6)
            .put("enableEch", settings.enableEch)
            .put("echQueryDomain", settings.echQueryDomain)
            .put("enableAdBlock", settings.enableAdBlock)
            .put("customDnsUrl", settings.customDnsUrl)
            .put("enableLanShare", settings.enableLanShare)
            .put("lanProxyPort", settings.effectiveLanPort)
            .put("multiHopEnabled", settings.multiHopEnabled)
            .put("chainRelayConfigId", settings.chainRelayConfigId)
            .put("autoSyncHours", settings.autoSyncHours)
            .put("pinnedConfigIds", pinnedArr)
            .put("excludedPackages", excludedArr)

        root.put("settings", sObj)
        return root.toString(2)
    }

    fun importJson(rawText: String, baseSettings: VpnSettings = VpnSettings()): Result<BackupPayload> {
        return runCatching {
            val trimmed = rawText.trim()
            require(trimmed.isNotBlank()) { "متن بکاپ خالی است." }

            if (!trimmed.startsWith("{")) {
                // Friendly fallback: allow pasting plain proxy links directly
                val direct = ConfigParser.parseContent(trimmed)
                require(direct.isNotEmpty()) { "فرمت JSON بکاپ یا لینک کانفیگ معتبر نیست." }
                return@runCatching BackupPayload(configs = direct, settings = null)
            }

            val root = JSONObject(trimmed)
            val format = root.optString("format")
            val parsedConfigs = mutableListOf<ProxyConfig>()

            val cfgArr = root.optJSONArray("configs")
            if (cfgArr != null) {
                for (i in 0 until cfgArr.length()) {
                    val uri = cfgArr.optString(i)
                    if (uri.isNotBlank()) {
                        ConfigParser.parseUri(uri)?.let { parsedConfigs.add(it) }
                    }
                }
            }

            var restoredSettings: VpnSettings? = null
            val sObj = root.optJSONObject("settings")
            if (sObj != null) {
                val stackId = sObj.optString("stackMode", baseSettings.stackMode.id)
                val dnsId = sObj.optString("dnsMode", baseSettings.dnsMode.id)
                val routeId = sObj.optString("routingMode", baseSettings.routingMode.id)

                val pinned = mutableSetOf<String>()
                sObj.optJSONArray("pinnedConfigIds")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { pinned.add(it) }
                }

                val excluded = mutableSetOf<String>()
                sObj.optJSONArray("excludedPackages")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { excluded.add(it) }
                }

                restoredSettings = baseSettings.copy(
                    autoBestMode = sObj.optBoolean("autoBestMode", baseSettings.autoBestMode),
                    stackMode = TunStackMode.entries.firstOrNull { it.id == stackId } ?: baseSettings.stackMode,
                    dnsMode = DnsMode.entries.firstOrNull { it.id == dnsId } ?: baseSettings.dnsMode,
                    routingMode = RoutingMode.entries.firstOrNull { it.id == routeId } ?: baseSettings.routingMode,
                    mtu = sObj.optInt("mtu", baseSettings.mtu).coerceIn(1280, 9000),
                    tcpFastOpen = sObj.optBoolean("tcpFastOpen", baseSettings.tcpFastOpen),
                    enableMultiplex = sObj.optBoolean("enableMultiplex", baseSettings.enableMultiplex),
                    enableTlsFragment = sObj.optBoolean("enableTlsFragment", baseSettings.enableTlsFragment),
                    utlsFingerprint = sObj.optString("utlsFingerprint", baseSettings.utlsFingerprint).ifBlank { "chrome" },
                    enableIpv6 = sObj.optBoolean("enableIpv6", baseSettings.enableIpv6),
                    enableEch = sObj.optBoolean("enableEch", baseSettings.enableEch),
                    echQueryDomain = sObj.optString("echQueryDomain", baseSettings.echQueryDomain),
                    enableAdBlock = sObj.optBoolean("enableAdBlock", baseSettings.enableAdBlock),
                    customDnsUrl = sObj.optString("customDnsUrl", baseSettings.customDnsUrl).ifBlank { "https://1.1.1.1/dns-query" },
                    enableLanShare = sObj.optBoolean("enableLanShare", baseSettings.enableLanShare),
                    lanProxyPort = sObj.optInt("lanProxyPort", baseSettings.lanProxyPort).coerceIn(1024, 65535),
                    multiHopEnabled = sObj.optBoolean("multiHopEnabled", baseSettings.multiHopEnabled),
                    chainRelayConfigId = sObj.optString("chainRelayConfigId", baseSettings.chainRelayConfigId),
                    autoSyncHours = sObj.optInt("autoSyncHours", baseSettings.autoSyncHours),
                    pinnedConfigIds = if (pinned.isNotEmpty()) pinned else baseSettings.pinnedConfigIds,
                    excludedPackages = if (excluded.isNotEmpty()) excluded else baseSettings.excludedPackages
                )
            }

            require(format == FORMAT_ID || parsedConfigs.isNotEmpty() || restoredSettings != null) {
                "فایل JSON معتبر نیست."
            }
            BackupPayload(configs = parsedConfigs.distinctBy { it.deduplicationKey }, settings = restoredSettings)
        }
    }
}
