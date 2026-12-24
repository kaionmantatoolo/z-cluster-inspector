# Z-Cluster Inspector v0.2.3 — HK RHD Edition

A minimal Android Kotlin diagnostic utility for the privately owned Hong Kong right-hand-drive Zeekr 7X base model, ZEEKR OS 2.1.2, with App Lab + Brave sideloading. It does not implement CarPlay Ultra or alter the instrument cluster.

## Download

- [v0.2.3 GitHub Release](https://github.com/kaionmantatoolo/z-cluster-inspector/releases/tag/v0.2.3) — APK, source and CI results.
- [Previous v0.2.2 GitHub Release](https://github.com/kaionmantatoolo/z-cluster-inspector/releases/tag/v0.2.2) — APK, source and validation after CI passes.
- [Previous v0.2.1 GitHub Release](https://github.com/kaionmantatoolo/z-cluster-inspector/releases/tag/v0.2.1) — APK, source and validation after CI passes.
- [Previous v0.2.0 GitHub Release](https://github.com/kaionmantatoolo/z-cluster-inspector/releases/tag/v0.2.0) — APK, SHA-256, source ZIP and validation results after release publication.
- [Previous v0.2.0 standalone APK](https://github.com/kaionmantatoolo/z-cluster-inspector/raw/refs/heads/main/downloads/Z-Cluster-Inspector-v0.2.0-HK-RHD.apk) — fallback compiled locally; [checksum](downloads/SHA256SUMS-v0.2.0).
- [v0.1.0 pre-release](https://github.com/kaionmantatoolo/z-cluster-inspector/releases/tag/v0.1.0) — previous diagnostic build.

The release is a test pre-release, not production or vehicle validated. CI debug certificates may differ across runs and from the standalone version. If an update is rejected, export existing reports, uninstall Inspector ONLY and install v0.2.3. Never remove or replace an OEM package.

## Safety boundary

No manifest permissions, no Internet client, no background service, no camera, no location, no vehicle-control APIs, no Binder probing, no hidden system property access, no overlay, no Presentation, no root, no ADB, no firmware modification. Only explicit foreground scans and user-initiated export. Park in P in a safe location before use. The parking checkbox is a manual assertion, not an actual gear sensor; do not use while driving. Close/uninstall the app if anything unexpected happens. No app can guarantee compatibility with the vehicle's safety-critical systems.

## Build with Android Studio

1. Extract the ZIP; open the folder containing settings.gradle.kts.
2. Use JDK 17 and Android SDK Platform 35, Build Tools 35.0.0; accept SDK licenses. Gradle wrapper is pinned to 8.10.2 with distribution checksum. AGP 8.7.3, Kotlin 2.0.21. First sync requires access to Google Maven, Maven Central and Gradle repositories.
3. Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` (Windows: gradlew.bat). Debug APK is app/build/outputs/apk/debug/app-debug.apk.
4. A GitHub Actions workflow is provided for a repository you control. It builds, tests and uploads a debug APK. The workflow runs on source pushes to main or manually; it checks the compiled APK signature, version and permissions before publishing the v0.2.3 pre-release.
5. An optional Linux standalone build script uses the embedded Kotlin compiler from Gradle 8.10.2 plus Android SDK command-line build tools and a local ZXing core 3.5.3 JAR (set ZXING_JAR). It is not an AGP build and uses a locally generated independent test signing key.

## Install and capture (parked car only)

- Verify the APK SHA-256 against the delivered checksum before transferring it. Use a trusted download source you control for Brave/App Lab (the GitHub release or direct APK link above). Do not bypass installer restrictions. Do not replace stock packages; package ID is io.zcluster.inspector.
- In App Lab's usual supported install flow, install the APK, return to App Lab and launch Inspector. If blocked or incompatible, stop and report the exact error; no permissions/privilege bypass.
- Confirm parked, choose **No CarPlay**, Run inspection. Save JSON via the document picker or Copy JSON as fallback. Review the entire output before sharing; external document providers or clipboard consumers may sync data.
- Repeat **CarPlay + Waze**, **CarPlay + Google Maps** (optional), **OEM navigation**, **CarPlay + Pelican** (optional) while parked. If switching away from CarPlay changes the active screen, label the capture as such separately; no background scan is implemented. The scenario is a manual label, not verified CarPlay state.
- Send the resulting JSONs to the researcher for comparison. No route, location, song title or CarPlay session data are captured. No vehicle control or service calls.
- Close/uninstall at completion. App updates may affect compatibility; do not defer critical security or safety updates to preserve sideloading.

## What the report can and cannot tell us

- System: public Build fields only; virtualized Pixel 3a/sargo or visible container package is a hint, not validated host identity. App Lab version only if package metadata is visible.
- Display: actual logical display IDs, dimensions, state, refresh rate and flags as visible to the app. 2560×536 is a candidate, not a confirmed cluster or permission to draw. The presentation category is queried, not a Presentation created.
- Package: targeted visibility queries plus filtered visible package names. No QUERY_ALL_PACKAGES. Hidden packages and services are not evidence of absence; no extraction or service binding.
- Navigation SDK Discovery: all relevant visible package discovery results plus navigation/system packages, declared geo and navigation intent handlers, AndroidX Car App service declarations, manifest component identifiers, matching metadata key names and shared library filenames. Hints for Mapbox, HERE, MapLibre, TomTom, Google Maps, Waze, AutoNavi, OSM and Horizon are not proof of runtime SDK use. No metadata values, APK extraction, service connection, or API key access. Embedded SDKs may leave no evidence. Report schema 2 retains existing fields and adds `navigationDiscovery`.
- Permission: reported grants and own declarations only. No permission requested or exercised.
- Framework: Class.forName with initialization disabled, no instance creation and no calls into vendor APIs. A visible class is not permission to use it; a missing class may be isolated by the container.
- JSON: local snapshot, basic redaction on platform strings, no explicit VIN, serial, location, account, network credentials or routes requested. Review before sharing because platform/container-supplied fields cannot be guaranteed free of identifiers.

## Source layout

- MainActivity.kt — manual capture, expanded summary and raw JSON, SAF export / clipboard / offline QR
- ReportQr.kt — compressed paged QR transport
- ReportQrTest.kt — JVM roundtrip and QR matrix decode tests
- tools/decode_qr.py — offline report reassembly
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

## New in v0.2.1: offline transfer without a file manager

1. Park, select a scenario, tap Run inspection.
2. Expand Show raw JSON and review before transfer. Tap Show offline QR report and confirm.
3. Scan each numbered QR page with a trusted local device (e.g. iPhone Shortcuts: Scan QR/Barcode → Copy to Clipboard, paste into a local text note). Alternatively photograph every page clearly, straight-on, without cropping or glare. A QR code is plain text, not a link; the ordinary Camera app may not provide a copy action.
4. Save one report's scanned page texts into a UTF-8 file (keep headers and payloads). Run `python3 tools/decode_qr.py pages.txt report.json`. Pages may be unordered; duplicates are tolerated if identical. Missing/mixed pages and hash mismatch are rejected.
5. If QR transfer fails, photograph the expanded Results section instead. No networking or camera access is added to Inspector.

QR payloads are gzip-compressed and Base64url-encoded, not encrypted. A full report can contain platform-supplied identifiers; review before sharing. QR is opt-in and clears when leaving the app. Payload chunks are at most 640 characters; raw report limit is 512 KiB. ZXing core 3.5.3 is a pinned third-party dependency ([Apache 2.0 license](https://github.com/zxing/zxing/blob/master/LICENSE)). No new Android manifest permissions. No on-car QR scan validation yet.

## v0.2.2: cluster clues, comparison and single-photo export

- Navigation discovery scans up to 2,500 declared component names per candidate (metadata keys still capped at 300 per package); records lexical matches for cluster/navigation/CarPlay/projection and similar terms. At most 40 matches per package and 160 overall; counts and truncation flags distinguish omitted data. These are manifest identifiers, **not callable interfaces**, and do not establish runtime state.
- Parked in P: capture No CarPlay, tap **Set current snapshot as comparison baseline**. Connect CarPlay using normal phone controls, return to Inspector, re-acknowledge parking and capture CarPlay + Waze. The baseline is session-only, survives ordinary activity saved-state if small enough, and is not persistent storage. Comparison covers display topology, visible package identity, declared navigation metadata and handlers. Up to 40 changed fields with values are retained. Labels are manual and not verified.
- Optional **Monitor displays (60s, parked)**: foreground-only Android DisplayListener, no rendering, no polling, at most 64 callbacks. It stops after 60 seconds, on leaving the app, removing the parking checkbox or starting an inspection. The next scan attaches events; callback silence does not imply unchanged screen contents. No vehicle-side or projection session state queried.
- **Quick QR** is a deliberately incomplete one-page summary using the existing ZCQR1 checksum format. If it cannot fit, the app offers full export instead. Full JSON/QR remains available. Short keys: quick=1 (summary format), v=app version, s=scenario, t=capture UTC; d=[id,width,height,flags,state], dc=display count; pc=package count, p=selected names; mc=total lexical matches observed, m=selected [package,kind,name] matches; hc=provider count, h=selected provider names; nc=inspected package count, ns=scan status; diff=changed field count (-1 no baseline), x=selected changed field paths; ev=recorded event count, e=selected [kind,display ID] events. Empty/short arrays can indicate omitted details due to QR budget; counts are not a full host inventory. Use full export if any specific evidence is absent. Decode with the same tools/decode_qr.py.
- Explicit button text/background colors improve visibility on car themes. No new Android permissions, no projection or vehicle control, no APK reading, no unknown Binder, no overlays, no writes to vehicle subsystems.

## v0.2.3: broader visible-system discovery and automatic snapshot comparisons

- Adds already-visible packages with system/updated-system application flags as metadata candidates, plus the standard APP_MAPS intent category query (declaration only). Public PackageManager visibility is unchanged except for this scoped intent query; no QUERY_ALL_PACKAGES permission or hidden package enumeration. System flags and counts may be container-proxied. Ordinary unrelated third-party app names are not added to the additional system-candidate set. Navigation/known candidates are prioritised over generic system candidates. Caps: 80 packages, 2,500 names per package, 12,000 names globally, 160 exported matches; reports disclose limits. No private manifest values, APK bytes, service calls or runtime activity.
- Excludes AndroidX/Android test instrumentation false positives. New AndroidX navigation class existence checks do not initialize or invoke classes.
- Each successful snapshot becomes the automatic next comparison baseline during the current activity session, including ordinary saved state if small enough. Optional Pin/Unpin overrides this. A failed scan retains the previous report. Capture No CarPlay, then CarPlay + Waze; no separate pin action needed. Snapshot comparisons are metadata comparisons, not projection-state detection.
- Quick QR adds vc (visible package count), sc (visible system-flagged count), cc (candidate count), cn (component names scanned), bs (baseline scenario label). Counts may be -1 if unavailable. Existing one-page budget remains; use full report for omitted details.
- Replaces native button styling with left-aligned accessible clickable TextViews using explicit dark state backgrounds and light labels. This is intended to improve App Lab theme compatibility; not yet confirmed in car.
- All previous zero-permission and parked-only safeguards remain.
