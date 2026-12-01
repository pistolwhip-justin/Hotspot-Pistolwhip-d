# 📡 Hotspot Pistolwhip'd

&nbsp;&nbsp;![Android](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)&nbsp;&nbsp;&nbsp;&nbsp;![Maintained](https://img.shields.io/badge/maintained-active-green.svg)&nbsp;&nbsp;&nbsp;&nbsp;![Version](https://img.shields.io/badge/version-0.4.7-blueviolet.svg)

Welcome to **Hotspot Pistolwhip'd**—a little Wi-Fi Direct experiment built to make sharing and receiving a nearby phone's connection more explicit, without leaning on Android's usual hotspot/tethering flow. It is a standalone Android project, not *Phuck My Hotspot*; different app, different repository, different purpose.

## 🎭 Background

Android's built-in hotspot experience is convenient, but it doesn't expose the connection flow this project is exploring. This app uses a Wi-Fi Direct group, a local SOCKS5 endpoint, and a separate Receive-side tunnel to move traffic between nearby devices.

The point isn't to claim a magic carrier-policy bypass. Wi-Fi, Wi-Fi Direct, VPN permission, routing, and background behavior remain controlled by Android and the device manufacturer. The goal is a more deliberate, testable Share/Receive workflow.

### Why Wi-Fi Direct?

- 📡 **A separate P2P group** — Share creates a direct group with the project SSID format.
- 🔐 **Credentials stay user-controlled** — copy, show as QR, or share them through Android's Sharesheet.
- 🔁 **Two independent roles** — Share and Receive can be toggled separately.
- 🧭 **Android remains in charge** — system Wi-Fi and VPN consent prompts are used where the OS requires them.

## 🚀 What it does

- Share creates a Wi-Fi Direct group named **DIRECT-WHIP-[phonename]**.
- A session passphrase is generated and shown after group creation and endpoint readiness.
- The Share SOCKS5 TCP/UDP listener binds to the group-owner P2P interface.
- Credentials can be copied, displayed as a standard Wi-Fi QR code, or sent through Android's Sharesheet; the user chooses the receiving app.
- Share/Receive attempt to enable Wi-Fi when permitted. If Android or the OEM rejects the request, the app hands off to system Wi-Fi controls.
- Receive supports a DIRECT-WHIP scan list, QR scanning, and manual SSID/password entry.
- Receive can continue after the user connects to the expected group through Android Wi-Fi settings.
- After group and endpoint verification, Receive requests Android VPN consent and starts the native TUN-to-SOCKS5 tunnel.
- The receiver supports TCP, UDP, DNS and IPv4/IPv6 routing as the upstream network allows.
- Quick Settings tiles toggle only their own role; long-press and persistent notification taps open the app.
- True-black AMOLED UI, system-scaled typography and Material 3 dynamic accents.

## 📂 Repository Structure

```text
├── app/                         # Android application and services
├── docs/
│   ├── assets/                  # Project artwork
│   ├── ARCHITECTURE.md
│   ├── DECISIONS.md
│   ├── DEVELOPMENT_PLAN.md
│   ├── REQUIREMENTS.md
│   ├── TEST_PLAN.md
│   └── WIFI_DIRECT_SPEC.md
├── scripts/                     # Pinned native-library retrieval
├── .github/workflows/            # Versioned CI/release workflows
├── THIRD_PARTY_NOTICES.md
└── README.md
```

## 📱 Test APK — v0.4.7

The v0.4.7 Receive-toggle preflight test build is published by GitHub Actions after the versioned workflow passes:

- [GitHub Release page](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.4.7)
- [Direct APK download](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/download/v0.4.7/Hotspot-Pistolwhipd-v0.4.7-debug.apk)
- [SHA-256 checksum file](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/download/v0.4.7/SHA256SUMS-v0.4.7.txt)

The Receive dashboard toggle now checks Wi-Fi before proceeding. If Wi-Fi is off, it shows a brief Toast and leaves Receive inactive. If Wi-Fi is on but the phone is not connected to a DIRECT-WHIP network, the existing network-selection overlay opens. If a DIRECT-WHIP network is already connected, the overlay is skipped and Receive proceeds through Android VPN consent and the existing Share-endpoint/tunnel checks. Unit tests cover the preflight decision. This is a debug-signed sideload test APK—not a production release. CI cannot verify end-to-end phone traffic; physical two-device acceptance remains pending.

For v0.4.7, the dedicated release workflow also supports a controlled same-repository release-validation PR. In that path it checks out and tags the PR's current `main` base commit, and its final verification requires the release tag to resolve to that exact source SHA.

## 📱 Previous test release — v0.4.6

The v0.4.6 test build corrected the receiver's upstream network routing: the selected DIRECT-WHIP network is configured on the VPN Builder before TUN establishment, and the app process is temporarily bound to that P2P network for the native HevSocks5Tunnel sockets, restoring its previous binding on shutdown/failure.

## 📡 What the v0.4.5 checklist adds

Before each role card, the dashboard shows the following user-confirmation checklist:

**Share**
- Prior to sharing your internet please confirm the following:
- [ ] Mobile Hotspot is off
- [ ] Wi-Fi is on & NOT connected to a Wi-Fi network

**Receive**
- Prior to receiving internet please confirm the following:
- [ ] WI-FI is on & NOT connected to a Wi-Fi network
- [ ] After tapping the toggle to activate receive choose the Wi-Fi network that begins with 'DIRECT-WHIP'

Both items must be checked before Share or Receive starts. An incomplete toggle attempt displays a brief Toast. Quick Settings activation is also gated; stopping a role clears its confirmations.

## 🧪 Two-phone test

1. Install the same v0.4.7 APK on both phones.
2. On phone A, enable Share and confirm the SSID is exactly DIRECT-WHIP-[phonename].
3. Share the displayed QR or credentials using Android's Sharesheet.
4. On phone B, tap Receive. If Wi-Fi is off, confirm the Toast and turn Wi-Fi on yourself. If the phone is not connected to DIRECT-WHIP, the existing overlay opens. Complete the Receive preconnect checklist before starting association from the overlay; then scan/select, scan the QR, enter credentials, or use Android Wi-Fi settings. Once DIRECT-WHIP is connected, tap Receive again if needed; the overlay should be skipped and VPN consent/endpoint checks should proceed.
5. Approve Android's VPN permission.
6. Test TCP browsing, DNS and UDP-dependent apps through phone A; test IPv6 when supported by the group and upstream network.
7. Test disconnect/reconnect, stop/start, multiple receivers, screen-off behavior and Samsung/One UI background restrictions.

A green endpoint/tunnel indicator confirms the app's checks; it is not a substitute for testing ordinary apps' real traffic. v0.4.6 specifically fixes the selected-network binding used by the native tunnel; confirm browsing on both phones rather than relying on the status indicator.

## ⚙️ Build from source

Requires JDK 17, Android SDK API 35 and Gradle 8.9.

```bash
bash scripts/fetch-native-libs.sh
gradle wrapper --gradle-version 8.9 --gradle-distribution-sha256-sum=d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab
./gradlew --no-daemon testDebugUnitTest assembleDebug
```

The versioned GitHub Actions workflow checks pinned native-library hashes, runs unit tests, assembles the debug APK, checks APK ZIP integrity and publishes the APK and checksum.

## 🛠️ Development

This repository follows the shared [development protocols](https://github.com/pistolwhip-justin/development-protocols-n-assets/blob/main/DEVELOPMENT_PROTOCOLS.md). Read the project requirements, plan, architecture, decision record and test plan before changing scope.

## ⚠️ Limitations & known rough edges

- Android/Samsung controls Wi-Fi Direct, Wi-Fi activation, network association and background execution; behavior varies by device and OS version.
- Wi-Fi scan results may require location permission and Location Services. Some devices do not expose Wi-Fi Direct group-owner networks to ordinary Wi-Fi scanning or `WifiNetworkSpecifier`.
- Android 10+ is required for the custom group SSID and app-assisted association.
- Physical two-device TCP/UDP/DNS forwarding, IPv6 and long-duration Samsung behavior must be validated separately from CI. The v0.4.6 network-binding correction is not yet physically verified.
- No kill switch is implemented; if the VPN service exits, Android may restore normal routing.
- Detailed verbose radio statistics and automatic recovery/log-sharing are deferred.
- AI, cloud relay, remote VPN server and traffic inspection are outside the approved scope.

## 🙏 Acknowledgments

The receiver uses [HevSocks5Tunnel](https://github.com/heiher/hev-socks5-tunnel) 2.20.0 (MIT). QR generation/scanning uses ZXing and JourneyApps Android Embedded. See [third-party notices](THIRD_PARTY_NOTICES.md) for attribution and license details.

---

Last updated: 2026-12-01 (v0.4.7 Receive preflight)
