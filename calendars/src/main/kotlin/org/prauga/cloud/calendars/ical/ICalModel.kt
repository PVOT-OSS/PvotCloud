// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.ical

data class ICalParameter(val name: String, val value: String)

data class ICalProperty(
    val name: String,
    val value: String,
    val parameters: List<ICalParameter> = emptyList(),
) {
    fun parameter(name: String): String? =
        parameters.firstOrNull { it.name.equals(name, ignoreCase = true) }?.value
}

data class ICalComponent(
    val name: String,
    val properties: List<ICalProperty> = emptyList(),
    val components: List<ICalComponent> = emptyList(),
) {
    fun property(name: String): ICalProperty? = properties.firstOrNull { it.name == name }

    fun all(name: String): List<ICalProperty> = properties.filter { it.name == name }
}
