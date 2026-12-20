package io.zcluster.inspector

import org.junit.Assert.*
import org.junit.Test

class DiscoveryPolicyTest {
    @Test fun matchesExactClusterDimensions() {
        assertTrue(DiscoveryPolicy.clusterSize(2560, 536))
        assertTrue(DiscoveryPolicy.clusterSize(536, 2560))
        assertFalse(DiscoveryPolicy.clusterSize(2560, 537))
        assertFalse(DiscoveryPolicy.clusterSize(1440, 480))
    }
    @Test fun matchesHudSeparately() {
        assertTrue(DiscoveryPolicy.hudSize(1440, 480))
        assertFalse(DiscoveryPolicy.hudSize(2560, 536))
    }
    @Test fun packageFiltering() {
        assertTrue(DiscoveryPolicy.relevantPackage("com.zeekr.systemui.extend"))
        assertTrue(DiscoveryPolicy.relevantPackage("com.vendor.CarPlay"))
        assertFalse(DiscoveryPolicy.relevantPackage("com.whatsapp"))
    }
    @Test fun privacyFilter() {
        assertEquals("test [redacted-mac]", DiscoveryPolicy.safeText("test 00:11:22:33:44:55"))
        assertEquals("VIN [redacted-id]", DiscoveryPolicy.safeText("VIN WBA12345678901234"))
        assertEquals(512, DiscoveryPolicy.safeText("x".repeat(600))!!.length)
        assertNull(DiscoveryPolicy.safeText(null))
    }

    @Test fun identifiesProviderNamespaces() {
        assertEquals(listOf("Mapbox"), DiscoveryPolicy.providerHints("com.mapbox.navigation.core.NavigationService"))
        assertEquals(listOf("HERE"), DiscoveryPolicy.providerHints("com.here.sdk.SomeClass"))
        assertEquals(listOf("MapLibre"), DiscoveryPolicy.providerHints("org.maplibre.android"))
        assertEquals(listOf("TomTom"), DiscoveryPolicy.providerHints("com.tomtom.maps"))
        assertEquals(listOf("AutoNavi/AMap"), DiscoveryPolicy.providerHints("com.autonavi.minimap"))
        assertEquals(listOf("Horizon Nav"), DiscoveryPolicy.providerHints("com.headunit.nav.public"))
    }

    @Test fun avoidsIncidentalProviderNames() {
        assertTrue(DiscoveryPolicy.providerHints("com.vendor.somewhere").isEmpty())
        assertTrue(DiscoveryPolicy.providerHints("com.mapboxfake").isEmpty())
        assertTrue(DiscoveryPolicy.providerHints("com.vendor.navi3").isEmpty())
    }

    @Test fun navigationScopeIncludesHintsWithoutClaimingProvider() {
        assertTrue(DiscoveryPolicy.navigationCandidate("com.vendor.navi3"))
        assertTrue(DiscoveryPolicy.navigationCandidate("com.vendor.navigation"))
        assertTrue(DiscoveryPolicy.navigationCandidate("com.here.app.maps"))
        assertFalse(DiscoveryPolicy.navigationCandidate("com.whatsapp"))
    }
}
