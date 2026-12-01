# Development plan

Development proceeds through readiness-gated phases. The v0.1.x and v0.2.0 releases are historical prototypes built around earlier conventional-hotspot assumptions; they do not satisfy the current Wi-Fi Direct design.

## Phase 1 — Wi-Fi Direct Share and credential handoff

- Establish a Share-side Wi-Fi Direct group using the exact approved SSID construction: `DIRECT-WH` + `IP-[phonename]` = `DIRECT-WHIP-[phonename]`. Do not add a second `IP-` segment.
- Generate a new session passphrase with the documented 18–20 character policy, including uppercase/lowercase, at least five digits and at least five approved special characters.
- Confirm group creation and returned credentials before showing Share as active.
- Bind the multi-client SOCKS5 TCP/UDP listener to the group-owner P2P interface, not a wildcard address on unrelated interfaces.
- Display SSID/password and P2P endpoint details.
- Share credentials only by user-initiated copy, standard Wi-Fi QR, or Android Sharesheet. The Sharesheet payload contains only SSID and password; do not hard-code destination apps or automatically send credentials.
- Keep secrets in memory for the active Share session only and clear them when Share stops.
- Preserve OLED-black, system-scaled Material 3 UI and independent service/Quick Settings controls.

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

## Phase 2 corrective iteration — Receive UX (source changes v0.4.0)

User device feedback identified Wi-Fi enablement, credential-to-association handoff and manual Wi-Fi connection detection failures. The corrective source changes attempt Wi-Fi activation before falling back to Android Wi-Fi system controls, implement the DIRECT-WHIP scan/QR/manual picker, keep the password step visible until association/tunnel success or failure, and detect a DIRECT-WHIP connection made through Android settings. Scan results are freshness-filtered; the Wi-Fi Direct group-owner address has a P2P API fallback. Auto reconnect is delegated to Android while its network request remains active; the app does not cache credentials or retry using a stored password.

The source changes were merged to main through [PR #8](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/pull/8), merge commit `ff3a05398aec93aca6ebef8eaaac4ef95a0ecb90`, with follow-up commit `fc39cbce03335e10dd2ad92e6e19812691906b69`. These merge facts do not establish physical-device behavior.

## v0.4.1 — Test APK delivery correction

- The v0.4.0 source iteration was merged; its release asset had been published, but it was not verified or attached in the earlier response.
- v0.4.1 is a patch-versioned test release carrying the merged Receive UX corrections and follow-up fixes without changing the approved feature scope.
- Android version metadata: `versionCode 6`, `versionName 0.4.1`.
- Dedicated workflow: `.github/workflows/release-0.4.1.yml`.
- GitHub Actions [run 46251699508](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46251699508) succeeded: native dependency checks, unit tests, debug APK assembly, APK ZIP integrity, asset publication and release/tag verification.
- Published [v0.4.1 Release](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.4.1); tag resolves to build commit `4c5dc5823fc146bb1e636b55972739ff886dae94`.
- APK asset SHA-256 verified against release asset metadata and CI artifact: `027198467192c3dd0584c85e4b5f781dca8c839466c685c6dd5e5b20788fd324`.
- The actual APK was retrieved into the current session and ZIP integrity checked; it is attached in the development conversation.
- Physical two-device association and tunnel traffic remain pending user/device acceptance.

## Phase 3 — diagnostics and resilience (not part of this release)

- Compact verbose-style Wi-Fi Direct/radio statistics with five-second refresh and network callbacks.
- Best-effort restart attempts after unexpected service failure.
- Consent-based diagnostic log sharing and saving with credential/identifier redaction.
- Samsung/One UI background, battery, accessibility and long-duration validation.

This phase remains separate; no AI, cloud relay, remote VPN server, traffic inspection or automatic log upload is approved.

## Historical release record

- v0.3.0 test release: [GitHub Release](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.3.0), workflow [run 46100179331](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46100179331). CI checks passed and the tag target was verified.
- v0.4.1 [release](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.4.1) and CI result verified as above.
- Physical two-device association, end-to-end TCP/UDP/DNS/IPv6 and Samsung background acceptance remain pending user testing.


## v0.4.5 — Preconnect checklist patch

- Add the supplied paragraph copy and two checkboxes directly above each Share/Receive role card.
- Gate activation on both role-specific confirmations; incomplete activation shows a brief Toast and does not start the role.
- Apply the same readiness rule to Quick Settings tiles and service entry points, without changing their established active/stop behavior.
- Reset the relevant checklist when its role stops.
- Add pure readiness-rule unit tests and update the README and versioned release workflow.

**Automated gate:** all checklist readiness tests pass, existing unit tests pass, native dependency hashes pass, and the v0.4.5 debug APK assembles with ZIP integrity checked.

**User/device gate:** verify the copy/layout, checklist behavior, Toast, role reset, Quick Settings prevention, and existing two-phone Share/Receive flow on Android. CI cannot verify whether the user actually switched off Mobile Hotspot or disconnected Wi-Fi; those boxes are user attestations.


## v0.4.6 — Receive tunnel routing correction

User-reported failure: Receiver associated with the DIRECT-WHIP Wi-Fi Direct group, but ordinary app internet checks failed.

Focused diagnosis in v0.4.5 source:
- `TunnelVpnService` called the service-level `setUnderlyingNetworks()` before `Builder.establish()`; Android's API contract requires `Builder.setUnderlyingNetworks()` for pre-establish configuration.
- HevSocks5Tunnel creates upstream sockets inside native code. The JNI wrapper supplies only a YAML config path and TUN fd; it does not bind those sockets to the selected Android `Network`. The pre-tunnel SOCKS probe uses `network.socketFactory`, so it could succeed even while native upstream sockets used the receiver's default network.

Implementation:
- Set the selected DIRECT-WHIP network on the VPN Builder before TUN establishment.
- Bind the app process to the selected P2P network before native engine start.
- Save and restore the prior process network binding on tunnel shutdown/start failure.
- Keep the app UID excluded from its VPN to prevent proxy recursion.
- Update README, architecture, requirements, decision record and physical acceptance checklist.

**Automated gate:** native library hashes, existing unit tests, debug APK assembly and ZIP integrity pass; versioned release workflow publishes v0.4.6 only from the exact main commit.

**Device acceptance gate:** On two phones, connect Share to an internet-providing upstream; join DIRECT-WHIP on Receive; approve VPN; verify `ismyinternetworking.com` and normal HTTPS browsing; confirm DNS and UDP-dependent traffic; stop Receive and verify its previous process binding/routing is restored. This device gate is not satisfied by CI.


## v0.4.7 — Dashboard Receive toggle preflight

- On the dashboard Receive toggle, check Wi-Fi before requesting nearby-device permission or VPN consent.
- If Wi-Fi is off, show the brief user-facing Toast and leave Receive inactive; do not attempt to enable Wi-Fi or open settings from this toggle.
- If Wi-Fi is enabled but the current SSID is not DIRECT-WHIP (including disconnected), open the existing Receive connection overlay.
- If DIRECT-WHIP is already connected, bypass the overlay and continue the existing VPN consent, endpoint validation and tunnel startup sequence.
- Keep Share's Wi-Fi enable/settings behavior unchanged. Do not weaken endpoint checks or introduce a new network-selection/credential mechanism.
- Add unit tests for Wi-Fi-off, disconnected/other SSID and connected DIRECT-WHIP decisions. Update README, requirements, decision record, test plan and dedicated release workflow.

**Automated gate — complete (2026-12-01):** Receive preflight and existing unit tests passed in GitHub Actions; pinned native-library hashes passed; debug APK assembly and ZIP integrity passed. The v0.4.7 tag resolves to source commit `4408333407e1c20c072b3bf7d1ab06c02dae6efc`. The published APK was re-downloaded in CI, verified against its release checksum and GitHub asset digest, and preserved as an exact-release-asset artifact (Actions run [46628027287](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46628027287)). Published APK SHA-256: `234028d782800aa6b8007ab48f8c565c446b3d4299ab734c8a4c6530eb05999f`.

**Device gate — pending:** On the user's Android device, verify Wi-Fi off produces only the Toast and leaves Receive off; Wi-Fi on with no network or another SSID opens the existing overlay; already-connected DIRECT-WHIP bypasses the overlay and proceeds to VPN/endpoint checks. Physical two-phone traffic validation remains separate from this UI gate.
