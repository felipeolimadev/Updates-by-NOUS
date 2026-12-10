package com.nous.updates
import org.junit.Assert.*
import org.junit.Test
class VersionTest {
    @Test fun orderAndBounds() {
        assertEquals(33001L, ciCode("ci-33-1") ?: -1L)
        assertTrue(ciCode("ci-34-1")!! > ciCode("ci-33-999")!!)
        assertNull(ciCode("lens-next-ci-22-1"))
        assertNull(ciCode("ci-0-1"))
        assertNull(ciCode("ci-1-1000"))
        assertNull(ciCode("ci-2100000-1"))
    }
}
