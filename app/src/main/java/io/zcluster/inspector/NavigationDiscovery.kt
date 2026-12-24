package io.zcluster.inspector

import android.content.Intent
import android.content.pm.ComponentInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Only public PackageManager metadata, scoped to visible navigation/system candidates.
 * Never launches apps, reads APK bytes, loads another app's classes, binds services or reads metadata values.
 */
internal class NavigationDiscovery(private val pm: PackageManager) {
    @Suppress("DEPRECATION")
    fun scan(additionalPackages: Collection<String> = emptyList()): JSONObject {
        val errors = JSONArray()
        val candidates = sortedMapOf<String, MutableSet<String>>()
        fun candidate(pkg: String, reason: String) {
            candidates.getOrPut(pkg) { sortedSetOf() }.add(reason)
        }
        fun failure(stage: String, e: Exception) {
            errors.put(JSONObject().put("stage", stage).put("type", e.javaClass.simpleName))
        }
        var visibleCount = -1
        var systemCount = 0
        try {
            val visible = pm.getInstalledPackages(0)
            visibleCount = visible.size
            visible.forEach {
                if (DiscoveryPolicy.navigationCandidate(it.packageName)) candidate(it.packageName, "visible_name_hint")
                val flags = it.applicationInfo?.flags ?: 0
                if (flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                    systemCount++
                    candidate(it.packageName, "visible_system_flag")
                }
            }
        } catch (e: Exception) { failure("visible_packages", e) }
        DiscoveryPolicy.navigationTargetPackages.forEach { pkg ->
            try { pm.getPackageInfo(pkg, 0); candidate(pkg, "targeted_visible") }
            catch (_: PackageManager.NameNotFoundException) { /* hidden or absent */ }
            catch (e: Exception) { failure("targeted_query", e) }
        }

        additionalPackages.forEach { candidate(it, "package_discovery_visible") }
        val handlers = JSONArray()
        val probes = listOf(
            "geo" to Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")),
            "google_navigation" to Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=0,0")),
            "android_navigate" to Intent("android.intent.action.NAVIGATE", Uri.parse("geo:0,0")),
            "maps_category" to Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS)
        )
        for ((label, intent) in probes) {
            try {
                val names = pm.queryIntentActivities(intent, 0).mapNotNull { it.activityInfo?.packageName }.distinct().sorted()
                names.forEach { candidate(it, "declared_intent_handler:$label") }
                handlers.put(JSONObject().put("kind", label).put("status", "ok").put("packages", JSONArray(names)))
            } catch (e: Exception) { failure(label, e); handlers.put(JSONObject().put("kind", label).put("status", "query_failed")) }
        }
        // Manifest declaration discovery only; no service connection.
        for ((label, category) in listOf("car_navigation_service" to "androidx.car.app.category.NAVIGATION",
            "car_cluster_service" to "androidx.car.app.category.FEATURE_CLUSTER")) {
            try {
                val intent = Intent("androidx.car.app.CarAppService").addCategory(category)
                val names = pm.queryIntentServices(intent, 0).mapNotNull { it.serviceInfo?.packageName }.distinct().sorted()
                names.forEach { candidate(it, "declared_service_category:$label") }
                handlers.put(JSONObject().put("kind", label).put("status", "ok").put("packages", JSONArray(names)))
            } catch (e: Exception) { failure(label, e); handlers.put(JSONObject().put("kind", label).put("status", "query_failed")) }
        }
        val packages = JSONArray()
        val providers = sortedMapOf<String, MutableSet<String>>()
        var remainingMatches = 160
        var remainingNames = 12_000
        // Bounded inspection avoids overloading a constrained head unit.
        val ordered = candidates.entries.sortedWith(compareByDescending<Map.Entry<String, MutableSet<String>>> {
            it.value.any { reason -> reason.startsWith("declared_") }
        }.thenByDescending { it.value.any { reason -> reason != "visible_system_flag" } }.thenBy { it.key })
        val maxPackages = 80
        for ((pkg, reasons) in ordered.take(maxPackages)) {
            if (remainingNames <= 0) break
            val evidence = JSONArray()
            val seen = mutableSetOf<Triple<String, String, String>>()
            fun fingerprint(source: String, value: String?) {
                if (value == null) return
                DiscoveryPolicy.providerHints(value).forEach { provider ->
                    val safe = DiscoveryPolicy.safeText(value) ?: return@forEach
                    if (seen.add(Triple(provider, source, safe)) && evidence.length() < 80) {
                        evidence.put(JSONObject().put("provider", provider).put("kind", source).put("identifier", safe))
                        providers.getOrPut(provider) { sortedSetOf() }.add(pkg)
                    }
                }
            }
            fingerprint("package_name", pkg)
            var status = "ok"
            var componentCount = 0
            var componentLimitReached = false
            var scannedNames = 0
            var matchingNames = 0
            val clusterMatches = JSONArray()
            try {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_META_DATA or PackageManager.GET_ACTIVITIES or
                    PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or
                    PackageManager.GET_SHARED_LIBRARY_FILES)
                val app = info.applicationInfo
                fun metadataKeys(keys: Set<String>?) { keys.orEmpty().sorted().forEach { fingerprint("manifest_metadata_key", it) } }
                metadataKeys(app?.metaData?.keySet())
                // Only the final library filename; never full filesystem paths.
                app?.sharedLibraryFiles?.forEach { fingerprint("shared_library_filename", it.substringAfterLast('/')) }
                val components = mutableListOf<Pair<String, ComponentInfo>>()
                info.activities?.forEach { components.add("activity" to it) }
                info.services?.forEach { components.add("service" to it) }
                info.receivers?.forEach { components.add("receiver" to it) }
                info.providers?.forEach { components.add("provider" to it) }
                componentCount = components.size
                // Scan names of all 1,177-style manifests up to a bounded limit.
                componentLimitReached = componentCount > minOf(2500, remainingNames)
                components.sortedWith(compareBy({ it.second.name }, { it.first })).take(2500).take(remainingNames).forEach { (kind, component) ->
                    scannedNames++
                    remainingNames--
                    val name = component.name ?: return@forEach
                    fingerprint("manifest_component_name", name)
                    val keywords = DiscoveryPolicy.clusterKeywords(name)
                    if (keywords.isNotEmpty()) {
                        matchingNames++
                        if (clusterMatches.length() < 40 && remainingMatches > 0) {
                            clusterMatches.put(JSONObject().put("kind", kind)
                                .put("name", DiscoveryPolicy.safeText(name))
                                .put("keywords", JSONArray(keywords)))
                            remainingMatches--
                        }
                    }
                    // Metadata KEY inspection remains bounded; no values.
                    if (scannedNames <= 300) metadataKeys(component.metaData?.keySet())
                }
            } catch (_: PackageManager.NameNotFoundException) { status = "not_visible_or_absent" }
            catch (e: Exception) { status = "partial"; failure("package_metadata", e) }
            packages.put(JSONObject().put("package", pkg).put("reasons", JSONArray(reasons))
                .put("metadataStatus", status).put("declaredComponentCount", componentCount)
                .put("componentLimitReached", componentLimitReached).put("scannedComponentNames", scannedNames)
                .put("metadataKeyLimitReached", componentCount > 300)
                .put("matchingComponentCount", matchingNames).put("componentMatchesTruncated", matchingNames > clusterMatches.length())
                .put("clusterComponentHints", clusterMatches).put("providerHints", evidence))
        }
        val summary = JSONArray()
        providers.forEach { (id, pkgs) -> summary.put(JSONObject().put("provider", id)
            .put("packages", JSONArray(pkgs)).put("confidence", "identifier_hint_only")) }
        return JSONObject()
            .put("status", if (errors.length() == 0 && candidates.size == packages.length() && remainingNames > 0) "ok" else "partial")
            .put("visiblePackageCount", visibleCount).put("visibleSystemFlagCount", systemCount)
            .put("componentNamesScannedTotal", 12_000 - remainingNames).put("globalNameLimitReached", remainingNames <= 0)
            .put("candidateCount", candidates.size).put("inspectedCount", packages.length())
            .put("packageLimitReached", candidates.size > maxPackages).put("packages", packages)
            .put("declaredHandlers", handlers).put("providerSummary", summary).put("errors", errors)
            .put("interpretation", "Identifier hints from visible package and manifest metadata only. No metadata values, APK bytes, installed SDK code or runtime activity inspected. Missing hints do not exclude embedded SDKs or hidden packages. Component name matches are lexical clues only, not callable interfaces or proof of active navigation or cluster access.")
    }
}
