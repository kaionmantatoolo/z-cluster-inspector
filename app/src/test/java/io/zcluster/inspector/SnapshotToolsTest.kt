package io.zcluster.inspector

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SnapshotToolsTest {
    private fun sample(label: String, width: Int = 2560): JSONObject {
        val display = JSONObject().put("id",2).put("widthPx",width).put("heightPx",536).put("flagsHex","0x8b").put("stateName","on")
        val pkgs = JSONArray((1..9).map { JSONObject().put("package","org.example.package"+it) })
        val evidence = JSONArray((1..40).map { JSONObject().put("kind","service").put("name","org.example.navigation.Cluster"+it) })
        return JSONObject().put("appVersion","0.2.2").put("scenario",label).put("capturedAtUtc","2026-01-01T00:00:00Z")
            .put("displayTopology",JSONObject().put("status","ok").put("displays",JSONArray().put(display)))
            .put("packageDiscovery",JSONObject().put("status","ok").put("relevantPackages",pkgs))
            .put("navigationDiscovery",JSONObject().put("status","ok").put("packages",JSONArray().put(JSONObject().put("package","org.example").put("clusterComponentHints",evidence))))
    }
    @Test fun compareIgnoresScenarioButFindsDisplayChange() {
        assertEquals(0, SnapshotTools.diff(sample("A"),sample("B")).getInt("changeCount"))
        val diff=SnapshotTools.diff(sample("A"),sample("B",1440))
        assertEquals(1,diff.getInt("changeCount"))
        assertEquals("displayTopology/2/widthPx",diff.getJSONArray("changes").getJSONObject(0).getString("field"))
    }
    @Test fun compactFitsOnePageAndShowsOmissions() {
        val q=SnapshotTools.quick(sample("CarPlay + Waze"))
        assertEquals(1,ReportQr.pages(q).size)
        val obj=JSONObject(q)
        assertEquals(40,obj.getInt("mc"))
        assertEquals(9,obj.getInt("pc"))
        assertTrue(obj.getJSONArray("m").length() < 40)
        assertEquals(2560,obj.getJSONArray("d").getJSONArray(0).getInt(1))
        ReportQr.matrix(ReportQr.pages(q).single())
    }
    @Test fun baselineDefaultsToPreviousAndCanBePinned() {
        val a=sample("A"); val b=sample("B")
        assertSame(a, SnapshotTools.comparisonBaseline(a,b))
        assertSame(b, SnapshotTools.comparisonBaseline(null,b))
        assertNull(SnapshotTools.comparisonBaseline(null,null))
    }
    @Test fun lexicalMatchesOnly() {
        assertTrue(DiscoveryPolicy.clusterKeywords("foo.CarPlayCluster").containsAll(listOf("carplay","cluster")))
        assertTrue(DiscoveryPolicy.clusterKeywords("foo.NormalActivity").isEmpty())
        assertTrue(DiscoveryPolicy.clusterKeywords("androidx.test.core.app.InstrumentationActivityInvoker").isEmpty())
    }
}
