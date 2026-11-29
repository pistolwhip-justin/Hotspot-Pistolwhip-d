# Development plan

Development proceeds through readiness-gated phases. The v0.1.x and v0.2.0 releases are historical prototypes built around the earlier conventional-hotspot assumptions; they do not satisfy the current Wi-Fi Direct design.

## Phase 1 — Wi-Fi Direct Share and credential handoff

- Establish a Share-side Wi-Fi Direct group using the exact approved SSID construction: `DIRECT-WH` + `IP-[phonename]` = `DIRECT-WHIP-[phonename]`. Do not add a second `IP-` segment.
- Generate a new session passphrase with the documented 18–20 character policy, including uppercase/lowercase, at least five digits and at least five approved special characters.
- Confirm group creation and returned credentials before showing Share as active.
- Bind the multi-client SOCKS5 TCP/UDP listener to the group-owner P2P interface, not a wildcard address on unrelated interfaces.
- Display SSID/password and P2P endpoint details.
- Share credentials only by user-initiated copy, standard Wi-Fi QR, or Android Sharesheet. The Sharesheet payload contains only SSID and password; do not hard-code destination apps or automatically send credentials.
- Keep secrets in memory for the active Share session only and clear them when Share stops.
- Preserve the OLED-black, system-scaled Material 3 UI and independent service/Quick Settings controls.

**Phase 1 automated gate:** unit tests for SSID construction, passphrase policy and QR parsing; compilation and APK assembly from committed source.

**Phase 1 device gate:** a real phone creates a visible Wi-Fi Direct group with the exact SSID, conventional Android Hotspot remains off, the P2P interface receives an address, and a second device can associate.

## Phase 2 — Receive association and device-wide tunnel

- If already connected to a matching `DIRECT-WHIP-` group, observe and validate that connection.
- Otherwise provide QR scanning and manual SSID/password entry.
- Pass user-selected credentials to Android through a local-only WifiNetworkSpecifier request (remove INTERNET capability). Android owns the approval UI and actual association; do not enumerate or silently choose saved networks. If the device lacks local-only STA concurrency, report Android's unavailable result and provide the system Wi-Fi settings fallback.
- Do not start Receive VPN before the expected Wi-Fi Direct network and SOCKS endpoint have been verified.
- Establish Android VpnService only after the user grants consent and the expected network is associated.
- Start the pinned HevSocks5Tunnel 2.20.0 native engine only after the VPN interface is established.
- Preserve TCP CONNECT, UDP ASSOCIATE, IPv4/IPv6 routes and DNS forwarding from the prior prototype, and bind the VPN to the selected Wi-Fi network.
- Keep health red until the endpoint probe and native tunnel checks succeed. A running service, group, listener or VPN interface alone is not proof of end-to-end forwarding.
- Update README, architecture, requirements, decisions, test plan, third-party notices and the versioned release workflow.

**Phase 2 automated gate:** runtime/build dependencies verified; Kotlin compilation and unit tests pass; native ABI checksums pass; debug APK assembles and is published from the exact source commit.

**Phase 2 device gate:** two real Android phones associate through QR and manual entry; Receive VPN starts only after association; TCP, UDP and DNS traffic traverse the Share phone; IPv6 is checked when supported; disconnect/stop/restart behavior is recorded. CI success is not physical acceptance.


## Phase 2 corrective iteration — Receive UX (v0.4.0)

User device feedback identified Wi-Fi enablement, credential-to-association handoff and manual Wi-Fi connection detection failures. This corrective iteration attempts Wi-Fi activation before falling back to the Android Wi-Fi system panel/settings, implements the DIRECT-WHIP scan/QR/manual picker, keeps the password step visible until association/tunnel success or failure, and detects a DIRECT-WHIP connection made through Android settings. Scan results are freshness-filtered; the Wi-Fi Direct group-owner address has a P2P API fallback. Auto reconnect is delegated to Android while its network request remains active; the app does not cache credentials or retry using a stored password. The release gate is a successful CI build/test and a published test APK; real two-device association and tunnel traffic remain a separate physical acceptance gate. The branch's earlier implementation descriptions were corrected during this iteration and must not be treated as proof that device behavior works.

## Phase 3 — diagnostics and resilience (not part of this release)

- Compact verbose-style Wi-Fi Direct/radio statistics with five-second refresh and network callbacks.
- Best-effort restart attempts after unexpected service failure.
- Consent-based diagnostic log sharing and saving with credential/identifier redaction.
- Samsung/One UI background, battery, accessibility and long-duration validation.

This phase remains separate; no AI, cloud relay, remote VPN server, traffic inspection or automatic log upload is approved.

## Phase 1 & 2 release record

- Source merged to main: `ed0da0bf674514eb0bb4a7373f7119535ce4c478`.
- Test release: [v0.3.0](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.3.0), debug-signed sideload APK.
- Release workflow and tag-target verification: [run 46100179331](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46100179331).
- CI unit tests, native ABI checksum validation and APK assembly passed.
- Physical two-device association, end-to-end TCP/UDP/DNS/IPv6 and Samsung background acceptance remain pending user testing.
