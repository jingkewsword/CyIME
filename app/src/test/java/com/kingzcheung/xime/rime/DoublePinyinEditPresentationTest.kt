package com.kingzcheung.xime.rime

import com.kingzcheung.xime.settings.DoublePinyinScheme
import com.kingzcheung.xime.settings.MigalaNineKey
import org.junit.Assert.*
import org.junit.Test

class DoublePinyinEditPresentationTest {
    private val variants = listOf(MigalaNineKey.ID, MigalaNineKey.TEN_ID, MigalaNineKey.SPACE_ID)
    private val flypy = DoublePinyinScheme.FLYPY.id
    private fun shown(raw: String, reading: String, schema: String = flypy) =
        DoublePinyinEditPresentation.build(raw, reading, schema)
    private fun session(raw: String, reading: String, enabled: Boolean) =
        PinyinEditSession(1, flypy, raw, "", "", raw, raw.length, false,
            editReading = reading, showDecodedReading = enabled)

    @Test fun migalaUsesTheActualReadingAndKeepsUnknownKeys() {
        for (schema in variants) {
            assertEquals("dong", shown("31", "dong", schema).text)
            assertEquals("dou", shown("31", "dou", schema).text)
            assertEquals("31", shown("31", "hao", schema).text)
            assertEquals("31", shown("31", "~dong", schema).text)
            assertEquals("31", shown("31", "", schema).text)
            assertEquals("dong 3", shown("313", "dong 3", schema).text)
            assertEquals("dong ch", shown("313", "dong ch", schema).text)
        }
    }

    @Test fun migalaZeroAndOneRemainPhysicalKeysDuringDeletionAndReinsertion() {
        for (schema in variants) {
            val raw = if (MigalaNineKey.usesZero(schema)) "3150" else "3158"
            val view = shown(raw, "dong lu", schema)
            assertEquals("dong lu", view.text)
            assertEquals(2, view.rawOffset(4))
            assertEquals(2, view.rawOffset(5))
            assertEquals(4, view.displayOffset(2))
            assertEquals(6, view.displayOffset(3))
            val deleted = editT9Keys(raw, view.rawOffset(4), "delete", preservePhysicalKeys = true)
            val restored = editT9Keys(deleted.first, deleted.second, "1", preservePhysicalKeys = true)
            assertEquals(raw to 2, restored)
            assertEquals("dong lu", shown(restored.first, "dong lu", schema).text)
        }
    }

    @Test fun letterDoublePinyinRetainsFullReadingOnCaretMovesAndRealEdits() {
        val start = session("ulpb", "shuang pin", true)
        assertEquals("shuang pin", start.decodedPresentation()!!.text)
        val moved = start.copy(caret = 2)
        assertEquals("ulpb", moved.text)
        assertEquals("shuang pin", moved.decodedPresentation()!!.text)
        val afterDelete = moved.copy(text = "upb", caret = 1, editReading = "sh pin")
        assertEquals("sh pin", afterDelete.decodedPresentation()!!.text)
        assertEquals(1, afterDelete.decodedPresentation()!!.rawOffset(2))
        val reinserted = afterDelete.copy(text = "ulpb", caret = 2, editReading = "shuang pin")
        assertEquals("shuang pin", reinserted.decodedPresentation()!!.text)
        assertNull(start.copy(showDecodedReading = false).decodedPresentation())
        assertEquals("ulpb", start.copy(showDecodedReading = false).text)
    }

    @Test fun everyPhysicalCaretMapsThroughExpandedReading() {
        val view = shown("ulpb", "shuang pin")
        assertEquals(listOf(0, 2, 6, 8, 10), (0..4).map(view::displayOffset))
        for (raw in 0..4) assertEquals(raw, view.rawOffset(view.displayOffset(raw)))
        val offsets = (0..view.text.length).map(view::rawOffset)
        assertTrue(offsets.zipWithNext().all { (a, b) -> a <= b })
        assertEquals(1, view.rawOffset(3))
        assertEquals(2, view.rawOffset(5))
    }

    @Test fun manualSeparatorsAndProtectedPrefixKeepTheirOwnPositions() {
        val view = shown("ul'pb", "shuang pin")
        assertEquals("shuang'pin", view.text)
        assertEquals(2, view.rawOffset(6))
        assertEquals(3, view.rawOffset(7))
        val protected = PinyinEditSession(1, MigalaNineKey.SPACE_ID, "3150", "", "东", "3150", 2, true,
            editReading = "dong lu", showDecodedReading = true)
        assertEquals(5, protected.inlineOffset("东dong lu"))
        assertEquals(2, protected.editOffset("东dong lu", 5))
        assertNull(protected.editOffset("西dong lu", 5))
        assertEquals("东", protected.protectedText)
        assertEquals("3150", protected.expectedInput)
    }

    @Test fun exactMigalaReadingCodesAreNotRemappedAsPhoneLetters() {
        val raw = MigalaNineKey.byPinyin.getValue("dong").spelling + "50"
        assertEquals("dong lu", shown(raw, "dong lu", MigalaNineKey.SPACE_ID).text)
        assertEquals(raw + "1" to raw.length + 1,
            editT9Keys(raw, raw.length, "1", preservePhysicalKeys = true))
        assertEquals(raw.dropLast(1) to raw.length - 1,
            editT9Keys(raw, raw.length, "delete", preservePhysicalKeys = true))
    }

    @Test fun realMigalaEditsRestorePhysicalDigitsBeforeEditingLockedReading() {
        for (schema in variants) {
            val entries = if (MigalaNineKey.usesZero(schema)) MigalaNineKey.tenByPinyin else MigalaNineKey.byPinyin
            val locked = entries.getValue("dong").spelling
            val tail = entries.getValue("lu").digits
            val raw = "$locked'$tail"
            val physical = migalaPhysicalEditKeys(raw, schema)
            assertEquals("31'$tail", physical)
            assertEquals("31'$tail".dropLast(1) to physical.length - 1,
                editT9Keys(physical, physical.length, "delete", preservePhysicalKeys = true))
            assertEquals("3'$tail" to 1, editT9Keys(physical, 2, "delete", preservePhysicalKeys = true))
            assertEquals("31'5", migalaPhysicalEditKeys("$locked'5", schema))
            assertEquals(locked.take(1), migalaPhysicalEditKeys(locked.take(1), schema))
            assertEquals("31$tail", migalaPhysicalEditKeys(locked + tail, schema))
        }
    }

    @Test fun migalaCaretSnapsWithinEachManualSeparatorSegment() {
        val raw = "3150'3150"
        val view = shown(raw, "dong lu dong lu", MigalaNineKey.SPACE_ID)
        assertEquals("dong lu'dong lu", view.text)
        for (position in listOf(0, 2, 4, 5, 7, 9)) {
            assertEquals(position, snapT9DoublePinyinCaret(raw, view.rawOffset(view.displayOffset(position)),
                pairWithinSeparators = true))
        }
        assertEquals(4, snapT9DoublePinyinCaret("3'3150", 3, pairWithinSeparators = true))
        assertEquals(2, snapT9DoublePinyinCaret("3'3150", 3, -1, pairWithinSeparators = true))
    }

    @Test fun spaceZeroRecognizesAPendingFinalAfterALockedReadingCode() {
        val locked = MigalaNineKey.byPinyin.getValue("dong").spelling
        fun editing(raw: String, caret: Int = raw.length) = PinyinEditSession(
            1, MigalaNineKey.SPACE_ID, raw, "", "", raw, caret, true)
        assertTrue(PinyinEditBuffer.migalaSpaceIsFinalAtCaret(editing(locked + "5")))
        assertTrue(PinyinEditBuffer.migalaSpaceIsFinalAtCaret(editing(locked + "'5")))
        assertFalse(PinyinEditBuffer.migalaSpaceIsFinalAtCaret(editing(locked)))
        assertFalse(PinyinEditBuffer.migalaSpaceIsFinalAtCaret(editing(locked + "50")))
        assertFalse(PinyinEditBuffer.migalaSpaceIsFinalAtCaret(editing(locked + "5", locked.length)))
    }

    @Test fun everyMigalaSyllableValidatesAgainstItsVariantAndKeepsEndpoints() {
        for (schema in variants) {
            val entries = if (MigalaNineKey.usesZero(schema)) MigalaNineKey.tenEntries else MigalaNineKey.entries
            for (entry in entries) {
                for (raw in listOf(entry.digits, entry.spelling)) {
                    val view = shown(raw, entry.reading, schema)
                    assertEquals("$schema $raw", entry.reading, view.text)
                    assertEquals(0, view.rawOffset(0))
                    assertEquals(raw.length, view.rawOffset(view.text.length))
                    assertEquals(view.text.length, view.displayOffset(raw.length))
                }
            }
        }
    }

    @Test fun onlyVerifiedSyllablesExpandAndAutomaticSeparatorsAreDisplayOnly() {
        assertEquals("shuang pb", shown("ulpb", "shuang pb").text)
        assertEquals("ulpb", shown("ulpb", "ni hao").text)
        assertEquals("shuang'pin", DoublePinyinEditPresentation.build("ulpb", "shuang pin", flypy, '\'').text)
        assertEquals("a ni", shown("aani", "a ni").text)
        assertEquals(2, shown("aani", "a ni").rawOffset(1))
    }
}
