package com.kingzcheung.xime.rime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MigalaPendingInitialKeyTest {
    @Test
    fun unfinishedDigitUsesTheNextSyllableNotTheFirstOne() {
        assertEquals('3', migalaPendingInitialKey("3"))
        assertNull(migalaPendingInitialKey("31"))
        assertEquals('6', migalaPendingInitialKey("316"))
        assertNull(migalaPendingInitialKey("3162"))
        assertEquals('6', migalaPendingInitialKey("316")) // delete the last final
    }

    @Test
    fun zeroOnsetPrefixAndTenKeyFinalKeepTheirOwnRoles() {
        assertEquals('2', migalaPendingInitialKey("2"))
        assertNull(migalaPendingInitialKey("21"))
        assertNull(migalaPendingInitialKey("50"))
        assertEquals('5', migalaPendingInitialKey("505"))
        assertNull(migalaPendingInitialKey("0"))
        assertNull(migalaPendingInitialKey("1"))
    }

    @Test
    fun emptyAndNonNumericSegmentsNeverShowFinals() {
        assertNull(migalaPendingInitialKey(""))
        assertNull(migalaPendingInitialKey("a12"))
    }
}
