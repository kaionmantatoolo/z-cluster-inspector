# Z-Cluster Inspector v0.2.0 — Validation report
Target: HK RHD Zeekr 7X base, OS 2.1.2. No vehicle compatibility assumption.
Date: 2026-12-20 (Hong Kong).

## Local checks
- Static Python source/manifest contract: 7/7 PASS.
- Source changes add public PackageManager manifest/intent discovery only. No new requested permissions.
- Independently downloaded official Android SDK 35, Build Tools 35.0.0 and Gradle 8.10.2 compiler distribution; archive checksums verified.
- Local standalone Kotlin compilation, AAPT2, D8, APK alignment, signature, ZIP integrity and compiled manifest zero-permission check: PASS.
- Local standalone APK: 623094 bytes; version 0.2.0, version code 2, min SDK 28, target SDK 35.
- Local standalone SHA-256: 8a71b227fda9ababa541ad3afecdfe3a474fe0086c7a5d056cd034ba8d377504 (local test signer; CI APK may differ).
- Local JUnit logic tests: 7/7 PASS. Local full Gradle AGP build and lint not performed; see CI status/release results.
- Unit tests include existing display/redaction tests and three additional provider recognition and scope tests.
- CI v0.1.0 failure was an unavailable sdkmanager command (exit 127). The first v0.2.0 workflow failed on obsolete SDK package tools; corrected to platform-tools, then SDK install succeeded. CI checks build/version/permission/signature before publishing.

## Limitations
Public PackageManager results may be virtualized, hidden, or incomplete. SDK names are hints; missing identifiers do not exclude embedded code. The APK does not read metadata values or APK contents, load foreign app classes, bind navigation services, send intents to apps, or observe an active projection. No root/ADB, network permissions, overlays, or vehicle control. No emulator or vehicle test. The parking gate is manual. Test key differs from v0.1.0; export existing reports before uninstalling Inspector if required.

## Parked acceptance checklist (not executed)
1. Install from release; check signature/checksum and launch on the main screen.
2. Confirm no permission prompts; scan disabled until parking acknowledgment.
3. Capture No CarPlay, CarPlay + Waze, CarPlay + Google Maps, OEM navigation as separate labeled snapshots.
4. Review navigation provider hints, handler declarations and raw JSON; photograph native map copyright/attribution and version.
5. Export via document picker or clipboard, review for identifiers before sharing.
6. Verify stock cluster, ADAS and infotainment remain unchanged. Stop and uninstall Inspector if any unexpected behavior occurs.
