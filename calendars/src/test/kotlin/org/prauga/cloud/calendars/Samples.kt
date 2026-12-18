// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars

object Samples {
    fun read(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("ical/$name")) { name }.readText()
}
