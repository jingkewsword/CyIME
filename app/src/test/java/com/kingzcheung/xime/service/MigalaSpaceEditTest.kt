package com.kingzcheung.xime.service

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import com.kingzcheung.xime.CoroutineTestRule
import com.kingzcheung.xime.rime.PinyinEditSession
import com.kingzcheung.xime.rime.RimeEngine
import com.kingzcheung.xime.rime.RimeProcessResult
import com.kingzcheung.xime.settings.MigalaNineKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, shadows = [MigalaSpaceEditTest.NoJni::class])
class MigalaSpaceEditTest {
    @org.robolectric.annotation.Implements(RimeEngine::class, isInAndroidSdk = false)
    class NoJni {
        companion object {
            @JvmStatic @org.robolectric.annotation.Implementation fun __staticInitializer__() = Unit
        }
    }

    @get:Rule val main = CoroutineTestRule()
    private val service = mock<XimeInputMethodService>()
    private val engine = mock<RimeEngine>()
    private val router = mock<ImeKeyRouter>()
    private val editor = ImePreeditEditor(service)
    private val commands = ArrayDeque<suspend () -> Unit>()
    private val replies = mutableListOf<String?>()
    private val confirmed = mutableListOf<String>()
    private var raw = "315"
    private lateinit var owner: PinyinEditSession

    @Before fun setup() = runBlocking {
        val schema = MigalaNineKey.SPACE_ID
        val ui = mutableStateOf(InputUIState(currentSchemaId = schema, inputSessionId = 1))
        whenever(service.uiState).thenReturn(ui)
        whenever(service.rimeEngine).thenReturn(engine)
        whenever(service.keyRouter).thenReturn(router)
        val controller = mock<ImeSessionController>()
        whenever(service.sessionController).thenReturn(controller)
        whenever(service.t9PartialSegments).thenReturn(mutableListOf())
        whenever(engine.readPinyinEditSnapshot()).thenAnswer { arrayOf(raw, raw.length.toString(), "0", "", "") }
        whenever(engine.readQueuedInput()).thenAnswer { raw }
        whenever(engine.t9GetRemainingDigits()).thenAnswer { raw }
        whenever(engine.applyT9PinyinEdit(any(), any(), anyOrNull(), anyOrNull(), any())).thenAnswer {
            assertEquals(raw, it.getArgument<String>(0))
            raw = it.getArgument(1)
            true
        }
        whenever(engine.placeT9CodeCaret(any(), anyOrNull(), anyOrNull(), any())).thenReturn(true)
        whenever(engine.editPinyinAndReadState(any())).thenAnswer {
            check(it.getArgument<() -> Boolean>(0).invoke())
            RimeProcessResult(true, "", raw, "", emptyArray(), false, false, false)
        }
        val scope = this
        doAnswer {
            val job = it.getArgument<suspend CoroutineScope.() -> Unit>(1)
            commands.add { job(scope) }
        }.whenever(router).postRimeJob(any(), any())
        doAnswer {
            val consume = it.getArgument<suspend () -> Boolean>(7)
            commands.add { if (!consume()) confirmed.add(raw) }
        }.whenever(router).handleKeyPress(eq("space"), eq(false), any(), anyOrNull(), anyOrNull(), any(), anyOrNull(), any())
        editor.open { owner = checkNotNull(it) }
        commands.removeFirst().invoke()
    }

    private fun press(key: String) = editor.edit(owner, key, null, null) { replies.add(it?.text) }

    @Test fun doubleTapBeforeFirstReplyInsertsOneZeroThenConfirms() = runBlocking {
        press("migala_space")
        press("migala_space")
        assertTrue(replies.isEmpty())
        while (commands.isNotEmpty()) commands.removeFirst().invoke()
        assertEquals(listOf("3150", null), replies)
        assertEquals(listOf("3150"), confirmed)
    }

    @Test fun queuedCaretMoveChangesTapToConfirmation() = runBlocking {
        press("preedit_cursor:start")
        press("migala_space")
        while (commands.isNotEmpty()) commands.removeFirst().invoke()
        assertEquals(listOf("315", null), replies)
        assertEquals(listOf("315"), confirmed)
    }
}
