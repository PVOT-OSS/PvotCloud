// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.android

import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import org.prauga.cloud.calendars.model.Alarm
import org.prauga.cloud.calendars.model.Attendee
import org.prauga.cloud.calendars.model.EventRecord

object EventRowReader {
    /**
     * Fields the calendar app can edit come from the rows; everything else comes from [base], the
     * last server copy.
     */
    fun read(rows: EventRows, base: EventRecord?): EventRecord {
        val values = rows.event
        val allDay = (values[Events.ALL_DAY] as? Number)?.toInt() == 1
        val tzid = (values[Events.EVENT_TIMEZONE] as? String) ?: base?.start?.tzid
        val start = (values[Events.DTSTART] as? Number)?.toLong()
        val end = (values[Events.DTEND] as? Number)?.toLong()
        val origin = base ?: EventRecord(uid = values[Events.UID_2445] as? String ?: "")
        return origin.copy(
            summary = values[Events.TITLE] as? String,
            description = values[Events.DESCRIPTION] as? String,
            location = values[Events.EVENT_LOCATION] as? String,
            start = start?.let { DateConverter.fromMillis(it, tzid, allDay) },
            end = end?.let { DateConverter.fromMillis(it, tzid, allDay) },
            duration = (values[Events.DURATION] as? String)?.takeIf { end == null },
            rrule = values[Events.RRULE] as? String,
            status = status(values[Events.STATUS] as? Number),
            transparency =
                if (values[Events.AVAILABILITY] == Events.AVAILABILITY_FREE) "TRANSPARENT"
                else "OPAQUE",
            alarms = rows.reminders.map { alarm(it, origin.alarms) },
            attendees = rows.attendees.map { attendee(it, origin.attendees) },
        )
    }

    private fun status(status: Number?): String? =
        when (status?.toInt()) {
            Events.STATUS_TENTATIVE -> "TENTATIVE"
            Events.STATUS_CONFIRMED -> "CONFIRMED"
            Events.STATUS_CANCELED -> "CANCELLED"
            else -> null
        }

    private fun alarm(row: Map<String, Any?>, known: List<Alarm>): Alarm {
        val minutes = (row[Reminders.MINUTES] as? Number)?.toInt() ?: 0
        val action = if (row[Reminders.METHOD] == Reminders.METHOD_EMAIL) "EMAIL" else "DISPLAY"
        return known.firstOrNull { it.minutesBefore == minutes }
            ?: Alarm(minutesBefore = minutes, action = action)
    }

    private fun attendee(row: Map<String, Any?>, known: List<Attendee>): Attendee {
        val email = row[Attendees.ATTENDEE_EMAIL] as? String ?: ""
        val previous = known.firstOrNull {
            it.address.removePrefix("mailto:").equals(email, ignoreCase = true)
        }
        val status = PartStat.fromAndroid((row[Attendees.ATTENDEE_STATUS] as? Number)?.toInt())
        return (previous ?: Attendee(address = "mailto:$email")).copy(
            commonName = row[Attendees.ATTENDEE_NAME] as? String ?: previous?.commonName,
            partStat = status ?: previous?.partStat,
        )
    }
}
