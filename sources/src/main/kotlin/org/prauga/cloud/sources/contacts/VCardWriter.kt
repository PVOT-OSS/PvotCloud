// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources.contacts

import java.util.Base64

/** Writes vCard 3.0 (RFC 2426), the version every contacts app imports. */
object VCardWriter {
    private const val LINE_LIMIT = 75

    fun write(cards: List<ContactCard>): String = buildString { cards.forEach { appendCard(it) } }

    private fun StringBuilder.appendCard(card: ContactCard) {
        line("BEGIN:VCARD")
        line("VERSION:3.0")
        line("FN:${escape(card.displayName)}")
        val name =
            listOf(card.familyName, card.givenName, card.middleName, card.prefix, card.suffix)
                .joinToString(";") { escape(it.orEmpty()) }
        line("N:$name")
        if (card.nicknames.isNotEmpty()) {
            line("NICKNAME:${card.nicknames.joinToString(",") { escape(it) }}")
        }
        card.phones.forEach { line("TEL${type(it.type)}:${escape(it.value)}") }
        card.emails.forEach { line("EMAIL${type(it.type)}:${escape(it.value)}") }
        card.addresses.forEach { line("ADR${type(it.type)}:;;${escape(it.value)};;;;") }
        card.organization?.let { line("ORG:${escape(it)}") }
        card.title?.let { line("TITLE:${escape(it)}") }
        card.birthday?.let { line("BDAY:$it") }
        card.websites.forEach { line("URL:${escape(it)}") }
        card.note?.let { line("NOTE:${escape(it)}") }
        card.photoJpeg?.let {
            line("PHOTO;ENCODING=b;TYPE=JPEG:${Base64.getEncoder().encodeToString(it)}")
        }
        line("END:VCARD")
    }

    private fun type(type: String?): String = if (type == null) "" else ";TYPE=$type"

    private fun escape(text: String): String =
        text.replace("\\", "\\\\").replace("\n", "\\n").replace(",", "\\,").replace(";", "\\;")

    // Long lines are folded at 75 octets with CRLF and a space, never inside a UTF-8 character.
    private fun StringBuilder.line(content: String) {
        var current = StringBuilder()
        var octets = 0
        var first = true
        for (char in content) {
            val size = char.toString().toByteArray().size
            val limit = if (first) LINE_LIMIT else LINE_LIMIT - 1
            if (octets + size > limit) {
                append(current).append("\r\n ")
                current = StringBuilder()
                octets = 0
                first = false
            }
            current.append(char)
            octets += size
        }
        append(current).append("\r\n")
    }
}
