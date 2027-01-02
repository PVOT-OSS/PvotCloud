// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.onboarding

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.core.data.BackupSetupRepository
import org.prauga.cloud.core.keys.RecoveryPhrase
import org.prauga.cloud.core.keys.RecoveryPhraseStore
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupCheck
import org.prauga.cloud.core.model.BackupSettings
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudProvider
import org.prauga.cloud.core.model.PhraseCheck
import org.prauga.cloud.core.model.SavedLocation
import org.prauga.cloud.testing.FakeCloudAccountRepository

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private class FakeSetup : BackupSetupRepository {
        val stored = MutableStateFlow(BackupSettings())
        var refuse = false
        override val settings: Flow<BackupSettings> = stored

        override suspend fun chooseLocation(treeUri: String): SavedLocation? =
            if (refuse) null
            else
                SavedLocation.Folder(treeUri, "SanDisk").also {
                    stored.value = stored.value.copy(location = it)
                }

        override suspend fun chooseCloud(accountId: String): SavedLocation? =
            SavedLocation.Cloud(accountId, "jane@murena.io").also {
                stored.value = stored.value.copy(location = it)
            }

        override suspend fun useLocation(location: SavedLocation) {
            stored.value = stored.value.copy(location = location)
        }

        override suspend fun setCategories(categories: Set<BackupCategory>) {
            stored.value = stored.value.copy(categories = categories)
        }

        override suspend fun confirmPhrase() {
            stored.value = stored.value.copy(phraseConfirmed = true)
        }

        val backups = mutableMapOf<String, List<String>>()
        var reachable = true

        var slowCheck = false

        override suspend fun findBackup(location: SavedLocation): BackupCheck =
            when {
                slowCheck -> awaitCancellation()
                !reachable -> BackupCheck.UNREACHABLE
                location.key in backups -> BackupCheck.FOUND
                else -> BackupCheck.NONE
            }

        override suspend fun checkPhrase(location: SavedLocation, words: List<String>) =
            when {
                !reachable -> PhraseCheck.UNREACHABLE
                backups[location.key] == words -> PhraseCheck.OPENS
                else -> PhraseCheck.WRONG
            }

        override suspend fun backups(location: SavedLocation): List<SavedLocation> {
            val prefix =
                when (location) {
                    is SavedLocation.Cloud -> "${location.accountId}/"
                    is SavedLocation.Folder -> "${location.uri}/"
                }
            val nested =
                backups.keys
                    .filter { it.startsWith(prefix) }
                    .map { it.removePrefix(prefix) }
                    .sortedWith(compareBy({ it != "Pvot Cloud" }, { it }))
            return when (location) {
                is SavedLocation.Cloud -> nested.map { location.copy(folder = it) }
                is SavedLocation.Folder ->
                    listOfNotNull(location.copy(folder = null).takeIf { location.uri in backups }) +
                        nested.map { location.copy(folder = it) }
            }
        }

        override suspend fun chooseSeparateBackup(location: SavedLocation): SavedLocation {
            val separate =
                when (location) {
                    is SavedLocation.Cloud -> location.copy(folder = "Pvot Cloud (Phone)")
                    is SavedLocation.Folder -> location.copy(folder = "Pvot Cloud (Phone)")
                }
            stored.value = stored.value.copy(location = separate)
            return separate
        }

        private val SavedLocation.key: String
            get() =
                when (this) {
                    is SavedLocation.Cloud -> "$accountId/$folder"
                    is SavedLocation.Folder -> if (folder == null) uri else "$uri/$folder"
                }
    }

    private class FakeStore : RecoveryPhraseStore {
        var saved: List<String>? = null

        override suspend fun save(words: List<String>) {
            saved = words
        }

        override suspend fun load(): List<String>? = saved

        override suspend fun exists(): Boolean = saved != null
    }

    private val setup = FakeSetup()
    private val store = FakeStore()
    private val clouds =
        FakeCloudAccountRepository(
            listOf(
                CloudAccount(
                    "acc",
                    CloudProvider.NEXTCLOUD,
                    "https://murena.io/",
                    "jane",
                    "Jane",
                    "jane@murena.io",
                    null,
                )
            )
        )
    private val testSubject by lazy { OnboardingViewModel(setup, store, clouds, Random(7)) }
    private val state
        get() = testSubject.state.value

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun answer(correct: Boolean) {
        state.questions.forEach { question ->
            val right = state.words[question.position]
            val word = if (correct) right else question.options.first { it != right }
            testSubject.onEvent(OnboardingEvent.Answer(question.position, word))
        }
    }

    @Test
    fun movingToAnEmptyFolder_keepsThePhraseAndFinishes() {
        val phrase = RecoveryPhrase.generate()
        store.saved = phrase
        setup.stored.value =
            BackupSettings(location = SavedLocation.Folder("old", "Old"), phraseConfirmed = true)
        testSubject.onEvent(OnboardingEvent.StartMove)
        assertThat(state.step).isEqualTo(OnboardingStep.LOCATION)

        testSubject.onEvent(OnboardingEvent.LocationPicked("new"))

        assertThat(state.step).isEqualTo(OnboardingStep.DONE)
        assertThat(store.saved).isEqualTo(phrase)
        assertThat(setup.stored.value.location).isEqualTo(SavedLocation.Folder("new", "SanDisk"))
    }

    @Test
    fun movingToABackupWithAnotherPhrase_thenClosing_putsTheOldLocationBack() {
        store.saved = RecoveryPhrase.generate()
        setup.backups["new"] = RecoveryPhrase.generate()
        val old = SavedLocation.Folder("old", "Old")
        setup.stored.value = BackupSettings(location = old, phraseConfirmed = true)
        testSubject.onEvent(OnboardingEvent.StartMove)
        testSubject.onEvent(OnboardingEvent.LocationPicked("new"))
        assertThat(state.step).isEqualTo(OnboardingStep.EXISTING)

        testSubject.onEvent(OnboardingEvent.Close)

        assertThat(setup.stored.value.location).isEqualTo(old)
    }

    @Test
    fun movingToACloudWhoseSeparateFolderHasAnotherPhrase_thenClosing_putsTheOldLocationBack() {
        store.saved = RecoveryPhrase.generate()
        setup.backups["acc/Pvot Cloud"] = RecoveryPhrase.generate()
        setup.backups["acc/Pvot Cloud (Phone)"] = RecoveryPhrase.generate()
        val old = SavedLocation.Folder("old", "Old")
        setup.stored.value = BackupSettings(location = old, phraseConfirmed = true)
        testSubject.onEvent(OnboardingEvent.StartMove)
        testSubject.onEvent(OnboardingEvent.CloudPicked("acc"))
        assertThat(state.step).isEqualTo(OnboardingStep.EXISTING)
        testSubject.onEvent(OnboardingEvent.StartSeparateBackup)

        testSubject.onEvent(OnboardingEvent.Close)

        assertThat(setup.stored.value.location).isEqualTo(old)
    }

    @Test
    fun closingAMoveWhileTheCheckRuns_putsTheOldLocationBack() {
        store.saved = RecoveryPhrase.generate()
        setup.backups["acc/Pvot Cloud"] = RecoveryPhrase.generate()
        setup.slowCheck = true
        val old = SavedLocation.Folder("old", "Old")
        setup.stored.value = BackupSettings(location = old, phraseConfirmed = true)
        testSubject.onEvent(OnboardingEvent.StartMove)
        testSubject.onEvent(OnboardingEvent.CloudPicked("acc"))
        assertThat(state.busy).isTrue()

        testSubject.onEvent(OnboardingEvent.Close)
        setup.slowCheck = false

        assertThat(setup.stored.value.location).isEqualTo(old)
    }

    @Test
    fun choosingACloudAccount_movesOnToThePhrase() {
        testSubject.onEvent(OnboardingEvent.Start)
        testSubject.onEvent(OnboardingEvent.Continue)

        assertThat(testSubject.state.value.clouds)
            .isEqualTo(listOf(CloudChoice("acc", "jane@murena.io")))

        testSubject.onEvent(OnboardingEvent.CloudPicked("acc"))

        assertThat(testSubject.state.value.step).isEqualTo(OnboardingStep.PHRASE)
        assertThat(testSubject.state.value.locationName).isEqualTo("jane@murena.io")
        assertThat(setup.stored.value.location)
            .isEqualTo(SavedLocation.Cloud("acc", "jane@murena.io"))
    }

    @Test
    fun anAccountWithABackup_asksForItsPhraseAndOpensIt() {
        val phrase = RecoveryPhrase.generate()
        setup.backups["acc/Pvot Cloud"] = phrase
        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.CloudPicked("acc"))
        assertThat(state.step).isEqualTo(OnboardingStep.EXISTING)

        testSubject.onEvent(OnboardingEvent.UseExistingBackup)
        testSubject.onEvent(
            OnboardingEvent.PhraseInput(RecoveryPhrase.generate().joinToString(" "))
        )
        testSubject.onEvent(OnboardingEvent.SubmitPhrase)
        assertThat(state.phraseWrong).isTrue()

        testSubject.onEvent(
            OnboardingEvent.PhraseInput("  " + phrase.joinToString("  ").uppercase())
        )
        testSubject.onEvent(OnboardingEvent.SubmitPhrase)

        assertThat(state.step).isEqualTo(OnboardingStep.CATEGORIES)
        assertThat(store.saved).isEqualTo(phrase)
        assertThat(setup.stored.value.phraseConfirmed).isTrue()
        assertThat(state.joined).isTrue()
    }

    @Test
    fun aSeparateBackupForThisPhone_getsItsOwnFolderAndANewPhrase() {
        setup.backups["acc/Pvot Cloud"] = RecoveryPhrase.generate()
        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.CloudPicked("acc"))

        testSubject.onEvent(OnboardingEvent.StartSeparateBackup)

        assertThat(state.step).isEqualTo(OnboardingStep.PHRASE)
        assertThat(state.words.size).isEqualTo(12)
        assertThat(setup.stored.value.location)
            .isEqualTo(SavedLocation.Cloud("acc", "jane@murena.io", "Pvot Cloud (Phone)"))
    }

    @Test
    fun anAccountWithSeveralBackups_letsANewPhonePickOne() {
        val nord = RecoveryPhrase.generate()
        setup.backups["acc/Pvot Cloud"] = RecoveryPhrase.generate()
        setup.backups["acc/Pvot Cloud (Nord N10 5G)"] = nord
        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.CloudPicked("acc"))

        assertThat(state.step).isEqualTo(OnboardingStep.CHOOSE_BACKUP)
        assertThat(state.backups.map { (it as SavedLocation.Cloud).folder })
            .isEqualTo(listOf("Pvot Cloud", "Pvot Cloud (Nord N10 5G)"))

        testSubject.onEvent(
            OnboardingEvent.BackupPicked(
                SavedLocation.Cloud("acc", "jane@murena.io", "Pvot Cloud (Nord N10 5G)")
            )
        )
        assertThat(state.step).isEqualTo(OnboardingStep.EXISTING)
        testSubject.onEvent(OnboardingEvent.UseExistingBackup)
        testSubject.onEvent(OnboardingEvent.PhraseInput(nord.joinToString(" ")))
        testSubject.onEvent(OnboardingEvent.SubmitPhrase)

        assertThat(state.step).isEqualTo(OnboardingStep.CATEGORIES)
        assertThat(setup.stored.value.location)
            .isEqualTo(SavedLocation.Cloud("acc", "jane@murena.io", "Pvot Cloud (Nord N10 5G)"))
    }

    @Test
    fun anUnreachableLocation_staysOnTheLocationStep() {
        setup.reachable = false
        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.CloudPicked("acc"))

        assertThat(state.step).isEqualTo(OnboardingStep.LOCATION)
        assertThat(state.locationFailed).isTrue()
    }

    @Test
    fun choosingAFolderShowsANewPhrase() {
        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.LocationPicked(null))
        assertThat(state.step).isEqualTo(OnboardingStep.LOCATION)

        setup.refuse = true
        testSubject.onEvent(OnboardingEvent.LocationPicked("content://tree/denied"))
        assertThat(state.locationFailed).isTrue()

        setup.refuse = false
        testSubject.onEvent(OnboardingEvent.LocationPicked("content://tree/sandisk"))
        assertThat(state.step).isEqualTo(OnboardingStep.PHRASE)
        assertThat(state.locationName).isEqualTo("SanDisk")
        assertThat(RecoveryPhrase.isValid(state.words)).isTrue()
    }

    @Test
    fun wrongAnswersAreRejectedAndRightOnesSaveThePhrase() {
        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.LocationPicked("content://tree/sandisk"))
        val words = state.words
        testSubject.onEvent(OnboardingEvent.PhraseWritten)
        assertThat(state.questions).hasSize(3)
        state.questions.forEach { assertThat(it.options).contains(words[it.position]) }

        answer(correct = false)
        testSubject.onEvent(OnboardingEvent.CheckAnswers)
        assertThat(state.answersWrong).isTrue()
        assertThat(state.step).isEqualTo(OnboardingStep.CONFIRM)
        assertThat(store.saved).isNull()
        assertThat(state.allAnswered).isFalse()

        answer(correct = true)
        testSubject.onEvent(OnboardingEvent.CheckAnswers)
        assertThat(state.step).isEqualTo(OnboardingStep.CATEGORIES)
        assertThat(store.saved).isEqualTo(words)
        assertThat(setup.stored.value.phraseConfirmed).isTrue()
        assertThat(state.words).isEmpty()
    }

    @Test
    fun chosenCategoriesAreSaved() {
        testSubject.onEvent(OnboardingEvent.SetCategory(BackupCategory.MESSAGES, enabled = false))
        testSubject.onEvent(OnboardingEvent.SaveCategories)

        assertThat(state.step).isEqualTo(OnboardingStep.DONE)
        assertThat(setup.stored.value.categories)
            .isEqualTo(BackupCategory.entries.toSet() - BackupCategory.MESSAGES)
    }

    @Test
    fun questionsAskThreeDifferentPositionsWithFourChoices() {
        val words = RecoveryPhrase.generate()

        val questions = ConfirmQuestion.create(words, Random(1))

        assertThat(questions.map { it.position }.distinct()).hasSize(3)
        questions.forEach {
            assertThat(it.options.distinct()).hasSize(4)
            assertThat(it.options).contains(words[it.position])
        }
    }

    @Test
    fun aFolderWithTwoPhonesBackups_letsANewPhonePickOne() {
        setup.backups["usb"] = RecoveryPhrase.generate()
        setup.backups["usb/Pvot Cloud (Pixel 9)"] = RecoveryPhrase.generate()
        val shared = SavedLocation.Folder("usb", "SanDisk")
        val pixel9 = SavedLocation.Folder("usb", "SanDisk", "Pvot Cloud (Pixel 9)")

        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.LocationPicked("usb"))
        val listed = state.backups
        val listedStep = state.step
        testSubject.onEvent(OnboardingEvent.BackupPicked(pixel9))

        assertThat(listedStep).isEqualTo(OnboardingStep.CHOOSE_BACKUP)
        assertThat(listed).isEqualTo(listOf(shared, pixel9))
        assertThat(state.step).isEqualTo(OnboardingStep.EXISTING)
        assertThat(setup.stored.value.location).isEqualTo(pixel9)
    }

    @Test
    fun aFolderWithABackup_offersASeparateBackupForThisPhone() {
        setup.backups["usb"] = RecoveryPhrase.generate()

        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.LocationPicked("usb"))
        val existingStep = state.step
        testSubject.onEvent(OnboardingEvent.StartSeparateBackup)

        assertThat(existingStep).isEqualTo(OnboardingStep.EXISTING)
        assertThat(state.step).isEqualTo(OnboardingStep.PHRASE)
        assertThat(setup.stored.value.location)
            .isEqualTo(SavedLocation.Folder("usb", "SanDisk", "Pvot Cloud (Phone)"))
    }

    @Test
    fun aFolderHoldingOnlyAnotherPhonesBackup_offersIt() {
        setup.backups["usb/Pvot Cloud (Pixel 9)"] = RecoveryPhrase.generate()

        testSubject.onEvent(OnboardingEvent.Continue)
        testSubject.onEvent(OnboardingEvent.LocationPicked("usb"))

        assertThat(state.step).isEqualTo(OnboardingStep.CHOOSE_BACKUP)
        assertThat(state.backups)
            .isEqualTo(listOf(SavedLocation.Folder("usb", "SanDisk", "Pvot Cloud (Pixel 9)")))
    }
}
