package io.zcluster.inspector

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import org.json.JSONArray
import org.json.JSONObject

internal class Inspector(private val context: Context) {
    private val errors = JSONArray()
    private val pm = context.packageManager

    private fun issue(section: String, error: Throwable) {
        // Exception messages can contain sensitive data; intentionally omit them.
        errors.put(JSONObject().put("section", section).put("type", error.javaClass.simpleName))
    }

    private inline fun section(name: String, block: () -> JSONObject): JSONObject =
        try { block() } catch (e: Exception) {
            issue(name, e)
            JSONObject().put("status", "error")
        } catch (e: LinkageError) {
            issue(name, e)
            JSONObject().put("status", "unavailable")
        }

    fun scan(scenario: String): JSONObject {
        val allowed = setOf("No CarPlay", "CarPlay + Waze", "CarPlay + Google Maps", "OEM navigation", "Other", "CarPlay + Pelican")
        val packageReport = section("packageDiscovery") { packages() }
        val visibleNames = packageReport.optJSONArray("relevantPackages")?.let { list ->
            (0 until list.length()).mapNotNull { i -> list.optJSONObject(i)?.optString("package")?.takeIf { it.isNotBlank() } }
        }.orEmpty()
        return JSONObject()
            .put("schemaVersion", 2)
            .put("appVersion", "0.2.3")
            .put("target", "HK RHD Zeekr 7X base / OS 2.1.2 (user supplied)")
            .put("scenario", if (scenario in allowed) scenario else "Other")
            .put("capturedAtUtc", java.time.Instant.now().toString())
            .put("systemIdentity", section("systemIdentity") { identity() })
            .put("displayTopology", section("displayTopology") { displays() })
            .put("packageDiscovery", packageReport)
            .put("navigationDiscovery", section("navigationDiscovery") { NavigationDiscovery(pm).scan(visibleNames) })
            .put("permissionAudit", section("permissionAudit") { permissions() })
            .put("frameworkDiscovery", section("frameworkDiscovery") { frameworks() })
            .put("captureScope", "Foreground snapshot only; no vehicle service calls, rendering tests or network")
            .put("errors", errors)
    }

    private fun identity(): JSONObject {
        val fields = JSONObject()
        mapOf(
            "manufacturer" to Build.MANUFACTURER, "brand" to Build.BRAND,
            "model" to Build.MODEL, "device" to Build.DEVICE,
            "product" to Build.PRODUCT, "board" to Build.BOARD,
            "hardware" to Build.HARDWARE, "displayBuild" to Build.DISPLAY,
            "fingerprint" to Build.FINGERPRINT, "release" to Build.VERSION.RELEASE,
            "securityPatch" to Build.VERSION.SECURITY_PATCH, "buildType" to Build.TYPE
        ).forEach { (key, value) -> fields.put(key, DiscoveryPolicy.safeText(value) ?: JSONObject.NULL) }
        fields.put("sdk", Build.VERSION.SDK_INT)
        fields.put("supportedAbis", JSONArray(Build.SUPPORTED_ABIS.toList()))
        val pixelHint = listOf(Build.MODEL, Build.DEVICE, Build.PRODUCT).any {
            it.equals("Pixel 3a", true) || it.equals("sargo", true)
        }
        val containerPackages = listOf("com.puneetlj.box", "com.vlite.sdk").filter {
            try { pm.getPackageInfo(it, 0); true } catch (_: PackageManager.NameNotFoundException) { false }
            catch (_: SecurityException) { false }
        }
        return JSONObject().put("status", "ok")
            .put("observedBuild", fields)
            .put("containerHints", JSONObject().put("pixel3aOrSargo", pixelHint)
                .put("visibleContainerPackages", JSONArray(containerPackages))
                .put("suspected", pixelHint || containerPackages.isNotEmpty()))
            .put("interpretation", "Public Build values may be virtualized; host identity not verified. No hidden system property access.")
    }

    @Suppress("DEPRECATION")
    private fun displays(): JSONObject {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            ?: return JSONObject().put("status", "service_unavailable")
        val presentationIds = try {
            dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).map { it.displayId }.toSet()
        } catch (e: Exception) { issue("presentationCategory", e); emptySet() }
        val items = JSONArray()
        var candidates = 0
        var failures = 0
        for (display in dm.displays.sortedBy { it.displayId }) {
            try {
                val size = Point()
                display.getRealSize(size)
                val cluster = display.displayId != Display.DEFAULT_DISPLAY && DiscoveryPolicy.clusterSize(size.x, size.y)
                if (cluster) candidates++
                val flags = display.flags
                items.put(JSONObject()
                    .put("id", display.displayId)
                    .put("name", DiscoveryPolicy.safeText(display.name) ?: JSONObject.NULL)
                    .put("widthPx", size.x).put("heightPx", size.y)
                    .put("state", display.state)
                    .put("stateName", when(display.state) {
                        Display.STATE_ON -> "on"; Display.STATE_OFF -> "off"
                        Display.STATE_DOZE -> "doze"; Display.STATE_DOZE_SUSPEND -> "doze_suspend"
                        else -> "other_or_unknown"
                    })
                    .put("refreshHz", if (display.refreshRate.isFinite()) display.refreshRate.toDouble() else JSONObject.NULL)
                    .put("flagsHex", "0x" + flags.toUInt().toString(16))
                    .put("privateFlag", flags and Display.FLAG_PRIVATE != 0)
                    .put("presentationFlag", flags and Display.FLAG_PRESENTATION != 0)
                    .put("presentationCategoryListed", display.displayId in presentationIds)
                    .put("clusterSizeCandidate", cluster)
                    .put("hudSizeCandidate", display.displayId != Display.DEFAULT_DISPLAY &&
                        DiscoveryPolicy.hudSize(size.x,size.y)))
            } catch (e: Exception) { failures++; issue("displayItem", e) }
        }
        return JSONObject().put("status", if (failures > 0) "partial" else "ok").put("visibleCount", items.length())
            .put("clusterCandidates", candidates).put("displays", items)
            .put("interpretation", "Logical display only; size match is a heuristic. No rendering or access test.")
    }

    @Suppress("DEPRECATION")
    private fun packages(): JSONObject {
        val result = JSONArray()
        val found = mutableSetOf<String>()
        val visible = pm.getInstalledPackages(0)
        fun add(name: String, version: String?, code: Long) {
            if (!found.add(name)) return
            result.put(JSONObject().put("package", name)
                .put("versionName", DiscoveryPolicy.safeText(version) ?: JSONObject.NULL)
                .put("versionCode", code))
        }
        visible.filter { DiscoveryPolicy.relevantPackage(it.packageName) }
            .sortedBy { it.packageName }
            .forEach { add(it.packageName, it.versionName, it.longVersionCode) }
        val targeted = JSONArray()
        DiscoveryPolicy.targetedPackages.forEach { name ->
            val status = try {
                val p = pm.getPackageInfo(name, 0)
                add(name, p.versionName, p.longVersionCode)
                "visible"
            } catch (_: PackageManager.NameNotFoundException) { "not_visible_or_absent" }
            catch (e: Exception) { issue("packageQuery", e); "query_failed" }
            targeted.put(JSONObject().put("package", name).put("status", status))
        }
        return JSONObject().put("status", "ok").put("relevantPackages", result)
            .put("targetedQueries", targeted)
            .put("interpretation", "Filtered package visibility; this is not a full host inventory. No APK extraction or services bound.")
    }

    private fun permissions(): JSONObject {
        val result = JSONArray()
        DiscoveryPolicy.permissionCandidates.forEach { permission ->
            val status = try {
                if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED)
                    "granted" else "not_granted_or_undefined"
            } catch (e: Exception) { issue("permissionCheck", e); "query_failed" }
            result.put(JSONObject().put("permission", permission).put("status", status))
        }
        val declared = try {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
                .requestedPermissions?.toList() ?: emptyList()
        } catch (e: Exception) { issue("ownManifestPermissions", e); null }
        return JSONObject().put("status", if (declared == null) "partial" else "ok")
            .put("declaredPermissions", declared?.let { JSONArray(it) } ?: JSONObject.NULL)
            .put("checks", result)
            .put("interpretation", "Reported grants only, possibly container-proxied. No permissions requested or exercised.")
    }

    private fun frameworks(): JSONObject {
        val items = JSONArray()
        DiscoveryPolicy.frameworkCandidates.forEach { name ->
            val status = try {
                Class.forName(name, false, context.classLoader)
                "class_visible_not_initialized"
            } catch (_: ClassNotFoundException) { "not_visible" }
            catch (e: SecurityException) { issue("frameworkLookup", e); "access_denied" }
            catch (e: LinkageError) { issue("frameworkLookup", e); "linkage_unavailable" }
            items.put(JSONObject().put("class", name).put("status", status))
        }
        return JSONObject().put("status", "ok").put("candidates", items)
            .put("interpretation", "Class lookup only, without initialization or method invocation. No car service accessed.")
    }
}
