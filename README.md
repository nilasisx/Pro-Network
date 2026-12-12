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
