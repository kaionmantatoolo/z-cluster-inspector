package io.zcluster.inspector

import java.util.Locale

internal object DiscoveryPolicy {
    val targetedPackages = listOf(
        "com.puneetlj.box", "com.vlite.sdk", "com.android.systemui",
        "com.zeekr.systemui.extend", "com.geely.pma.settings", "ecarx.launcher3",
        "com.ecarx.btphone", "android"
    )
    val frameworkCandidates = listOf(
        "com.ecarx.xui.adaptapi.car.Car",
        "android.car.Car",
        "android.car.hardware.property.CarPropertyManager",
        "com.vlite.sdk.VLite"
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
