package com.kingzcheung.xime.clipboard

import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ClipboardExportRangeTest {
    private fun day(date: String, zone: String) = LocalDate.parse(date).let {
        ClipboardExportRange.fromLocalMinutes(it.atStartOfDay(), it.atTime(23, 59), ZoneId.of(zone))
    }

    @Test fun localDayIncludesBothEdgesAndExcludesNextMidnight() {
        val range = day("2026-12-30", "Asia/Singapore")
        assertEquals(Instant.parse("2026-12-29T16:00:00Z").toEpochMilli(), range.startInclusive)
        assertEquals(Instant.parse("2026-12-30T16:00:00Z").toEpochMilli(), range.endExclusive)
        assertFalse(range.startInclusive - 1 in range)
        assertTrue(range.startInclusive in range)
        assertTrue(range.endExclusive - 1 in range)
        assertFalse(range.endExclusive in range)
    }

    @Test fun sameMinuteIncludesAllItsSeconds() {
        val date = LocalDate.parse("2026-12-30").atTime(10, 25)
        val range = ClipboardExportRange.fromLocalMinutes(date, date, ZoneId.of("Asia/Singapore"))
        assertEquals(60_000L, range.endExclusive - range.startInclusive)
    }

    @Test fun daylightSavingDaysFollowCalendarNotFixed24Hours() {
        val spring = day("2026-03-08", "America/New_York")
        val autumn = day("2026-11-01", "America/New_York")
        assertEquals(Duration.ofHours(23).toMillis(), spring.endExclusive - spring.startInclusive)
        assertEquals(Duration.ofHours(25).toMillis(), autumn.endExclusive - autumn.startInclusive)
    }

    @Test fun reversedSelectionIsRejected() {
        val date = LocalDate.parse("2026-12-30")
        val error = assertThrows(IllegalArgumentException::class.java) {
            ClipboardExportRange.fromLocalMinutes(date.atTime(12, 1), date.atTime(12, 0), ZoneId.of("Asia/Singapore"))
        }
        assertEquals("开始时间不能晚于结束时间", error.message)
    }
}
