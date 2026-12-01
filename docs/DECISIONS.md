# Decision record

## D-001 — Standalone application structure
- Date: 2026-11-24
- Decision: Maintain a standalone Kotlin/Android application with project-owned source, identifiers and distribution identity.
- Status: Accepted.

## D-002 — Wi-Fi Direct is the required local transport
- Date: 2026-11-25
- Decision: Share creates a Wi-Fi Direct group without enabling Android's conventional Hotspot setting. Receive joins that group and uses the receiver VPN/tunnel.
- Rationale: This is the defining product architecture and must not be replaced by conventional hotspot/tethering.
- Status: Accepted; implementation pending.

## D-003 — Exact group/network naming
- Date: 2026-11-25
- Decision: The actual SSID is `DIRECT-WHIP-[phonename]`, formed from group prefix `DIRECT-WH` plus friendly name `IP-[phonename]`.
- Rationale: Preserve the required Wi-Fi Direct prefix and consistent recognizable network identity.
- Status: Accepted.

## D-004 — Android Sharesheet for all compatible destinations
- Date: 2026-11-25
- Decision: Use Android's standard Sharesheet/chooser without a hard-coded app allowlist. Offer QR and copy as additional methods. The shared text payload contains only SSID and passphrase.
- Rationale: Let Android expose the communication apps installed on each device and let the user choose the destination.
- Status: Accepted; implementation pending.

## D-005 — Android owns Wi-Fi association and credential persistence
- Date: 2026-11-25
- Decision: The app provides the requested in-app visual configuration layer and passes the user's selected network credentials and action to Android's supported Wi-Fi APIs/system UI. Android performs the actual association and saving.
- Rationale: Avoid duplicating restricted system Wi-Fi management and use Android's own persistence behavior.
- Status: Accepted; implementation pending.

## D-006 — VPN starts only after valid Wi-Fi Direct association
- Date: 2026-11-25
- Decision: Receive waits ten seconds after Wi-Fi enablement, reads the active SSID, and only proceeds toward VPN establishment when the connected network matches `DIRECT-WHIP-` and endpoint validation succeeds.
- Rationale: Avoid starting a VPN against an unrelated network or before the local transport exists.
- Status: Accepted; implementation pending.

## D-007 — Truthful layered health states
- Date: 2026-11-25
- Decision: Report service, P2P group, listener, receiver association, VPN, native tunnel and verified traffic as separate states. Never infer full tunnel health from a local listener or service toggle.
- Rationale: Prevent false-positive status and misleading connection claims.
- Status: Accepted.

## D-008 — Recovery and log-sharing consent
- Date: 2026-11-25
- Decision: On unexpected Share service failure, make three best-effort restart attempts ten seconds apart; then offer Cancel, Share & Discard, or Share & Save. Redact credentials and identifiers; never send logs automatically.
- Rationale: Improve recovery without compromising user privacy.
- Status: Accepted; implementation pending.

## D-009 — Native TUN-to-SOCKS5 engine
- Date: 2026-11-25
- Decision: Retain HevSocks5Tunnel 2.20.0 (MIT) as the candidate receiver-side TUN packet engine, subject to successful integration with the Wi-Fi Direct group architecture.
- Rationale: A maintained native engine provides established TCP/UDP and IP packet handling.
- Status: Candidate retained; end-to-end physical validation pending.

## Superseded decisions

- Earlier decision that the receiver joins a conventional Android hotspot and that Wi-Fi Direct is not required is superseded by D-002.
- Earlier release instructions that tell the user to enable conventional hotspot are historical and must not be reused.
- The v0.2.0 listener/VPN prototype is not accepted as proof of Wi-Fi Direct or end-to-end tunnel functionality.

## D-011 — Exact Wi-Fi Direct SSID construction
- Date: 2026-11-28
- Decision: Concatenate the direct-group prefix `DIRECT-WH` with the friendly network name `IP-[phonename]`, producing exactly `DIRECT-WHIP-[phonename]`. Do not append a second `IP-` segment.
- Rationale: Preserve the user's explicitly approved SSID construction and make the group discoverable by its expected prefix.
- Status: Accepted; SSID utility and unit test updated.

## D-012 — User-controlled credential sharing
- Date: 2026-11-28
- Decision: Provide copy, standard Wi-Fi QR, and Android's standard Sharesheet. Do not maintain a destination-app allowlist. The text share payload contains only the SSID and passphrase, and the user chooses the compatible installed destination.
- Rationale: Send connection details to another person so they can join correctly, without broader app integrations or automatic credential transfer.
- Status: Accepted; QR generation, scanner, copy and Sharesheet flow implemented in the Phase 1/2 branch.

## D-013 — Android-managed receiver association
- Date: 2026-11-28
- Decision: Receive accepts QR/manual credentials and submits them through Android's supported Wi-Fi network request/association flow. Android owns approval and association; the app does not enumerate or silently select saved networks.
- Rationale: Keep network selection user-approved and avoid bypassing Android's saved-network behavior.
- Status: Accepted; implementation uses WifiNetworkSpecifier local-only request and requires physical-device validation.

## D-014 — Wi-Fi enablement and receiver entry flow
- Date: 2026-11-29
- Decision: If Wi-Fi is off, Share/Receive first attempts the platform Wi-Fi enable API. If rejected, it opens Android's Wi-Fi system panel/settings and resumes the pending role when Wi-Fi becomes enabled. An already-connected DIRECT-WHIP network bypasses the credential overlay.
- Rationale: The toggle should initiate the requested service flow rather than require the user to pre-enable Wi-Fi or repeat the action after settings.
- Status: Original behavior implemented in v0.4.0 source; for the dashboard Receive toggle this behavior is superseded by D-019. Share retains its platform Wi-Fi enable/settings behavior. Device verification pending.


## D-015 — Receive network picker and active-session reconnect
- Date: 2026-11-29
- Decision: Receive displays recent DIRECT-WHIP scan results, QR scanning and manual entry; selecting a network/QR advances to a password screen with Auto reconnect checked by default. Android owns association and reconnection while the app's network request remains active. The app does not persist credentials or run a retry loop.
- Rationale: Make the association flow discoverable while retaining Android's user-approved network control and the existing no-credential-persistence privacy boundary.
- Status: Implemented in v0.4.0 source; physical association and tunnel verification pending

## D-016 — Pure-black synthwave icon background
- Date: 2026-12-01
- Decision: Use a solid pure-black (#000000) background behind the synthwave artwork in the launcher/app icon and both Share/Receive Quick Settings tile icons; the published artwork SVG also uses the same black background.
- Rationale: The artwork does not present well against white or transparent backgrounds.
- Status: Approved by user; source updated for v0.4.4 test build.


## D-017 — Share/Receive preconnect checklist
- Date: 2026-12-01
- Decision: Add the user-provided preconnect instruction and two checkboxes immediately above each Share and Receive role card. Require both confirmations before activating the corresponding role; show a brief Toast when activation is attempted before completion. Apply the same guard to Quick Settings and direct service starts. Clear the relevant confirmations when that role stops.
- Rationale: Make the required radio/network preconditions explicit before starting the Wi-Fi Direct service.
- Boundary: The checkboxes are user attestations. Do not claim the app programmatically verifies conventional Mobile Hotspot state or Wi-Fi disconnection.
- Status: Implemented in v0.4.5 source; automated and physical-device validation pending.


## D-018 — Bind native Receive sockets to the Wi-Fi Direct Network
- Date: 2026-12-01
- Decision: Configure the selected Wi-Fi Direct Network on the VPN Builder before TUN establishment, then bind the app process to that Network while HevSocks5Tunnel is running and restore the prior process binding on shutdown/failure.
- Evidence: The v0.4.5 code called `VpnService.setUnderlyingNetworks()` before VPN establishment; Android's API contract says this service method only succeeds after establishment and the pre-establish setting belongs on `VpnService.Builder`. The native HevSocks5Tunnel JNI API accepts a config path and TUN file descriptor but no Android Network/socket-binding handle, so its upstream sockets otherwise use the process/system default network rather than necessarily the P2P group.
- Rationale: Receiver must connect its native SOCKS TCP/UDP sockets to the group-owner gateway over DIRECT-WHIP. Merely associating with the P2P group or reporting VPN engine running does not route those sockets through that local-only network.
- Boundary: Process binding is temporary and must be restored. CI cannot prove actual carrier internet forwarding; physical two-device testing remains required.
- Status: Implemented in v0.4.6 source; CI and user-device verification pending.


## D-019 — Dashboard Receive toggle preflight
- Date: 2026-12-01
- Decision: When the dashboard Receive toggle is enabled, first check whether Wi-Fi is enabled. If off, show a brief Toast that Wi-Fi must be turned on and leave Receive inactive; do not attempt to enable Wi-Fi or open system settings from this toggle. If Wi-Fi is enabled but no DIRECT-WHIP SSID is currently connected (disconnected or connected to another network), show the existing Receive connection overlay. If a DIRECT-WHIP SSID is already connected, skip the overlay and proceed to the existing VPN consent and receiver startup/endpoint checks.
- Rationale: Make Receive activation respond to the user's current radio/network state without unexpectedly changing Wi-Fi settings or requesting VPN consent before the required local network is present.
- Boundary: Share behavior is unchanged. Wi-Fi/SSID preflight runs before the checklist gate so the Wi-Fi-off Toast and connection overlay are reachable; actual Receive activation and user-initiated association remain gated by the existing checklist. The existing endpoint verification remains mandatory before the VPN/tunnel is established. Quick Settings behavior is not silently redefined by this dashboard-toggle decision.
- Status: Implemented in v0.4.7 source; unit tests and GitHub Actions validation pending; physical-device verification required.
