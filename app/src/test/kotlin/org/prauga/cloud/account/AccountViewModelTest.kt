// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.data.PhotoSyncScheduler
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudProvider
import org.prauga.cloud.core.model.CloudResult
import org.prauga.cloud.core.model.CloudService
import org.prauga.cloud.core.model.CloudServiceSummary
import org.prauga.cloud.core.model.RefreshOutcome
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.core.model.SignOutOutcome
import org.prauga.cloud.core.model.StorageEntry

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    private class FakeRepository : CloudAccountRepository {
        val stored = MutableStateFlow(listOf(ACCOUNT))
        var breakdown: CloudResult<List<StorageEntry>> = CloudResult.Loaded(ENTRIES)
        var signOut = SignOutOutcome.REVOKED
        var services: CloudResult<List<CloudServiceSummary>> = CloudResult.Loaded(SERVICES)
        var refreshed = 0

        override val accounts: Flow<List<CloudAccount>> = stored

        override suspend fun startSignIn(address: String) = SignInStart.NotSupported

        override suspend fun finishSignIn(): SignInOutcome = SignInOutcome.Expired

        override suspend fun signInWithPassword(loginName: String, password: String) =
            SignInOutcome.Refused

        override fun cancelSignIn() = Unit

        override suspend fun refresh(accountId: String): RefreshOutcome {
            refreshed++
            return RefreshOutcome.UPDATED
        }

        override suspend fun storageBreakdown(accountId: String) = breakdown

        override suspend fun services(accountId: String) = services

        var photos: Boolean? = null

        override suspend fun setPhotosEnabled(accountId: String, enabled: Boolean) {
            photos = enabled
        }

        override suspend fun signOut(accountId: String): SignOutOutcome {
            stored.value = emptyList()
            return signOut
        }
    }

    private val repository = FakeRepository()
    private val scheduler =
        object : PhotoSyncScheduler {
            var requests = 0

            override fun syncNow() {
                requests++
            }
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun refresh_reloadsTheAccountAndItsBreakdown() = runTest {
        val testSubject = AccountViewModel(ACCOUNT.id, repository, scheduler)
        testSubject.onEvent(AccountEvent.Refresh)

        testSubject.state.test {
            assertThat(expectMostRecentItem())
                .isEqualTo(
                    AccountUiState(ACCOUNT, Loadable.Loaded(ENTRIES), Loadable.Loaded(SERVICES))
                )
        }
        assertThat(repository.refreshed).isEqualTo(1)
    }

    @Test
    fun unreachableServer_offersARetry() = runTest {
        repository.breakdown = CloudResult.Unreachable
        val testSubject = AccountViewModel(ACCOUNT.id, repository, scheduler)
        testSubject.onEvent(AccountEvent.Refresh)

        testSubject.state.test {
            assertThat(expectMostRecentItem().breakdown).isEqualTo(Loadable.Unavailable)
            repository.breakdown = CloudResult.Loaded(ENTRIES)

            testSubject.onEvent(AccountEvent.Refresh)

            assertThat(expectMostRecentItem().breakdown).isEqualTo(Loadable.Loaded(ENTRIES))
        }
    }

    @Test
    fun signOut_reportsWhetherTheServerRevokedAccess() = runTest {
        repository.signOut = SignOutOutcome.NOT_REVOKED
        val testSubject = AccountViewModel(ACCOUNT.id, repository, scheduler)

        testSubject.effect.test {
            testSubject.onEvent(AccountEvent.SignOut)

            assertThat(awaitItem()).isEqualTo(AccountEffect.SignedOut(revoked = false))
        }
    }

    @Test
    fun turningPhotosOn_savesItAndStartsAnUpload() = runTest {
        val testSubject = AccountViewModel(ACCOUNT.id, repository, scheduler)

        testSubject.onEvent(AccountEvent.SetPhotos(true))

        assertThat(repository.photos).isEqualTo(true)
        assertThat(scheduler.requests).isEqualTo(1)
    }

    @Test
    fun turningPhotosOff_startsNoUpload() = runTest {
        val testSubject = AccountViewModel(ACCOUNT.id, repository, scheduler)

        testSubject.onEvent(AccountEvent.SetPhotos(false))

        assertThat(repository.photos).isEqualTo(false)
        assertThat(scheduler.requests).isEqualTo(0)
    }

    private companion object {
        val ACCOUNT =
            CloudAccount(
                "id",
                CloudProvider.NEXTCLOUD,
                "https://murena.io/",
                "jane",
                "Jane",
                null,
                null,
            )
        val ENTRIES = listOf(StorageEntry("Photos", 200, isFolder = true))
        val SERVICES = listOf(CloudServiceSummary(CloudService.CONTACTS, 12, collections = 1))
    }
}
