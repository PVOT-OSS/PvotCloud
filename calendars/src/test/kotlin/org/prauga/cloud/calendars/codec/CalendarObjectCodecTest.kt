// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.codec

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import org.junit.Test
import org.prauga.cloud.calendars.Samples
import org.prauga.cloud.calendars.model.ICalDate

class CalendarObjectCodecTest {
    private fun roundTrip(name: String) =
        CalendarObjectCodec.parse(Samples.read(name)).also {
            assertThat(CalendarObjectCodec.parse(CalendarObjectCodec.write(it))).isEqualTo(it)
        }

    @Test
    fun allDay() {
        val event = roundTrip("all_day.ics").events.single()
        assertThat(event.start).isEqualTo(ICalDate("20261224"))
        assertThat(event.start?.allDay == true).isTrue()
        assertThat(event.summary).isEqualTo("Christmas, at home")
        assertThat(event.categories).containsExactly("Holidays", "Family")
        assertThat(event.unknownProperties.map { it.name })
            .containsExactly("CREATED", "DTSTAMP", "LAST-MODIFIED", "SEQUENCE", "X-NC-GROUP-ID")
    }

    @Test
    fun timedWithTimezoneAndAlarms() {
        val calendar = roundTrip("timed_alarms.ics")
        val event = calendar.events.single()
        assertThat(calendar.timezones).hasSize(1)
        assertThat(event.start).isEqualTo(ICalDate("20261218T100000", "Europe/Berlin"))
        assertThat(event.description).isEqualTo("Bring insurance card.\nRoom 2")
        assertThat(event.organizer?.commonName).isEqualTo("Doe, Jane")
        assertThat(event.attendees.single().partStat).isEqualTo("NEEDS-ACTION")
        assertThat(event.alarms.single().minutesBefore).isEqualTo(15)
        assertThat(event.unknownComponents.single().property("TRIGGER")?.value)
            .isEqualTo("20261217T090000Z")
    }

    @Test
    fun recurringWithExceptions() {
        val events = roundTrip("recurring.ics").events
        assertThat(events).hasSize(2)
        assertThat(events[0].rrule).isEqualTo("FREQ=WEEKLY;BYDAY=MO;UNTIL=20270301T080000Z")
        assertThat(events[0].exdates).hasSize(2)
        assertThat(events[0].alarms.single().minutesBefore).isEqualTo(1440)
        assertThat(events[1].recurrenceId).isEqualTo(ICalDate("20261214T090000", "Europe/Berlin"))
        assertThat(
                CalendarObjectCodec.write(CalendarObjectCodec.parse(Samples.read("recurring.ics")))
            )
            .isEqualTo(
                CalendarObjectCodec.write(
                    CalendarObjectCodec.parse(
                        CalendarObjectCodec.write(
                            CalendarObjectCodec.parse(Samples.read("recurring.ics"))
                        )
                    )
                )
            )
    }

    @Test
    fun task() {
        val task = roundTrip("task.ics").tasks.single()
        assertThat(task.percentComplete).isEqualTo(40)
        assertThat(task.priority).isEqualTo(5)
        assertThat(task.parentUid).isEqualTo("aaaa-parent")
        assertThat(task.due).isEqualTo(ICalDate("20261220"))
        assertThat(task.description).isEqualTo("Oat, 2 l")
        assertThat(task.unknownProperties.map { it.name })
            .containsExactly("CREATED", "LAST-MODIFIED", "DTSTAMP", "X-APPLE-SORT-ORDER")
    }

    @Test
    fun triggers() {
        assertThat(AlarmCodec.triggerMinutes("-PT15M")).isEqualTo(15)
        assertThat(AlarmCodec.triggerMinutes("-P1W")).isEqualTo(10080)
        assertThat(AlarmCodec.triggerMinutes("PT5M")).isEqualTo(-5)
        assertThat(AlarmCodec.trigger(1440)).isEqualTo("-P1D")
        assertThat(AlarmCodec.trigger(90)).isEqualTo("-PT90M")
    }
}
