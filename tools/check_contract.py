#!/usr/bin/env python3
"""Source-level safety and structure checks, not a substitute for Android compilation."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
NS = "{http://schemas.android.com/apk/res/android}"
SRC = ROOT / "app/src/main/java/io/zcluster/inspector"

class Contract(unittest.TestCase):
    def test_manifest_no_permissions_or_components(self):
        m = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
        self.assertFalse(any(el.tag.startswith("uses-permission") for el in m))
        app = m.find("application")
        self.assertEqual(app.get(NS+"allowBackup"), "false")
        self.assertEqual(app.get(NS+"usesCleartextTraffic"), "false")
        self.assertEqual(len(app.findall("activity")), 1)
        for typ in ("service", "provider", "receiver"):
            self.assertEqual(app.findall(typ), [])
    def test_no_sensitive_calls(self):
        src = "\n".join(p.read_text() for p in SRC.glob("*.kt"))
        for forbidden in (r"\bServiceManager\b", r"\.transact\(", r"\bRuntime\.getRuntime\(",
                          r"ProcessBuilder\(", r"\brequestPermissions\(", r"\bPresentation\(",
                          r"\bcreateVirtualDisplay\(", r"\bsetFunctionValue\(", r"\bgetSensorEvent\(",
                          r"\bopenCamera\(", r"\bHttpURLConnection\b", r"\bSocket\(",
                          r"\bgetSerial\(", r"\bANDROID_ID\b", r"\bgetDeclaredMethod\(",
                          r"\bgetSystemProperty\(", r"\bSystemProperties\b"):
            self.assertIsNone(re.search(forbidden, src), forbidden)
        self.assertIn("Class.forName(name, false, context.classLoader)", src)
    def test_report_contract(self):
        s = (SRC / "Inspector.kt").read_text()
        for key in ("schemaVersion", "systemIdentity", "displayTopology", "packageDiscovery",
                    "permissionAudit", "frameworkDiscovery", "navigationDiscovery", "errors", "scenario"):
            self.assertIn(f'"{key}"', s)
        self.assertIn("not_visible_or_absent", s)
        self.assertIn("class_visible_not_initialized", s)
    def test_park_gate_and_export(self):
        s = (SRC / "MainActivity.kt").read_text()
        self.assertIn("!foreground || !parked.isChecked || scanning", s)
        self.assertIn("Intent.ACTION_CREATE_DOCUMENT", s)
        self.assertIn('uri.scheme != "content"', s)
        self.assertIn("parked.isChecked = false", s)
    def test_navigation_discovery_read_only(self):
        s = (SRC / "NavigationDiscovery.kt").read_text()
        for term in ("queryIntentActivities", "queryIntentServices", "GET_META_DATA", "keySet()", "identifier_hint_only"):
            self.assertIn(term, s)
        for forbidden in ("startActivity(", "startService(", "bindService(", "getApplicationContext(", "createPackageContext(", "DexClassLoader", "getString(", "openInputStream(", "ZipFile(", ".metaData?.get(", "loadClass("):
            self.assertNotIn(forbidden, s)
        self.assertIn('val maxPackages = 80', s)
        self.assertIn('not_visible_or_absent', s)
    def test_qr_offline(self):
        s = (SRC / "ReportQr.kt").read_text()
        for term in ("GZIPOutputStream", "SHA-256", "QRCodeWriter", "MAX_REPORT_BYTES"):
            self.assertIn(term, s)
        self.assertIn("NavigationDiscovery(pm).scan(visibleNames)", (SRC / "Inspector.kt").read_text())
    def test_v022_features_readonly(self):
        n=(SRC / "NavigationDiscovery.kt").read_text()
        self.assertIn("take(2500)",n)
        self.assertIn("clusterComponentHints",n)
        a=(SRC / "MainActivity.kt").read_text()
        for term in ("registerDisplayListener","unregisterDisplayListener","60_000","SnapshotTools.diff","SnapshotTools.quick"):
            self.assertIn(term,a)
        self.assertNotIn("setLaunchDisplayId",a)
    def test_v023_bounded_scope_and_ui(self):
        n=(SRC / "NavigationDiscovery.kt").read_text()
        self.assertIn("ApplicationInfo.FLAG_SYSTEM", n)
        self.assertIn("remainingNames = 12_000", n)
        self.assertIn("take(remainingNames)", n)
        a=(SRC / "MainActivity.kt").read_text()
        self.assertIn("SnapshotTools.comparisonBaseline(baseline, previous)", a)
        self.assertIn("StateListDrawable()", a)
        self.assertIn("Gravity.START", a)
    def test_version_consistency(self):
        self.assertIn('"appVersion", "0.2.3"', (SRC / "Inspector.kt").read_text())
        self.assertIn('"schemaVersion", 2', (SRC / "Inspector.kt").read_text())
        self.assertIn('HK RHD Edition • 0.2.3', (SRC / "MainActivity.kt").read_text())
        self.assertIn('versionCode = 5', (ROOT / "app/build.gradle.kts").read_text())
    def test_build_config(self):
        b = (ROOT / "app/build.gradle.kts").read_text()
        for expected in ('applicationId = "io.zcluster.inspector"', 'minSdk = 28',
                         'targetSdk = 35', 'versionName = "0.2.3"'):
            self.assertIn(expected, b)

if __name__ == "__main__":
    unittest.main(verbosity=2)
