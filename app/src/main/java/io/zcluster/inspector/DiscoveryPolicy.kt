package io.zcluster.inspector

import java.util.Locale

internal object DiscoveryPolicy {
    val targetedPackages = listOf(
        "com.puneetlj.box", "com.vlite.sdk", "com.android.systemui",
        "com.zeekr.systemui.extend", "com.geely.pma.settings", "ecarx.launcher3",
        "com.ecarx.btphone", "android"
    )
    // Exact targets are public third-party package IDs, not asserted OEM package names.
    val navigationTargetPackages = listOf(
        "com.here.app.maps", "com.google.android.apps.maps", "com.waze",
        "com.headunit.nav.public", "com.headunit.nav.play", "com.tomtom.gplay.navapp",
        "com.autonavi.minimap"
    )
    private val providerPatterns = mapOf(
        "Mapbox" to listOf("mapbox"),
        "HERE" to listOf("com.here", "here.sdk", "here.maps", "here_map", "herewego", "navteq"),
        "MapLibre" to listOf("maplibre"),
        "TomTom" to listOf("tomtom"),
        "OpenStreetMap/osmdroid" to listOf("openstreetmap", "osmdroid"),
        "Google Maps" to listOf("com.google.android.apps.maps", "com.google.android.gms.maps"),
        "Waze" to listOf("com.waze"),
        "AutoNavi/AMap" to listOf("autonavi", "com.amap"),
        "Horizon Nav" to listOf("com.headunit.nav", "horizonnav")
    )
    private val providerRegex = providerPatterns.mapValues { (_, patterns) ->
        patterns.map { Regex("(^|[^a-z0-9])" + Regex.escape(it) + "($|[^a-z0-9])") }
    }
    fun providerHints(identifier: String): List<String> {
        val n = identifier.lowercase(Locale.ROOT)
        return providerRegex.filterValues { patterns -> patterns.any { it.containsMatchIn(n) } }.keys.sorted()
    }
    fun clusterKeywords(name: String): List<String> {
        val n = name.lowercase(Locale.ROOT)
        if (n.startsWith("androidx.test.") || n.startsWith("android.test.") || n.contains("instrumentationactivityinvoker")) return emptyList()
        return listOf("cluster", "instrument", "carplay", "projection", "navigation", "androidauto", "adas", "hud", "navi", "map", "guidance", "phoneprojection", "carlink", "smartlink", "mirrorlink")
            .filter { n.contains(it) }
    }
    fun navigationCandidate(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT)
        return name in navigationTargetPackages || providerHints(name).isNotEmpty() ||
            relevantPackage(name) || listOf("navigation", "navi", "map", "routing", "location", "guidance")
                .any { Regex("(^|[._-])" + it + "([0-9]*$|[._-])").containsMatchIn(n) }
    }
    val frameworkCandidates = listOf(
        "com.ecarx.xui.adaptapi.car.Car",
        "android.car.Car",
        "android.car.hardware.property.CarPropertyManager",
        "com.vlite.sdk.VLite",
        "androidx.car.app.CarAppService",
        "androidx.car.app.navigation.NavigationManager",
        "androidx.car.app.navigation.model.Trip"
    )
    val permissionCandidates = listOf(
        "android.permission.INTERNET",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.INTERNAL_SYSTEM_WINDOW",
        "android.permission.QUERY_ALL_PACKAGES",
        "android.permission.DUMP",
        "android.permission.READ_LOGS",
        "android.permission.CAMERA",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.RECORD_AUDIO",
        "android.car.permission.CAR_SPEED",
        "android.car.permission.CAR_ENERGY",
        "car.permission.CARPLAY_APP",
        "car.permission.ANDROIDAUTO_APP"
    )
    fun relevantPackage(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT)
        return n in targetedPackages ||
            listOf("zeekr", "ecarx", "geely", "carplay", "instrumentcluster", "automotive",
                "projection", "app.lab", "applab", "vlite", "puneetlj", "androidauto", "car.navigation",
                "car.cluster", "adas").any { n.contains(it) }
    }
    fun clusterSize(width: Int, height: Int): Boolean =
        (width == 2560 && height == 536) || (width == 536 && height == 2560)
    fun hudSize(width: Int, height: Int): Boolean =
        (width == 1440 && height == 480) || (width == 480 && height == 1440)

    // Limit fields sourced from the platform; redact obvious device identifiers.
    fun safeText(input: String?): String? = input?.take(512)
        ?.replace(Regex("(?i)\\b[A-HJ-NPR-Z0-9]{17}\\b"), "[redacted-id]")
        ?.replace(Regex("(?i)\\b(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}\\b"), "[redacted-mac]")
        ?.replace(Regex("[\\p{Cntrl}]"), " ")
}
