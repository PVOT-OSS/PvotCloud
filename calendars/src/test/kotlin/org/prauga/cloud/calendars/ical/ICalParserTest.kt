// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.ical

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.Test
import org.prauga.cloud.calendars.Samples

class ICalParserTest {
    @Test
    fun rawRoundTripIsByteExact() {
        for (name in listOf("all_day.ics", "timed_alarms.ics", "recurring.ics", "task.ics")) {
            val text = Samples.read(name)
            assertThat(ICalParser.unfold(ICalWriter.write(ICalParser.parse(text))))
                .isEqualTo(ICalParser.unfold(text))
        }
    }

    @Test
    fun unfoldsAndFoldsLongLines() {
        val long = "DESCRIPTION:" + "ä".repeat(100)
        val folded = ICalWriter.fold(long)
        folded.split("\r\n").forEach { assertThat(it.toByteArray().size <= 75).isEqualTo(true) }
        assertThat(ICalParser.unfold(folded)).isEqualTo(listOf(long))
    }

    @Test
    fun parsesQuotedParameters() {
        val property =
            ICalParser.parseLine("ATTENDEE;CN=\"Doe, Jane: CEO\";ROLE=CHAIR:mailto:j@example.com")
        assertThat(property.parameter("CN")).isEqualTo("\"Doe, Jane: CEO\"")
        assertThat(property.value).isEqualTo("mailto:j@example.com")
        assertThat(property.parameter("RSVP")).isNull()
    }

    @Test
    fun escapesText() {
        val text = "a,b;c\\d\nline"
        assertThat(ICalText.unescape(ICalText.escape(text))).isEqualTo(text)
        assertThat(ICalText.escape("a,b")).isEqualTo("a\\,b")
    }
}
