// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import assertk.assertThat
import assertk.assertions.containsExactly
import org.junit.Test
import org.prauga.cloud.core.model.ConnectedApp

class AppLabelsTest {

    @Test
    fun appsSharingALabelShowTheirPackage() {
        val testSubject =
            listOf(
                app("org.prauga.assistant", "Veya"),
                app("org.prauga.assistant.dev", "Veya"),
                app("org.prauga.notes", "Notes"),
            )

        val labels = testSubject.withDistinctLabels().map { it.label }

        assertThat(labels)
            .containsExactly(
                "Veya (org.prauga.assistant)",
                "Veya (org.prauga.assistant.dev)",
                "Notes",
            )
    }

    private fun app(packageName: String, label: String) =
        ConnectedApp(packageName, label, included = false, lastBackup = null)
}
