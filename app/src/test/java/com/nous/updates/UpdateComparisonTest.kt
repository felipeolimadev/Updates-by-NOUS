package com.nous.updates
import org.junit.Assert.*
import org.junit.Test
class UpdateComparisonTest {
    @Test fun comparesNumericCodesNotNames() {
        assertTrue(isNewerVersion(75001,76001))
        assertTrue(isNewerVersion(75001,75002))
        assertFalse(isNewerVersion(75001,75001))
        assertFalse(isNewerVersion(76001,75001))
        assertFalse(isNewerVersion(null,75001))
        assertFalse(isNewerVersion(75001,null))
    }
}
