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

    @Test fun tenKeyMovesOnlyUVeEiAndHasDistinctProfileAndRail() {
        assertEquals("70", MigalaNineKey.digits("su", tenKey = true))
        assertEquals("50", MigalaNineKey.digits("lv", tenKey = true))
        assertEquals("20", MigalaNineKey.digits("bei", tenKey = true))
        assertEquals("31", MigalaNineKey.digits("dong", tenKey = true))
        assertEquals("78", MigalaNineKey.digits("seng", tenKey = true))
        assertEquals("78", MigalaNineKey.digits("su"))
        assertEquals(MigalaNineKey.entries.map { it.spelling }, MigalaNineKey.tenEntries.map { it.spelling })
        assertTrue(DoublePinyinSchemes.isT9(MigalaNineKey.TEN_ID))
        assertNull(DoublePinyinSchemes.find(MigalaNineKey.TEN_ID))
        assertEquals(InputLayout.T9, InputProfiles.builtin(MigalaNineKey.TEN_ID).layout)
        val ten = NineKeyFuzzyReadings(null, emptySet(), migala = true, tenKey = true)
        assertTrue(ten.options("70").any { it.pinyin == "su" })
        assertFalse(ten.options("78").any { it.pinyin == "su" })
        assertTrue(ten.options("78").any { it.pinyin == "seng" })
        assertTrue(MigalaNineKey.finalHint('7', '0', tenKey = true).split(' ').contains("u"))
        assertTrue(MigalaNineKey.finalHint('7', '0', tenKey = false).isEmpty())
        val yaml = DoublePinyinScheme.FLYPY.migalaT9Schema(tenKey = true)
        assertTrue("schema_id: ${MigalaNineKey.TEN_ID}" in yaml)
        assertTrue("  migala_zero: true" in yaml)
        assertFalse("migala_zero" in DoublePinyinScheme.FLYPY.migalaT9Schema())
    }

    @Test fun spaceAndDedicatedZeroHaveSeparateProfilesButTheSameSpellingTable() {
        val space = DoublePinyinScheme.FLYPY.migalaT9Schema(spaceZero = true)
        val key = DoublePinyinScheme.FLYPY.migalaT9Schema(tenKey = true)
        assertTrue(MigalaNineKey.isMigala(MigalaNineKey.SPACE_ID))
        assertTrue(DoublePinyinSchemes.isT9(MigalaNineKey.SPACE_ID))
        assertEquals(InputLayout.T9, InputProfiles.builtin(MigalaNineKey.SPACE_ID).layout)
        assertEquals(space.lineSequence().filter { "derive/" in it }.toList(),
            key.lineSequence().filter { "derive/" in it }.toList())
        assertTrue("migala_zero: true" in space)
        assertTrue("schema_id: ${MigalaNineKey.SPACE_ID}" in space)
        assertFalse(MigalaNineKey.usesZero(MigalaNineKey.ID))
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
