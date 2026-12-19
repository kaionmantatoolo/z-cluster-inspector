# Z-Cluster Inspector v0.1.0 — Validation report

Target: HK RHD Zeekr 7X base, OS 2.1.2 (not tested on car).
Date: 2026-12-20 (Hong Kong).

## Executed
- Static Python source/manifest contract: 5/5 PASS.
- Kotlin JVM JUnit DiscoveryPolicy tests: 4/4 PASS (cluster size, HUD size, relevant package filtering, privacy text).
- Kotlin compile against Android API 35: PASS (embedded compiler Kotlin 1.9.24, JVM 17 target).
- AAPT2 resources and manifest link: PASS.
- D8 dex build, min API 28: PASS.
- APK alignment and ZIP integrity: PASS.
- APK signature verification: PASS (Android signature scheme v3; independent local test certificate).
- Compiled APK permission dump: PASS, zero uses-permission declarations.
- APK metadata: io.zcluster.inspector, version 0.1.0 / code 1, min SDK 28, target SDK 35.
- Final APK size: 618998 bytes.
- Final APK SHA-256: ee482a363c000a65168a5985fea673e9e018ca345c4fb6828c877a0c43591177
- Signer certificate SHA-256: d856bfc5c4a9f38c67c87cc553458ae2675bcaf6019ffdb584c5686c66f2ab27

## Limitations
Gradle wrapper was included, but Java network access failed resolving the Gradle distribution in this environment. The delivered APK was built using the checked-in standalone build script and locally downloaded, checksum-verified Gradle 8.10.2 distribution and Android 35 SDK/build-tools. Full AGP Gradle build and lint were NOT executed. No emulator or real device/vehicle was available. Unit tests are pure logic, not Android integration tests. Static checks are not formal verification. Signature and compile success do not guarantee App Lab installation, scan accuracy or vehicle compatibility. The temporary test signing key is not shipped; future independently signed builds may require uninstalling the prior version (export reports first).

## Parked acceptance checklist (not yet executed)
1. App Lab accepts installer and launches Inspector on main screen.
2. App requests no runtime permissions; scan is disabled until parking acknowledgment.
3. Run each scenario (No CarPlay, CarPlay + Waze, CarPlay + Google Maps, OEM navigation) and review captured data; no cluster/UI alterations.
4. JSON saved through SAF is valid UTF-8 and matches the preview; clipboard fallback if provider unavailable.
5. Verify no persistent notification, no changed vehicle settings, and stock CarPlay/cluster still function normally.
6. Exit or uninstall after diagnostics. If any interference occurs, stop immediately; do not try to bypass restrictions.
