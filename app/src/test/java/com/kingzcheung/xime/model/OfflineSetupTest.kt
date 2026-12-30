package com.kingzcheung.xime.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingzcheung.xime.settings.CandidateCommentMode
import com.kingzcheung.xime.settings.InputLayout
import com.kingzcheung.xime.settings.MigalaNineKey
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.keyboard.CursorChoices
import com.kingzcheung.xime.ui.keyboard.KeyboardInputPreferences
import com.kingzcheung.xime.ui.keyboard.SpaceHoldAction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class OfflineSetupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun keepCurrentDoesNotWritePreferences() = runBlocking {
        val prefs = SettingsPreferences.getPrefsPublic(context)
        prefs.edit().putString("existing_user_setting", "keep").commit()
        val before = prefs.all.toMap()
        OfflineSetup.apply(context, OfflineSetupChoices())
        assertEquals(before, prefs.all)
    }

    @Test fun voiceChoiceUsesExistingLocalSettings() = runBlocking {
        SettingsPreferences.setSttEnabled(context, false)
        SettingsPreferences.setSttOnlineCorrection(context, true)
        OfflineSetup.apply(context, OfflineSetupChoices(speech = true))
        assertTrue(SettingsPreferences.isSttEnabled(context))
        assertTrue(SettingsPreferences.isSttUseLocal(context))
        assertFalse(SettingsPreferences.isSttOnlineCorrection(context))
    }

    @Test fun directionOnlyPreservesOtherKeyboardPreferences() = runBlocking {
        val before = KeyboardInputPreferences.read(context)
        OfflineSetup.apply(context, OfflineSetupChoices(sameDirection = !before.reverseSymbolSwipe))
        assertEquals(before.copy(reverseSymbolSwipe = !before.reverseSymbolSwipe), KeyboardInputPreferences.read(context))
    }

    @Test fun holdVoiceUsesSharedGestureConflictRules() = runBlocking {
        val before = KeyboardInputPreferences.read(context)
        val expected = CursorChoices.withSpaceHold(before, SpaceHoldAction.VOICE_TOGGLE)
        OfflineSetup.apply(context, OfflineSetupChoices(holdVoice = true))
        assertEquals(expected, KeyboardInputPreferences.read(context))
    }

    @Test fun frequentChoicesUseExistingPreferencesWithoutChangingOtherGestures() = runBlocking {
        val before = KeyboardInputPreferences.read(context)
        val commentContent = SettingsPreferences.candidateCommentContent(context)
        OfflineSetup.apply(context, OfflineSetupChoices(spaceSwipeZero = true, voiceSwipeCancel = true,
            candidateComments = CandidateCommentMode.HIDE, symbolRecentFirst = true,
            mergeExpandedCandidates = true, symbolReturnAfterPick = true))
        assertEquals(before.copy(t9SpaceSwipeUpZero = true, voiceSwipeCancel = true), KeyboardInputPreferences.read(context))
        assertEquals(CandidateCommentMode.HIDE, SettingsPreferences.candidateCommentMode(context))
        assertEquals(commentContent, SettingsPreferences.candidateCommentContent(context))
        assertTrue(SettingsPreferences.isSymbolRecentFirstEnabled(context))
        assertTrue(SettingsPreferences.mergeExpandedCandidateBar(context))
        assertTrue(SettingsPreferences.isSymbolReturnAfterPickEnabled(context))

        OfflineSetup.apply(context, OfflineSetupChoices(spaceSwipeZero = false,
            candidateComments = CandidateCommentMode.AUTO, symbolRecentFirst = false, holdVoice = true,
            mergeExpandedCandidates = false, symbolReturnAfterPick = false))
        assertEquals(CursorChoices.withSpaceHold(before.copy(t9SpaceSwipeUpZero = false, voiceSwipeCancel = true), SpaceHoldAction.VOICE_TOGGLE),
            KeyboardInputPreferences.read(context))
        assertEquals(CandidateCommentMode.AUTO, SettingsPreferences.candidateCommentMode(context))
        assertFalse(SettingsPreferences.isSymbolRecentFirstEnabled(context))
        assertFalse(SettingsPreferences.mergeExpandedCandidateBar(context))
        assertFalse(SettingsPreferences.isSymbolReturnAfterPickEnabled(context))
        OfflineSetup.apply(context, OfflineSetupChoices(voiceSwipeCancel = false))
        assertEquals(CursorChoices.withSpaceHold(before.copy(t9SpaceSwipeUpZero = false, voiceSwipeCancel = false), SpaceHoldAction.VOICE_TOGGLE),
            KeyboardInputPreferences.read(context))
    }

    @Test fun migalaVariantsRemainDistinctSchemesOnNineKeyLayout() {
        val choices = OfflineSetup.schemes.filter { MigalaNineKey.isMigala(it.id) }
        assertEquals(setOf(MigalaNineKey.ID, MigalaNineKey.SPACE_ID, MigalaNineKey.TEN_ID), choices.map { it.id }.toSet())
        assertTrue(choices.all { it.layout == InputLayout.T9.id })
        assertEquals(OfflineSetup.schemes.size, OfflineSetup.schemes.map { it.id }.toSet().size)
    }
    @Test fun naturalCodePairRequiresExplicitBindingOfMigala() {
        for (id in listOf(MigalaNineKey.ID, MigalaNineKey.SPACE_ID, MigalaNineKey.TEN_ID)) {
            assertTrue(OfflineSetupChoices(schema = id, bindLayout = true, bindNaturalCode = true).pairNaturalCode)
            assertFalse(OfflineSetupChoices(schema = id, bindLayout = true).pairNaturalCode)
            assertFalse(OfflineSetupChoices(schema = id, bindNaturalCode = true).pairNaturalCode)
        }
        assertFalse(OfflineSetupChoices(schema = "t9_pinyin", bindLayout = true, bindNaturalCode = true).pairNaturalCode)
        assertFalse(OfflineSetupChoices(bindLayout = true, bindNaturalCode = true).pairNaturalCode)
    }
}
