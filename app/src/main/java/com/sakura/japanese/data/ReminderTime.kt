package com.sakura.japanese.data

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Pure time rule of the study reminder, kept free of Android classes so it can be unit tested. */
object ReminderTime {
    /** The next moment at [hour]:[minute] that is after [now] (milliseconds since the epoch). */
    fun nextTrigger(now: Long, hour: Int, minute: Int, zone: ZoneId = ZoneId.systemDefault()): Long {
        val current = Instant.ofEpochMilli(now).atZone(zone)
        var next = current.toLocalDate().atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))).atZone(zone)
        if (!next.isAfter(current)) next = next.plusDays(1)
        return next.toInstant().toEpochMilli()
    }
}
