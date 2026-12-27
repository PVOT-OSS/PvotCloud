// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.onboarding

import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.prauga.cloud.core.data.BackupSetupRepository
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.keys.RecoveryPhrase
import org.prauga.cloud.core.keys.RecoveryPhraseStore
import org.prauga.cloud.core.model.BackupCheck
import org.prauga.cloud.core.model.PhraseCheck
import org.prauga.cloud.core.model.SavedLocation

@HiltViewModel
class OnboardingViewModel
internal constructor(
    private val setup: BackupSetupRepository,
    private val phraseStore: RecoveryPhraseStore,
    accounts: CloudAccountRepository,
    private val random: Random,
) : ViewModel() {

    @Inject
    constructor(
        setup: BackupSetupRepository,
        phraseStore: RecoveryPhraseStore,
        accounts: CloudAccountRepository,
    ) : this(setup, phraseStore, accounts, Random.Default)

    private val mutableState = MutableStateFlow(OnboardingUiState())

    // The location check under way, so closing a move can stop it before putting the old one back.
    private var checking: Job? = null
    private val clouds =
        accounts.accounts.map { list ->
            list.map {
                CloudChoice(
                    it.id,
                    it.email ?: "${it.loginName} · ${it.server.toUri().host.orEmpty()}",
                )
            }
        }
    val state: StateFlow<OnboardingUiState> =
        combine(mutableState, clouds) { state, choices -> state.copy(clouds = choices) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, OnboardingUiState())

    fun onEvent(event: OnboardingEvent) {
        when (event) {
            OnboardingEvent.Start -> mutableState.value = OnboardingUiState()
            OnboardingEvent.StartMove,
            OnboardingEvent.Close -> onMoveEvent(event)
            OnboardingEvent.Continue ->
                mutableState.update { it.copy(step = OnboardingStep.LOCATION) }
            is OnboardingEvent.LocationPicked ->
                event.treeUri?.let { uri -> choose { setup.chooseLocation(uri) } }
            is OnboardingEvent.CloudPicked -> pickCloud(event.accountId)
            is OnboardingEvent.BackupPicked,
            OnboardingEvent.UseExistingBackup,
            OnboardingEvent.StartSeparateBackup,
            is OnboardingEvent.PhraseInput,
            OnboardingEvent.SubmitPhrase -> onExistingBackupEvent(event)
            OnboardingEvent.PhraseWritten ->
                mutableState.update {
                    it.copy(
                        step = OnboardingStep.CONFIRM,
                        questions = ConfirmQuestion.create(it.words, random),
                        answers = emptyMap(),
                        answersWrong = false,
                    )
                }
            is OnboardingEvent.Answer ->
                mutableState.update {
                    it.copy(
                        answers = it.answers + (event.position to event.word),
                        answersWrong = false,
                    )
                }
            OnboardingEvent.CheckAnswers -> checkAnswers()
            OnboardingEvent.ShowPhraseAgain ->
                mutableState.update { it.copy(step = OnboardingStep.PHRASE) }
            is OnboardingEvent.SetCategory ->
                mutableState.update {
                    it.copy(
                        categories =
                            if (event.enabled) it.categories + event.category
                            else it.categories - event.category
                    )
                }
            OnboardingEvent.SaveCategories -> saveCategories()
        }
    }

    private fun onExistingBackupEvent(event: OnboardingEvent) {
        when (event) {
            OnboardingEvent.UseExistingBackup ->
                mutableState.update {
                    it.copy(
                        step = OnboardingStep.ENTER_PHRASE,
                        phraseInput = "",
                        phraseWrong = false,
                    )
                }
            OnboardingEvent.StartSeparateBackup -> startSeparateBackup()
            is OnboardingEvent.BackupPicked -> {
                val chosen = mutableState.value.chosen as? SavedLocation.Cloud ?: return
                val location = chosen.copy(folder = event.folder)
                mutableState.update { it.copy(busy = true) }
                checking = viewModelScope.launch {
                    setup.useLocation(location)
                    arrive(location)
                }
            }
            is OnboardingEvent.PhraseInput ->
                mutableState.update {
                    it.copy(phraseInput = event.text, phraseWrong = false, checkFailed = false)
                }
            OnboardingEvent.SubmitPhrase -> submitPhrase()
            else -> Unit
        }
    }

    private fun choose(pick: suspend () -> SavedLocation?) {
        mutableState.update { it.copy(busy = true, locationFailed = false) }
        checking = viewModelScope.launch {
            val location = pick()
            if (location == null) {
                mutableState.update { it.copy(busy = false, locationFailed = true) }
            } else {
                arrive(location)
            }
        }
    }

    // Choosing a location saves it at once, so leaving a move half-way puts the old one back.
    private fun onMoveEvent(event: OnboardingEvent) {
        val current = mutableState.value
        val previous = current.previous
        when {
            event == OnboardingEvent.StartMove ->
                viewModelScope.launch {
                    mutableState.value =
                        OnboardingUiState(
                            step = OnboardingStep.LOCATION,
                            moving = true,
                            previous = setup.settings.first().location,
                        )
                }
            !current.moving || current.step == OnboardingStep.DONE || previous == null -> Unit
            // A pick is saved before its check ends, so put the old location back either way.
            else -> {
                val running = checking
                viewModelScope.launch {
                    running?.cancelAndJoin()
                    setup.useLocation(previous)
                    mutableState.update { it.copy(busy = false) }
                }
            }
        }
    }

    private suspend fun arriveMoving(location: SavedLocation) {
        val check = setup.findBackup(location)
        val stored = phraseStore.load()
        val opens =
            check == BackupCheck.FOUND &&
                stored != null &&
                setup.checkPhrase(location, stored) == PhraseCheck.OPENS
        mutableState.update {
            val moved = it.copy(busy = false, chosen = location, locationName = location.name)
            when {
                check == BackupCheck.UNREACHABLE -> it.copy(busy = false, locationFailed = true)
                check == BackupCheck.NONE || opens -> moved.copy(step = OnboardingStep.DONE)
                else -> moved.copy(step = OnboardingStep.EXISTING)
            }
        }
    }

    private suspend fun arrive(location: SavedLocation) {
        if (mutableState.value.moving) return arriveMoving(location)
        val check = setup.findBackup(location)
        mutableState.update {
            when (check) {
                BackupCheck.NONE ->
                    it.copy(
                        busy = false,
                        chosen = location,
                        locationName = location.name,
                        step = OnboardingStep.PHRASE,
                        words = RecoveryPhrase.generate(),
                    )
                BackupCheck.FOUND ->
                    it.copy(
                        busy = false,
                        chosen = location,
                        locationName = location.name,
                        step = OnboardingStep.EXISTING,
                    )
                BackupCheck.UNREACHABLE -> it.copy(busy = false, locationFailed = true)
            }
        }
    }

    // An account can hold the shared backup and phones' own; a new phone picks which to restore.
    private fun pickCloud(accountId: String) {
        mutableState.update { it.copy(busy = true, locationFailed = false) }
        checking = viewModelScope.launch {
            val location = setup.chooseCloud(accountId) as? SavedLocation.Cloud
            val backups =
                if (location == null || mutableState.value.moving) emptyList()
                else setup.cloudBackups(location)
            when {
                location == null ->
                    mutableState.update { it.copy(busy = false, locationFailed = true) }
                backups.size > 1 ->
                    mutableState.update {
                        it.copy(
                            busy = false,
                            chosen = location,
                            locationName = location.name,
                            backups = backups,
                            step = OnboardingStep.CHOOSE_BACKUP,
                        )
                    }
                else -> arrive(location)
            }
        }
    }

    private fun startSeparateBackup() {
        val chosen = mutableState.value.chosen as? SavedLocation.Cloud ?: return
        mutableState.update { it.copy(busy = true) }
        checking = viewModelScope.launch { arrive(setup.chooseSeparateBackup(chosen)) }
    }

    private fun submitPhrase() {
        val current = mutableState.value
        val location = current.chosen ?: return
        val words =
            current.phraseInput.trim().lowercase().split(WHITESPACE).filter(String::isNotEmpty)
        if (!RecoveryPhrase.isValid(words)) {
            mutableState.update { it.copy(phraseWrong = true) }
            return
        }
        mutableState.update { it.copy(busy = true, phraseWrong = false, checkFailed = false) }
        viewModelScope.launch {
            when (setup.checkPhrase(location, words)) {
                PhraseCheck.OPENS -> {
                    phraseStore.save(words)
                    setup.confirmPhrase()
                    mutableState.update {
                        it.copy(
                            busy = false,
                            step =
                                if (it.moving) OnboardingStep.DONE else OnboardingStep.CATEGORIES,
                            phraseInput = "",
                            joined = true,
                        )
                    }
                }
                PhraseCheck.WRONG ->
                    mutableState.update { it.copy(busy = false, phraseWrong = true) }
                PhraseCheck.UNREACHABLE ->
                    mutableState.update { it.copy(busy = false, checkFailed = true) }
            }
        }
    }

    private fun checkAnswers() {
        val current = mutableState.value
        val correct =
            current.questions.all { current.answers[it.position] == current.words[it.position] }
        if (!correct) {
            mutableState.update { it.copy(answersWrong = true, answers = emptyMap()) }
            return
        }
        mutableState.update { it.copy(busy = true) }
        viewModelScope.launch {
            phraseStore.save(current.words)
            setup.confirmPhrase()
            mutableState.update {
                it.copy(
                    busy = false,
                    step = OnboardingStep.CATEGORIES,
                    words = emptyList(),
                    questions = emptyList(),
                    answers = emptyMap(),
                )
            }
        }
    }

    private fun saveCategories() {
        val categories = mutableState.value.categories
        mutableState.update { it.copy(busy = true) }
        viewModelScope.launch {
            setup.setCategories(categories)
            mutableState.update { it.copy(busy = false, step = OnboardingStep.DONE) }
        }
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}
