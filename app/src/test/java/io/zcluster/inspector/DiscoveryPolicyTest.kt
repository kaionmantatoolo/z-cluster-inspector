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
}
