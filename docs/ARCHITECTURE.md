# Architecture

## Product topology

The app uses a direct Wi-Fi Direct group:

- **Share:** creates the group-owner network and hosts a multi-client SOCKS5 endpoint on the P2P interface.
- **Receive:** associates with that network through Android's user-approved Wi-Fi connection flow, establishes Android VpnService, and forwards device traffic to Share.

Android's conventional Hotspot/tethering API is not used as the Share transport. The required SSID is exactly `DIRECT-WHIP-[phonename]`; see [WIFI_DIRECT_SPEC.md](WIFI_DIRECT_SPEC.md).

## Share role

1. `WifiDirectGroup` requests a Wi-Fi Direct group using Android's `WifiP2pManager` and `WifiP2pConfig.Builder`.
2. The group SSID and passphrase are retrieved from Android's group information and validated against the requested value and credential policy.
3. `ShareService` waits for an IPv4 address on the group-owner P2P interface.
4. The SOCKS5 server binds directly to that P2P address and port 1080; accepted clients are additionally checked against the interface subnet.
5. Share health turns green only after the listener binds and starts accepting connections.
6. Credentials are held in process memory for the active Share session and cleared when Share stops.
7. The Share panel offers copy, a standard Wi-Fi QR code and Android Sharesheet. The share text contains only the SSID and password.

No credentials, phone number, hardware identifier or diagnostic data are included in the transfer payload or written to logs.

## Receive association

1. If Wi-Fi is off, the Activity first calls the platform Wi-Fi enable API. If rejected, it opens the Wi-Fi system panel (full Wi-Fi settings fallback) and resumes the pending action when Wi-Fi becomes enabled. If a matching DIRECT-WHIP network is already connected, the Activity starts monitoring directly; otherwise it opens the network picker.
2. The picker reads Wi-Fi scan results (filtered to DIRECT-WHIP) and offers QR scanning, manual entry and the Android Wi-Fi settings fallback. Android scan access requires runtime location permission and may depend on Location Services.
3. QR credentials prefill the second-step SSID/password form. Auto reconnect is checked by default. The app keeps the Android network request active when enabled, allowing Android to manage reconnection; it does not retain a password or implement retry logic.
4. The app passes the user's selection to Android through `WifiNetworkSpecifier`. The request removes `NET_CAPABILITY_INTERNET` because the P2P group is local-only; Android owns approval and association, and the app does not enumerate saved networks.
5. Android may satisfy the request as a secondary local-only Wi-Fi connection when the device supports STA concurrency. Unsupported device/OEM combinations may return `onUnavailable`; the app reports this and offers the system Wi-Fi settings fallback. If the user connects manually in settings, the Activity resumes and the Receive service's location-aware callback detects the matching SSID.
5. A network callback provides the associated `Network`. The service checks that the network is Wi-Fi and matches the expected SSID.
6. The service obtains the group-owner gateway from `LinkProperties`/DHCP where available, with `WifiP2pManager.requestConnectionInfo()` as the Wi-Fi Direct-specific fallback, then performs a SOCKS5 TCP CONNECT probe over the selected network.
7. If the endpoint is unavailable, Receive remains unhealthy and the VPN is not started.

## VPN and TUN-to-SOCKS data plane

1. The user grants Android VpnService consent.
2. After expected network association and endpoint validation, `TunnelVpnService` establishes a TUN interface and binds the VPN's underlying network to the selected Wi-Fi network.
3. The app's own UID is excluded from its VPN to prevent the native SOCKS transport from recursively entering the TUN.
4. HevSocks5Tunnel 2.20.0 (MIT) converts TUN packets to SOCKS5 TCP CONNECT and UDP ASSOCIATE flows to the Share endpoint.
5. The tunnel config routes IPv4/IPv6 default traffic and DNS through the native engine. IPv6 remains dependent on the network's support.
6. The tunnel stops when Receive is stopped, the underlying network is lost, VPN consent is revoked, or the native engine fails.

Native ABI libraries for arm64-v8a, armeabi-v7a, x86 and x86_64 are fetched from the pinned upstream release and SHA-256 verified by `scripts/fetch-native-libs.sh`. They are not committed as opaque binary assets. See [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).

## Layered health reporting

The app distinguishes:

1. Share service started.
2. Wi-Fi Direct group confirmed.
3. SOCKS5 listener bound to the P2P interface.
4. Receive associated with the expected group.
5. Share endpoint/upstream probe passed.
6. VPN interface established.
7. Native tunnel engine running.

A green service indicator is not a guarantee that arbitrary app traffic has been verified on a physical device. TCP, UDP, DNS and IPv6 acceptance remain device tests.

## Platform and privacy boundaries

- Android/Samsung owns group formation, network association, Wi-Fi settings, DHCP/IP assignment and background policy. Wi-Fi enablement is attempted through the platform API, but the OS may reject it; system settings is the fallback.
- Wi-Fi scan results require runtime location permission and may require Location Services. Wi-Fi Direct groups may not appear in ordinary scan results on all devices.
- Android 10+ is required for the custom group SSID and app-assisted local Wi-Fi request.
- The Share SOCKS endpoint is unauthenticated and is intended only for the private Wi-Fi Direct group. It binds to the P2P interface and checks peer subnet.
- No cloud relay, remote VPN server, TLS interception, traffic inspection, browsing-history collection, automatic log upload or AI service is part of this phase.
- No kill switch is implemented; if the VPN exits, Android may restore normal routing.


## Preconnect checklist and activation gate (v0.4.5)

The dashboard places each role's preconnect instruction and two checkboxes directly above its existing role card, using paragraph-sized text. Share confirms Mobile Hotspot is off and Wi-Fi is on but not connected to a Wi-Fi network. Receive confirms Wi-Fi is on and disconnected, plus the user's intention to select a network beginning with `DIRECT-WHIP` after enabling Receive. Checkbox values are stored in the app's existing private preferences so the Quick Settings tiles and service entry points can enforce the same gate. An incomplete attempt shows a short Toast and does not start the service. Stopping a role clears that role's checklist so the user confirms again next time. These are explicit user confirmations; the app does not claim to automatically verify the mobile-hotspot state or that Wi-Fi is disconnected.


## v0.4.6 — Native tunnel upstream routing correction

The v0.4.5 receiver incorrectly called `VpnService.setUnderlyingNetworks(arrayOf(network))` before `Builder.establish()`. Android documents that this service method only succeeds after the VPN is established; before establishment, the network must be supplied through `VpnService.Builder.setUnderlyingNetworks()`. In addition, the selected underlying network is descriptive/system routing metadata and does not automatically bind sockets created internally by the native HevSocks5Tunnel engine.

The v0.4.6 correction:

1. Requires the selected DIRECT-WHIP `Network` for a receiver tunnel.
2. Supplies it to `Builder.setUnderlyingNetworks()` before establishing the TUN interface.
3. Binds the app process to that local-only Wi-Fi Direct network before starting the native engine, so its internally-created SOCKS TCP/UDP sockets reach the Share phone rather than the receiver's default network.
4. Preserves the app-UID VPN exclusion to avoid recursive TUN routing.
5. Restores the process's previous network binding after native shutdown or startup failure.

This is a code-level routing correction supported by Android's API contract. It still requires the user's physical two-phone test to verify end-to-end forwarding on the target devices.
