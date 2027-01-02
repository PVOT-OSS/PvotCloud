// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.onboarding

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.prauga.pvot.designsystem.components.PvotOnboardingSheet
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.components.list.PvotListRow
import com.prauga.pvot.designsystem.components.textfield.PvotTextField
import org.prauga.cloud.R
import org.prauga.cloud.core.model.SavedLocation

@Composable
internal fun ExistingBackupSheet(
    state: OnboardingUiState,
    visible: Boolean,
    onEvent: (OnboardingEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cloud = state.chosen is SavedLocation.Cloud
    PvotOnboardingSheet(
        visible = visible,
        title = stringResource(R.string.onboarding_existing_title),
        message =
            stringResource(
                if (cloud) R.string.onboarding_existing_message_cloud
                else R.string.onboarding_existing_message_folder,
                state.locationName.orEmpty(),
            ),
        icon = { StepIcon(R.drawable.ic_t_restore) },
        primaryActionLabel = stringResource(R.string.onboarding_existing_enter),
        onPrimaryAction = { onEvent(OnboardingEvent.UseExistingBackup) },
        primaryActionEnabled = !state.busy,
        secondaryActionLabel = stringResource(R.string.onboarding_existing_separate),
        onSecondaryAction =
            if (state.busy) null else ({ onEvent(OnboardingEvent.StartSeparateBackup) }),
        onDismissRequest = onClose,
        modifier = modifier,
    ) {
        when {
            state.busy -> Notice(stringResource(R.string.onboarding_checking), error = false)
            state.locationFailed ->
                Notice(stringResource(R.string.onboarding_location_failed), error = true)
        }
    }
}

/** The account holds several backups: pick the one to restore, or start this phone's own. */
@Composable
internal fun ChooseBackupSheet(
    state: OnboardingUiState,
    visible: Boolean,
    onEvent: (OnboardingEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PvotOnboardingSheet(
        visible = visible,
        title = stringResource(R.string.onboarding_choose_backup_title),
        message =
            stringResource(R.string.onboarding_choose_backup_message, state.locationName.orEmpty()),
        icon = { StepIcon(R.drawable.ic_t_restore) },
        primaryActionLabel = stringResource(R.string.onboarding_choose_backup_new),
        onPrimaryAction = { onEvent(OnboardingEvent.StartSeparateBackup) },
        primaryActionEnabled = !state.busy,
        onDismissRequest = onClose,
        modifier = modifier,
    ) {
        PvotListGroup(Modifier.fillMaxWidth()) {
            state.backups.forEach { backup ->
                item {
                    PvotListRow(
                        title = backupLabel(backup),
                        leading = {
                            Icon(
                                painterResource(R.drawable.ic_t_restore),
                                contentDescription = null,
                            )
                        },
                        enabled = !state.busy,
                        onClick = { onEvent(OnboardingEvent.BackupPicked(backup)) },
                    )
                }
            }
        }
    }
}

/** "Pvot Cloud (Nord N10 5G)" reads as the phone's name; the shared folder as the shared backup. */
@Composable
private fun backupLabel(backup: SavedLocation): String {
    val folder =
        when (backup) {
            is SavedLocation.Cloud -> backup.folder
            is SavedLocation.Folder -> backup.folder
        }
    return if (folder == null || !SavedLocation.isPhoneFolder(folder)) {
        stringResource(R.string.onboarding_choose_backup_shared)
    } else {
        folder.removePrefix("${SavedLocation.SHARED_FOLDER} (").removeSuffix(")")
    }
}

@Composable
internal fun EnterPhraseSheet(
    state: OnboardingUiState,
    visible: Boolean,
    onEvent: (OnboardingEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PvotOnboardingSheet(
        visible = visible,
        title = stringResource(R.string.onboarding_enter_title),
        message = stringResource(R.string.onboarding_enter_message),
        icon = { StepIcon(R.drawable.ic_t_key) },
        primaryActionLabel = stringResource(R.string.onboarding_enter_open),
        onPrimaryAction = { onEvent(OnboardingEvent.SubmitPhrase) },
        primaryActionEnabled = !state.busy && state.phraseInput.isNotBlank(),
        secure = true,
        onDismissRequest = onClose,
        modifier = modifier,
    ) {
        PvotTextField(
            value = state.phraseInput,
            onValueChange = { onEvent(OnboardingEvent.PhraseInput(it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.onboarding_enter_hint),
            isError = state.phraseWrong,
            minLines = PHRASE_LINES,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
        )
        if (state.phraseWrong) Notice(stringResource(R.string.onboarding_enter_wrong), error = true)
        if (state.checkFailed)
            Notice(stringResource(R.string.onboarding_enter_failed), error = true)
    }
}

private const val PHRASE_LINES = 3
