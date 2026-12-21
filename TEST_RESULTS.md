# Z-Cluster Inspector v0.2.1 — Validation report
Target: HK RHD Zeekr 7X base, OS 2.1.2. No vehicle compatibility assumption.

## Local checks
- Static Python source/manifest contract: 8/8 PASS.
- Offline Python decoder: reordered multi-page reassembly, missing page rejection, incorrect digest rejection PASS using synthetic data.
- Android Gradle compilation, JVM QR roundtrip, lint, APK signature/version and compiled manifest check: see CI release results. Not yet validated locally for v0.2.1.
- No on-car or emulator test of this version.

## Limits
QR transport is compressed, not encrypted; review locally before sharing. A photo does not guarantee successful decoding. Public metadata may be hidden or virtualized. Logical display dimensions and flags do not establish permission or physical-panel existence. Provider hints do not prove an embedded SDK; missing hints do not exclude one. No manifest permissions, APK extraction, active projection access, service binding, vehicle controls, overlay or Presentation. Parking gate is manual. Signing may differ between builds; export before uninstalling Inspector only if necessary.

## Parked acceptance checklist
1. Install release APK; verify checksum, launch and confirm no permission prompts.
2. Parked in P, capture No CarPlay, CarPlay + Waze, CarPlay + Google Maps, OEM navigation; optional Pelican.
3. Inspect display flags/names, package names and navigation metadata results.
4. Test all QR pages on a separate trusted device; verify decoded report matches JSON.
5. Photograph OEM map copyright/attribution or version page.
6. Verify stock cluster, ADAS and infotainment remain unchanged. Stop and uninstall Inspector if anything unexpected occurs.
