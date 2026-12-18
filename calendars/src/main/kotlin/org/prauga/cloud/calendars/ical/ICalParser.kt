// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.ical

class ICalParseException(message: String) : Exception(message)

object ICalParser {
    fun parse(text: String): ICalComponent {
        val stack = ArrayDeque<Builder>()
        var root: ICalComponent? = null
        for (line in unfold(text)) {
            val property = parseLine(line)
            when (property.name) {
                "BEGIN" -> stack.addLast(Builder(property.value.uppercase()))
                "END" -> {
                    val done =
                        stack.removeLastOrNull()?.build()
                            ?: throw ICalParseException("END without BEGIN")
                    val parent = stack.lastOrNull()
                    if (parent == null) root = done else parent.components += done
                }
                else -> stack.lastOrNull()?.properties?.add(property)
            }
        }
        return root ?: throw ICalParseException("No component")
    }

    fun unfold(text: String): List<String> {
        val lines = mutableListOf<StringBuilder>()
        for (raw in text.split("\r\n", "\n", "\r")) {
            val last = lines.lastOrNull()
            if (last != null && isContinuation(raw)) {
                last.append(raw, 1, raw.length)
            } else if (raw.isNotEmpty()) {
                lines += StringBuilder(raw)
            }
        }
        return lines.map { it.toString() }
    }

    fun parseLine(line: String): ICalProperty {
        val colon = valueStart(line)
        if (colon < 0) throw ICalParseException("Content line without value")
        val head = line.substring(0, colon)
        val segments = splitQuoted(head, ';')
        val parameters =
            segments.drop(1).map { segment ->
                val eq = segment.indexOf('=')
                if (eq < 0) {
                    ICalParameter(segment.uppercase(), "")
                } else {
                    ICalParameter(segment.substring(0, eq).uppercase(), segment.substring(eq + 1))
                }
            }
        return ICalProperty(
            name = segments.first().uppercase(),
            value = line.substring(colon + 1),
            parameters = parameters,
        )
    }

    private fun isContinuation(raw: String) = raw.startsWith(' ') || raw.startsWith('\t')

    private fun valueStart(line: String): Int {
        var quoted = false
        line.forEachIndexed { index, c ->
            if (c == '"') quoted = !quoted
            if (c == ':' && !quoted) return index
        }
        return -1
    }

    private fun splitQuoted(text: String, separator: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        for (c in text) {
            if (c == '"') quoted = !quoted
            if (c == separator && !quoted) {
                parts += current.toString()
                current.clear()
            } else {
                current.append(c)
            }
        }
        parts += current.toString()
        return parts
    }

    private class Builder(val name: String) {
        val properties = mutableListOf<ICalProperty>()
        val components = mutableListOf<ICalComponent>()

        fun build() = ICalComponent(name, properties.toList(), components.toList())
    }
}
