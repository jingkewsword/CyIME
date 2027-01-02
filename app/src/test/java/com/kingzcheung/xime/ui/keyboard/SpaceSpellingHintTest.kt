package com.kingzcheung.xime.ui.keyboard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class SpaceSpellingHintTest {
    @get:Rule val rule = createComposeRule()

    @Test fun spellingHintDoesNotFlashAndKeepsItsOwnVisibility() {
        SpaceLanguageFlash.resetForTest()
        var schema by mutableStateOf("米旮旯三")
        var hint by mutableStateOf<String?>("u ü ei")
        var settings by mutableStateOf(KeyboardInputPreferences(doublePinyinKeyHints = true))
        var corner by mutableStateOf<String?>(null)
        try {
            rule.setContent {
                CompositionLocalProvider(LocalKeyboardInputPreferences provides settings,
                    LocalKeyboardInputActions provides KeyboardInputActions()) {
                    Box(Modifier.size(240.dp, 64.dp)) {
                        SpaceKeyButton(onClick = {}, backgroundColor = Color.White, textColor = Color.Black,
                            schemaName = schema, zeroSpellingHint = hint, cornerLabel = corner)
                    }
                }
            }
            val spelling = rule.onNodeWithTag("space-zero-spelling-hint", useUnmergedTree = true)
            spelling.assertTextEquals("0 · u ü ei")
            rule.runOnIdle { hint = "u" }
            spelling.assertTextEquals("0 · u")
            rule.runOnIdle { assertNull(SpaceLanguageFlash.current); corner = "0" }
            spelling.assertTextEquals("u")
            rule.onNodeWithTag("space-corner-label", useUnmergedTree = true).assertTextEquals("0")

            rule.runOnIdle { settings = settings.copy(spaceNameFade = false) }
            spelling.assertTextEquals("u")
            rule.runOnIdle { settings = settings.copy(doublePinyinKeyHints = false) }
            spelling.assertDoesNotExist()
            rule.runOnIdle {
                assertNull(SpaceLanguageFlash.current)
                schema = "中文26键"
                hint = null
            }
            rule.waitForIdle()
            rule.runOnIdle { assertEquals("中文26键", SpaceLanguageFlash.current?.name) }
        } finally {
            SpaceLanguageFlash.resetForTest()
        }
    }
}
