package com.kingzcheung.xime.ui.render

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingzcheung.xime.data.RecentUsageStore
import com.kingzcheung.xime.settings.IncognitoState
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.keyboard.AppFonts
import com.kingzcheung.xime.ui.keyboard.SymbolKeyboardLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h800dp-xxhdpi")
class SymbolRecentFirstTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val context: Application get() = ApplicationProvider.getApplicationContext()
    private val generation = mutableStateOf(0)
    private val selections = mutableListOf<String>()

    @Before @After fun resetPreferences() {
        SettingsPreferences.getPrefsPublic(context).edit()
            .remove(SettingsPreferences.KEY_SYMBOL_RECENT_FIRST)
            .remove(SettingsPreferences.KEY_SYMBOL_RETURN_AFTER_PICK).commit()
        context.getSharedPreferences("recent_usage", Context.MODE_PRIVATE).edit().clear().commit()
        IncognitoState.manual = false
        IncognitoState.sensitiveEditor = false
        IncognitoState.clipboardSearch = false
    }

    private fun record(vararg symbols: String) {
        symbols.forEach { RecentUsageStore.record(context, RecentUsageStore.KEY_RECENT_SYMBOLS, it) }
    }

    private fun show() {
        AppFonts.initialize(rule.activity)
        rule.setContent {
            MaterialTheme {
                key(generation.value) {
                    SymbolKeyboardLayout(onSelect = { selections += it }, onSelectExact = { selections += it },
                        onBack = {}, onNumber = {}, backgroundColor = Color.White, textColor = Color.Black,
                        accentColor = Color.Blue, keyBgColor = Color.White, modifier = Modifier.size(420.dp, 260.dp))
                }
            }
        }
    }

    private fun recentKey(symbol: String) = rule.onNode(
        hasTestTag("symbol-key:$symbol") and hasAnyAncestor(hasTestTag("symbol-grid:recentSymbols")),
        useUnmergedTree = true)

    private fun categoryLeft(id: String) = rule.onNodeWithTag("symbol-category:$id", true)
        .fetchSemanticsNode().boundsInRoot.left

    @Test fun defaultKeepsCommonFirstEvenWhenHistoryExists() {
        record("←", "→")
        assertFalse(SettingsPreferences.isSymbolRecentFirstEnabled(context))
        show()
        rule.onNodeWithTag("symbol-category:common", true).assertIsSelected()
        assertTrue(categoryLeft("common") < categoryLeft("recentSymbols"))
    }

    @Test fun recentFirstKeepsPositionsUntilReopenedAndCanBeDisabled() {
        record("←", "→")
        SettingsPreferences.setSymbolRecentFirstEnabled(context, true)
        show()
        rule.onNodeWithTag("symbol-category:recentSymbols", true).assertIsSelected()
        assertTrue(categoryLeft("recentSymbols") < categoryLeft("common"))
        val before = recentKey("←").fetchSemanticsNode().boundsInRoot
        recentKey("←").performTouchInput { down(center); up() }
        assertEquals(before, recentKey("←").fetchSemanticsNode().boundsInRoot)
        rule.runOnIdle {
            assertEquals(listOf("←"), selections)
            assertEquals(listOf("←", "→"), RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_SYMBOLS))
            generation.value++
        }
        assertTrue(recentKey("←").fetchSemanticsNode().boundsInRoot.left <
            recentKey("→").fetchSemanticsNode().boundsInRoot.left)
        rule.runOnIdle {
            SettingsPreferences.setSymbolRecentFirstEnabled(context, false)
            generation.value++
        }
        rule.onNodeWithTag("symbol-category:common", true).assertIsSelected()
        assertTrue(categoryLeft("common") < categoryLeft("recentSymbols"))
    }

    @Test fun emptyHistoryOpensCommonWhileKeepingRecentTabFirst() {
        SettingsPreferences.setSymbolRecentFirstEnabled(context, true)
        show()
        rule.onNodeWithTag("symbol-category:common", true).assertIsSelected()
        assertTrue(categoryLeft("recentSymbols") < categoryLeft("common"))
    }

    @Test fun incognitoSelectionDoesNotChangeHistory() {
        record("←", "→")
        SettingsPreferences.setSymbolRecentFirstEnabled(context, true)
        IncognitoState.manual = true
        show()
        recentKey("←").performTouchInput { down(center); up() }
        rule.runOnIdle {
            assertEquals(listOf("←"), selections)
            assertEquals(listOf("→", "←"), RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_SYMBOLS))
        }
    }
}
