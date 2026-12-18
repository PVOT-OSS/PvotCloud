// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.codec

import java.time.Duration
import org.prauga.cloud.calendars.ical.ICalComponent
import org.prauga.cloud.calendars.ical.ICalProperty
import org.prauga.cloud.calendars.model.Alarm

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 1440
private const val DAYS_PER_WEEK = 7L

internal object AlarmCodec {
    /**
     * Alarms with absolute or END-related triggers come back null so the caller keeps them
     * verbatim.
     */
    fun read(component: ICalComponent): Alarm? {
        val trigger = component.property("TRIGGER") ?: return null
        val related = trigger.parameter("RELATED")
        val relative = trigger.parameter("VALUE") == null && (related == null || related == "START")
        val minutes = triggerMinutes(trigger.value)?.takeIf { relative }
        return minutes?.let {
            Alarm(
                minutesBefore = it,
                action = component.property("ACTION")?.value ?: "DISPLAY",
                extra =
                    component.properties.filter { p -> p.name != "TRIGGER" && p.name != "ACTION" },
            )
        }
    }

    fun write(alarm: Alarm): ICalComponent =
        ICalComponent(
            name = "VALARM",
            properties =
                listOf(
                    ICalProperty("ACTION", alarm.action),
                    ICalProperty("TRIGGER", trigger(alarm.minutesBefore)),
                ) + alarm.extra,
        )

    /**
     * Minutes before the anchor for a relative TRIGGER such as `-PT15M` or `-P1W`; null when not
     * relative.
     */
    fun triggerMinutes(trigger: String): Int? {
        val negative = trigger.startsWith('-')
        val body = trigger.trimStart('-', '+')
        val duration =
            runCatching {
                if (body.endsWith('W')) {
                    Duration.ofDays(
                        body.removePrefix("P").removeSuffix("W").toLong() * DAYS_PER_WEEK
                    )
                } else {
                    Duration.parse(body)
                }
            }
                .getOrNull() ?: return null
        val minutes = duration.toMinutes().toInt()
        return if (negative) minutes else -minutes
    }

    fun trigger(minutesBefore: Int): String {
        val sign = if (minutesBefore >= 0) "-" else ""
        val minutes = kotlin.math.abs(minutesBefore)
        return when {
            minutes == 0 -> "PT0S"
            minutes % MINUTES_PER_DAY == 0 -> "${sign}P${minutes / MINUTES_PER_DAY}D"
            minutes % MINUTES_PER_HOUR == 0 -> "${sign}PT${minutes / MINUTES_PER_HOUR}H"
            else -> "${sign}PT${minutes}M"
        }
    }
}
