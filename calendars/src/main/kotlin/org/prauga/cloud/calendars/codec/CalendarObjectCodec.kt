// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.codec

import org.prauga.cloud.calendars.ical.ICalComponent
import org.prauga.cloud.calendars.ical.ICalParser
import org.prauga.cloud.calendars.ical.ICalProperty
import org.prauga.cloud.calendars.ical.ICalWriter
import org.prauga.cloud.calendars.model.CalendarObject

private val HANDLED = setOf("VEVENT", "VTODO", "VTIMEZONE")

object CalendarObjectCodec {
    fun parse(text: String): CalendarObject {
        val root = ICalParser.parse(text)
        return CalendarObject(
            events = root.components.filter { it.name == "VEVENT" }.map(EventCodec::read),
            tasks = root.components.filter { it.name == "VTODO" }.map(TaskCodec::read),
            timezones = root.components.filter { it.name == "VTIMEZONE" },
            calendarProperties = root.properties,
            otherComponents = root.components.filter { it.name !in HANDLED },
        )
    }

    fun write(calendar: CalendarObject): String {
        val properties = calendar.calendarProperties.ifEmpty { DEFAULT_HEADER }
        val root =
            ICalComponent(
                name = "VCALENDAR",
                properties = properties,
                components =
                    calendar.timezones +
                        calendar.events.map(EventCodec::write) +
                        calendar.tasks.map(TaskCodec::write) +
                        calendar.otherComponents,
            )
        return ICalWriter.write(root)
    }

    private val DEFAULT_HEADER =
        listOf(ICalProperty("VERSION", "2.0"), ICalProperty("PRODID", "-//Pvot//Pvot Cloud//EN"))
}
