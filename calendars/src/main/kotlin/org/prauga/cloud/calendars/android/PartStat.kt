// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.android

import android.provider.CalendarContract.Attendees

internal object PartStat {
    private val TABLE =
        mapOf(
            "ACCEPTED" to Attendees.ATTENDEE_STATUS_ACCEPTED,
            "DECLINED" to Attendees.ATTENDEE_STATUS_DECLINED,
            "TENTATIVE" to Attendees.ATTENDEE_STATUS_TENTATIVE,
            "NEEDS-ACTION" to Attendees.ATTENDEE_STATUS_INVITED,
        )

    fun toAndroid(partStat: String?): Int = TABLE[partStat] ?: Attendees.ATTENDEE_STATUS_NONE

    fun fromAndroid(status: Int?): String? = TABLE.entries.firstOrNull { it.value == status }?.key
}
