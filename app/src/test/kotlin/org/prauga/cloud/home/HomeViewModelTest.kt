// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.prauga.pvot.coreui.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.core.data.BackupScheduler
import org.prauga.cloud.core.data.BackupStatusRepository
import org.prauga.cloud.core.data.BackupVerification
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.keys.RecoveryPhraseStore
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupOverview
import org.prauga.cloud.core.model.BackupSchedule
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudProvider
import org.prauga.cloud.core.model.CloudResult
import org.prauga.cloud.core.model.RefreshOutcome
import org.prauga.cloud.core.model.RunProgress
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.core.model.SignOutOutcome
import org.prauga.cloud.core.model.VerifyOutcome

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun showsTheOverviewAndTheRunningBackup() = runTest {
        val overview = BackupOverview.notSetUp()
        val scheduler = Scheduler()
        val progress = RunProgress(files = 3, totalFiles = 10, bytes = 300, totalBytes = 1000)
        val testSubject =
            HomeViewModel(
                Repository(flowOf(overview)),
                scheduler,
                Accounts(),
                Verifier(),
                Phrases(),
            )

        testSubject.state.test {
            assertThat(awaitLoaded()).isEqualTo(UiState.Success(HomeData(overview, running = null)))

            scheduler.progress.value = progress

            assertThat(awaitItem()).isEqualTo(UiState.Success(HomeData(overview, progress)))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun backUpNowAsksTheScheduler() {
        val scheduler = Scheduler()
        val testSubject =
            HomeViewModel(
                Repository(flowOf(BackupOverview.notSetUp())),
                scheduler,
                Accounts(),
                Verifier(),
                Phrases(),
            )

        testSubject.onEvent(HomeEvent.BackUpNow)

        assertThat(scheduler.requests).isEqualTo(1)
    }

    @Test
    fun choosingAScheduleSavesIt() = runTest {
        val repository = Repository(flowOf(BackupOverview.notSetUp()))
        val testSubject = HomeViewModel(repository, Scheduler(), Accounts(), Verifier(), Phrases())

        testSubject.onEvent(HomeEvent.SetSchedule(BackupSchedule.MANUAL))
        advanceUntilIdle()

        assertThat(repository.schedules).containsExactly(BackupSchedule.MANUAL)
    }

    @Test
    fun leavingACategoryOutSavesIt() = runTest {
        val repository = Repository(flowOf(BackupOverview.notSetUp()))
        val testSubject = HomeViewModel(repository, Scheduler(), Accounts(), Verifier(), Phrases())

        testSubject.onEvent(HomeEvent.SetIncluded(BackupCategory.CONTACTS, false))
        advanceUntilIdle()

        assertThat(repository.included).containsExactly(BackupCategory.CONTACTS to false)
    }

    @Test
    fun revealingThePhraseShowsItUntilHidden() = runTest {
        val testSubject =
            HomeViewModel(
                Repository(flowOf(BackupOverview.notSetUp())),
                Scheduler(),
                Accounts(),
                Verifier(),
                Phrases(),
            )

        testSubject.onEvent(HomeEvent.RevealPhrase)
        advanceUntilIdle()
        assertThat(testSubject.revealedPhrase.value).isEqualTo(WORDS)

        testSubject.onEvent(HomeEvent.HidePhrase)
        assertThat(testSubject.revealedPhrase.value).isEqualTo(null)
    }

    @Test
    fun failureShowsAnError() = runTest {
        val testSubject =
            HomeViewModel(
                Repository(flow { error("storage unavailable") }),
                Scheduler(),
                Accounts(),
                Verifier(),
                Phrases(),
            )

        testSubject.state.test {
            assertThat(awaitLoaded()).isInstanceOf<UiState.Error>()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun refreshAccounts_marksAccountsWhosePasswordWasRevoked() = runTest {
        val overview = BackupOverview.notSetUp()
        val accounts = Accounts(RefreshOutcome.SIGNED_OUT)
        val testSubject =
            HomeViewModel(
                Repository(flowOf(overview)),
                Scheduler(),
                accounts,
                Verifier(),
                Phrases(),
            )

        testSubject.state.test {
            assertThat(awaitLoaded())
                .isEqualTo(
                    UiState.Success(
                        HomeData(overview, null, listOf(AccountSummary(ACCOUNT, false)))
                    )
                )

            testSubject.onEvent(HomeEvent.RefreshAccounts)

            assertThat(awaitItem())
                .isEqualTo(
                    UiState.Success(HomeData(overview, null, listOf(AccountSummary(ACCOUNT, true))))
                )
            assertThat(accounts.refreshed).isEqualTo(listOf(ACCOUNT.id))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun verify_runsTheCheckAndShowsItsOutcome() = runTest {
        val overview = BackupOverview.notSetUp()
        val verifier = Verifier(VerifyOutcome.PROBLEMS_FOUND)
        val testSubject =
            HomeViewModel(
                Repository(flowOf(overview)),
                Scheduler(),
                Accounts(),
                verifier,
                Phrases(),
            )

        testSubject.state.test {
            awaitLoaded()

            testSubject.onEvent(HomeEvent.Verify)

            assertThat(expectMostRecentItem())
                .isEqualTo(
                    UiState.Success(
                        HomeData(
                            overview,
                            null,
                            verify = VerifyState(outcome = VerifyOutcome.PROBLEMS_FOUND),
                        )
                    )
                )
            assertThat(verifier.runs).isEqualTo(1)
        }
    }

    private suspend fun ReceiveTurbine<UiState<HomeData>>.awaitLoaded(): UiState<HomeData> {
        var item = awaitItem()
        while (item == UiState.Loading) item = awaitItem()
        return item
    }

    private class Repository(override val overview: Flow<BackupOverview>) : BackupStatusRepository {
        val schedules = mutableListOf<BackupSchedule>()
        val included = mutableListOf<Pair<BackupCategory, Boolean>>()

        override suspend fun setSchedule(schedule: BackupSchedule) {
            schedules += schedule
        }

        override suspend fun setIncluded(category: BackupCategory, included: Boolean) {
            this.included += category to included
        }

        override suspend fun addFolder(treeUri: String) = true

        override suspend fun removeFolder(uri: String) = Unit
    }

    private class Accounts(private val outcome: RefreshOutcome = RefreshOutcome.UPDATED) :
        CloudAccountRepository {
        val refreshed = mutableListOf<String>()
        override val accounts: Flow<List<CloudAccount>> =
            flowOf(if (outcome == RefreshOutcome.UPDATED) emptyList() else listOf(ACCOUNT))

        override suspend fun startSignIn(address: String) = SignInStart.NotSupported

        override suspend fun finishSignIn(): SignInOutcome = SignInOutcome.Expired

        override suspend fun signInWithPassword(loginName: String, password: String) =
            SignInOutcome.Refused

        override fun cancelSignIn() = Unit

        override suspend fun refresh(accountId: String): RefreshOutcome {
            refreshed += accountId
            return outcome
        }

        override suspend fun storageBreakdown(accountId: String) = CloudResult.Failed

        override suspend fun services(accountId: String) = CloudResult.Failed

        override suspend fun setPhotosEnabled(accountId: String, enabled: Boolean) = Unit

        override suspend fun signOut(accountId: String) = SignOutOutcome.REVOKED
    }

    private class Verifier(private val outcome: VerifyOutcome = VerifyOutcome.VERIFIED) :
        BackupVerification {
        var runs = 0

        override suspend fun verify(): VerifyOutcome {
            runs++
            return outcome
        }
    }

    private class Scheduler : BackupScheduler {
        val progress = MutableStateFlow<RunProgress?>(null)
        var requests = 0
        override val running: Flow<RunProgress?> = progress

        override fun backUpNow(needsNetwork: Boolean) {
            requests++
        }

        override fun schedule(schedule: BackupSchedule, needsNetwork: Boolean) = Unit

        override fun cancelSchedule() = Unit
    }

    private class Phrases : RecoveryPhraseStore {
        override suspend fun save(words: List<String>) = Unit

        override suspend fun load(): List<String> = WORDS

        override suspend fun exists() = true
    }

    private companion object {
        val WORDS = List(12) { "word$it" }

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
    }
}
