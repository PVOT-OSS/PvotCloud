// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources.contacts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardWriterTest {
    @Test
    fun writesTheFieldsContactsAppsImport() {
        val text =
            VCardWriter.write(
                listOf(
                    ContactCard(
                        displayName = "Ana María López",
                        givenName = "Ana María",
                        familyName = "López",
                        phones = listOf(ContactCard.Typed("+34 600 000 000", "CELL")),
                        emails = listOf(ContactCard.Typed("ana@example.org", "WORK")),
                        organization = "Pvot, Inc.",
                        note = "Met at FOSDEM;\nlikes tea",
                        birthday = "1990-04-02",
                    )
                )
            )

        assertEquals(
            listOf(
                "BEGIN:VCARD",
                "VERSION:3.0",
                "FN:Ana María López",
                "N:López;Ana María;;;",
                "TEL;TYPE=CELL:+34 600 000 000",
                "EMAIL;TYPE=WORK:ana@example.org",
                "ORG:Pvot\\, Inc.",
                "BDAY:1990-04-02",
                "NOTE:Met at FOSDEM\\;\\nlikes tea",
                "END:VCARD",
                "",
            ),
            text.split("\r\n"),
        )
    }

    @Test
    fun foldsLongLinesWithoutSplittingCharacters() {
        val text = VCardWriter.write(listOf(ContactCard(displayName = "é".repeat(100))))
        val lines = text.split("\r\n").filter { it.isNotEmpty() }

        assertTrue(lines.all { it.toByteArray().size <= 75 })
        val unfolded = text.replace("\r\n ", "")
        assertTrue(unfolded.contains("FN:" + "é".repeat(100)))
    }
}
