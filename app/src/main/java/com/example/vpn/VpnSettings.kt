package com.example.vpn

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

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

enum class ConnectionPreset(
    val id: String,
    val label: String,
    val badge: String,
    val subtitle: String
) {
    SAFE_MOBILE("safe_mobile", "موبایل پایدار", "SAFE", "بهترین برای همراه اول/ایرانسل (gVisor · MTU 1380)"),
    TURBO_SPEED("turbo", "توربو سرعت", "FAST", "حداکثر سرعت دانلود و وب‌گردی (Mixed · FakeIP)"),
    STEALTH_DPI("stealth", "ضد‌DPI حداکثر", "STEALTH", "عبور از فیلترینگ شدید (Fragment · ECH · MTU 1280)"),
    GAMING("gaming", "گیمینگ", "PING", "کمترین لگ و جیتر برای بازی آنلاین (System · بدون Mux)")
}

data class BypassAppPreset(
    val packageName: String,
    val label: String,
    val emoji: String = ""
)

val POPULAR_BYPASS_APPS: List<BypassAppPreset> = listOf(
    BypassAppPreset("ir.resaneh1.iptv", "روبیکا"),
    BypassAppPreset("ir.eitaa.messenger", "ایتا"),
    BypassAppPreset("ir.nasim", "بله"),
    BypassAppPreset("org.telegram.messenger", "تلگرام"),
    BypassAppPreset("com.whatsapp", "واتساپ"),
    BypassAppPreset("com.instagram.android", "اینستاگرام"),
    BypassAppPreset("com.google.android.youtube", "یوتیوب"),
    BypassAppPreset("cab.snapp.passenger", "اسنپ"),
    BypassAppPreset("com.digikala", "دیجی‌کالا"),
    BypassAppPreset("com.aparat", "آپارات"),
    BypassAppPreset("com.samanpr.blu", "بلوبانک"),
    BypassAppPreset("com.sibche.aspardproject.app", "آپ"),
    BypassAppPreset("ir.divar", "دیوار"),
    BypassAppPreset("com.tapsi.passenger", "تپسی")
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
    val mtu: Int = 1400,
    val tcpFastOpen: Boolean = false,
    val enableMultiplex: Boolean = false,
    val enableTlsFragment: Boolean = false,
    val utlsFingerprint: String = "chrome",
    val enableIpv6: Boolean = false,
    val excludedPackages: Set<String> = emptySet(),
    val enableEch: Boolean = false,
    val echQueryDomain: String = "cloudflare-ech.com",
    val enableAdBlock: Boolean = false,
    val customDnsUrl: String = "https://1.1.1.1/dns-query",
    val enableLanShare: Boolean = false,
    val lanProxyPort: Int = 0,
    val lanProxyUser: String = "hiva",
    val lanProxyPass: String = "",
    val enableKillSwitch: Boolean = false,
    val renameConfigsToAppName: Boolean = false,
    val useMirrorsForCustomSub: Boolean = false,
    val multiHopEnabled: Boolean = false,
    val chainRelayConfigId: String = "",
    val pinnedConfigIds: Set<String> = emptySet(),
    val autoSyncHours: Int = 0,
    val activePresetId: String = ConnectionPreset.TURBO_SPEED.id
) {
    fun applyPreset(preset: ConnectionPreset): VpnSettings = when (preset) {
        ConnectionPreset.SAFE_MOBILE -> copy(
            stackMode = TunStackMode.GVISOR,
            dnsMode = DnsMode.FAKE_IP,
            routingMode = RoutingMode.SMART_BYPASS,
            mtu = 1380,
            tcpFastOpen = false,
            enableMultiplex = false,
            enableTlsFragment = false,
            enableEch = false,
            enableAdBlock = false,
            utlsFingerprint = "chrome",
            activePresetId = preset.id
        )
        ConnectionPreset.TURBO_SPEED -> copy(
            stackMode = TunStackMode.MIXED,
            dnsMode = DnsMode.FAKE_IP,
            routingMode = RoutingMode.SMART_BYPASS,
            mtu = 1400,
            tcpFastOpen = false,
            enableMultiplex = false,
            enableTlsFragment = false,
            enableEch = false,
            enableAdBlock = false,
            utlsFingerprint = "chrome",
            activePresetId = preset.id
        )
        ConnectionPreset.STEALTH_DPI -> copy(
            stackMode = TunStackMode.MIXED,
            dnsMode = DnsMode.FAKE_IP,
            routingMode = RoutingMode.SMART_BYPASS,
            mtu = 1280,
            tcpFastOpen = false,
            enableMultiplex = false,
            enableTlsFragment = true,
            enableEch = true,
            enableAdBlock = false,
            utlsFingerprint = "randomized",
            activePresetId = preset.id
        )
        ConnectionPreset.GAMING -> copy(
            stackMode = TunStackMode.SYSTEM,
            dnsMode = DnsMode.FAKE_IP,
            routingMode = RoutingMode.SMART_BYPASS,
            mtu = 1400,
            tcpFastOpen = false,
            enableMultiplex = false,
            enableTlsFragment = false,
            enableEch = false,
            enableAdBlock = false,
            utlsFingerprint = "chrome",
            activePresetId = preset.id
        )
    }

    val effectiveMtu: Int
        get() = clampMtu(mtu, stackMode)

    val effectiveLanPort: Int
        get() = if (lanProxyPort in 1025..65535 && lanProxyPort != 10811) lanProxyPort else 10809

    val engineSummary: String
        get() = buildString {
            append(stackMode.id.uppercase())
            append(" · ")
            append(if (dnsMode == DnsMode.FAKE_IP) "FakeIP" else "DoH")
            if (enableEch) append(" · ECH")
            if (enableAdBlock) append(" · ADBLOCK")
            if (enableKillSwitch) append(" · KILL")
            if (multiHopEnabled && chainRelayConfigId.isNotBlank()) append(" · HOP2")
        }

    companion object {
        private const val PASS_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        private val secureRandom = SecureRandom()

        fun clampMtu(rawMtu: Int, stackMode: TunStackMode): Int {
            return if (stackMode == TunStackMode.GVISOR) {
                rawMtu.coerceIn(1280, 1500)
            } else {
                rawMtu.coerceIn(1280, 9000)
            }
        }

        fun generateRandomLanPort(): Int {
            val port = 20000 + secureRandom.nextInt(30000)
            return if (port == 10811) port + 1 else port
        }

        fun generateRandomPassword(length: Int = 14): String {
            return buildString(length) {
                repeat(length) {
                    append(PASS_CHARS[secureRandom.nextInt(PASS_CHARS.length)])
                }
            }
        }
    }
}

object VpnSettingsStore {
    private const val LEGACY_PREFS_NAME = "hiva_vpn_settings_v6"
    private const val FALLBACK_LEGACY_PREFS_NAME = "hiva_vpn_settings_v3"
    private const val PREFS_NAME = "hiva_vpn_settings_v7"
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
    private const val KEY_LAN_USER = "lan_proxy_user"
    private const val KEY_LAN_PASS = "lan_proxy_pass"
    private const val KEY_KILL_SWITCH = "enable_kill_switch"
    private const val KEY_RENAME_TO_APP = "rename_configs_to_app_name"
    private const val KEY_CUSTOM_MIRRORS = "use_mirrors_for_custom_sub"
    private const val KEY_MULTI_HOP = "multi_hop_enabled"
    private const val KEY_CHAIN_RELAY_ID = "chain_relay_config_id"
    private const val KEY_PINNED_IDS = "pinned_config_ids"
    private const val KEY_AUTO_SYNC_HOURS = "auto_sync_hours"
    private const val KEY_ACTIVE_PRESET = "active_preset_id"

    private val _settings = MutableStateFlow(VpnSettings())
    val settings: StateFlow<VpnSettings> = _settings.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_STACK)) {
            val legacy = appCtx.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            val fallbackLegacy = appCtx.getSharedPreferences(FALLBACK_LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            val src = if (legacy.contains(KEY_STACK)) legacy else fallbackLegacy
            val clean = VpnSettings(
                autoBestMode = src.getBoolean(KEY_AUTO_BEST, true),
                excludedPackages = src.getStringSet(KEY_EXCLUDED, emptySet())?.toSet() ?: emptySet(),
                pinnedConfigIds = src.getStringSet(KEY_PINNED_IDS, emptySet())?.toSet() ?: emptySet(),
                autoSyncHours = src.getInt(KEY_AUTO_SYNC_HOURS, 0),
                lanProxyPort = VpnSettings.generateRandomLanPort(),
                lanProxyUser = "hiva",
                lanProxyPass = VpnSettings.generateRandomPassword()
            )
            _settings.value = clean
            persist(appCtx, clean)
            return
        }
        val stackId = prefs.getString(KEY_STACK, TunStackMode.MIXED.id)
        val dnsId = prefs.getString(KEY_DNS, DnsMode.FAKE_IP.id)
        val routeId = prefs.getString(KEY_ROUTING, RoutingMode.SMART_BYPASS.id)
        val stackMode = TunStackMode.entries.firstOrNull { it.id == stackId } ?: TunStackMode.MIXED
        val savedMtu = prefs.getInt(KEY_MTU, 1400)
        val savedLanPort = prefs.getInt(KEY_LAN_PORT, 0)
        val savedLanPass = prefs.getString(KEY_LAN_PASS, "").orEmpty()
        val effectiveLanPort = if (savedLanPort in 1025..65535 && savedLanPort != 10811) savedLanPort else VpnSettings.generateRandomLanPort()
        val effectiveLanPass = savedLanPass.ifBlank { VpnSettings.generateRandomPassword() }

        val loadedSettings = VpnSettings(
            autoBestMode = prefs.getBoolean(KEY_AUTO_BEST, true),
            stackMode = stackMode,
            dnsMode = DnsMode.entries.firstOrNull { it.id == dnsId } ?: DnsMode.FAKE_IP,
            routingMode = RoutingMode.entries.firstOrNull { it.id == routeId } ?: RoutingMode.SMART_BYPASS,
            mtu = VpnSettings.clampMtu(savedMtu, stackMode),
            tcpFastOpen = prefs.getBoolean(KEY_TFO, false),
            enableMultiplex = prefs.getBoolean(KEY_MUX, false),
            enableTlsFragment = prefs.getBoolean(KEY_FRAGMENT, false),
            utlsFingerprint = prefs.getString(KEY_FP, "chrome") ?: "chrome",
            enableIpv6 = prefs.getBoolean(KEY_IPV6, false),
            excludedPackages = prefs.getStringSet(KEY_EXCLUDED, emptySet())?.toSet() ?: emptySet(),
            enableEch = prefs.getBoolean(KEY_ECH, false),
            echQueryDomain = prefs.getString(KEY_ECH_DOMAIN, "cloudflare-ech.com") ?: "cloudflare-ech.com",
            enableAdBlock = prefs.getBoolean(KEY_ADBLOCK, false),
            customDnsUrl = prefs.getString(KEY_CUSTOM_DNS, "https://1.1.1.1/dns-query") ?: "https://1.1.1.1/dns-query",
            enableLanShare = prefs.getBoolean(KEY_LAN_SHARE, false),
            lanProxyPort = effectiveLanPort,
            lanProxyUser = prefs.getString(KEY_LAN_USER, "hiva").orEmpty().ifBlank { "hiva" },
            lanProxyPass = effectiveLanPass,
            enableKillSwitch = prefs.getBoolean(KEY_KILL_SWITCH, false),
            renameConfigsToAppName = prefs.getBoolean(KEY_RENAME_TO_APP, false),
            useMirrorsForCustomSub = prefs.getBoolean(KEY_CUSTOM_MIRRORS, false),
            multiHopEnabled = prefs.getBoolean(KEY_MULTI_HOP, false),
            chainRelayConfigId = prefs.getString(KEY_CHAIN_RELAY_ID, "") ?: "",
            pinnedConfigIds = prefs.getStringSet(KEY_PINNED_IDS, emptySet())?.toSet() ?: emptySet(),
            autoSyncHours = prefs.getInt(KEY_AUTO_SYNC_HOURS, 0),
            activePresetId = prefs.getString(KEY_ACTIVE_PRESET, ConnectionPreset.TURBO_SPEED.id) ?: ConnectionPreset.TURBO_SPEED.id
        )
        _settings.value = loadedSettings
        if (savedLanPort != effectiveLanPort || savedLanPass.isBlank()) {
            persist(appCtx, loadedSettings)
        }
    }

    fun update(context: Context, transform: (VpnSettings) -> VpnSettings) {
        val transformed = transform(_settings.value)
        val normalized = transformed.copy(
            mtu = VpnSettings.clampMtu(transformed.mtu, transformed.stackMode),
            lanProxyPort = if (transformed.lanProxyPort in 1025..65535 && transformed.lanProxyPort != 10811) {
                transformed.lanProxyPort
            } else {
                VpnSettings.generateRandomLanPort()
            },
            lanProxyUser = transformed.lanProxyUser.trim().ifBlank { "hiva" },
            lanProxyPass = transformed.lanProxyPass.ifBlank { VpnSettings.generateRandomPassword() }
        )
        _settings.value = normalized
        persist(context.applicationContext, normalized)
    }

    private fun persist(appCtx: Context, next: VpnSettings) {
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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
            .putInt(KEY_LAN_PORT, next.lanProxyPort)
            .putString(KEY_LAN_USER, next.lanProxyUser)
            .putString(KEY_LAN_PASS, next.lanProxyPass)
            .putBoolean(KEY_KILL_SWITCH, next.enableKillSwitch)
            .putBoolean(KEY_RENAME_TO_APP, next.renameConfigsToAppName)
            .putBoolean(KEY_CUSTOM_MIRRORS, next.useMirrorsForCustomSub)
            .putBoolean(KEY_MULTI_HOP, next.multiHopEnabled)
            .putString(KEY_CHAIN_RELAY_ID, next.chainRelayConfigId)
            .putStringSet(KEY_PINNED_IDS, next.pinnedConfigIds)
            .putInt(KEY_AUTO_SYNC_HOURS, next.autoSyncHours)
            .putString(KEY_ACTIVE_PRESET, next.activePresetId)
            .apply()
    }
}
