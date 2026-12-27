// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.onboarding

import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.SavedLocation

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val busy: Boolean = false,
    val locationName: String? = null,
    val locationFailed: Boolean = false,
    val chosen: SavedLocation? = null,
    val phraseInput: String = "",
    val phraseWrong: Boolean = false,
    val checkFailed: Boolean = false,
    val clouds: List<CloudChoice> = emptyList(),
    val backups: List<SavedLocation.Cloud> = emptyList(),
    val words: List<String> = emptyList(),
    val questions: List<ConfirmQuestion> = emptyList(),
    val answers: Map<Int, String> = emptyMap(),
    val answersWrong: Boolean = false,
    val categories: Set<BackupCategory> = BackupCategory.entries.toSet(),
    val moving: Boolean = false,
    val joined: Boolean = false,
    val previous: SavedLocation? = null,
) {
    val allAnswered: Boolean
        get() = questions.isNotEmpty() && questions.all { it.position in answers }
}
