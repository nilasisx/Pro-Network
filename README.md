# Pro Network

> **Play Smooth. Stay Ahead.**  
> A lightweight, 100% rootless Android gaming network firewall, live India 4G/5G band analyzer, DNS benchmarker, and pre-match latency tester built with Kotlin & Jetpack Compose.

<p align="center">
  <img src="docs/logo.jpg" alt="Pro Network Logo" width="220" />
</p>

---

## Features

- **Local On-Device Firewall (`ProVpnService`):**
  - Uses Android's standard `VpnService` (`MTU 1500`) entirely on-device—zero traffic is routed to any external VPN server.
  - Prioritized games/apps and critical system telephony/GMS services bypass the local TUN directly via `addDisallowedApplication()` for zero added ping, while remaining background app traffic is dropped locally.
  - Includes Quick Settings Tile (`ProTileService`) and persistent foreground notification with instant **Disconnect**.
- **Real-Time Network & Wi-Fi Telemetry (`NetworkMonitor`):**
  - Reads real Wi-Fi PHY link speeds (`5 GHz` / `6 GHz` / `2.4 GHz`) via `WifiInfo`, live `TrafficStats` throughput in `Mbps` / `Gbps`, and optional 24-hour foreground/background insights via `NetworkStatsManager`.
- **India Live 4G/5G Band & Signal Analyzer (`IndiaBandMonitor`):**
  - Displays active Indian carrier context (**Jio**, **Airtel**, **Vi**, **BSNL**), serving band (`n78`, `n28`, `B40`, `B41`, `B3`, `B1`, `B8`, etc.), frequency (`MHz`/`GHz`), `RSRP` (`dBm`), `SINR` (`dB`), tower congestion warnings (`SINR < 5 dB`), and a **Smart Band-Drop Alert** with one-tap **Refresh Data** (`Settings.Panel.ACTION_INTERNET_CONNECTIVITY`).
- **Optional Gaming DNS Selector & Live UDP Benchmark (`DnsRepository`):**
  - Defaults to **Carrier Native** (no custom DNS detour), with 20+ presets (**Cloudflare Gaming**, **Google Public DNS**, **Quad9 Unfiltered ECS**, **OpenDNS**, **AdGuard DNS**, **ControlD**, **NextDNS**, etc.), Custom IPv4 entry, live concurrent UDP latency testing, and one-tap **Copy & Open Private DNS**.
- **Pre-Match Regional Ping, Jitter & Packet Loss Tester (`MatchReadinessTester`):**
  - Runs a 5-second burst of 15 TCP:443 probes against **Mumbai**, **Chennai**, or **Singapore** (using either Phone DNS or any chosen test DNS independently) and scores connection readiness (**Tournament Ready**, **Playable**, **Unstable Connection**).
- **Ghost-Touch Floating Alert Pill (`FloatingAlertService`):**
  - Uses `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN` so all game taps pass right through, monitoring battery thermal state passively via `ACTION_BATTERY_CHANGED` (`>= 41.0°C`).

---

## Privacy & Safety Guarantees

- **100% Local On-Device Operation:** The local `VpnService` firewall drops non-whitelisted background traffic directly on your phone. Zero user traffic is sent to any external VPN server.
- **Zero Data Collection:** No analytics, no crash trackers, no ads, no accounts, and no telemetry leaves your device (network calls are only made on-demand when you run the optional DNS Benchmark or Pre-Match Ping Test).
- **Minimal Permissions Only:** Uses scoped `<queries>` for launchable apps (instead of `QUERY_ALL_PACKAGES`), optional Precise Location only when you enable the 4G/5G Band Analyzer, and optional Overlay permission only if you enable In-Game Ghost Alerts.

---

## Installation & Setup Guide (Android 13–15)

### 1. Google Play Protect "Scan App" Prompt
Because **Pro Network** is distributed directly via GitHub Releases with an independent developer signature (`NilasisX`), Google Play Protect may prompt **"Scan app"** on your first sideloaded install:
- Tap **Scan app** (or **Install anyway** if shown) so Google Play Protect can verify the APK checksum—this is normal for any newly released open-source APK outside Google Play Store.
- You can inspect the entire source code in this repository or compile the APK yourself from source.

### 2. Fixing "Display over other apps" (Android 13/14/15 Restricted Settings)
If you enable **In-Game Ghost Alerts** in Settings and Android displays *"App was denied access / Restricted setting"* with a grayed-out toggle:
1. **Trigger the restriction once:** Tap **Overlay** in Pro Network Settings (or go to *Settings → Apps → Special app access → Display over other apps → Pro Network*) and tap the disabled toggle so the warning appears, then tap **OK**.
2. **Allow Restricted Settings:** Tap **App Info** (or long-press the Pro Network app icon → **App info**), tap the **3-dot menu (`⋮`)** in the top-right corner → tap **Allow restricted settings**, and verify with your PIN or fingerprint.
3. **Turn Overlay ON:** Return to **Display over other apps → Pro Network** and switch **Allow display over other apps** to **ON**.

*(Note: Installing via USB using `adb install -r Pro Network v1.0.0.apk` skips Android's sideload Restricted Settings lock automatically.)*

---

## Architecture

```text
app/src/main/java/com/theastramind/pronetwork/
├── data/
│   ├── AppRepository.kt           # Launchable app/game discovery & icon cache
│   ├── DnsRepository.kt           # DNS presets, IPv4 validation & UDP benchmark
│   ├── IndiaBandMonitor.kt        # 4G LTE / 5G NR band, frequency & SINR analyzer
│   ├── MatchReadinessTester.kt    # 15-probe regional ping, jitter & packet loss tester
│   ├── NetworkMonitor.kt          # Physical link & TrafficStats throughput telemetry
│   └── PreferencesRepository.kt   # Jetpack DataStore persistence
├── domain/model/
│   └── Models.kt                  # Immutable state & telemetry models
├── service/
│   ├── FloatingAlertService.kt    # Touch-pass-through overlay pill & thermal monitor
│   ├── ProNetworkController.kt    # Service lifecycle & VPN state controller
│   ├── ProTileService.kt          # Quick Settings tile integration
│   ├── ProVpnService.kt           # Local on-device VpnService blackhole & DNS forwarder
│   ├── VpnActionReceiver.kt       # Notification Disconnect broadcast handler
│   └── VpnStateHolder.kt          # Atomic in-memory VPN state holder
└── ui/
    ├── components/                # Glassmorphism cards, Canvas emblem & DNS sheet
    ├── screens/                   # Dashboard, App Selection & Settings screens
    ├── theme/                     # Deep Navy / Electric Purple / Neon Blue theme
    └── viewmodel/                 # ProNetworkViewModel
```

---

## Building from Source

1. Clone the repository and open the folder in **Android Studio** (JDK 17, Android SDK 35 / build-tools 34+).
2. Build a debug or release APK via Gradle:
   ```bash
   ./gradlew assembleDebug
   ./gradlew assembleRelease
   ```
   *(If `keystore.properties` is not present locally, release builds fall back cleanly to the standard debug signing config.)*

---

## Credits

- **Brand:** The AstraMind
- **Developer:** Nilasis Khanra (`NilasisX`)
