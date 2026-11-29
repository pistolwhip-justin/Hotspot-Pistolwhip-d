# 📡 Hotspot Pistolwhip'd

![Android](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white) ![Status](https://img.shields.io/badge/status-v0.4.2%20icon%20refresh%20test%20APK-brightgreen)

A standalone Android app from Pistol Whip Productions for sharing one phone's internet connection with nearby phones over a direct Wi-Fi Direct group—without using Android's conventional Hotspot/tethering transport.

## 🎨 Synthwave Hotspot Icon

![Hotspot Pistolwhip'd synthwave icon](docs/assets/hotspot-synthwave-icon.svg)

The transparent app/system icon now uses the neon purple, magenta and cyan 80s synthwave Wi-Fi artwork. The same drawable is assigned to the launcher/app icon and both Share/Receive Quick Settings tiles; Android launchers and system surfaces may apply their own masking or tint.

## 🎯 Phase 1 & 2 — Share and Receive

- Share creates a Wi-Fi Direct group using the exact SSID format **DIRECT-WHIP-[phonename]**.
- A fresh session passphrase is generated and shown only after group creation and the SOCKS endpoint are ready.
- The Share SOCKS5 TCP/UDP listener binds to the group-owner P2P interface.
- Credentials can be copied, displayed as a standard Wi-Fi QR code, or sent through Android's Sharesheet. No destination app list is hard-coded; Android offers compatible installed apps and the user chooses.
- With Wi-Fi off, Share/Receive attempt platform Wi-Fi activation. If Android/OEM policy rejects it, the app opens the Wi-Fi system panel or settings and resumes the requested flow when Wi-Fi is enabled.
- Receive provides a DIRECT-WHIP scan list, QR scanning, and manual SSID/password entry. Selecting a network opens a password step with Android-managed reconnect checked by default; the app does not cache the password or run a password retry loop.
- Receive can detect a DIRECT-WHIP network connected manually through Android Wi-Fi settings and continue into endpoint verification and the VPN/tunnel.
- After the expected group and Share endpoint are verified, Receive requests Android VPN consent and starts the native TUN-to-SOCKS5 tunnel.
- The receiver tunnel supports TCP, UDP, DNS and IPv4/IPv6 routing as the underlying network permits.
- Share and Receive controls remain independent. Quick Settings tile taps toggle only their role; long-press and persistent notification taps open the app.
- True-black AMOLED UI, system-scaled typography and Material 3 dynamic accents.

## 📦 Icon Refresh Test APK — v0.4.2

**CI-built and published:** debug-signed sideload test APK with the synthwave icon refresh.

- [GitHub Release page](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.4.2)
- [Download v0.4.2 APK directly](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/download/v0.4.2/Hotspot-Pistolwhipd-v0.4.2-debug.apk)
- [SHA-256 checksum file](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/download/v0.4.2/SHA256SUMS-v0.4.2.txt)

APK SHA-256: `2a5050adc338855725fa635b799f7abdbb4af6bb0bdf1438309c808c44db5ef9`

This remains a debug-signed test APK, not a production release. Physical two-device testing is still required.

## 📦 Test APK — v0.4.1

**Released and CI-verified:** v0.4.1 debug-signed sideload test APK.

- [GitHub Release page](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.4.1)
- [Download v0.4.1 APK directly](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/download/v0.4.1/Hotspot-Pistolwhipd-v0.4.1-debug.apk)
- [SHA-256 checksum file](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/download/v0.4.1/SHA256SUMS-v0.4.1.txt)

APK SHA-256: `027198467192c3dd0584c85e4b5f781dca8c839466c685c6dd5e5b20788fd324`

GitHub Actions [release run 46251699508](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46251699508) passed pinned native-library checksum validation, unit tests, APK assembly, APK ZIP integrity check and release/tag verification. The v0.4.1 tag resolves to source commit `4c5dc5823fc146bb1e636b55972739ff886dae94`.

This is a debug-signed sideload test APK, not a production or Play Store release. If Android refuses to update an older test build because its debug signing certificate differs, uninstall the previous test build and install v0.4.1.

## 📱 Two-phone test checklist

1. Install the same v0.4.1 APK on both phones.
2. On phone A, enable Share. Confirm the SSID is exactly DIRECT-WHIP-[phonename] and conventional Android Hotspot was not enabled.
3. Send the displayed QR or credentials through Android's Sharesheet.
4. On phone B, enable Receive, select the network or scan its QR, enter/confirm the password, and approve Android's connection prompt. If app-assisted association is unavailable, connect through Android Wi-Fi settings and return to the app.
5. Approve Android VPN permission.
6. Verify TCP web traffic, DNS and UDP-dependent apps through phone A. Check IPv6 when the group/upstream network supports it.
7. If phone B is already connected through Android settings, enable Receive and verify it skips the credential overlay and proceeds to endpoint/tunnel verification.
8. Test disconnect/reconnect, stopping Share/Receive, multiple receivers, screen-off/background behavior and Samsung/One UI restrictions.

A green health indicator confirms the app's endpoint and tunnel checks; it does not replace testing real traffic from ordinary apps. **Physical two-device acceptance remains pending user testing.**

## 🏗️ Architecture and project docs

- [Wi-Fi Direct product specification](docs/WIFI_DIRECT_SPEC.md)
- [Requirements](docs/REQUIREMENTS.md)
- [Development plan](docs/DEVELOPMENT_PLAN.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Decision record](docs/DECISIONS.md)
- [Test plan](docs/TEST_PLAN.md)
- [Third-party notices](THIRD_PARTY_NOTICES.md)

The receiver uses [HevSocks5Tunnel](https://github.com/heiher/hev-socks5-tunnel) 2.20.0 (MIT), with native ABI libraries fetched and SHA-256 verified during CI. QR generation/scanning uses ZXing and JourneyApps Android Embedded; see third-party notices.

## 🛠️ Build from source

Requires JDK 17, Android SDK API 35 and Gradle 8.9.

~~~bash
bash scripts/fetch-native-libs.sh
gradle wrapper --gradle-version 8.9 --gradle-distribution-sha256-sum=d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab
./gradlew --no-daemon testDebugUnitTest assembleDebug
~~~

The versioned GitHub Actions workflow validates pinned native libraries, runs unit tests and assembles the debug APK from committed source.

## ⚠️ Limitations

- Android/Samsung controls Wi-Fi Direct, Wi-Fi settings and background execution. Direct Wi-Fi activation may be rejected by Android/OEM policy; the app then hands off to system Wi-Fi controls.
- Wi-Fi scan results require location permission and may require Location Services. Some devices do not expose Wi-Fi Direct group-owner networks to ordinary Wi-Fi scanning or `WifiNetworkSpecifier`; use Android Wi-Fi settings and return to the app if needed.
- The app does not store Wi-Fi passwords or implement its own reconnect loop. Auto reconnect keeps Android's network request active so the OS can manage reconnection; actual behavior varies by device/OEM.
- Android 10+ is required for the custom group SSID and app-assisted association.
- Physical two-device TCP/UDP/DNS forwarding, IPv6 and long-duration Samsung behavior must be validated separately from CI.
- No kill switch is implemented; if the VPN service exits, Android may restore normal routing.
- Detailed verbose radio statistics and automatic recovery/log-sharing are deferred to a later phase.
- AI, cloud relay, remote VPN server and traffic inspection are outside the approved scope.

## 🏢 Project

Developed by **Pistol Whip Productions**.

---

Last updated: 2026-11-29
