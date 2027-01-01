package com.huddlz.app.ui

import com.huddlz.app.data.Huddl
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// A huddl's times always read in the time zone it happens in.

private val clock = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val shortDay = DateTimeFormatter.ofPattern("EEE, MMM d")
private val longDay = DateTimeFormatter.ofPattern("EEEE, MMMM d")
private val month = DateTimeFormatter.ofPattern("MMM")
private val zoneName = DateTimeFormatter.ofPattern("z")

private val Huddl.start: ZonedDateTime get() = startsAt.atZone(zone)
private val Huddl.end: ZonedDateTime get() = endsAt.atZone(zone)

/** "7:00 AM EST" */
val Huddl.startTime: String get() = "${clock.format(start)} ${zoneName.format(start)}"

/** "Mon, Jan 4 · 7:00 AM EST" */
val Huddl.startDayAndTime: String get() = "${shortDay.format(start)} · $startTime"

/** "Monday, January 4" */
val Huddl.startDay: String get() = longDay.format(start)

/** "7:00 AM – 8:00 AM EST"; an end on a later day names that day. */
val Huddl.timeRange: String
    get() {
        val ending = if (end.toLocalDate() == start.toLocalDate()) clock.format(end) else "${shortDay.format(end)}, ${clock.format(end)}"
        return "${clock.format(start)} – $ending ${zoneName.format(end)}"
    }

val Huddl.startMonth: String get() = month.format(start)
val Huddl.startDayOfMonth: String get() = start.dayOfMonth.toString()

fun dayHeading(date: LocalDate): String = longDay.format(date)
