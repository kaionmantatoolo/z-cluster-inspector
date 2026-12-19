# Z-Cluster Inspector v0.1.0 — HK RHD Edition

A minimal Android Kotlin diagnostic utility for the privately owned Hong Kong right-hand-drive Zeekr 7X base model, ZEEKR OS 2.1.2, with App Lab + Brave sideloading. It does not implement CarPlay Ultra or alter the instrument cluster.

## Download

- [GitHub Releases](https://github.com/kaionmantatoolo/z-cluster-inspector/releases) — versioned prebuilt APK, checksum and test report when published.
- [Direct APK download](https://github.com/kaionmantatoolo/z-cluster-inspector/raw/refs/heads/main/downloads/Z-Cluster-Inspector-v0.1.0-HK-RHD.apk) — same verified v0.1.0 APK, retained as a fallback.
- [SHA-256](downloads/SHA256SUMS) · [Validation results](TEST_RESULTS.md).

The release is a test pre-release, not a production or in-vehicle-validated app. The prebuilt APK uses an independent test key; do not expect future differently signed builds to update it directly.

## Safety boundary

No manifest permissions, no Internet client, no background service, no camera, no location, no vehicle-control APIs, no Binder probing, no hidden system property access, no overlay, no Presentation, no root, no ADB, no firmware modification. Only explicit foreground scans and user-initiated export. Park in P in a safe location before use. The parking checkbox is a manual assertion, not an actual gear sensor; do not use while driving. Close/uninstall the app if anything unexpected happens. No app can guarantee compatibility with the vehicle's safety-critical systems.

## Build with Android Studio

1. Extract the ZIP; open the folder containing settings.gradle.kts.
2. Use JDK 17 and Android SDK Platform 35, Build Tools 35.0.0; accept SDK licenses. Gradle wrapper is pinned to 8.10.2 with distribution checksum. AGP 8.7.3, Kotlin 2.0.21. First sync requires access to Google Maven, Maven Central and Gradle repositories.
3. Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` (Windows: gradlew.bat). Debug APK is app/build/outputs/apk/debug/app-debug.apk.
4. A GitHub Actions workflow is provided for a repository you control. It builds, tests and uploads a debug APK. The workflow runs on pushes to main and may also be triggered manually.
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
- Permission: reported grants and own declarations only. No permission requested or exercised.
- Framework: Class.forName with initialization disabled, no instance creation and no calls into vendor APIs. A visible class is not permission to use it; a missing class may be isolated by the container.
- JSON: local snapshot, basic redaction on platform strings, no explicit VIN, serial, location, account, network credentials or routes requested. Review before sharing because platform/container-supplied fields cannot be guaranteed free of identifiers.

## Source layout

- MainActivity.kt — manual capture, summary and raw JSON, SAF export / clipboard
- Inspector.kt — six read-only scan/report modules
- DiscoveryPolicy.kt — display heuristics, relevant package filter and redaction
- DiscoveryPolicyTest.kt — pure logic JVM tests
- tools/check_contract.py — static source/manifest tests

Reference leads (independently implemented; no copied third-party GPL code):
- https://github.com/dts88/zeekr-shortcut-car — cluster dimensions
- https://github.com/FerixzTanz/CAMCORDER — container and display diagnostic leads
- https://github.com/maxim-saplin/zeekr_apk_mod — package names
- https://developer.android.com/reference/android/hardware/display/DisplayManager
- https://developer.android.com/training/package-visibility

See TEST_RESULTS.md for actual validations and remaining tests.
