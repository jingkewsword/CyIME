package com.kingzcheung.xime.service

import android.view.inputmethod.InputConnection

/** Absolute UTF-16 insertion point. Matching letters alone cannot identify a word in the document. */
internal class EnglishEditorPosition private constructor(
    val id: Long, private val session: Long, private val connection: InputConnection, val end: Int?,
) {
    fun owns(editor: Long, ic: InputConnection?) = session == editor && connection === ic

    /** A real move may land on an older outstanding commit. Drop that history before
     * EditorTextMemory processes the new selection as the start of the next word. */
    fun forgetCaretHistory() {
        (connection as? TrackedInputConnection)?.memory?.edited()
    }

    fun atCaret(ic: InputConnection?): Boolean =
        ic === connection && end != null && SelectedEnglishCompletion.caret(ic) == end

    companion object {
        fun afterWrite(id: Long, session: Long, ic: InputConnection, previous: EnglishEditorPosition?, delta: Int?): EnglishEditorPosition {
            // A delayed selection can invalidate the editor's cache. Continue from our last
            // accepted letter in that case, without doing a synchronous read for each key.
            val continued = if (delta != null && previous != null && previous.owns(session, ic))
                previous.end?.plus(delta) else null
            val end = continued ?: (ic as? TrackedInputConnection)?.memory?.expectedCaret()
                ?: SelectedEnglishCompletion.caret(ic)
            return EnglishEditorPosition(id, session, ic, end)
        }
    }
}