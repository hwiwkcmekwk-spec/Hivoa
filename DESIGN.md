# Hiva Config — Design System (`Modern Security Console`)

This document defines the visual language, design tokens, interaction rules, and data-honesty standards applied across Hiva Config (Phase 3 redesign).

---

## 1. Visual Direction

**Modern Security Console** — OLED-first, calm, RTL-native Persian interface inspired by enterprise network consoles (Cloudflare One, Tailscale, Proton VPN). Every visual surface prioritizes readability, honest telemetry, and zero decorative clutter.

- **No fake telemetry**: Unknown values render explicitly as `نامشخص`, `تست‌نشده`, or `--`.
- **No idle infinite animations**: Continuous animations (`rememberInfiniteTransition`) run **only** during active states (connecting, testing, syncing, live connected tunnel). When idle, screens render static calm frames.
- **Reduce Motion**: `rememberReduceMotion()` reads `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` and disables scale/morph animations when system animations are turned off.
- **Backdrop**: `MatrixGlyphRainBackdrop` was replaced with a static cached (`drawWithCache`) low-alpha blueprint edge grid strictly near top (22%) and bottom (20%) screen edges with a subtle single radial accent glow.

---

## 2. Color & OLED Palette Tokens

All three palettes enforce near-black OLED backgrounds, stepped surface elevation (`+4%` luminance per tier), crisp `6–8%` hairline borders, and a **single primary accent** per palette.

| Token | Sapphire (Default) | Terminal Emerald | Titanium Mono |
| :--- | :--- | :--- | :--- |
| `background` (OLED canvas) | `#05080D` | `#050A08` | `#07080B` |
| `surface` (primary card) | `#0E131B` | `#0C1511` | `#101217` |
| `surfaceElevated` (nested) | `#161D28` | `#14201B` | `#191C23` |
| `surfaceTertiary` (chip/track) | `#1F2735` | `#1D2C26` | `#232730` |
| `separator` (hairline) | `rgba(255,255,255,0.08)` | `rgba(255,255,255,0.08)` | `rgba(255,255,255,0.08)` |
| `accent` (single primary) | `#0A84FF` | `#00E676` | `#D6DAE0` |
| `onAccent` | `#FFFFFF` | `#04140B` | `#090B0E` |
| `dockGlass` | `rgba(11,16,23,0.87)` | `rgba(10,19,15,0.88)` | `rgba(14,16,21,0.88)` |

### Semantic Status Colors (Shared)
- **Connected / Verified / Alive**: `#30D158` (`AppleGreen`)
- **Connecting / Probe**: `#64D2FF` (`AppleTeal`)
- **Warning / Degraded / Paused**: `#FF9F0A` (`AppleOrange`)
- **Error / Unreachable / Dead**: `#FF453A` (`AppleRed`)

### Contrast & Label Hierarchy (WCAG AA ≥ 4.5:1 on OLED canvas)
- `AppleTextPrimary`: `#F5F7FA` (> 17:1)
- `AppleTextSecondary`: `#A9B2C0` (> 8.5:1)
- `AppleTextTertiary`: `#8892A2` (> 5.6:1)

---

## 3. Typography

Local static TTF fonts bundled under `app/src/main/res/font/` via `font-util` (zero network font downloads, safe API 24–36):

- **UI / Persian**: `Vazirmatn` (`R.font.vazirmatn`, `HivaFontFamily`)
- **Technical / Numbers / IPs / Ports / Logs**: `JetBrains Mono` (`R.font.jetbrains_mono`, `HivaMonoFontFamily`) with `fontFeatureSettings = "tnum"` for tabular alignment.

> **Known limitation**: `font-util` installs static single-weight TTF files (`fvar: False`, `tnum: False`). Bold/Medium weights use Android synthetic weight rendering until multi-weight static files are bundled if desired.

| Scale | Size / Line Height | Family | Usage |
| :--- | :--- | :--- | :--- |
| Display Small | `30sp / 36sp` | Vazirmatn | Hero headlines |
| Headline Medium | `26sp / 32sp` | Vazirmatn | Screen titles |
| Title Large | `20sp / 26sp` | Vazirmatn | Sheet / dialog titles |
| Title Medium | `18sp / 24sp` | Vazirmatn | Card section titles |
| Title Small | `15sp / 21sp` | Vazirmatn | List row primary labels |
| Body Large / Med / Small | `14sp / 13sp / 12sp` | Vazirmatn | Descriptions & secondary metadata |
| Label Medium / Small | `11sp / 10sp` | JetBrains Mono (`tnum`) | Latencies, IPs, ports, versions, log timestamps |

---

## 4. Shape, Spacing & Touch Targets

- **Spacing grid**: 8dp base (`4dp` tight, `8dp` inline, `12dp` card internal gap, `16dp` screen edge & section gap).
- **Shapes (`HivaShapes`)**: `8dp` (XS badges), `12dp` (Small inputs), `16dp` (Medium nested cards/tiles), `20dp` (Large primary cards/sheets), `24dp` (XL hero containers).
- **Orb Hero Expressive Shape Morphing** (`animateDpAsState` in `VpnOrbHero.kt`):
  - `DISCONNECTED`: `76.dp` circle
  - `CONNECTING`: `42.dp` rounded square
  - `CONNECTED`: `34.dp` squircle
  - `DISCONNECTING`: `44.dp` rounded square
  - `ERROR`: `22.dp` sharper warning square
- **Liquid Glass**: Single-layer translucent dock & card rim (`0.7–0.9dp` subtle hairline border, no stacked multi-layer blurs).
- **Accessibility**: Minimum `48dp × 48dp` interactive touch targets (`minimumInteractiveComponentSize()`) on every button, tab pill, console icon, and palette swatch; meaningful Persian `contentDescription` on interactive icons.

---

## 5. Screen-by-Screen Structure

1. **خانه (Home — `VpnHomeScreen`)**:
   - Clean Persian state header (`قطع`, `در حال اتصال`, `متصل • تأییدشده`, etc.) — no slash-jargon.
   - Morphing hero connection orb with honest engine badge (`CoreVersionInfo.displayVersion()`).
   - `TunnelPipelineStrip` + `LiveTrafficWaveChart` showing real measured speeds and session bytes only.
2. **کانفیگ‌ها (Configs — `ConfigsScreen`)**:
   - `ClusterHealthHeroCard` showing real total/alive/best-ping/protocol segment counts.
   - Honest Persian status/empty states (`فهرست نودها خالی است`, `نود مطابقی یافت نشد`).
   - `ConfigCard` with `HivaMonoFontFamily` server/port/latency metrics.
3. **استخراج (Extractor — `ExtractorScreen`)**:
   - `NeuralHarvesterTopologyCard` displaying real configured sources and live fetch status (clean Persian header: `خط استخراج • N منبع`).
   - `LivePayloadScannerBar` showing real decoded URI protocol counts.
   - Persistent vault (`ذخیره‌سازی ماندگار`) and subscription quota card (`سهمیه اشتراک`).
4. **تشخیص شبکه (Diagnostics — `NetworkDiagnosticScreen`)**:
   - Side-by-side separation when connected: **شبکه دستگاه** vs **خروجی تونل (از داخل لوپ‌بک)**.
   - `SocThreatSonarRadar` plotting real nodes strictly by measured latency and **true geodesic azimuth bearing** (`GeoCoords.bearingDegrees`) from user's detected country. Omits nodes without real coordinates and Anycast/CDN nodes.
   - `InteractiveWireframeGlobe` using shared `GeoCoords` with **no Tehran fallback** when origin country is unknown.
   - `DnsRaceBattleCard` and `JitterOscilloscopeResult` for real TCP/jitter measurements.
5. **پروفایل (Profile — `CommunityProfileScreen`)**:
   - `HolographicBadgeCard` with real app `versionName`/`versionCode` and `CoreVersionInfo.displayVersion()`.
   - `CyberBentoStatTile` trio showing real alive/total, active stack, and MTU or session bytes.
   - `LiveOpsTerminalCard` with segmented **وضعیت** / **لاگ (N)** toggle reading real `CoreLogBuffer.entries`, plus Pause/Resume, Copy, and Clear actions.
   - Official channels deck (`کانال تلگرام`, `کانال روبیکا`, `ادمین و پشتیبانی`) and 3-palette OLED switcher (`Sapphire`, `Emerald`, `Titanium`).

---

## 6. Non-Real / Removed UI Elements (Phases 1–3)

To preserve 100% data honesty and calm visual design, the following placeholder or theatrical elements were removed:

- `PreloadedConfigDatabase` (hardcoded sample nodes) — removed.
- `HealthChecker` (unused duplicate probe utility) — removed.
- `KineticText` / `ScrambleText` theatrical character-scramble animations — removed.
- Fake static badges: `V2-SIG OK`, `SHIELD: MAX`, `ZERO-TRUST`, `ENCRYPTED COMMS`, hardcoded `"sing-box 1.12"` — removed.
- `computeShortSha256` dead helper with hardcoded fake fallback `"E4:7A:2C:9F:..."` — removed.
- Fake "admin online" green indicator dot — disabled/removed.
- Per-node `GEMINI READY` card on Diagnostics — removed and replaced with real `DEAD` count.
- `hashCode()`-based pseudo-random radar blip angles — replaced with real geodesic azimuth bearings.
- Hardcoded Tehran (`IR`) fallback on globe and radar when user country is unknown — removed.
- Falling Matrix character rain backdrop (`RainStream`) — replaced with calm static blueprint edge grid.
- Slash-jargon headers (`SHIELD // READY`, `SOC // LAB`, `ROUTE // ENCRYPTED`, `VAULT // PERSISTENT`, `CYBER OPS SUITE // 2026–2027`, etc.) — replaced with clear Persian labels.
- Idle infinite typewriter loop & blinking terminal cursor — replaced with clean static status + real `CoreLogBuffer` live log tab.

---

## 7. Roborazzi Screenshot Verification Matrix

15 screenshots generated via `./gradlew :app:testDebugUnitTest` under `app/src/test/screenshots/`:

| Screen | Sapphire | Emerald | Titanium |
| :--- | :--- | :--- | :--- |
| Home | `home_sapphire.png` | `home_terminal_emerald.png` | `home_titanium_mono.png` |
| Configs | `configs_sapphire.png` | `configs_terminal_emerald.png` | `configs_titanium_mono.png` |
| Extractor | `extractor_sapphire.png` | `extractor_terminal_emerald.png` | `extractor_titanium_mono.png` |
| Diagnostics | `diagnostics_sapphire.png` | `diagnostics_terminal_emerald.png` | `diagnostics_titanium_mono.png` |
| Profile | `profile_sapphire.png` | `profile_terminal_emerald.png` | `profile_titanium_mono.png` |
