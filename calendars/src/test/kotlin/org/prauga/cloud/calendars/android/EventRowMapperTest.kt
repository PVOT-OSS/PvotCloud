// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.android

import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.Test
import org.prauga.cloud.calendars.Samples
import org.prauga.cloud.calendars.codec.CalendarObjectCodec

class EventRowMapperTest {
    private fun rows(name: String, index: Int = 0): Pair<EventRows, String> {
        val raw = Samples.read(name)
        val event = CalendarObjectCodec.parse(raw).events[index]
        val key =
            SyncKey(
                calendarId = 7,
                href = "/remote.php/dav/calendars/u/personal/$name",
                etag = "\"e1\"",
                raw = raw,
            )
        return EventRowMapper.toRows(event, key) to raw
    }

    @Test
    fun allDayMapsToUtcMidnight() {
        val values = rows("all_day.ics").first.event
        assertThat(values[Events.DTSTART]).isEqualTo(1_798_070_400_000L)
        assertThat(values[Events.DTEND]).isEqualTo(1_798_243_200_000L)
        assertThat(values[Events.ALL_DAY]).isEqualTo(1)
        assertThat(values[Events.EVENT_TIMEZONE]).isEqualTo("UTC")
        assertThat(values[Events.AVAILABILITY]).isEqualTo(Events.AVAILABILITY_FREE)
        assertThat(values[Events._SYNC_ID])
            .isEqualTo("/remote.php/dav/calendars/u/personal/all_day.ics")
        assertThat(values[Events.SYNC_DATA1]).isEqualTo("\"e1\"")
    }

    @Test
    fun timedEventKeepsZoneRemindersAndAttendees() {
        val rows = rows("timed_alarms.ics").first
        assertThat(rows.event[Events.DTSTART]).isEqualTo(1_797_584_400_000L)
        assertThat(rows.event[Events.EVENT_TIMEZONE]).isEqualTo("Europe/Berlin")
        assertThat(rows.reminders.single()[Reminders.MINUTES]).isEqualTo(15)
        assertThat(rows.attendees.single()[Attendees.ATTENDEE_EMAIL]).isEqualTo("bob@example.com")
        assertThat(rows.attendees.single()[Attendees.ATTENDEE_STATUS])
            .isEqualTo(Attendees.ATTENDEE_STATUS_INVITED)
    }

    @Test
    fun recurringUsesDurationAndExceptionsPointAtMaster() {
        val master = rows("recurring.ics").first.event
        assertThat(master[Events.DTEND]).isNull()
        assertThat(master[Events.DURATION]).isEqualTo("PT1800S")
        assertThat(master[Events.EXDATE]).isEqualTo("20261228T080000Z,20270104T080000Z")
        val exception = rows("recurring.ics", index = 1).first.event
        assertThat(exception[Events._SYNC_ID]).isNull()
        assertThat(exception[Events.ORIGINAL_SYNC_ID])
            .isEqualTo("/remote.php/dav/calendars/u/personal/recurring.ics")
        assertThat(exception[Events.ORIGINAL_INSTANCE_TIME])
            .isEqualTo(1_765_699_200_000L + 31_536_000_000L)
    }

    @Test
    fun readingRowsBackKeepsServerOnlyData() {
        val (rows, raw) = rows("timed_alarms.ics")
        val base = CalendarObjectCodec.parse(raw).events.single()
        assertThat(EventRowReader.read(rows, base)).isEqualTo(base.copy(transparency = "OPAQUE"))
        val edited = rows.copy(event = rows.event + (Events.TITLE to "Dentist (new time)"))
        val read = EventRowReader.read(edited, base)
        assertThat(read.summary).isEqualTo("Dentist (new time)")
        assertThat(read.unknownComponents).isEqualTo(base.unknownComponents)
        assertThat(read.attendees.single().otherParameters)
            .isEqualTo(base.attendees.single().otherParameters)
    }
}
