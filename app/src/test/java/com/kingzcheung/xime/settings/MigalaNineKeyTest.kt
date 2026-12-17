package com.kingzcheung.xime.settings

import org.junit.Assert.*
import org.junit.Test

class MigalaNineKeyTest {
    @Test fun usesDedicatedDigitMappingAndRails() {
        assertEquals("31", MigalaNineKey.digits("dong"))
        assertEquals("21", MigalaNineKey.digits("ou"))
        assertEquals("78", MigalaNineKey.digits("su"))
        assertEquals("78", MigalaNineKey.digits("seng"))
        val rail = NineKeyFuzzyReadings(null, emptySet(), migala = true)
        val readings = rail.options("78").filter { it.pinyin == "su" || it.pinyin == "seng" }
        assertEquals(setOf("su", "seng"), readings.map { it.pinyin }.toSet())
        assertEquals(2, readings.map { it.spelling }.distinct().size)
        assertTrue(readings.all { it.digits == 2 })
    }

    @Test fun generatedSchemaDoesNotModifyExistingSchemes() {
        val migala = DoublePinyinScheme.FLYPY.migalaT9Schema()
        assertTrue("  migala_digits: true" in migala)
        assertTrue("  sentence_model: t9_rerank" in migala)
        assertTrue("  rescore_keys_per_syllable: 2" in migala)
        assertFalse("accept: 1, send: apostrophe" in migala)
        assertTrue(DoublePinyinSchemes.isT9(MigalaNineKey.ID))
        val xiaohe = DoublePinyinScheme.FLYPY.t9Schema()
        assertFalse("migala_digits" in xiaohe)
        assertTrue("accept: 1, send: apostrophe" in xiaohe)
        assertEquals("ni", DoublePinyinScheme.ZIRANMA.code("ni"))
    }
}
