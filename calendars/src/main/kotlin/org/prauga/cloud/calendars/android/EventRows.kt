// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.android

import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import org.prauga.cloud.calendars.model.Attendee
import org.prauga.cloud.calendars.model.EventRecord

private const val MILLIS_PER_SECOND = 1000L
private const val SECONDS_PER_DAY = 86_400L

data class EventRows(
    val event: Map<String, Any?>,
    val reminders: List<Map<String, Any?>>,
    val attendees: List<Map<String, Any?>>,
)

/**
 * [href] is the server resource (stored as _SYNC_ID), [etag] its version (SYNC_DATA1), [raw] the
 * whole object (SYNC_DATA2).
 */
data class SyncKey(val calendarId: Long, val href: String, val etag: String?, val raw: String?)

object EventRowMapper {
    fun toRows(event: EventRecord, key: SyncKey): EventRows {
        val values = eventValues(event, key.calendarId)
        if (event.recurrenceId == null) {
            values[Events._SYNC_ID] = key.href
            values[Events.SYNC_DATA1] = key.etag
            values[Events.SYNC_DATA2] = key.raw
        } else {
            values[Events.ORIGINAL_SYNC_ID] = key.href
            values[Events.ORIGINAL_INSTANCE_TIME] = DateConverter.toMillis(event.recurrenceId)
            values[Events.ORIGINAL_ALL_DAY] = if (event.recurrenceId.allDay) 1 else 0
        }
        return EventRows(
            event = values,
            reminders =
                event.alarms.map {
                    mapOf(
                        Reminders.MINUTES to it.minutesBefore,
                        Reminders.METHOD to reminderMethod(it.action),
                    )
                },
            attendees = event.attendees.map { attendeeValues(it) },
        )
    }

    private fun eventValues(event: EventRecord, calendarId: Long): MutableMap<String, Any?> {
        val start = event.start?.let(DateConverter::toMillis)
        val end = event.end?.let(DateConverter::toMillis)
        val recurring = event.rrule != null || event.rdates.isNotEmpty()
        return mutableMapOf(
            Events.CALENDAR_ID to calendarId,
            Events.UID_2445 to event.uid,
            Events.TITLE to event.summary,
            Events.DESCRIPTION to event.description,
            Events.EVENT_LOCATION to event.location,
            Events.DTSTART to start,
            Events.DTEND to end.takeUnless { recurring },
            Events.DURATION to if (recurring) duration(event, start, end) else null,
            Events.EVENT_TIMEZONE to DateConverter.androidZone(event.start),
            Events.ALL_DAY to if (event.start?.allDay == true) 1 else 0,
            Events.RRULE to event.rrule,
            Events.RDATE to DateConverter.utcList(event.rdates),
            Events.EXDATE to DateConverter.utcList(event.exdates),
            Events.STATUS to status(event.status),
            Events.AVAILABILITY to
                if (event.transparency == "TRANSPARENT") Events.AVAILABILITY_FREE
                else Events.AVAILABILITY_BUSY,
            Events.ORGANIZER to event.organizer?.address?.removePrefix("mailto:"),
            Events.HAS_ALARM to if (event.alarms.isEmpty()) 0 else 1,
            Events.HAS_ATTENDEE_DATA to if (event.attendees.isEmpty()) 0 else 1,
        )
    }

    private fun duration(event: EventRecord, start: Long?, end: Long?): String? {
        val seconds = if (start != null && end != null) (end - start) / MILLIS_PER_SECOND else null
        return when {
            event.duration != null -> event.duration
            seconds == null -> null
            event.start?.allDay == true -> "P${seconds / SECONDS_PER_DAY}D"
            else -> "PT${seconds}S"
        }
    }

    private fun status(status: String?): Int? =
        when (status) {
            "TENTATIVE" -> Events.STATUS_TENTATIVE
            "CONFIRMED" -> Events.STATUS_CONFIRMED
            "CANCELLED" -> Events.STATUS_CANCELED
            else -> null
        }

    private fun reminderMethod(action: String): Int =
        when (action) {
            "EMAIL" -> Reminders.METHOD_EMAIL
            "AUDIO" -> Reminders.METHOD_ALARM
            else -> Reminders.METHOD_ALERT
        }

    private fun attendeeValues(attendee: Attendee): Map<String, Any?> =
        mapOf(
            Attendees.ATTENDEE_EMAIL to attendee.address.removePrefix("mailto:"),
            Attendees.ATTENDEE_NAME to attendee.commonName,
            Attendees.ATTENDEE_RELATIONSHIP to Attendees.RELATIONSHIP_ATTENDEE,
            Attendees.ATTENDEE_TYPE to
                when (attendee.role) {
                    "OPT-PARTICIPANT" -> Attendees.TYPE_OPTIONAL
                    "NON-PARTICIPANT" -> Attendees.TYPE_NONE
                    else -> Attendees.TYPE_REQUIRED
                },
            Attendees.ATTENDEE_STATUS to PartStat.toAndroid(attendee.partStat),
        )
}
