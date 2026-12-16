// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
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
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudProvider
import org.prauga.cloud.core.model.CloudStorage
import org.prauga.cloud.core.model.PhotoSync

@OptIn(ExperimentalCoroutinesApi::class)
class CloudAccountsDataSourceTest {

    @get:Rule val folder = TemporaryFolder()

    private fun testSubject(scope: TestScope) =
        CloudAccountsDataSource(
            PreferenceDataStoreFactory.create(scope = scope.backgroundScope) {
                folder.root.resolve("accounts.preferences_pb")
            }
        )

    @Test
    fun startsEmpty() =
        runTest(UnconfinedTestDispatcher()) {
            assertThat(testSubject(this).accounts.first()).isEmpty()
        }

    @Test
    fun listsAccountsInTheOrderTheyWereAdded() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)

            testSubject.add(SECOND, Instant.ofEpochMilli(2))
            testSubject.add(FIRST, Instant.ofEpochMilli(1))

            assertThat(testSubject.accounts.first()).containsExactly(FIRST, SECOND)
        }

    @Test
    fun updateProfile_replacesNameEmailAndStorage() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            testSubject.add(FIRST, Instant.EPOCH)
            val storage = CloudStorage(5, null, Instant.ofEpochMilli(9))

            testSubject.updateProfile(FIRST.id, "Jane", null, storage)

            assertThat(testSubject.accounts.first())
                .containsExactly(FIRST.copy(displayName = "Jane", email = null, storage = storage))
        }

    @Test
    fun updateProfile_ofARemovedAccount_doesNotBringItBack() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)

            testSubject.updateProfile(FIRST.id, "Jane", null, CloudStorage(1, 2, Instant.EPOCH))

            assertThat(testSubject.accounts.first()).isEmpty()
        }

    @Test
    fun photoSync_isRememberedAndForgottenWithTheAccount() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            testSubject.add(FIRST, Instant.EPOCH)

            testSubject.setPhotosEnabled(FIRST.id, true)
            testSubject.recordPhotoSync(FIRST.id, Instant.ofEpochMilli(5), uploaded = 3, total = 4)

            assertThat(testSubject.accounts.first().single().photos)
                .isEqualTo(
                    PhotoSync(
                        enabled = true,
                        syncedAt = Instant.ofEpochMilli(5),
                        uploaded = 3,
                        total = 4,
                    )
                )

            testSubject.remove(FIRST.id)
            testSubject.add(FIRST, Instant.EPOCH)

            assertThat(testSubject.accounts.first().single().photos).isEqualTo(PhotoSync())
        }

    @Test
    fun remove_forgetsOnlyThatAccount() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject(this)
            testSubject.add(FIRST, Instant.ofEpochMilli(1))
            testSubject.add(SECOND, Instant.ofEpochMilli(2))

            testSubject.remove(FIRST.id)

            assertThat(testSubject.accounts.first()).containsExactly(SECOND)
        }

    private companion object {
        val FIRST =
            CloudAccount(
                id = "first",
                provider = CloudProvider.NEXTCLOUD,
                server = "https://murena.io/",
                loginName = "jane",
                displayName = "Jane Doe",
                email = "jane@murena.io",
                storage = CloudStorage(250, 1250, Instant.ofEpochMilli(7)),
            )
        val SECOND =
            CloudAccount(
                id = "second",
                provider = CloudProvider.WEBDAV,
                server = "https://dav.example.org/",
                loginName = "john",
                displayName = null,
                email = null,
                storage = null,
            )
    }
}
