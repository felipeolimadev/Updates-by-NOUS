package com.nous.updates
import org.junit.Assert.*
import org.junit.Test
class ChannelTest {
    @Test fun activeChannels() {
        val orbit = apps.single { it.title == "Orbit" }
        assertTrue(matchesRelease(orbit,"ci-33-1","a".repeat(40),"Orbit.apk"))
        assertFalse(matchesRelease(orbit,"orbit-lab-ci-1-1","experiment/orbit-link-engine-host","Orbit-Lab-1-1-api31.apk"))
        val next = apps.single { it.title == "Lens Next" }
        assertTrue(matchesRelease(next,"lens-next-ci-22-1","a".repeat(40),"LensNext-Lab-22-1.apk"))
        assertFalse(matchesRelease(next,"ci-22-1","main","Lens.apk"))
        val spatial = apps.single { it.title == "Spatial Sample" }
        assertTrue(matchesRelease(spatial,"spatial-sample-ci-106-1","main","NOUS-Spatial-Sample-106-1.apk"))
        assertFalse(matchesRelease(spatial,"spatial-sample-ci-106-1","main","NOUS-Spatial-Sample-105-1.apk"))
        val updates = apps.single { it.title == "Updates" }
        assertFalse(matchesRelease(updates,"preview-3-1","main","Updates-preview.apk"))
        assertEquals(8,apps.size)
        assertTrue(apps.single { it.title == "Hub" }.privateRepo)
    }
}
