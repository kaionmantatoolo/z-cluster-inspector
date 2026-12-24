# Z-Cluster Inspector v0.2.3 — Validation report

- Local static contract: 10/10 PASS. CI checks Gradle JVM tests, lint, APK assembly, version, signature and zero compiled permissions (see release).
- New test: default previous record, optional pinned record, missing record and exclusion of AndroidX instrumentation false positive.
- v0.2.2 full six-page baseline and one-page Quick QR independently decoded from on-car photos and SHA-256 verified. Private diagnostics are not included in source.
- v0.2.3 not yet tested on a vehicle or emulator. Broader visibility depends on container; no hidden package access or operational cluster interface established.

Parked acceptance: inspect No CarPlay, then CarPlay + Waze; compare Quick QR (baseline label, change count, discovery counts), check labels, and export full report if new relevant components are found. Remain stationary; no overlay, rendering, vehicle-control or service calls. If signature differs, export prior reports and uninstall Inspector only before installing.
