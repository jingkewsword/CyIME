package com.kingzcheung.xime.rime

import com.kingzcheung.xime.settings.InputProfiles
import com.kingzcheung.xime.settings.MigalaNineKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MigalaPreeditTest {
    private val schemas = listOf(MigalaNineKey.ID, MigalaNineKey.TEN_ID, MigalaNineKey.SPACE_ID)

    @Test fun everySyllableUsesItsOwnReadingAndNotAnArbitraryHomocode() {
        for (schema in schemas) {
            val map = if (MigalaNineKey.usesZero(schema)) MigalaNineKey.tenEntries else MigalaNineKey.entries
            for ((reading, digits, spelling) in map) {
                assertEquals(reading, migalaPreedit(schema, digits, digits, reading))
                assertEquals(reading, migalaPreedit(schema, spelling, spelling, reading))
                assertFalse(InputProfiles.describe(schema).hasExactT9Letters(spelling, reading))
            }
            assertTrue(InputProfiles.describe(schema).hasExactT9Letters("school", "sao huo ol"))
        }
    }

    @Test fun onlyDecodeMatchingKeysAndRespectExistingPreedit() {
        for (schema in schemas) {
            fun show(input: String, comment: String, preedit: String = input) =
                migalaPreedit(schema, input, preedit, comment)
            assertEquals("dong", show("31", "dong"))
            assertEquals("dou", show("31", "dou"))
            assertEquals("31", show("31", ""))
            assertEquals("31", show("31", "hao"))
            assertEquals("31", show("31", "~dong"))
            assertEquals("东 ou", show("3121", "ou", "东 ou"))
            assertEquals("dong ch", show("313", "dong chong"))
            assertEquals("dong 3", show("313", "dong"))
            assertEquals("dong'ou", t9MarkedPreedit("31'21", show("31'21", "dong ou"), intArrayOf(2), true))
            val zero = MigalaNineKey.usesZero(schema)
            assertEquals(if (zero) "su" else "70", show("70", "su"))
            assertEquals(if (zero) "78" else "su", show("78", "su"))
        }
    }
}
