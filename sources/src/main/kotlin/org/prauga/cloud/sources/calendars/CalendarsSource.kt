// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources.calendars

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import org.prauga.cloud.calendars.android.EventRowReader
import org.prauga.cloud.calendars.android.EventRows
import org.prauga.cloud.calendars.codec.CalendarObjectCodec
import org.prauga.cloud.calendars.model.CalendarObject
import org.prauga.cloud.calendars.model.EventRecord
import org.prauga.cloud.repo.source.SourceDirectory
import org.prauga.cloud.sources.GeneratedDirectory
import org.prauga.cloud.sources.GeneratedFile

/** Each of the phone's calendars as an iCalendar file, `calendars/<name>.ics`. */
class CalendarsSource(private val resolver: ContentResolver) {

    data class PhoneCalendar(val id: Long, val name: String, val events: Int)

    fun calendars(): List<PhoneCalendar> {
        val counts = mutableMapOf<Long, Int>()
        resolver
            .query(Events.CONTENT_URI, arrayOf(Events.CALENDAR_ID), NOT_DELETED, null, null)
            ?.use { while (it.moveToNext()) counts.merge(it.getLong(0), 1, Int::plus) }
        val calendars = mutableListOf<PhoneCalendar>()
        resolver
            .query(
                Calendars.CONTENT_URI,
                arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME),
                null,
                null,
                Calendars._ID,
            )
            ?.use {
                while (it.moveToNext()) {
                    val id = it.getLong(0)
                    calendars += PhoneCalendar(id, it.getString(1).orEmpty(), counts[id] ?: 0)
                }
            }
        return calendars.filter { it.events > 0 }
    }

    fun tree(calendars: List<PhoneCalendar>): SourceDirectory {
        val taken = mutableSetOf<String>()
        return GeneratedDirectory(
            ROOT_NAME,
            calendars.map { calendar ->
                GeneratedFile(fileName(calendar, taken)) { ics(calendar.id).toByteArray() }
            },
        )
    }

    private fun ics(calendarId: Long): String {
        val reminders = childRows(Reminders.CONTENT_URI, Reminders.EVENT_ID)
        val attendees = childRows(Attendees.CONTENT_URI, Attendees.EVENT_ID)
        val events = mutableListOf<EventRecord>()
        resolver
            .query(
                Events.CONTENT_URI,
                null,
                "$NOT_DELETED AND ${Events.CALENDAR_ID} = ?",
                arrayOf(calendarId.toString()),
                Events.DTSTART,
            )
            ?.use { cursor ->
                while (cursor.moveToNext()) {
                    val row = cursor.row()
                    val id = (row[Events._ID] as? Long) ?: continue
                    val rows = EventRows(row, reminders[id].orEmpty(), attendees[id].orEmpty())
                    val record = EventRowReader.read(rows, null)
                    events += if (record.uid.isEmpty()) record.copy(uid = "pvot-$id") else record
                }
            }
        return CalendarObjectCodec.write(CalendarObject(events = events))
    }

    private fun childRows(uri: Uri, eventColumn: String): Map<Long, List<Map<String, Any?>>> {
        val rows = mutableMapOf<Long, MutableList<Map<String, Any?>>>()
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val row = cursor.row()
                val eventId = row[eventColumn] as? Long ?: continue
                rows.getOrPut(eventId) { mutableListOf() } += row
            }
        }
        return rows
    }

    private fun Cursor.row(): Map<String, Any?> =
        columnNames.withIndex().associate { (index, name) ->
            name to
                when (getType(index)) {
                    Cursor.FIELD_TYPE_INTEGER -> getLong(index)
                    Cursor.FIELD_TYPE_FLOAT -> getDouble(index)
                    Cursor.FIELD_TYPE_STRING -> getString(index)
                    Cursor.FIELD_TYPE_BLOB -> getBlob(index)
                    else -> null
                }
        }

    private fun fileName(calendar: PhoneCalendar, taken: MutableSet<String>): String {
        val base = calendar.name.replace(UNSAFE, " ").trim().ifEmpty { "Calendar ${calendar.id}" }
        var name = "$base.ics"
        var n = 2
        while (!taken.add(name)) name = "$base ($n).ics".also { n++ }
        return name
    }

    private companion object {
        const val ROOT_NAME = "calendars"
        val NOT_DELETED = "${Events.DELETED} = 0"
        val UNSAFE = Regex("[\\\\/:*?\"<>|]")
    }
}
