package com.nous.updates
import org.junit.Assert.*
import org.junit.Test
class VersionTest {
    @Test fun inferredFolioCodeMustMatchDownloadedManifest() {
        val legacy = Release("artefact-ci-124-1","Build 124.1",124001,null,"", "a".repeat(64),1,"")
        assertTrue(matchesApkVersion(legacy,124001,"1.0.19-ci.124.1"))
        assertFalse(matchesApkVersion(legacy,123001,"1.0.19-ci.123.1"))
        val verified = legacy.copy(name = "1.0.19-ci.124.1", versionNameVerified = true)
        assertTrue(matchesApkVersion(verified,124001,"1.0.19-ci.124.1"))
        assertFalse(matchesApkVersion(verified,124001,"different"))
    }
    @Test fun orderAndBounds() {
        assertEquals(33001L, ciCode("ci-33-1") ?: -1L)
        assertTrue(ciCode("ci-34-1")!! > ciCode("ci-33-999")!!)
        assertNull(ciCode("lens-next-ci-22-1"))
        assertNull(ciCode("ci-0-1"))
        assertNull(ciCode("ci-1-1000"))
        assertNull(ciCode("ci-2100000-1"))
    }
}
