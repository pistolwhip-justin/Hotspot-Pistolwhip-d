# Test and validation plan

## Phase 1 — automated checks

- SSID construction exactly produces `DIRECT-WHIP-[phonename]` without an extra `IP-` segment and remains within 32 bytes.
- Generated passphrases are 20 characters and satisfy the uppercase/lowercase/digit/special-character policy.
- Wi-Fi QR parser accepts a standard WPA payload for a DIRECT-WHIP network and rejects unrelated or weak credentials.
- QR field escaping round-trips the supported Wi-Fi characters.
- Existing SOCKS5 TCP and UDP codec tests pass.
- Android Kotlin/Java compilation succeeds.
- Native HevSocks5Tunnel ABI checksums pass for all supported ABIs.
- Debug APK assembles from committed source.

## Phase 2 — automated checks

- Receive rejects credentials that do not match the DIRECT-WHIP prefix or passphrase policy.
- Receive requests a local-only Wi-Fi network through Android with the selected SSID/password and does not enumerate saved networks.
- Devices without local-only STA concurrency report unavailable and use the Android Wi-Fi settings fallback.
- Receive validates the associated SSID and SOCKS5 upstream before requesting the VPN tunnel.
- VPN/native tunnel startup failure, consent denial and network loss leave the Receive health indicator red.
- The versioned release workflow publishes the expected APK from the exact commit identified by its tag.

## v0.4.0 Receive UX regression checks

- Main dashboard content starts below status bar with additional top spacing.
- With Wi-Fi off, verify the app first attempts the Wi-Fi enable API; if rejected, verify the Wi-Fi system panel/settings fallback and automatic flow resumption.
- Receive lists recent DIRECT-WHIP scan results, allows QR scan/rescan/manual entry and opens Android Wi-Fi settings fallback.
- QR parsing prepopulates SSID/password; selecting a scan result opens the password step.
- Auto reconnect is checked by default. Android manages reconnection while the app's network request remains active; the app must not persist passwords or run a password retry loop.
- A network connected manually through Android settings is detected after return and starts the existing-network monitor.
- Scan results older than two minutes are excluded. API 31+ callbacks request location-aware Wi-Fi information so SSID can be validated before endpoint probing.
- If LinkProperties and DHCP do not expose the P2P gateway, `WifiP2pManager.requestConnectionInfo()` provides the group-owner address fallback.

## Physical two-device acceptance

Use two real Android phones and the same test APK.

1. Install the APK on both devices. If signing identity differs, uninstall the prior test build first.
2. On phone A, enable Share. Confirm Android creates a Wi-Fi Direct group with SSID exactly `DIRECT-WHIP-[phonename]`.
3. Confirm conventional Android Hotspot remains off.
4. Confirm Share shows its passphrase and P2P endpoint only after group/listener readiness.
5. Verify credential QR and Android Sharesheet contain only SSID/password and do not hard-code a destination.
6. On phone B, use QR and manual entry paths; confirm Android presents its association UI.
7. If local-only association is unavailable, test Android Wi-Fi settings fallback.
8. Confirm Receive remains unhealthy until the expected group and SOCKS endpoint are verified.
9. Approve VPN consent; verify VPN notification and native engine state.
10. From ordinary apps on phone B, verify TCP, DNS and UDP traffic through phone A.
11. Check IPv6 when supported and confirm no unintended bypass.
12. Test multiple receivers, stopping Share, reconnecting, stopping Receive and VPN removal.
13. Test permission denial, Wi-Fi off, canceled association, invalid QR/credentials, screen-off/background and Samsung/One UI behavior.

CI success is not physical-device acceptance. Physical two-device association and tunnel traffic remain pending user testing.

## Historical results

- v0.1.0 and v0.1.1: historical local-link prototypes.
- v0.2.0: historical conventional-hotspot VPN prototype; it does not implement the current Wi-Fi Direct topology.
- Phase 1/2 source commit `c0be9dde255cbb366711ac992a7a9397e06eb910`: Actions run [46099750644](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46099750644) completed successfully; native ABI checksum validation, `testDebugUnitTest` and `assembleDebug` passed; artifact 15244734328 was uploaded. CI only.
- v0.3.0 test release: [release page](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.3.0), workflow [run 46100179331](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46100179331), exact source/tag target verified. APK SHA-256: `05825d3ce36867127399dec05bfb5045e00c9d1fd3c5f92453e817b1c0a19138`.
- v0.4.0 source corrections merged to main in PR [#8](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/pull/8), merge commit `ff3a05398aec93aca6ebef8eaaac4ef95a0ecb90`, with follow-up `fc39cbce03335e10dd2ad92e6e19812691906b69`. The v0.4.0 APK was published, but its asset was not verified/attached in the earlier response; the v0.4.1 patch release provides the follow-up source and verified test build.
- v0.4.1 [release](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/tag/v0.4.1) published from source commit `4c5dc5823fc146bb1e636b55972739ff886dae94`. Actions run [46251699508](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46251699508) passed native-library checksum validation, unit tests, APK assembly, APK ZIP integrity and release/tag verification.
- Published v0.4.1 APK: [direct asset](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/releases/download/v0.4.1/Hotspot-Pistolwhipd-v0.4.1-debug.apk). GitHub release asset metadata SHA-256 and downloaded CI artifact SHA-256 both match: `027198467192c3dd0584c85e4b5f781dca8c839466c685c6dd5e5b20788fd324`. APK ZIP integrity passed.
- Physical two-device association, end-to-end TCP/UDP/DNS/IPv6 and Samsung background acceptance remain pending user testing.


## v0.4.5 preconnect checklist validation

### Automated
- Share readiness is false unless exactly both Share confirmation items are checked.
- Receive readiness is false unless exactly both Receive confirmation items are checked.
- Empty, partial and unexpected checklist lengths cannot pass readiness.
- Existing unit tests, native ABI checksum validation, APK assembly and APK ZIP integrity continue to pass.

### UI/device
- Both supplied instruction paragraphs appear immediately above their respective role cards in paragraph font, not as headings.
- Each role shows the exact two supplied checklist labels.
- With either item unchecked, tapping the role switch displays a short Toast and leaves the role inactive.
- Checking both permits activation; unchecking a box blocks the next start attempt.
- Stopping Share or Receive clears that role's confirmations.
- Quick Settings tile attempts before checklist completion are denied with a Toast; tiles still stop an active role normally.
- Confirm Receive launches the DIRECT-WHIP network-selection flow after activation.
- Verify the app does not represent these checkboxes as automatic system-state verification.


## v0.4.6 — Receive tunnel upstream network binding

### Code/CI
- VPN Builder receives the selected DIRECT-WHIP Network through `Builder.setUnderlyingNetworks()` before `establish()`.
- The service no longer calls service-level `setUnderlyingNetworks()` before VPN establishment.
- The app process is bound to the selected P2P Network before native TProxy start; a failed bind prevents native startup and is reported.
- The previous process-bound Network is restored after native stop, VPN startup failure, Receive stop and service destruction.
- App UID remains excluded from the VPN.
- Native dependency SHA checks, unit tests, APK build and APK ZIP integrity pass.

### Physical two-phone acceptance (required; CI cannot perform)
1. Use a Share phone with a working upstream internet connection and Mobile Hotspot off.
2. Activate Share; confirm the P2P endpoint and passphrase appear.
3. On Receive, join the exact DIRECT-WHIP SSID, approve VPN consent and wait for the VPN notification.
4. Open `https://ismyinternetworking.com` and confirm the receiver has internet; also test multiple HTTPS sites.
5. Test DNS resolution and a UDP-dependent app, then IPv6 if both networks support it.
6. Stop Receive; verify ordinary receiver connectivity returns to its prior state and the app process is no longer bound to the P2P Network.
7. Disconnect/reconnect the P2P network and verify the native tunnel does not report active if its upstream binding fails.

Do not mark end-to-end forwarding as device-verified until the above test is completed on the user's phones.


## v0.4.7 — Receive dashboard toggle preflight

### Automated decision tests
- Wi-Fi disabled always returns the Wi-Fi-off decision, even if a DIRECT-WHIP SSID value is supplied.
- Wi-Fi enabled with no connected DIRECT-WHIP SSID (null/disconnected or another SSID) selects the existing connection overlay.
- Wi-Fi enabled with a matching `DIRECT-WHIP-` SSID selects the Receive startup path.

### Physical-device UI checks
1. With the Receive preconnect checklist incomplete and Wi-Fi off, tap Receive; verify the Wi-Fi-required Toast appears first, Receive remains inactive, and the app does not open settings or attempt radio enablement.
2. Turn Wi-Fi on but remain disconnected; tap Receive and verify the existing connection overlay appears.
3. Connect to a non-DIRECT-WHIP Wi-Fi network; tap Receive and verify the same overlay appears.
4. Verify an incomplete Receive checklist prevents actual association/start from the overlay with the existing checklist Toast. Complete the checklist before proceeding.
5. Connect to a DIRECT-WHIP network before tapping Receive; verify the overlay is skipped and the existing VPN consent/endpoint validation/tunnel flow proceeds.
6. Verify endpoint failure still prevents tunnel health from turning green and VPN/tunnel establishment is not falsely reported as successful.
7. Confirm Share's existing Wi-Fi behavior and the Share/Receive checklist text/requirements are unchanged.

CI verifies decision logic and build integrity only. The UI paths and real two-device tunnel traffic require physical-device testing.


## v0.4.7 CI verification record — 2026-12-01

- GitHub Actions build/test gate passed for the v0.4.7 source; ReceivePreflight unit tests and existing unit tests passed.
- Release tag `v0.4.7` was checked against source commit `4408333407e1c20c072b3bf7d1ab06c02dae6efc`.
- The exact published APK asset was downloaded in Actions, checked with `SHA256SUMS-v0.4.7.txt`, compared with GitHub's published asset digest, and uploaded as a delivery artifact. Run: [46628027287](https://github.com/pistolwhip-justin/Hotspot-Pistolwhip-d/actions/runs/46628027287).
- APK SHA-256: `234028d782800aa6b8007ab48f8c565c446b3d4299ab734c8a4c6530eb05999f`.
- Physical-device UI behavior and two-phone traffic acceptance remain pending; CI does not certify those checks.
