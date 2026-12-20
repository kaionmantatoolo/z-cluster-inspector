# Z-Cluster Inspector v0.2.0 — HK RHD Edition

A minimal Android Kotlin diagnostic utility for the privately owned Hong Kong right-hand-drive Zeekr 7X base model, ZEEKR OS 2.1.2, with App Lab + Brave sideloading. It does not implement CarPlay Ultra or alter the instrument cluster.

## Download

- [v0.2.0 GitHub Release](https://github.com/kaionmantatoolo/z-cluster-inspector/releases/tag/v0.2.0) — APK, SHA-256, source ZIP and validation results after release publication.
- [Direct verified standalone APK](https://github.com/kaionmantatoolo/z-cluster-inspector/raw/refs/heads/main/downloads/Z-Cluster-Inspector-v0.2.0-HK-RHD.apk) — fallback compiled locally; [checksum](downloads/SHA256SUMS-v0.2.0).
- [v0.1.0 pre-release](https://github.com/kaionmantatoolo/z-cluster-inspector/releases/tag/v0.1.0) — previous diagnostic build.

The release is a test pre-release, not production or vehicle validated. v0.2.0 uses an independent test certificate (CI or standalone), different from the locally signed v0.1.0. The CI and standalone builds have different certificates and checksums; use the release APK consistently. If an update is rejected, export existing reports, uninstall Inspector ONLY and install v0.2.0. Never remove or replace an OEM package.

## Safety boundary

No manifest permissions, no Internet client, no background service, no camera, no location, no vehicle-control APIs, no Binder probing, no hidden system property access, no overlay, no Presentation, no root, no ADB, no firmware modification. Only explicit foreground scans and user-initiated export. Park in P in a safe location before use. The parking checkbox is a manual assertion, not an actual gear sensor; do not use while driving. Close/uninstall the app if anything unexpected happens. No app can guarantee compatibility with the vehicle's safety-critical systems.

## Build with Android Studio

1. Extract the ZIP; open the folder containing settings.gradle.kts.
2. Use JDK 17 and Android SDK Platform 35, Build Tools 35.0.0; accept SDK licenses. Gradle wrapper is pinned to 8.10.2 with distribution checksum. AGP 8.7.3, Kotlin 2.0.21. First sync requires access to Google Maven, Maven Central and Gradle repositories.
3. Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` (Windows: gradlew.bat). Debug APK is app/build/outputs/apk/debug/app-debug.apk.
4. A GitHub Actions workflow is provided for a repository you control. It builds, tests and uploads a debug APK. The workflow runs on source pushes to main or manually; it checks the compiled APK signature, version and permissions before publishing the v0.2.0 pre-release.
5. An optional Linux standalone build script uses the embedded Kotlin compiler from Gradle 8.10.2 plus Android SDK command-line build tools. It is not an AGP build and uses a locally generated independent test signing key.

## Install and capture (parked car only)

- Verify the APK SHA-256 against the delivered checksum before transferring it. Use a trusted download source you control for Brave/App Lab (the GitHub release or direct APK link above). Do not bypass installer restrictions. Do not replace stock packages; package ID is io.zcluster.inspector.
- In App Lab's usual supported install flow, install the APK, return to App Lab and launch Inspector. If blocked or incompatible, stop and report the exact error; no permissions/privilege bypass.
- Confirm parked, choose **No CarPlay**, Run inspection. Save JSON via the document picker or Copy JSON as fallback. Review the entire output before sharing; external document providers or clipboard consumers may sync data.
- Repeat **CarPlay + Waze**, **CarPlay + Google Maps** (optional), **OEM navigation** while parked. If switching away from CarPlay changes the active screen, label the capture as such separately; no background scan is implemented. The scenario is a manual label, not verified CarPlay state.
- Send the resulting JSONs to the researcher for comparison. No route, location, song title or CarPlay session data are captured. No vehicle control or service calls.
- Close/uninstall at completion. App updates may affect compatibility; do not defer critical security or safety updates to preserve sideloading.

## What the report can and cannot tell us

- System: public Build fields only; virtualized Pixel 3a/sargo or visible container package is a hint, not validated host identity. App Lab version only if package metadata is visible.
- Display: actual logical display IDs, dimensions, state, refresh rate and flags as visible to the app. 2560×536 is a candidate, not a confirmed cluster or permission to draw. The presentation category is queried, not a Presentation created.
- Package: targeted visibility queries plus filtered visible package names. No QUERY_ALL_PACKAGES. Hidden packages and services are not evidence of absence; no extraction or service binding.
- Navigation SDK Discovery (new): visible navigation/system packages, declared geo and navigation intent handlers, AndroidX Car App service declarations, manifest component identifiers, matching metadata key names and shared library filenames. Hints for Mapbox, HERE, MapLibre, TomTom, Google Maps, Waze, AutoNavi, OSM and Horizon are not proof of runtime SDK use. No metadata values, APK extraction, service connection, or API key access. Embedded SDKs may leave no evidence. Report schema 2 retains existing fields and adds `navigationDiscovery`.
- Permission: reported grants and own declarations only. No permission requested or exercised.
- Framework: Class.forName with initialization disabled, no instance creation and no calls into vendor APIs. A visible class is not permission to use it; a missing class may be isolated by the container.
- JSON: local snapshot, basic redaction on platform strings, no explicit VIN, serial, location, account, network credentials or routes requested. Review before sharing because platform/container-supplied fields cannot be guaranteed free of identifiers.

## Source layout

- MainActivity.kt — manual capture, summary and raw JSON, SAF export / clipboard
- Inspector.kt — read-only scan/report modules
- NavigationDiscovery.kt — public package-manager navigation/provider hints, no active service calls
- DiscoveryPolicy.kt — display heuristics, relevant package filter and redaction
- DiscoveryPolicyTest.kt — pure logic JVM tests
- tools/check_contract.py — static source/manifest tests

Reference leads (independently implemented; no copied third-party GPL code):
- https://github.com/dts88/zeekr-shortcut-car — cluster dimensions
- https://github.com/FerixzTanz/CAMCORDER — container and display diagnostic leads
- https://github.com/maxim-saplin/zeekr_apk_mod — package names
- https://developer.android.com/reference/android/hardware/display/DisplayManager
- https://developer.android.com/training/package-visibility

## Navigation test additions

While parked, capture OEM navigation as a manual scenario and photograph the original map's attribution and About/Map Information page if available. Export the report even if no provider hints appear. Repeat the previous CarPlay scenarios; the plugin cannot tell which app is actively navigating. A declared Android Auto service does not prove a CarPlay cluster surface exists.

References: https://github.com/benbishop028-arch/Horizon-Maps (public navigation integration reference), https://github.com/borconi/openzeekr (projection research reference), https://www.mapbox.com/press-releases/zeekr-partners-with-mapbox-to-elevate-smart-driving-experience (global partnership, not HK verification). No third-party source copied.

See TEST_RESULTS.md and CI release assets for actual validations and remaining tests.
