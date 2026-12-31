package com.example.vpn

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TunStackMode(val id: String, val label: String, val subtitle: String) {
    MIXED("mixed", "Mixed (توربو)", "سرعت کرنل برای TCP + پایداری gVisor برای UDP"),
    SYSTEM("system", "System (حداکثر)", "سریع‌ترین پشته ممکن برای دانلود و استریم"),
    GVISOR("gvisor", "gVisor (پایدار)", "سازگارترین حالت روی شبکه‌های محدود")
}

enum class DnsMode(val id: String, val label: String, val subtitle: String) {
    FAKE_IP("fakeip", "FakeIP توربو", "پاسخ آنی DNS بدون انتظار در باز شدن سایت‌ها"),
    DOH("doh", "DoH رمزگذاری‌شده", "پرس‌وجوی مستقیم از Cloudflare 1.1.1.1")
}

enum class RoutingMode(val id: String, val label: String, val subtitle: String) {
    SMART_BYPASS("smart", "هوشمند (.ir مستقیم)", "سایت‌ها و شبکه‌های داخلی بدون VPN باز می‌شوند"),
    GLOBAL("global", "سراسری (Global)", "عبور صددرصد ترافیک دستگاه از داخل تونل")
}

data class BypassAppPreset(
    val packageName: String,
    val label: String,
    val emoji: String
)

val POPULAR_BYPASS_APPS: List<BypassAppPreset> = listOf(
    BypassAppPreset("ir.resaneh1.iptv", "روبیکا", "🟢"),
    BypassAppPreset("ir.eitaa.messenger", "ایتا", "🟠"),
    BypassAppPreset("ir.nasim", "بله", "🔵"),
    BypassAppPreset("cab.snapp.passenger", "اسنپ", "🟩"),
    BypassAppPreset("com.digikala", "دیجی‌کالا", "🔴"),
    BypassAppPreset("com.aparat", "آپارات", "🌸"),
    BypassAppPreset("com.samanpr.blu", "بلوبانک", "💙"),
    BypassAppPreset("com.sibche.aspardproject.app", "آپ", "⚪"),
    BypassAppPreset("ir.divar", "دیوار", "🟤"),
    BypassAppPreset("com.tapsi.passenger", "تپسی", "🟧")
)

data class DnsPreset(
    val label: String,
    val badge: String,
    val url: String
)

val DNS_PRESETS: List<DnsPreset> = listOf(
    DnsPreset("Cloudflare DoH", "DoH", "https://1.1.1.1/dns-query"),
    DnsPreset("Quad9 DoH", "DoH", "https://9.9.9.9/dns-query"),
    DnsPreset("AdGuard DoH", "AD-DNS", "https://dns.adguard-dns.com/dns-query"),
    DnsPreset("Cloudflare DoT", "DoT", "tls://1.1.1.1:853"),
    DnsPreset("AdGuard DoQ", "DoQ", "quic://dns.adguard-dns.com:853")
)

data class VpnSettings(
    val autoBestMode: Boolean = true,
    val stackMode: TunStackMode = TunStackMode.MIXED,
    val dnsMode: DnsMode = DnsMode.FAKE_IP,
    val routingMode: RoutingMode = RoutingMode.SMART_BYPASS,
    val mtu: Int = 9000,
    val tcpFastOpen: Boolean = true,
    val enableMultiplex: Boolean = false,
    val enableTlsFragment: Boolean = false,
    val utlsFingerprint: String = "chrome",
    val enableIpv6: Boolean = false,
    val excludedPackages: Set<String> = emptySet(),
    // v4.0 Flagship Power Options
    val enableEch: Boolean = false,
    val echQueryDomain: String = "cloudflare-ech.com",
    val enableAdBlock: Boolean = true,
    val customDnsUrl: String = "https://1.1.1.1/dns-query",
    val enableLanShare: Boolean = false,
    val lanProxyPort: Int = 10809,
    val multiHopEnabled: Boolean = false,
    val chainRelayConfigId: String = "",
    val pinnedConfigIds: Set<String> = emptySet(),
    val autoSyncHours: Int = 0
) {
    val effectiveMtu: Int
        get() = if (stackMode == TunStackMode.GVISOR) mtu.coerceIn(1280, 1500) else mtu.coerceIn(1280, 9000)

    val effectiveLanPort: Int
        get() = lanProxyPort.coerceIn(1024, 65535)

    val engineSummary: String
        get() = buildString {
            append(stackMode.id.uppercase())
            append(" · ")
            append(if (dnsMode == DnsMode.FAKE_IP) "FakeIP" else "DoH")
            if (enableEch) append(" · ECH")
            if (enableAdBlock) append(" · SHIELD")
            if (multiHopEnabled && chainRelayConfigId.isNotBlank()) append(" · HOP2")
        }
}

object VpnSettingsStore {
    private const val PREFS_NAME = "hiva_vpn_settings_v3"
    private const val KEY_AUTO_BEST = "auto_best_mode"
    private const val KEY_STACK = "stack_mode"
    private const val KEY_DNS = "dns_mode"
    private const val KEY_ROUTING = "routing_mode"
    private const val KEY_MTU = "mtu"
    private const val KEY_TFO = "tcp_fast_open"
    private const val KEY_MUX = "enable_mux"
    private const val KEY_FRAGMENT = "enable_tls_fragment"
    private const val KEY_FP = "utls_fp"
    private const val KEY_IPV6 = "enable_ipv6"
    private const val KEY_EXCLUDED = "excluded_pkgs"
    private const val KEY_ECH = "enable_ech"
    private const val KEY_ECH_DOMAIN = "ech_query_domain"
    private const val KEY_ADBLOCK = "enable_adblock"
    private const val KEY_CUSTOM_DNS = "custom_dns_url"
    private const val KEY_LAN_SHARE = "enable_lan_share"
    private const val KEY_LAN_PORT = "lan_proxy_port"
    private const val KEY_MULTI_HOP = "multi_hop_enabled"
    private const val KEY_CHAIN_RELAY_ID = "chain_relay_config_id"
    private const val KEY_PINNED_IDS = "pinned_config_ids"
    private const val KEY_AUTO_SYNC_HOURS = "auto_sync_hours"

    private val _settings = MutableStateFlow(VpnSettings())
    val settings: StateFlow<VpnSettings> = _settings.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stackId = prefs.getString(KEY_STACK, TunStackMode.MIXED.id)
        val dnsId = prefs.getString(KEY_DNS, DnsMode.FAKE_IP.id)
        val routeId = prefs.getString(KEY_ROUTING, RoutingMode.SMART_BYPASS.id)
        _settings.value = VpnSettings(
            autoBestMode = prefs.getBoolean(KEY_AUTO_BEST, true),
            stackMode = TunStackMode.entries.firstOrNull { it.id == stackId } ?: TunStackMode.MIXED,
            dnsMode = DnsMode.entries.firstOrNull { it.id == dnsId } ?: DnsMode.FAKE_IP,
            routingMode = RoutingMode.entries.firstOrNull { it.id == routeId } ?: RoutingMode.SMART_BYPASS,
            mtu = prefs.getInt(KEY_MTU, 9000),
            tcpFastOpen = prefs.getBoolean(KEY_TFO, true),
            enableMultiplex = prefs.getBoolean(KEY_MUX, false),
            enableTlsFragment = prefs.getBoolean(KEY_FRAGMENT, false),
            utlsFingerprint = prefs.getString(KEY_FP, "chrome") ?: "chrome",
            enableIpv6 = prefs.getBoolean(KEY_IPV6, false),
            excludedPackages = prefs.getStringSet(KEY_EXCLUDED, emptySet())?.toSet() ?: emptySet(),
            enableEch = prefs.getBoolean(KEY_ECH, false),
            echQueryDomain = prefs.getString(KEY_ECH_DOMAIN, "cloudflare-ech.com") ?: "cloudflare-ech.com",
            enableAdBlock = prefs.getBoolean(KEY_ADBLOCK, true),
            customDnsUrl = prefs.getString(KEY_CUSTOM_DNS, "https://1.1.1.1/dns-query") ?: "https://1.1.1.1/dns-query",
            enableLanShare = prefs.getBoolean(KEY_LAN_SHARE, false),
            lanProxyPort = prefs.getInt(KEY_LAN_PORT, 10809),
            multiHopEnabled = prefs.getBoolean(KEY_MULTI_HOP, false),
            chainRelayConfigId = prefs.getString(KEY_CHAIN_RELAY_ID, "") ?: "",
            pinnedConfigIds = prefs.getStringSet(KEY_PINNED_IDS, emptySet())?.toSet() ?: emptySet(),
            autoSyncHours = prefs.getInt(KEY_AUTO_SYNC_HOURS, 0)
        )
    }

    fun update(context: Context, transform: (VpnSettings) -> VpnSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_AUTO_BEST, next.autoBestMode)
            .putString(KEY_STACK, next.stackMode.id)
            .putString(KEY_DNS, next.dnsMode.id)
            .putString(KEY_ROUTING, next.routingMode.id)
            .putInt(KEY_MTU, next.mtu)
            .putBoolean(KEY_TFO, next.tcpFastOpen)
            .putBoolean(KEY_MUX, next.enableMultiplex)
            .putBoolean(KEY_FRAGMENT, next.enableTlsFragment)
            .putString(KEY_FP, next.utlsFingerprint)
            .putBoolean(KEY_IPV6, next.enableIpv6)
            .putStringSet(KEY_EXCLUDED, next.excludedPackages)
            .putBoolean(KEY_ECH, next.enableEch)
            .putString(KEY_ECH_DOMAIN, next.echQueryDomain)
            .putBoolean(KEY_ADBLOCK, next.enableAdBlock)
            .putString(KEY_CUSTOM_DNS, next.customDnsUrl)
            .putBoolean(KEY_LAN_SHARE, next.enableLanShare)
            .putInt(KEY_LAN_PORT, next.effectiveLanPort)
            .putBoolean(KEY_MULTI_HOP, next.multiHopEnabled)
            .putString(KEY_CHAIN_RELAY_ID, next.chainRelayConfigId)
            .putStringSet(KEY_PINNED_IDS, next.pinnedConfigIds)
            .putInt(KEY_AUTO_SYNC_HOURS, next.autoSyncHours)
            .apply()
    }
}
