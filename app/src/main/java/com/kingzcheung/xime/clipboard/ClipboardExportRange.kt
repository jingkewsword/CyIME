package com.kingzcheung.xime.clipboard

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Local calendar selection, including the entire selected end minute. */
internal data class ClipboardExportRange(val startInclusive: Long, val endExclusive: Long) {
    init { require(startInclusive < endExclusive) { "开始时间不能晚于结束时间" } }

    operator fun contains(timestamp: Long): Boolean = timestamp >= startInclusive && timestamp < endExclusive

    companion object {
        fun fromLocalMinutes(start: LocalDateTime, end: LocalDateTime, zone: ZoneId): ClipboardExportRange {
            val first = start.truncatedTo(ChronoUnit.MINUTES)
            val last = end.truncatedTo(ChronoUnit.MINUTES)
            require(!first.isAfter(last)) { "开始时间不能晚于结束时间" }
            return ClipboardExportRange(
                first.atZone(zone).toInstant().toEpochMilli(),
                last.plusMinutes(1).atZone(zone).toInstant().toEpochMilli(),
            )
        }
    }
}
