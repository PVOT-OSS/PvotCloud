// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.onboarding

import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.prauga.cloud.core.data.BackupSetupRepository
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.keys.RecoveryPhrase
import org.prauga.cloud.core.keys.RecoveryPhraseStore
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
            OnboardingEvent.Continue ->
                mutableState.update { it.copy(step = OnboardingStep.LOCATION) }
            is OnboardingEvent.LocationPicked ->
                event.treeUri?.let { uri -> choose { setup.chooseLocation(uri) } }
            is OnboardingEvent.CloudPicked -> choose { setup.chooseCloud(event.accountId) }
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

    private fun choose(pick: suspend () -> SavedLocation?) {
        mutableState.update { it.copy(busy = true, locationFailed = false) }
        viewModelScope.launch {
            val location = pick()
            mutableState.update {
                if (location == null) {
                    it.copy(busy = false, locationFailed = true)
                } else {
                    it.copy(
                        busy = false,
                        locationName = location.name,
                        step = OnboardingStep.PHRASE,
                        words = RecoveryPhrase.generate(),
                    )
                }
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
}
