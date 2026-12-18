// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.android

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders

data class SyncAccount(val name: String, val type: String)

object EventOperations {
    fun asSyncAdapter(uri: Uri, account: SyncAccount): Uri =
        uri.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, account.name)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, account.type)
            .build()

    /**
     * Appends the event, its reminders and attendees; child rows point back to the event through a
     * back reference.
     */
    fun insert(
        rows: EventRows,
        account: SyncAccount,
        operations: MutableList<ContentProviderOperation>,
    ) {
        val eventIndex = operations.size
        operations +=
            ContentProviderOperation.newInsert(asSyncAdapter(Events.CONTENT_URI, account))
                .withValues(contentValues(rows.event))
                .build()
        for (reminder in rows.reminders) {
            operations +=
                ContentProviderOperation.newInsert(asSyncAdapter(Reminders.CONTENT_URI, account))
                    .withValues(contentValues(reminder))
                    .withValueBackReference(Reminders.EVENT_ID, eventIndex)
                    .build()
        }
        for (attendee in rows.attendees) {
            operations +=
                ContentProviderOperation.newInsert(asSyncAdapter(Attendees.CONTENT_URI, account))
                    .withValues(contentValues(attendee))
                    .withValueBackReference(Attendees.EVENT_ID, eventIndex)
                    .build()
        }
    }

    fun deleteByHref(href: String, account: SyncAccount): ContentProviderOperation =
        ContentProviderOperation.newDelete(asSyncAdapter(Events.CONTENT_URI, account))
            .withSelection(
                "${Events._SYNC_ID}=? OR ${Events.ORIGINAL_SYNC_ID}=?",
                arrayOf(href, href),
            )
            .build()

    fun contentValues(values: Map<String, Any?>): ContentValues =
        ContentValues().apply {
            for ((key, value) in values) {
                when (value) {
                    null -> putNull(key)
                    is String -> put(key, value)
                    is Int -> put(key, value)
                    is Long -> put(key, value)
                    else -> put(key, value.toString())
                }
            }
        }
}
