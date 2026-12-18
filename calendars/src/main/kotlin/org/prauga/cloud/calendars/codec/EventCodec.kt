// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.codec

import org.prauga.cloud.calendars.ical.ICalComponent
import org.prauga.cloud.calendars.ical.ICalProperty
import org.prauga.cloud.calendars.model.EventRecord

private val EVENT_PROPERTIES =
    setOf(
        "UID",
        "SUMMARY",
        "DESCRIPTION",
        "LOCATION",
        "DTSTART",
        "DTEND",
        "DURATION",
        "RRULE",
        "RDATE",
        "EXDATE",
        "RECURRENCE-ID",
        "ORGANIZER",
        "ATTENDEE",
        "STATUS",
        "TRANSP",
        "CATEGORIES",
        "COLOR",
    )

internal object EventCodec {
    fun read(component: ICalComponent): EventRecord {
        val children =
            component.components.map {
                it to if (it.name == "VALARM") AlarmCodec.read(it) else null
            }
        val rdates = component.all("RDATE")
        val periodRdates = rdates.filter { it.parameter("VALUE") == "PERIOD" }
        return EventRecord(
            uid = component.property("UID")?.value.orEmpty(),
            summary = Values.text(component.property("SUMMARY")),
            description = Values.text(component.property("DESCRIPTION")),
            location = Values.text(component.property("LOCATION")),
            start = Values.date(component.property("DTSTART")),
            end = Values.date(component.property("DTEND")),
            duration = component.property("DURATION")?.value,
            rrule = component.property("RRULE")?.value,
            rdates = Values.dates(rdates - periodRdates.toSet()),
            exdates = Values.dates(component.all("EXDATE")),
            recurrenceId = Values.date(component.property("RECURRENCE-ID")),
            alarms = children.mapNotNull { it.second },
            organizer = component.property("ORGANIZER")?.let(Values::attendee),
            attendees = component.all("ATTENDEE").map(Values::attendee),
            status = component.property("STATUS")?.value,
            transparency = component.property("TRANSP")?.value,
            categories = Values.categories(component.all("CATEGORIES")),
            color = component.property("COLOR")?.value,
            unknownProperties =
                component.properties.filter { it.name !in EVENT_PROPERTIES } + periodRdates,
            unknownComponents = children.filter { it.second == null }.map { it.first },
        )
    }

    fun write(event: EventRecord): ICalComponent {
        val properties =
            listOfNotNull(
                ICalProperty("UID", event.uid),
                Values.dateProperty("RECURRENCE-ID", event.recurrenceId),
                Values.dateProperty("DTSTART", event.start),
                Values.dateProperty("DTEND", event.end),
                event.duration?.let { ICalProperty("DURATION", it) },
                event.rrule?.let { ICalProperty("RRULE", it) },
                Values.textProperty("SUMMARY", event.summary),
                Values.textProperty("DESCRIPTION", event.description),
                Values.textProperty("LOCATION", event.location),
                event.status?.let { ICalProperty("STATUS", it) },
                event.transparency?.let { ICalProperty("TRANSP", it) },
                Values.categoriesProperty(event.categories),
                event.color?.let { ICalProperty("COLOR", it) },
                event.organizer?.let { Values.attendeeProperty("ORGANIZER", it) },
            ) +
                Values.dateList("RDATE", event.rdates) +
                Values.dateList("EXDATE", event.exdates) +
                event.attendees.map { Values.attendeeProperty("ATTENDEE", it) } +
                event.unknownProperties
        return ICalComponent(
            name = "VEVENT",
            properties = properties,
            components = event.alarms.map(AlarmCodec::write) + event.unknownComponents,
        )
    }
}
