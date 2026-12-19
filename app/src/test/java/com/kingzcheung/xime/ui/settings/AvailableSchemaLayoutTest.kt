package com.kingzcheung.xime.ui.settings

import com.kingzcheung.xime.settings.InputLayout
import com.kingzcheung.xime.settings.LayoutKind
import com.kingzcheung.xime.settings.MigalaNineKey
import com.kingzcheung.xime.settings.SchemaMeta
import org.junit.Assert.assertEquals
import org.junit.Test

class AvailableSchemaLayoutTest {
    private val migala10 = MigalaNineKey.TEN_ID
    private val spaceZero = MigalaNineKey.SPACE_ID
    private val ids = listOf("t9_pinyin", "pinyin_14jian", "double_pinyin_flypy_14jian", "double_pinyin_flypy",
        "pinyin_17jian", "pinyin_18jian", migala10, MigalaNineKey.ID, spaceZero)

    private fun result(layout: AvailableSchemaLayout, enabled: Set<String> = emptySet()) =
        availableSchemas(ids.map { SchemaMeta(it, it) }, enabled, layout) { 0 }.map { it.schemaId }

    @Test fun groupsByActualLayoutAndKeepsUnrelatedLayoutsDiscoverable() {
        assertEquals(listOf(MigalaNineKey.ID, spaceZero, migala10, "t9_pinyin"), result(AvailableSchemaLayout.KEYPAD))
        assertEquals(listOf("double_pinyin_flypy"), result(AvailableSchemaLayout.QWERTY))
        assertEquals(setOf("pinyin_14jian", "double_pinyin_flypy_14jian"), result(AvailableSchemaLayout.FOURTEEN).toSet())
        assertEquals(setOf("pinyin_17jian", "pinyin_18jian"), result(AvailableSchemaLayout.OTHER).toSet())
        val custom = InputLayout("custom_14", "自定义 14 键", LayoutKind.MERGED)
        assertEquals(false, AvailableSchemaLayout.FOURTEEN.matches(custom))
        assertEquals(true, AvailableSchemaLayout.OTHER.matches(custom))
    }

    @Test fun prioritizesMigalaSchemesExceptWhenAlreadyEnabled() {
        assertEquals(listOf(MigalaNineKey.ID, spaceZero, migala10), result(AvailableSchemaLayout.ALL).take(3))
        assertEquals(listOf(migala10, "t9_pinyin"), result(AvailableSchemaLayout.KEYPAD, setOf(MigalaNineKey.ID, spaceZero)))
    }
}
