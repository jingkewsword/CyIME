package com.kingzcheung.xime.service

import android.app.Application
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.runtime.mutableStateOf
import androidx.test.core.app.ApplicationProvider
import com.kingzcheung.xime.CoroutineTestRule
import com.kingzcheung.xime.rime.InputCommandQueue
import kotlinx.coroutines.*
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class EnglishEditorPositionTest {
    @get:Rule val main = CoroutineTestRule()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val editor = EditText(app)
    private val host = TrackedInputConnection(editor.onCreateInputConnection(EditorInfo())!!)
    private val service = mock<XimeInputMethodService>()
    private val prediction = mock<PredictionManager>()
    private val ui = mutableStateOf(InputUIState(isAsciiMode = true, inputSessionId = 1))
    private val state = mutableStateOf(CandidateState())
    private val router = ImeKeyRouter(service)
    private val dispatcher = StandardTestDispatcher()
    private val scope = CoroutineScope(dispatcher)
    private val queue = InputCommandQueue(scope, dispatcher)
    private val ready = InputReadiness().apply { completeStartup() }

    @Before fun setup() {
        whenever(service.currentInputConnection).thenReturn(host)
        whenever(service.uiState).thenReturn(ui)
        whenever(service.candidateState).thenReturn(state)
        whenever(service.keyRouter).thenReturn(router)
        whenever(service.serviceScope).thenReturn(scope)
        whenever(service.inputReadiness).thenReturn(ready)
        whenever(service.inputCommands).thenReturn(queue)
        whenever(service.editorInputPolicy).thenReturn(EditorSessionInputPolicy())
        whenever(service.predictionManager).thenReturn(prediction)
        whenever(service.applicationContext).thenReturn(app)
        whenever(service.isDeviceProtectedStorage).thenReturn(true)
        whenever(service.getSharedPreferences(any(), any())).thenAnswer { app.getSharedPreferences(it.getArgument(0), it.getArgument(1)) }
        editor.setText("hel / ")
        editor.setSelection(6)
        host.memory.started(6, 6, true)
    }

    @After fun finish() {
        queue.close()
        scope.cancel()
    }

    private fun type(word: String) {
        for (c in word) {
            val previous = state.value
            val next = commitEnglishLetter(previous, c.toString(), false, { true }) { host.commitText(it, 1) }!!
            state.value = router.trackEnglishInput(next, if (previous.pendingEnglishText.isEmpty()) null else 1)
        }
    }

    private fun selection(start: Int, end: Int = start) {
        editor.setSelection(start, end)
        if (!router.onEnglishSelection(start, end)) host.memory.selectionReported(start, end, -1, -1)
    }

    @Test fun pendingLookupAndOriginalDisappearEvenWithNoSuggestions() {
        type("hel")
        state.value = state.value.copy(englishFirstCompletionPending = true)
        runBlocking {
            whenever(prediction.getDirectWordSuggestions(any(), any(), any(), anyOrNull())).thenReturn(listOf("hello"))
        }
        router.requestEnglishCompletions(state.value)
        selection(3)
        assertEquals("", state.value.pendingEnglishText)
        assertFalse(state.value.englishFirstCompletionPending)
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(state.value.associationCandidates.isEmpty())
        assertEquals("hel / hel", editor.text.toString())
        type("x")
        assertEquals("helx / hel", editor.text.toString())
        assertEquals("x", state.value.pendingEnglishText)
    }

    @Test fun oldTapBeforeSelectionCallbackCannotCompleteOrCorrectAnotherOccurrence() {
        type("hel")
        state.value = state.value.copy(associationCandidates = listOf("hello"))
        editor.setSelection(3)
        assertFalse(router.selectAssociation(1))
        assertFalse(host.commitEnglishCompletion("hel", "hello", 9))
        assertFalse(host.commitEnglishCompletion("hel", "Help", 9))
        assertEquals("hel / hel", editor.text.toString())
        assertTrue(state.value.associationCandidates.isEmpty())
    }

    @Test fun normalAndLateAcknowledgementsKeepTheWordButASelectionDoesNot() {
        type("h")
        selection(7)
        type("el")
        assertTrue(router.onEnglishSelection(8, 8))
        assertFalse(router.onEnglishSelection(9, 9))
        assertEquals("hel", state.value.pendingEnglishText)
        selection(6, 9)
        assertEquals("", state.value.pendingEnglishText)
        assertEquals("hel / hel", editor.text.toString())
    }

    @Test fun movingBackToAnUnacknowledgedLetterResetsTheEditorCacheToo() {
        type("hel")
        state.value = state.value.copy(associationCandidates = listOf("hello"))
        selection(7) // The real caret moved to the h; this is also an outstanding commit acknowledgement.
        assertEquals("", state.value.pendingEnglishText)
        assertTrue(state.value.associationCandidates.isEmpty())
        type("x")
        assertEquals("hel / hxel", editor.text.toString())
        assertFalse(router.onEnglishSelection(8, 8))
        assertEquals("x", state.value.pendingEnglishText)
    }

    @Test fun oldLookupCannotReviveWhenTheSamePrefixIsRetyped() {
        type("hel")
        val old = state.value
        runBlocking {
            whenever(prediction.getDirectWordSuggestions(any(), any(), any(), anyOrNull())).thenReturn(listOf("hello"))
        }
        router.requestEnglishCompletions(old)
        selection(0)
        type("hel")
        dispatcher.scheduler.advanceUntilIdle()
        assertNotEquals(old.englishInputId, state.value.englishInputId)
        assertTrue(state.value.associationCandidates.isEmpty())
        router.requestEnglishCompletions(state.value)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("hello"), state.value.associationCandidates)
    }

    @Test fun gestureAndHardwareBoundaryKeepThePrefixButMovingWithoutACallbackEndsIt() {
        val controller = ImeSchemaController(service)
        type("hel")
        controller.moveEditorCursor(1)
        dispatcher.scheduler.advanceUntilIdle()
        controller.moveHardwareCursor(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals("hel", state.value.pendingEnglishText)
        controller.moveEditorCursor(-1)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(8, editor.selectionStart)
        assertEquals("", state.value.pendingEnglishText)
        type("x")
        controller.moveHardwareCursor(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(8, editor.selectionStart)
        assertEquals("", state.value.pendingEnglishText)
    }

    @Test fun nextWordsBelongOnlyToTheOriginalSpace() {
        editor.setText("thank / thank ")
        editor.setSelection(14)
        host.memory.started(14, 14, true)
        fun lookup(move: Boolean) {
            val job = Job()
            whenever(service.serviceScope).thenReturn(CoroutineScope(job + dispatcher))
            router.requestEnglishNextWords("thank")
            if (move) selection(6)
            runBlocking {
                withTimeout(15000) {
                    while (job.children.any()) {
                        dispatcher.scheduler.runCurrent()
                        delay(5)
                    }
                }
            }
            job.cancel()
        }
        lookup(move = true)
        assertTrue(state.value.associationCandidates.isEmpty())
        lookup(move = false)
        assertEquals("you", state.value.associationCandidates.first())
        selection(14)
        assertTrue(state.value.associationCandidates.isEmpty())
    }

    @Test fun anotherIdenticalSpaceIsNeverConsumedOrDeleted() {
        for (key in listOf("space", ".")) {
            editor.setText("thank / thank ")
            editor.setSelection(14)
            host.memory.started(14, 14, true)
            router.armEnglishSpace("thank")
            assertTrue(router.englishAutoSpace.isArmed)
            editor.setSelection(6)
            runBlocking(router.captureInputContext()) { assertFalse(router.consumeEnglishAutoSpace(key)) }
            assertEquals("thank / thank ", editor.text.toString())
        }
    }

    @Test fun selectionWhileRimeComposesKeepsThePreedit() {
        type("hel")
        val composition = CandidateState(isComposing = true, inputText = "hel", candidates = listOf("hello"))
        ui.value = InputUIState(currentSchemaId = com.kingzcheung.xime.settings.InputModes.ENGLISH_WORDS)
        state.value = composition
        selection(8)
        assertEquals(composition, state.value)
    }

    @Test fun editorOrSessionChangeRejectsEvenAnIdenticalCaret() {
        type("hel")
        val pos = EnglishEditorPosition.afterWrite(1, 1, host, null, null)
        assertFalse(pos.owns(1, TrackedInputConnection(host.base)))
        assertFalse(pos.owns(2, host))
        ui.value = ui.value.copy(inputSessionId = 2)
        router.onEnglishSelection(9, 9)
        assertEquals("", state.value.pendingEnglishText)
    }
}
