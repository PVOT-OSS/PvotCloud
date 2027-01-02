// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import assertk.assertThat
import assertk.assertions.isEqualTo
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.prauga.cloud.core.model.AppRecord
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupOutcome
import org.prauga.cloud.core.model.BackupSettings
import org.prauga.cloud.core.model.CategoryCount
import org.prauga.cloud.core.model.IncludedApp
import org.prauga.cloud.core.model.LastBackup
import org.prauga.cloud.core.model.SavedLocation

@OptIn(ExperimentalCoroutinesApi::class)
class BackupSettingsDataSourceTest {

    @get:Rule val folder = TemporaryFolder()

    private fun testSubject(scope: TestScope) =
        BackupSettingsDataSource(
            PreferenceDataStoreFactory.create(scope = scope.backgroundScope) {
                folder.root.resolve("settings.preferences_pb")
            }
        )

    @Test
    fun startsWithDefaults() =
        runTest(UnconfinedTestDispatcher()) {
            assertThat(testSubject(this).settings.first()).isEqualTo(BackupSettings())
        }

    @Test
    fun savesWhatTheUserChose() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            val location =
                SavedLocation.Folder(
                    "content://com.android.externalstorage.documents/tree/1234",
                    "SanDisk",
                )

            testSubject.setLocation(location)
            testSubject.setCategories(setOf(BackupCategory.PHOTOS, BackupCategory.CONTACTS))
            testSubject.setPhraseConfirmed(true)

            assertThat(testSubject.settings.first())
                .isEqualTo(
                    BackupSettings(
                        location,
                        setOf(BackupCategory.PHOTOS, BackupCategory.CONTACTS),
                        phraseConfirmed = true,
                    )
                )
        }

    @Test
    fun aCloudLocation_replacesTheFolder() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            testSubject.setLocation(SavedLocation.Folder("content://tree/1", "SanDisk"))

            testSubject.setLocation(SavedLocation.Cloud("account-1", "jane@murena.io"))

            assertThat(testSubject.settings.first().location)
                .isEqualTo(SavedLocation.Cloud("account-1", "jane@murena.io"))
        }

    @Test
    fun aSeparateCloudFolder_isKeptAndDroppedWithAFolderLocation() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            val separate = SavedLocation.Cloud("account-1", "jane@murena.io", "Pvot Cloud (Phone)")

            testSubject.setLocation(separate)
            assertThat(testSubject.settings.first().location).isEqualTo(separate)

            testSubject.setLocation(SavedLocation.Folder("content://tree/1", "SanDisk"))
            testSubject.setLocation(SavedLocation.Cloud("account-1", "jane@murena.io"))
            assertThat(testSubject.settings.first().location)
                .isEqualTo(SavedLocation.Cloud("account-1", "jane@murena.io", "Pvot Cloud"))
        }

    @Test
    fun remembersTheLastBackup() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            val first = Instant.parse("2026-11-27T10:00:00Z")
            val failed = first.plusSeconds(3600)
            val counts = mapOf(BackupCategory.PHOTOS to CategoryCount(9013, 41_000_000_000L))

            testSubject.recordSuccess(first, counts)
            val succeeded = testSubject.settings.first()
            testSubject.recordFailure(failed)
            val afterFailure = testSubject.settings.first()

            assertThat(succeeded.lastBackup).isEqualTo(LastBackup(first, BackupOutcome.SUCCESS))
            assertThat(succeeded.counts).isEqualTo(counts)
            assertThat(afterFailure.lastBackup).isEqualTo(LastBackup(failed, BackupOutcome.FAILED))
            assertThat(afterFailure.counts).isEqualTo(counts)
        }

    @Test
    fun remembersIncludedAppsAndTheirLastBackup() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            val finished = Instant.parse("2026-11-27T10:00:00Z")

            testSubject.include(IncludedApp("org.example.notes", "ab12"))
            testSubject.include(IncludedApp("org.example.vault", "cd34"))
            testSubject.include(IncludedApp("org.example.notes", "ef56"))
            testSubject.exclude("org.example.vault")
            testSubject.recordApp(
                AppRecord("org.example.notes", finished, BackupOutcome.SUCCESS, bytes = 2048)
            )
            testSubject.recordApp(
                AppRecord("org.example.vault", finished, BackupOutcome.FAILED, "the app stopped")
            )
            val settings = testSubject.settings.first()

            assertThat(settings.includedApps)
                .isEqualTo(setOf(IncludedApp("org.example.notes", "ef56")))
            assertThat(settings.appRecords["org.example.notes"])
                .isEqualTo(
                    AppRecord("org.example.notes", finished, BackupOutcome.SUCCESS, bytes = 2048)
                )
            assertThat(settings.appRecords["org.example.vault"]?.detail)
                .isEqualTo("the app stopped")
        }

    @Test
    fun aFolderKeepsItsSeparateBackupFolder() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            val separate =
                SavedLocation.Folder("content://tree/usb", "USB", "Pvot Cloud (Pixel 6a)")
            val plain = SavedLocation.Folder("content://tree/usb", "USB")

            testSubject.setLocation(separate)
            val withFolder = testSubject.settings.first().location
            testSubject.setLocation(plain)
            val withoutFolder = testSubject.settings.first().location

            assertThat(withFolder).isEqualTo(separate)
            assertThat(withoutFolder).isEqualTo(plain)
        }
}
