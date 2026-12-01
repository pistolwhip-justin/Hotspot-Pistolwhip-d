# Product requirements

The authoritative Wi-Fi Direct behavior is described in [WIFI_DIRECT_SPEC.md](WIFI_DIRECT_SPEC.md). These requirements define the current Phase 1 and Phase 2 test release.

## Product identity and scope

1. The app display name is exactly **Hotspot Pistolwhip'd**.
2. The project is a standalone Android application with project-owned source, application identity and release channel.
3. Share and Receive are independent roles, each controlled by one toggle.
4. Stopping either role must not close the app UI or stop the other role.
5. No root, cloud relay, remote VPN server, AI service or traffic inspection is required.

## Phase 1 — Share

6. Share creates a Wi-Fi Direct group. Android's conventional Hotspot/tethering API is not the transport.
7. The SSID is formed exactly as `DIRECT-WH` + `IP-[phonename]` = `DIRECT-WHIP-[phonename]`. The implementation must not append an additional `IP-` segment.
8. The phone-name portion is normalized to SSID-safe ASCII and the full SSID stays within 32 bytes.
9. A fresh per-session passphrase is generated, 18–20 characters long, with uppercase and lowercase letters, at least five digits and at least five characters from `!@#$%^&*`. Credentials are not logged or persisted.
10. Share is shown active only after Android confirms group creation and the group credentials are verified.
11. The SOCKS5 listener starts only after group creation and binds to the Wi-Fi Direct group-owner interface. It must not be exposed on unrelated interfaces.
12. The Share panel shows the actual SSID, passphrase and available P2P endpoint information.
13. Credential transfer is user-initiated and limited to copy, a standard Wi-Fi QR code, and Android's standard Sharesheet. Sharesheet text contains only SSID and password; no fixed destination allowlist or automatic send is permitted.
14. Share supports multiple independent SOCKS5 TCP CONNECT and UDP ASSOCIATE sessions.

## Phase 2 — Receive and tunnel

15. Share may attempt the platform Wi-Fi enable API; if Android/OEM policy rejects it, Share opens Android's Wi-Fi system panel/settings. The dashboard Receive toggle has a separate preflight: if Wi-Fi is off, show a brief Toast that Wi-Fi must be turned on and leave Receive inactive without attempting to enable the radio or opening settings. If Wi-Fi is on but no DIRECT-WHIP network is currently connected (including when disconnected or connected to another SSID), show the existing Receive connection overlay. If the connected SSID begins with `DIRECT-WHIP`, skip the overlay and proceed to Android VPN consent and the existing receiver endpoint/tunnel checks.
16. Selecting a scan result or scanning the Share QR code advances to a password step and passes the selected SSID/password to Android through a local-only WifiNetworkSpecifier request (remove INTERNET capability). Android owns approval and association. The password step includes Auto reconnect, checked by default. Android owns association and reconnection while the app's network request remains active; the app does not persist passwords or run a credential-based retry loop. The app does not enumerate or silently select saved networks. Unsupported devices can use Android Wi-Fi settings; on return, Receive detects the connected DIRECT-WHIP network.
17. Receive must not establish a VPN while the user is still entering credentials or before the expected Wi-Fi Direct network and Share endpoint are verified.
18. Android VpnService consent is explicit. The VPN interface is established before the native tunnel starts.
19. The receiver tunnel forwards TCP and UDP through the Share SOCKS5 endpoint and routes IPv4, IPv6 and DNS as supported by the selected network.
20. The VPN is bound to the selected Wi-Fi network and the app's own UID is excluded to prevent proxy recursion.
21. Health remains red until the Share endpoint/upstream probe and native tunnel checks pass. A service toggle, group, listener or VPN interface alone is not proof of end-to-end forwarding.
22. Network loss, endpoint failure, VPN revocation or native engine failure clears the healthy state and stops the dependent tunnel.

## UI and platform behavior

23. Preserve true-black AMOLED styling, system-scaled Roboto/system typography, Material 3 dynamic accents, compact responsive spacing and the existing independent Quick Settings tiles.
24. Quick Settings tile taps toggle only their corresponding service; they do not open or foreground the app. Long-press opens the app through the tile settings activity. Persistent service notification taps open the app. Status-indicator taps do nothing.
25. Android/Samsung owns Wi-Fi Direct, Wi-Fi enablement, system approval and background execution. Share may attempt the platform Wi-Fi enable API when Wi-Fi is off; Android 10+ may reject global radio toggling for ordinary apps, in which case Share opens the Wi-Fi system panel/settings. The dashboard Receive toggle follows the explicit v0.4.7 preflight in requirement 15 and does not auto-enable Wi-Fi when off. Wi-Fi scan access requires runtime location permission and may depend on Location Services. Where platform operations are blocked, report the limitation and provide a system handoff.
26. Android 10 or newer is required for custom Wi-Fi Direct group names and the app-assisted credential association flow. Older versions may use the manual Android Wi-Fi settings path where supported.

## Explicit exclusions

- No conventional Android hotspot/tethering transport.
- No hard-coded sharing destination list.
- No automatic credential sharing or upload.
- No saved-network enumeration or silent network selection.
- No phone-number prerequisite.
- No kill switch/lockdown behavior in this phase.
- No AI, cloud relay, remote VPN server, traffic inspection or automatic log upload.

## Readiness status

- Historical v0.1.x and v0.2.0 releases do not implement the approved Wi-Fi Direct topology.
- Phase 1/2 source commit c0be9dde255cbb366711ac992a7a9397e06eb910 passed GitHub Actions unit tests and debug APK assembly; native ABI checksum validation also passed.
- v0.3.0 debug-signed test release is published through the dedicated versioned GitHub Release workflow.
- Physical-device acceptance remains separate and is recorded in [TEST_PLAN.md](TEST_PLAN.md).


## v0.4.5 — Preconnect checklist and activation gate

27. Place the user-confirmation checklist immediately above each Share and Receive section, using paragraph-sized instruction text rather than a new heading. Share must display exactly:

   - Prior to sharing your internet please confirm the following:
   - Mobile Hotspot is off
   - Wi-Fi is on & NOT connected to a Wi-Fi network

   Receive must display exactly:

   - Prior to receiving internet please confirm the following:
   - WI-FI is on & NOT connected to a Wi-Fi network
   - After tapping the toggle to activate receive choose the Wi-Fi network that begins with 'DIRECT-WHIP'

   Both items in the corresponding checklist must be checked before activation proceeds. An incomplete attempt displays a brief Toast-style message and leaves the role inactive. The same gate applies to Quick Settings tile activation and direct service starts. Checklist confirmations are per-role and are cleared when that role stops; they are user attestations, not automatic radio/network inspection.


## v0.4.6 — Receiver native-socket network binding

28. The receiver must explicitly route the native HevSocks5Tunnel engine's upstream SOCKS TCP/UDP sockets over the selected DIRECT-WHIP Wi-Fi Direct `Network`. The VPN Builder must declare that selected network before `establish()`. Because the native engine creates sockets without an Android `Network` parameter or per-socket binding hook, bind the app process to the selected network while the native engine is active; save and restore the process's prior network binding when the tunnel stops or fails. Do not call `VpnService.setUnderlyingNetworks()` before VPN establishment, and do not treat the VPN's underlying-network metadata alone as socket routing.


## v0.4.7 — Receive toggle preflight

29. The dashboard Receive toggle must evaluate Wi-Fi state and the currently connected SSID before requesting VPN consent or nearby-device permission. Wi-Fi off produces the specified Toast and leaves Receive inactive; no radio-enable attempt or settings handoff occurs from this toggle. A disconnected device or non-DIRECT-WHIP SSID opens the existing connection overlay. A connected DIRECT-WHIP SSID bypasses that overlay; the existing Receive preconnect checklist must still be complete before activation proceeds. A user-initiated association from the overlay is also gated by the checklist. The flow then proceeds through the existing VPN consent, Share endpoint validation and tunnel startup sequence. This preflight does not relax endpoint verification or the requirement that VPN/tunnel startup follow the expected group association.
