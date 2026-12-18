// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.ical

private const val MAX_LINE_OCTETS = 75

object ICalWriter {
    fun write(component: ICalComponent): String = buildString { appendComponent(component) }

    fun line(property: ICalProperty): String = buildString {
        append(property.name)
        for (parameter in property.parameters) {
            append(';').append(parameter.name)
            if (parameter.value.isNotEmpty()) append('=').append(parameter.value)
        }
        append(':').append(property.value)
    }

    fun fold(line: String): String {
        val out = StringBuilder()
        var octets = 0
        var i = 0
        while (i < line.length) {
            val codePoint = line.codePointAt(i)
            val chars = Character.charCount(codePoint)
            val size = String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8).size
            if (octets + size > MAX_LINE_OCTETS) {
                out.append("\r\n ")
                octets = 1
            }
            out.append(line, i, i + chars)
            octets += size
            i += chars
        }
        return out.toString()
    }

    private fun StringBuilder.appendComponent(component: ICalComponent) {
        append("BEGIN:").append(component.name).append("\r\n")
        for (property in component.properties) append(fold(line(property))).append("\r\n")
        for (child in component.components) appendComponent(child)
        append("END:").append(component.name).append("\r\n")
    }
}
