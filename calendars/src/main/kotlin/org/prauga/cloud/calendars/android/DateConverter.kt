// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.android

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import org.prauga.cloud.calendars.model.ICalDate

private val DATE = DateTimeFormatter.BASIC_ISO_DATE
private val DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

internal object DateConverter {
    /**
     * All-day dates map to UTC midnight, as CalendarContract requires; floating times use the
     * device zone.
     */
    fun toMillis(date: ICalDate): Long =
        when {
                date.allDay -> LocalDate.parse(date.value, DATE).atStartOfDay(ZoneOffset.UTC)
                date.value.endsWith('Z') ->
                    LocalDateTime.parse(date.value.dropLast(1), DATE_TIME).atZone(ZoneOffset.UTC)
                else -> LocalDateTime.parse(date.value, DATE_TIME).atZone(zone(date.tzid))
            }
            .toInstant()
            .toEpochMilli()

    fun fromMillis(millis: Long, tzid: String?, allDay: Boolean): ICalDate {
        val instant = Instant.ofEpochMilli(millis)
        return when {
            allDay -> ICalDate(instant.atZone(ZoneOffset.UTC).toLocalDate().format(DATE))
            tzid == null || tzid == "UTC" ->
                ICalDate(instant.atZone(ZoneOffset.UTC).format(DATE_TIME) + "Z")
            else -> ICalDate(value = instant.atZone(zone(tzid)).format(DATE_TIME), tzid = tzid)
        }
    }

    fun androidZone(date: ICalDate?): String =
        when {
            date == null || date.allDay || date.value.endsWith('Z') -> "UTC"
            else -> zone(date.tzid).id
        }

    fun utcList(dates: List<ICalDate>): String? =
        dates
            .takeIf { it.isNotEmpty() }
            ?.joinToString(",") {
                Instant.ofEpochMilli(toMillis(it)).atZone(ZoneOffset.UTC).format(DATE_TIME) + "Z"
            }

    private fun zone(tzid: String?): ZoneId =
        tzid?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
}
