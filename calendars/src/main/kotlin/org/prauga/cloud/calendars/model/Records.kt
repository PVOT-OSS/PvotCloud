// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.model

import org.prauga.cloud.calendars.ical.ICalComponent
import org.prauga.cloud.calendars.ical.ICalParameter
import org.prauga.cloud.calendars.ical.ICalProperty

/**
 * [value] is the raw iCalendar form: `20261218` (all-day), `20261218T100000` with [tzid], or UTC
 * ending in `Z`.
 */
data class ICalDate(val value: String, val tzid: String? = null) {
    val allDay: Boolean
        get() = !value.contains('T')
}

data class Alarm(
    val minutesBefore: Int,
    val action: String = "DISPLAY",
    val extra: List<ICalProperty> = emptyList(),
)

data class Attendee(
    val address: String,
    val commonName: String? = null,
    val role: String? = null,
    val partStat: String? = null,
    val otherParameters: List<ICalParameter> = emptyList(),
)

data class EventRecord(
    val uid: String,
    val summary: String? = null,
    val description: String? = null,
    val location: String? = null,
    val start: ICalDate? = null,
    val end: ICalDate? = null,
    val duration: String? = null,
    val rrule: String? = null,
    val rdates: List<ICalDate> = emptyList(),
    val exdates: List<ICalDate> = emptyList(),
    val recurrenceId: ICalDate? = null,
    val alarms: List<Alarm> = emptyList(),
    val organizer: Attendee? = null,
    val attendees: List<Attendee> = emptyList(),
    val status: String? = null,
    val transparency: String? = null,
    val categories: List<String> = emptyList(),
    val color: String? = null,
    val unknownProperties: List<ICalProperty> = emptyList(),
    val unknownComponents: List<ICalComponent> = emptyList(),
)

data class TaskRecord(
    val uid: String,
    val summary: String? = null,
    val description: String? = null,
    val due: ICalDate? = null,
    val start: ICalDate? = null,
    val completed: ICalDate? = null,
    val percentComplete: Int? = null,
    val priority: Int? = null,
    val status: String? = null,
    val rrule: String? = null,
    val categories: List<String> = emptyList(),
    val parentUid: String? = null,
    val alarms: List<Alarm> = emptyList(),
    val unknownProperties: List<ICalProperty> = emptyList(),
    val unknownComponents: List<ICalComponent> = emptyList(),
)

/**
 * One CalDAV resource: a master event plus its RECURRENCE-ID exceptions, or tasks, with everything
 * else kept verbatim.
 */
data class CalendarObject(
    val events: List<EventRecord> = emptyList(),
    val tasks: List<TaskRecord> = emptyList(),
    val timezones: List<ICalComponent> = emptyList(),
    val calendarProperties: List<ICalProperty> = emptyList(),
    val otherComponents: List<ICalComponent> = emptyList(),
)
