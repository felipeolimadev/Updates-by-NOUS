package com.nous.updates
import org.junit.Assert.*
import org.junit.Test
class ChannelTest {
    @Test fun folioArtefactChannelIsSeparateAndStrict() {
        val main = apps.single { it.title == "Folio" }
        val artefact = apps.single { it.channel == FOLIO_ARTEFACT_CHANNEL }
        val sha = "87cb6b7a125ecc2f43ac86164b4635b66c79bdb8"
        assertEquals(main.pkg, artefact.pkg)
        assertNotEquals(main.key, artefact.key)
        assertTrue(artefact.experimental)
        assertTrue(matchesRelease(artefact,"artefact-ci-124-1",sha,"Folio-debug-124-1.apk"))
        assertFalse(matchesRelease(main,"artefact-ci-124-1",sha,"Folio-debug-124-1.apk"))
        assertFalse(matchesRelease(artefact,"artefact-ci-124-1",sha,"Folio-debug-123-1.apk"))
        assertFalse(matchesRelease(artefact,"artefact-ci-124-1","main","Folio-debug-124-1.apk"))
        assertFalse(matchesRelease(artefact,"artefact-ci-124-1000",sha,"Folio-debug-124-1000.apk"))
        assertFalse(matchesRelease(artefact,"main","main","Folio.apk"))
        assertEquals(124001L, releaseOrder("artefact-ci-124-1"))
        assertTrue(isNewerVersion(123001, folioArtefactCode("artefact-ci-124-1")))
        assertTrue(releaseOrder("artefact-ci-124-1")!! > releaseOrder("artefact-ci-123-999")!!)
    }
    @Test fun activeChannels() {
        val orbit = apps.single { it.title == "Orbit" }
        assertTrue(matchesRelease(orbit,"ci-33-1","a".repeat(40),"Orbit.apk"))
        assertFalse(matchesRelease(orbit,"orbit-lab-ci-1-1","experiment/orbit-link-engine-host","Orbit-Lab-1-1-api31.apk"))
        val next = apps.single { it.title == "Lens Next" }
        assertTrue(matchesRelease(next,"lens-next-ci-22-1","a".repeat(40),"LensNext-Lab-22-1.apk"))
        assertFalse(matchesRelease(next,"ci-22-1","main","Lens.apk"))
        val updates = apps.single { it.title == "Updates" }
        assertFalse(matchesRelease(updates,"preview-3-1","main","Updates-preview.apk"))
        assertTrue(matchesRelease(next,"lens-next-ci-32-1","a".repeat(40),"Lens-lens-next-raw-first.apk"))
        val catalog = apps.single { it.title == "Design System" }
        assertEquals("main",catalog.channel)
        assertEquals("artefact-catalog-main",catalog.permanentTag)
        assertEquals("com.nous.catalog.artefact",catalog.pkg)
        assertFalse(catalog.experimental)
        assertFalse(catalog.allowLegacyFallback)
        assertTrue(matchesRelease(catalog,"artefact-catalog-main","main","Design-System.apk"))
        assertFalse(matchesRelease(catalog,"artefact-catalog-main","main","NOUS-Catalog.apk"))
        assertFalse(matchesRelease(catalog,"main","main","Design-System.apk"))
        assertFalse(matchesRelease(catalog,"ci-120-1","main","Design-System.apk"))
        assertFalse(matchesRelease(catalog,"ci-94-1","main","NOUS-Catalog.apk"))
        assertFalse(matchesRelease(catalog,"spatial-sample-ci-120-1","experiment/organic-spatial","Design-System-experiment-organic-spatial.apk"))
        assertFalse(matchesRelease(next,"ci-120-1","main","Lens-lens-next-raw-first.apk"))
        assertTrue(matchesRelease(orbit,"main","main","Orbit.apk"))
        assertTrue(matchesRelease(next,"lens-next-raw-first","main","Lens-lens-next-raw-first.apk"))
        assertFalse(matchesRelease(next,"main","main","Lens-lens-next-raw-first.apk"))
        assertFalse(matchesRelease(catalog,"experiment-organic-spatial","main","Design-System.apk"))
        assertFalse(apps.any { it.channel == "experiment/organic-spatial" })
        assertEquals(8,apps.size)
        val hub = apps.single { it.title == "Hub" }
        assertFalse(hub.privateRepo)
        assertFalse(hub.allowLegacyFallback)
        assertEquals("com.nous.hub", hub.pkg)
        assertTrue(matchesRelease(hub, "main", "main", "Hub.apk"))
        assertFalse(matchesRelease(hub, "v1.2-mnn-log", "main", "NOUS.apk"))
        assertFalse(matchesRelease(hub, "ci-120-1", "main", "Hub.apk"))
    }
}
