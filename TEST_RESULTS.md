# Z-Cluster Inspector v0.2.2 — Validation report

## Checks
- Local static source and manifest contract: 9/9 PASS.
- CI checks: Gradle unit tests, lint, assembled APK, version and zero compiled permissions, signature (see release CI result).
- New JVM tests exercise stable-field comparison, synthetic one-page summary with omitted details, QR generation and lexical matching.
- Actual v0.2.1 full QR capture was reconstructed and SHA-256 verified from five on-car photos. No private vehicle data committed.
- v0.2.2 has NOT yet been tested on a vehicle or emulator.

## Acceptance (parked in P)
1. Install release APK, check signature; if mismatched export prior report and uninstall Inspector only.
2. Capture No CarPlay, set baseline; connect CarPlay, capture Waze, review comparison and Quick QR.
3. Optional monitor parked in P: check callbacks during normal phone-side connection changes, then scan; leaving app ends monitoring.
4. Full QR still available for additional metadata. Stop if any unexpected vehicle behavior. No permissions exercised, cluster rendering, firmware or control interface changes.
