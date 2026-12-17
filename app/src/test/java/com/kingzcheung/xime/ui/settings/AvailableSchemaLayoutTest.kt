package com.kingzcheung.xime.ui.settings

import com.kingzcheung.xime.settings.MigalaNineKey
import com.kingzcheung.xime.settings.SchemaMeta
import org.junit.Assert.assertEquals
import org.junit.Test

class AvailableSchemaLayoutTest {
    private val migala10 = MigalaNineKey.TEN_ID
    private val ids = listOf("t9_pinyin", "pinyin_14jian", "double_pinyin_flypy", migala10, MigalaNineKey.ID)

    private fun result(layout: AvailableSchemaLayout, enabled: Set<String> = emptySet()) =
        availableSchemas(ids.map { SchemaMeta(it, it) }, enabled, layout) { 0 }.map { it.schemaId }

    @Test fun groupsByActualLayoutAndKeepsUnrelatedLayoutsDiscoverable() {
        assertEquals(listOf(MigalaNineKey.ID, migala10, "t9_pinyin"), result(AvailableSchemaLayout.KEYPAD))
        assertEquals(listOf("double_pinyin_flypy"), result(AvailableSchemaLayout.QWERTY))
        assertEquals(listOf("pinyin_14jian"), result(AvailableSchemaLayout.OTHER))
    }

    @Test fun prioritizesBothMigalaSchemesExceptWhenAlreadyEnabled() {
        assertEquals(listOf(MigalaNineKey.ID, migala10), result(AvailableSchemaLayout.ALL).take(2))
        assertEquals(listOf(migala10, "t9_pinyin"), result(AvailableSchemaLayout.KEYPAD, setOf(MigalaNineKey.ID)))
    }
}
