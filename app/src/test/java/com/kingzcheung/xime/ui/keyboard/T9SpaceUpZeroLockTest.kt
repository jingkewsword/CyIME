package com.kingzcheung.xime.ui.keyboard

import com.kingzcheung.xime.ui.settings.t9SpaceUpZeroSubtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class T9SpaceUpZeroLockTest {
    @Test fun zeroAndVoiceCancelCanBeEnabledInEitherOrder() {
        val voice = KeyboardInputPreferences().withSpaceHold(SpaceHoldAction.VOICE_TOGGLE)
        assertFalse(voice.voiceSwipeCancel)
        assertFalse(voice.t9SpaceSwipeUpZero)
        for (zero in listOf(false, true)) for (cancel in listOf(false, true)) {
            val prefs = voice.copy(t9SpaceSwipeUpZero = zero, voiceSwipeCancel = cancel)
            assertEquals(InputGestureLocks.of(voice), InputGestureLocks.of(prefs))
        }
    }

    @Test fun subtitleFollowsMergedZero() {
        assertTrue(t9SpaceUpZeroSubtitle(false).contains("→"))
        assertFalse(t9SpaceUpZeroSubtitle(true).contains("→"))
    }
}
