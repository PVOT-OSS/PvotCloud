// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.codec

import org.prauga.cloud.calendars.ical.ICalParameter
import org.prauga.cloud.calendars.ical.ICalProperty
import org.prauga.cloud.calendars.ical.ICalText
import org.prauga.cloud.calendars.model.Attendee
import org.prauga.cloud.calendars.model.ICalDate

private val ATTENDEE_PARAMS = setOf("CN", "ROLE", "PARTSTAT")
private val NEEDS_QUOTES = Regex("[,;:]")

internal object Values {
    fun text(property: ICalProperty?): String? = property?.let { ICalText.unescape(it.value) }

    fun textProperty(name: String, value: String?): ICalProperty? = value?.let {
        ICalProperty(name, ICalText.escape(it))
    }

    fun date(property: ICalProperty?): ICalDate? = property?.let {
        ICalDate(value = it.value, tzid = it.parameter("TZID")?.trim('"'))
    }

    fun dates(properties: List<ICalProperty>): List<ICalDate> = properties.flatMap { p ->
        p.value.split(',').map { ICalDate(value = it, tzid = p.parameter("TZID")?.trim('"')) }
    }

    fun dateProperty(name: String, date: ICalDate?): ICalProperty? = date?.let {
        dateList(name, listOf(it)).first()
    }

    fun dateList(name: String, dates: List<ICalDate>): List<ICalProperty> =
        dates
            .groupBy { it.tzid to it.allDay }
            .map { (key, group) ->
                val parameters = buildList {
                    if (key.second) add(ICalParameter("VALUE", "DATE"))
                    key.first?.let { add(ICalParameter("TZID", it)) }
                }
                ICalProperty(
                    name = name,
                    value = group.joinToString(",") { it.value },
                    parameters = parameters,
                )
            }

    fun attendee(property: ICalProperty): Attendee =
        Attendee(
            address = property.value,
            commonName = property.parameter("CN")?.trim('"'),
            role = property.parameter("ROLE"),
            partStat = property.parameter("PARTSTAT"),
            otherParameters = property.parameters.filter { it.name !in ATTENDEE_PARAMS },
        )

    fun attendeeProperty(name: String, attendee: Attendee): ICalProperty {
        val parameters = buildList {
            attendee.commonName?.let {
                add(ICalParameter("CN", if (NEEDS_QUOTES.containsMatchIn(it)) "\"$it\"" else it))
            }
            attendee.role?.let { add(ICalParameter("ROLE", it)) }
            attendee.partStat?.let { add(ICalParameter("PARTSTAT", it)) }
            addAll(attendee.otherParameters)
        }
        return ICalProperty(name = name, value = attendee.address, parameters = parameters)
    }

    fun categories(properties: List<ICalProperty>): List<String> =
        properties.flatMap { ICalText.splitUnescaped(it.value, ',') }.map(ICalText::unescape)

    fun categoriesProperty(categories: List<String>): ICalProperty? =
        categories
            .takeIf { it.isNotEmpty() }
            ?.let { list ->
                ICalProperty("CATEGORIES", list.joinToString(",") { ICalText.escape(it) })
            }
}
