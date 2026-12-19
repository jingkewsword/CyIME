package com.kingzcheung.xime.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LayoutSchemeBindingsTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val zh = InputLanguage.CHINESE
    private val t9 = InputLayout.T9.id
    private val qwerty = InputLayout.QWERTY.id
    private val ziranma = DoublePinyinScheme.ZIRANMA_ID
    private val ziranmaT9 = DoublePinyinScheme.t9Id(ziranma)
    private val migala = MigalaNineKey.ID
    private val entries = listOf(ziranma, ziranmaT9, migala).map { SchemaInfo(it, it, "", "", "") }
    private val switchable = entries.map { it.schemaId }.toSet()

    @Test fun mayPreferMigalaEvenWhenZiranmaHasItsOwnNineKeyVariant() {
        assertEquals(ziranmaT9, InputProfileSelection.switchLayout(entries, entries.first(), t9)?.entry?.schemaId)
        assertEquals(migala, LayoutSchemeBindings.eligible(entries, switchable, zh, t9, migala)?.schemaId)
        assertNull(LayoutSchemeBindings.eligible(entries, switchable - migala, zh, t9, migala))
        assertNull(LayoutSchemeBindings.eligible(entries.filter { it.schemaId != migala }, switchable, zh, t9, migala))
        assertNull(LayoutSchemeBindings.eligible(entries, switchable, zh, qwerty, migala))
        assertNull(LayoutSchemeBindings.eligible(entries, switchable, InputLanguage.ENGLISH, t9, migala))
    }

    @Test fun rebindAndUnbindOnlyChangeTheSpecifiedLanguageAndLayout() {
        val prefs = SettingsPreferences.getPrefsPublic(context)
        assertNull(LayoutSchemeBindings.saved(prefs, zh, t9))
        LayoutSchemeBindings.save(context, zh, t9, migala)
        LayoutSchemeBindings.save(context, zh, qwerty, ziranma)
        assertEquals(migala, LayoutSchemeBindings.saved(prefs, zh, t9))
        assertNull(LayoutSchemeBindings.saved(prefs, InputLanguage.ENGLISH, t9))
        LayoutSchemeBindings.save(context, zh, t9, ziranmaT9)
        assertEquals(ziranmaT9, LayoutSchemeBindings.saved(prefs, zh, t9))
        LayoutSchemeBindings.save(context, zh, t9, null)
        assertNull(LayoutSchemeBindings.saved(prefs, zh, t9))
        assertEquals(ziranma, LayoutSchemeBindings.saved(prefs, zh, qwerty))
    }
}
