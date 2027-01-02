package com.kingzcheung.xime.ui.render

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingzcheung.xime.rime.RimeCandidate
import com.kingzcheung.xime.rime.T9InputController
import com.kingzcheung.xime.service.CandidateState
import com.kingzcheung.xime.settings.KeysConfigHelper
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.keyboard.AppFonts
import com.kingzcheung.xime.ui.keyboard.KeyboardCallbacks
import com.kingzcheung.xime.ui.keyboard.KeyboardView
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import com.kingzcheung.xime.viewmodel.KeyboardUiState
import com.kingzcheung.xime.viewmodel.KeyboardViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w600dp-h850dp-hdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MergedAssociationRenderTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val words = listOf("世界", "朋友", "大家", "生活", "未来", "明天", "今天", "你好")

    @Before fun setUp() {
        AppFonts.initialize(app)
        KeysConfigHelper.loadConfig(app)
        KeyboardThemes.initFromConfig(app)
    }

    @After fun reset() {
        SettingsPreferences.getPrefsPublic(app).edit()
            .remove(SettingsPreferences.KEY_MERGE_EXPANDED_CANDIDATE_BAR).commit()
    }

    @Test fun mergedAssociationsStartAtFirstItemAfterCompositionAndReopening() {
        SettingsPreferences.setMergeExpandedCandidateBar(app, true)
        val model = spy(KeyboardViewModel(app))
        val snapshot = mutableStateOf(CandidateState(
            candidates = listOf("你好", "拟好"), inputText = "nihao", isComposing = true,
            expandedCandidates = listOf(RimeCandidate("你好", ""), RimeCandidate("拟好", "")),
            expandedCandidatesLoaded = true,
        ))
        var selected = -1
        val callbacks = KeyboardCallbacks(onKeyPress = { _, _ -> }, onCandidateSelect = {},
            onAssociationSelect = { selected = it })
        doReturn(mock<T9InputController>()).whenever(model).bindT9Controller(callbacks)
        rule.setContent {
            KeyboardView(model, KeyboardUiState(currentSchemaId = "rime_ice"), callbacks,
                modifier = Modifier.size(400.dp, 284.dp), candidateState = snapshot, inputSessionManagedByHost = true)
        }
        val arrow = rule.onNodeWithTag("candidate-expansion")
        arrow.performClick()
        rule.onNodeWithTag("expanded-candidate:0", true).assertIsDisplayed()
        rule.runOnIdle {
            // 联想先到时，旧组字列表的清理可能尚未反映到界面。
            snapshot.value = snapshot.value.copy(candidates = emptyList(), inputText = "", isComposing = false,
                associationCandidates = words, engineRevision = 1)
        }
        fun firstInPanel() = rule.onNode(
            hasText(words.first()) and hasAnyAncestor(hasTestTag("expanded-candidates")), useUnmergedTree = true)
        firstInPanel().assertIsDisplayed()
        rule.onAllNodesWithText(words.first(), useUnmergedTree = true).assertCountEquals(1)
        rule.onNodeWithTag("expanded-candidate:0", true).assertDoesNotExist()
        arrow.performClick()
        firstInPanel().assertDoesNotExist()
        rule.onNodeWithText(words.first(), useUnmergedTree = true).assertIsDisplayed()
        arrow.performClick()
        firstInPanel().assertIsDisplayed().performClick()
        rule.runOnIdle {
            assertEquals(0, selected)
            assertEquals(false, model.candidatePageExpanded.value)
        }
    }

    @Test fun disabledMergeKeepsTheFirstAssociationInTheTopBar() {
        SettingsPreferences.setMergeExpandedCandidateBar(app, false)
        val model = spy(KeyboardViewModel(app))
        val snapshot = mutableStateOf(CandidateState(associationCandidates = words))
        var selected = -1
        val callbacks = KeyboardCallbacks(onKeyPress = { _, _ -> }, onCandidateSelect = {},
            onAssociationSelect = { selected = it })
        doReturn(mock<T9InputController>()).whenever(model).bindT9Controller(callbacks)
        rule.setContent {
            KeyboardView(model, KeyboardUiState(currentSchemaId = "rime_ice"), callbacks,
                modifier = Modifier.size(400.dp, 284.dp), candidateState = snapshot, inputSessionManagedByHost = true)
        }
        rule.onNodeWithTag("candidate-expansion").performClick()
        rule.onNode(hasText(words.first()) and hasAnyAncestor(hasTestTag("expanded-candidates")),
            useUnmergedTree = true).assertDoesNotExist()
        rule.onAllNodesWithText(words.first(), useUnmergedTree = true).assertCountEquals(1)
        rule.onNodeWithText(words.first(), useUnmergedTree = true).assertIsDisplayed().performClick()
        rule.runOnIdle { assertEquals(0, selected) }
    }
}
