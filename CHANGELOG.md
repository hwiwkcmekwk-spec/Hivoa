# Changelog

## [Unreleased] — v8.0 Rebuild

### Phase 1: Core, Security & Data Honesty
- **Core version detection & config compatibility (§1.2)**:
  - Added `CoreVersionInfo` to detect the runtime `libbox` version safely instead of hardcoding `sing-box 1.12` in UI, widgets, and profiles.
  - Removed deprecated `independent_cache` from generated DNS configs.
  - Version-gated TLS fragmentation (`record_fragment: true` on core >= 1.15; `fragment: true` + `fragment_fallback_delay` on older cores) and omitted TUN `stack` on core >= 1.15.
  - **Known blocker (§1.1)**: Official `SagerNet/sing-box` `libbox.aar` is not published on Maven Central and this build environment has no `go` compiler. `net.clever-vpn:libbox-android:2.1.6` remains temporarily in `libs.versions.toml` until an official `libbox.aar` built via Go/GitHub Actions is supplied in `app/libs/`.
- **Loopback tunnel proxy & honest exit verification (§1.3)**:
  - Always emits an internal loopback `mixed` inbound on `127.0.0.1:10811` (`loopback-in`), independent of LAN sharing.
  - Added `TunnelHttpClient` routing in-tunnel probes strictly through `127.0.0.1:10811`.
  - Updated `HivaVpnService.resolveExitGeoAsync` and `DnsLeakTester` to route through the loopback tunnel when connected.
  - Stopped `fetchMyIp()` and connected UI banners from mixing direct device IP/country with tunnel exit IP/country.
  - Renamed `LeakTestReport.dnsSafe` to `ipCheckPassed` + `routedThroughTunnel`, relabeled UI to «بررسی IP و IPv6», and added a browser link to `https://dnsleaktest.com`.
- **Honest diagnostics & Gemini testing (§1.4)**:
  - Added `PingTester.testGeminiThroughTunnel()` and restricted Gemini testing to active VPN tunnel sessions.
  - Removed per-node `"GEMINI READY"` badges from `ConfigCard` and `ConfigDetailSheet`.
  - Renamed DNS Race to «تأخیر اتصال به سرویس‌ها» and removed the Gemini target from it.
  - Renamed Packet Loss to «نرخ خطای اتصال» with configurable sample count (10 / 20 / 30; minimum 10).
- **Removed fake/unverified data & dead code (§1.5)**:
  - Deleted `PreloadedConfigDatabase.kt` and `HealthChecker.kt`; vault starts empty with honest copy.
  - Replaced `ScrambleText` / `ScrambleNumberText` with plain `Text` and deleted `KineticText.kt`.
  - Removed fake status badges (`V2-SIG OK`, `SHIELD: MAX`, `ZERO-TRUST`, `ENCRYPTED COMMS`, `hiva@ops:~# status`, fake SHA-256 fingerprint strip, fake admin online dot, hardcoded `TLS+FRAG`, hardcoded `۸ منبع`, hardcoded Tehran origin on world map).
  - Fixed `groupCount` inflation bug in `VpnHomeScreen.kt`.
- **HTTPS-only & privacy (§1.6)**:
  - Removed `http://ip-api.com` endpoints and cleartext exception from `network_security_config.xml`.
  - Replaced `v2rayNG/...` User-Agent with `HivaConfig/<version>`.
  - Disabled third-party fetch mirrors for custom subscription URLs by default (`useMirrorsForCustomSub = false`).
  - Disabled automatic GeoIP lookups inside `batchTestPings` / `testSingleConfig` and removed silent background GeoIP resolution.
- **Full JSON/YAML parsing & config preservation (§1.7)**:
  - Added `ProxyConfig.rawOutboundJson` (persisted via `ConfigStorage`) so native sing-box JSON, Xray JSON, and Clash YAML outbounds preserve TLS/Reality/uTLS/transport/SNI/path/Host/gRPC fields.
  - Preserved original node names by default (`renameConfigsToAppName = false`).
- **VPN reliability & security controls (§1.8)**:
  - Added `KEY_WAS_CONNECTED` / `KEY_USER_STOPPED` persistence in `HivaVpnService` for honest sticky restart handling.
  - Added `enableKillSwitch` (`VpnService.Builder.setBlocking(true)`) + system VPN settings shortcut (`Settings.ACTION_VPN_SETTINGS`).
  - Required username/password authentication on LAN share inbound (`lan-in`) with random high port (avoiding `10811`) and security warning.
  - Unified DNS spoof detection in `PingTester.isDnsSpoofed`.
  - Fixed MTU clamping in `VpnSettings.clampMtu` (1280..1500 for gVisor, 1280..9000 otherwise).
  - Replaced `"SHIELD"` with `"ADBLOCK"` in `VpnSettings.engineSummary`.
- **Tests**:
  - Updated `SingBoxConfigBuilderTest.kt` for loopback inbound, `proxy` selector, no `independent_cache`, core >= 1.15 `record_fragment`/TUN stack omission, and LAN authentication.
