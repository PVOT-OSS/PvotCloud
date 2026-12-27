// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud.sdk.agent

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test
import org.prauga.cloud.sdk.agent.BackupRules.Rule

class BackupRulesTest {

    @Test
    fun noRulesKeepEverything() {
        assertThat(BackupRules.NONE.keeps(ArchiveDomain.FILE, "notes/today.txt")).isTrue()
    }

    @Test
    fun anIncludeKeepsOnlyWhatItCovers() {
        val testSubject = BackupRules(BackupRules.rules("file", "notes"), emptyList())

        assertThat(testSubject.keeps(ArchiveDomain.FILE, "notes/today.txt")).isTrue()
        assertThat(testSubject.keeps(ArchiveDomain.FILE, "notesold/a.txt")).isFalse()
        assertThat(testSubject.keeps(ArchiveDomain.DATABASE, "ledger.db")).isFalse()
    }

    @Test
    fun anExcludeTakesAPathBackOut() {
        val testSubject =
            BackupRules(
                BackupRules.rules("file", "."),
                BackupRules.rules("file", "notes/secret.txt"),
            )

        assertThat(testSubject.keeps(ArchiveDomain.FILE, "notes/today.txt")).isTrue()
        assertThat(testSubject.keeps(ArchiveDomain.FILE, "notes/secret.txt")).isFalse()
    }

    @Test
    fun rootPathsMapToTheArchivesOwnDomains() {
        assertThat(BackupRules.rules("root", "databases/alarms.db"))
            .containsExactly(Rule(ArchiveDomain.DATABASE, "alarms.db"))
        assertThat(BackupRules.rules("root", "shared_prefs/a.xml"))
            .containsExactly(Rule(ArchiveDomain.SHARED_PREFS, "a.xml"))
        assertThat(BackupRules.rules("root", "app_extra"))
            .containsExactly(Rule(ArchiveDomain.ROOT, "app_extra"))
    }

    @Test
    fun deviceDomainsMapIntoDeviceProtectedStorage() {
        assertThat(BackupRules.rules("device_database", "alarms.db"))
            .containsExactly(Rule(ArchiveDomain.DEVICE, "databases/alarms.db"))
        assertThat(BackupRules.rules("device_sharedpref", "clock.xml"))
            .containsExactly(Rule(ArchiveDomain.DEVICE, "shared_prefs/clock.xml"))
        assertThat(BackupRules.rules("device_file", "."))
            .containsExactly(Rule(ArchiveDomain.DEVICE, "files"))
    }

    @Test
    fun unknownDomainsAreIgnored() {
        assertThat(BackupRules.rules("somewhere", "x")).containsExactly()
    }
}
