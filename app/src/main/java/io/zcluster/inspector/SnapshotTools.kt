package io.zcluster.inspector

import org.json.JSONArray
import org.json.JSONObject

/** Compare only visible diagnostic data; timestamps and capture labels are not changes. */
internal object SnapshotTools {
    fun comparisonBaseline(pinned: JSONObject?, previous: JSONObject?): JSONObject? = pinned ?: previous
    fun objects(a: JSONArray?): List<JSONObject> = (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it) }
    private fun canonical(v: Any?): String = when (v) {
        is JSONObject -> v.keys().asSequence().sorted().joinToString(prefix="{",postfix="}") { JSONObject.quote(it)+":"+canonical(v.opt(it)) }
        is JSONArray -> (0 until v.length()).joinToString(prefix="[",postfix="]") { canonical(v.opt(it)) }
        null, JSONObject.NULL -> "null"
        is String -> JSONObject.quote(v)
        else -> v.toString()
    }
    fun diff(before: JSONObject, after: JSONObject): JSONObject {
        val changes = JSONArray()
        var total = 0
        fun emit(path: String, a: Any?, b: Any?) {
            if (canonical(a) == canonical(b)) return
            total++
            if (changes.length() < 40) changes.put(JSONObject().put("field", path)
                .put("before", a ?: JSONObject.NULL).put("after", b ?: JSONObject.NULL))
        }
        fun compareRows(section: String, collection: String, key: String) {
            val a = before.optJSONObject(section); val b = after.optJSONObject(section)
            emit("$section.status", a?.opt("status"), b?.opt("status"))
            val x = objects(a?.optJSONArray(collection)).associateBy { it.optString(key) }
            val y = objects(b?.optJSONArray(collection)).associateBy { it.optString(key) }
            (x.keys + y.keys).sorted().forEach { k ->
                val one = x[k]; val two = y[k]
                if (one == null || two == null) emit("$section/$k", one, two)
                else (one.keys().asSequence().toSet() + two.keys().asSequence().toSet()).sorted().forEach { f ->
                    emit("$section/$k/$f", one.opt(f), two.opt(f))
                }
            }
        }
        compareRows("displayTopology","displays","id")
        compareRows("packageDiscovery","relevantPackages","package")
        compareRows("navigationDiscovery","packages","package")
        compareRows("navigationDiscovery","declaredHandlers","kind")
        return JSONObject().put("beforeScenario",before.optString("scenario")).put("afterScenario",after.optString("scenario"))
            .put("beforeUtc",before.optString("capturedAtUtc")).put("afterUtc",after.optString("capturedAtUtc"))
            .put("changeCount",total).put("truncated",total > changes.length()).put("changes",changes)
            .put("interpretation","Observed field differences only; visibility changes are not proof of active CarPlay or cluster access.")
    }

    /** Compact transport, never claims to be the full report. Fixed keys documented in README. */
    fun quick(report: JSONObject): String {
        val nav = report.optJSONObject("navigationDiscovery")
        val displays = objects(report.optJSONObject("displayTopology")?.optJSONArray("displays"))
        val pkgs = objects(report.optJSONObject("packageDiscovery")?.optJSONArray("relevantPackages"))
        val navPackages = objects(nav?.optJSONArray("packages"))
        val matches = navPackages.flatMap { p ->
            objects(p.optJSONArray("clusterComponentHints")).map { h ->
                JSONArray().put(p.optString("package")).put(h.optString("kind")).put(h.optString("name"))
            }
        }
        val q = JSONObject().put("quick",1).put("v",report.optString("appVersion"))
            .put("s",report.optString("scenario")).put("t",report.optString("capturedAtUtc"))
            .put("d",JSONArray(displays.take(8).map { d ->
                JSONArray().put(d.optInt("id")).put(d.optInt("widthPx")).put(d.optInt("heightPx"))
                    .put(d.optString("flagsHex")).put(d.optString("stateName"))
            }))
            .put("dc",displays.size).put("pc",pkgs.size).put("mc",navPackages.sumOf { it.optInt("matchingComponentCount",objects(it.optJSONArray("clusterComponentHints")).size) })
            .put("hc",nav?.optJSONArray("providerSummary")?.length() ?: 0)
            .put("nc",nav?.optInt("inspectedCount",-1) ?: -1)
            .put("ns",nav?.optString("status","unavailable") ?: "unavailable")
            .put("vc",nav?.optInt("visiblePackageCount",-1) ?: -1).put("sc",nav?.optInt("visibleSystemFlagCount",-1) ?: -1)
            .put("cc",nav?.optInt("candidateCount",-1) ?: -1).put("cn",nav?.optInt("componentNamesScannedTotal",-1) ?: -1)
            .put("bs",report.optJSONObject("snapshotDiff")?.optString("beforeScenario") ?: "")
            .put("diff",report.optJSONObject("snapshotDiff")?.optInt("changeCount",-1) ?: -1)
            .put("ev",report.optJSONObject("displayEvents")?.optJSONArray("events")?.length() ?: 0)
            .put("p",JSONArray()).put("m",JSONArray()).put("h",JSONArray()).put("e",JSONArray()).put("x",JSONArray())
        // Greedy bounded additions; report counts disclose omitted details.
        fun tryAppend(key: String, value: Any) {
            val a=q.getJSONArray(key)
            a.put(value)
            if (ReportQr.pages(q.toString()).size != 1) a.remove(a.length()-1)
        }
        objects(nav?.optJSONArray("providerSummary")).forEach { tryAppend("h",it.optString("provider")) }
        objects(report.optJSONObject("displayEvents")?.optJSONArray("events")).take(5).forEach {
            tryAppend("e",JSONArray().put(it.optString("kind")).put(it.optInt("id")))
        }
        objects(report.optJSONObject("snapshotDiff")?.optJSONArray("changes")).take(5).forEach {
            tryAppend("x",it.optString("field"))
        }
        // Prioritise cluster clues, then package names. Full report retains everything collected.
        matches.take(4).forEach { tryAppend("m",it) }
        pkgs.take(30).forEach { tryAppend("p",it.optString("package")) }
        matches.drop(4).take(20).forEach { tryAppend("m",it) }
        check(ReportQr.pages(q.toString()).size == 1) { "Compact summary exceeds one page; use full export." }
        return q.toString()
    }
}
