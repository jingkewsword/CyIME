package com.kingzcheung.xime.rime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MigalaPendingInitialKeyTest {
    @Test
    fun spaceOnlySuppliesTheMissingFinalOnce() {
        assertEquals(true, migalaSpaceNeedsZero("INPUT;;0;;7;0;7"))
        assertEquals(false, migalaSpaceNeedsZero("INPUT;;0;;70;0;70"))
        assertEquals(true, migalaSpaceNeedsZero("INPUT;;0;;705;0;705"))
        assertEquals(false, migalaSpaceNeedsZero("INPUT;;0;;7050;0;7050"))
        assertEquals(true, migalaSpaceNeedsZero("INPUT;;0;;2;0;2"))
    }

    @Test
    fun spaceIgnoresDisplayedHistoryAndUsesOnlyThePendingTail() {
        assertEquals(false, migalaSpaceNeedsZero("SELECTION;s;1;7;7;1;"))
        assertEquals(true, migalaSpaceNeedsZero("SELECTION;su;2;70;70;1;5"))
        assertEquals(false, migalaSpaceNeedsZero("IDLE;;0;;7;0;7"))
        assertEquals(false, migalaSpaceNeedsZero("INPUT;;0;;7;0"))
        assertEquals(false, migalaSpaceNeedsZero("INPUT;;0;;1;0;1"))
    }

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
