// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prauga.pvot.coreui.PvotErrorContent
import com.prauga.pvot.coreui.PvotLoadingContent
import com.prauga.pvot.coreui.UiState
import com.prauga.pvot.designsystem.components.PvotBottomSheet
import com.prauga.pvot.designsystem.components.PvotScreen
import com.prauga.pvot.designsystem.components.PvotSheetItem
import com.prauga.pvot.designsystem.components.PvotStatus
import com.prauga.pvot.designsystem.components.PvotTileGrid
import com.prauga.pvot.designsystem.components.button.PvotButton
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.theme.PvotSpacing
import java.time.Instant
import org.prauga.cloud.R
import org.prauga.cloud.core.model.BackupOverview
import org.prauga.cloud.core.model.BackupSchedule
import org.prauga.cloud.core.model.VerifyOutcome
import org.prauga.cloud.onboarding.OnboardingFlow
import org.prauga.cloud.permissions.backupPermissions
import org.prauga.cloud.permissions.rememberPermissionRequest

@Composable
fun HomeScreen(
    onOpenApps: () -> Unit,
    onOpenRestore: () -> Unit,
    onAddAccount: () -> Unit,
    onOpenAccount: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val revealed by viewModel.revealedPhrase.collectAsStateWithLifecycle()
    var settingUp by rememberSaveable { mutableStateOf(false) }
    var moving by rememberSaveable { mutableStateOf(false) }
    val askThenBackUp = rememberPermissionRequest { viewModel.onEvent(HomeEvent.BackUpNow) }
    val revealPhrase = rememberDeviceCheck { viewModel.onEvent(HomeEvent.RevealPhrase) }
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(HomeEvent.RefreshAccounts)
        onPauseOrDispose {}
    }
    HomeContent(
        state = state,
        onEvent = viewModel::onEvent,
        onSetUp = { settingUp = true },
        onBackUpNow = {
            val chosen =
                (state as? UiState.Success)?.data?.overview?.categories.orEmpty().map {
                    it.category
                }
            askThenBackUp(backupPermissions(chosen))
        },
        actions =
            HomeActions(
                onOpenApps = onOpenApps,
                onOpenRestore = onOpenRestore,
                onAddAccount = onAddAccount,
                onOpenAccount = onOpenAccount,
                onChangeLocation = { moving = true },
                onRevealPhrase = revealPhrase,
            ),
        modifier = modifier,
    )
    OnboardingFlow(
        visible = settingUp || moving,
        moving = moving,
        onClose = {
            settingUp = false
            moving = false
        },
    )
    PhraseSheet(
        phrase = revealed?.joinToString(" "),
        onDismiss = { viewModel.onEvent(HomeEvent.HidePhrase) },
    )
}

@Composable
private fun HomeContent(
    state: UiState<HomeData>,
    onEvent: (HomeEvent) -> Unit,
    onSetUp: () -> Unit,
    onBackUpNow: () -> Unit,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    when (state) {
        UiState.Loading -> PvotLoadingContent(modifier)
        is UiState.Error ->
            PvotErrorContent(
                title = stringResource(R.string.home_error_title),
                message = stringResource(R.string.home_error_message),
                onRetry = { onEvent(HomeEvent.Retry) },
                modifier = modifier,
            )
        is UiState.Success ->
            Overview(
                data = state.data,
                onEvent = onEvent,
                onSetUp = onSetUp,
                onBackUpNow = onBackUpNow,
                actions = actions,
                modifier = modifier,
            )
    }
}

@Composable
private fun Overview(
    data: HomeData,
    onEvent: (HomeEvent) -> Unit,
    onSetUp: () -> Unit,
    onBackUpNow: () -> Unit,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val overview = data.overview
    val running = data.running
    val accounts = data.accounts
    val setUp = overview.location != null && overview.recoveryPhraseSaved
    PvotScreen(modifier.fillMaxSize()) {
        item { Header(Modifier.fillMaxWidth()) }
        if (accounts.isEmpty()) {
            item { AddAccountGroup(actions.onAddAccount, Modifier.fillMaxWidth()) }
        }
        accounts.forEach { summary ->
            item(key = summary.account.id) {
                AccountCard(
                    summary = summary,
                    onClick = { actions.onOpenAccount(summary.account.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item { StorageCard(overview, Modifier.fillMaxWidth()) }
        item { StatusCard(overview, running, Modifier.fillMaxWidth()) }
        if (!setUp) {
            item { WideButton(stringResource(R.string.home_set_up), onSetUp) }
        } else if (running == null) {
            item { WideButton(stringResource(R.string.home_back_up_now), onBackUpNow) }
        }
        item { ContentsGrid(overview) }
        item {
            SecurityGroup(
                data,
                { onEvent(HomeEvent.Verify) },
                actions.onRevealPhrase,
                actions.onOpenRestore,
                Modifier.fillMaxWidth(),
            )
        }
        item {
            SettingsGroup(
                overview,
                actions,
                { onEvent(HomeEvent.SetSchedule(it)) },
                Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WideButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PvotButton(text = text, onClick = onClick, modifier = modifier.fillMaxWidth())
}

@Composable
private fun ContentsGrid(overview: BackupOverview, modifier: Modifier = Modifier) {
    val tiles = overview.categories.map { status -> tileFor(status) }
    PvotTileGrid(
        title =
            stringResource(
                if (overview.lastBackup == null) R.string.home_contents_planned
                else R.string.home_contents_saved
            ),
        status = if (overview.lastBackup == null) PvotStatus.Neutral else PvotStatus.Good,
        modifier = modifier,
    ) {
        tiles.forEach { tile ->
            tile(
                title = tile.title,
                value = tile.value,
                icon = { Icon(painterResource(tile.icon), contentDescription = null) },
            )
        }
    }
}

@Composable
private fun SecurityGroup(
    data: HomeData,
    onVerify: () -> Unit,
    onRevealPhrase: () -> Unit,
    onOpenRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overview = data.overview
    val setUp = overview.location != null && overview.recoveryPhraseSaved
    PvotListGroup(modifier) {
        item {
            ValueRow(
                R.drawable.ic_t_key,
                R.string.home_recovery_phrase,
                stringResource(
                    if (overview.recoveryPhraseSaved) R.string.home_value_show
                    else R.string.home_value_not_set
                ),
                onClick = if (overview.recoveryPhraseSaved) onRevealPhrase else null,
            )
        }
        item {
            ValueRow(
                R.drawable.ic_t_shield_check,
                R.string.home_verify,
                verifyText(data.verify, overview.lastVerified),
                onClick = if (setUp && !data.verify.running) onVerify else null,
            )
        }
        if (overview.lastBackup != null) {
            item {
                ValueRow(
                    R.drawable.ic_t_restore,
                    R.string.home_restore,
                    "",
                    onClick = onOpenRestore,
                )
            }
        }
        item {
            ValueRow(
                R.drawable.ic_t_lock,
                R.string.home_encryption,
                stringResource(R.string.home_value_always_on),
            )
        }
    }
}

@Composable
private fun verifyText(verify: VerifyState, lastVerified: Instant?): String =
    if (verify.running) stringResource(R.string.home_verify_running)
    else
        when (verify.outcome) {
            null,
            VerifyOutcome.VERIFIED -> verifiedText(lastVerified)
            VerifyOutcome.PROBLEMS_FOUND -> stringResource(R.string.home_verify_problems)
            VerifyOutcome.NOT_SET_UP -> stringResource(R.string.home_value_not_set)
            VerifyOutcome.LOCATION_UNAVAILABLE -> stringResource(R.string.home_verify_unreachable)
            VerifyOutcome.ACCOUNT_SIGNED_OUT -> stringResource(R.string.home_verify_signed_out)
            VerifyOutcome.WRONG_PHRASE -> stringResource(R.string.home_verify_wrong_phrase)
        }

@Composable
private fun SettingsGroup(
    overview: BackupOverview,
    actions: HomeActions,
    onSetSchedule: (BackupSchedule) -> Unit,
    modifier: Modifier = Modifier,
) {
    var choosingSchedule by rememberSaveable { mutableStateOf(false) }
    ScheduleSheet(
        visible = choosingSchedule,
        current = overview.schedule,
        onChoose = {
            choosingSchedule = false
            onSetSchedule(it)
        },
        onDismiss = { choosingSchedule = false },
    )
    PvotListGroup(modifier) {
        item {
            ValueRow(
                R.drawable.ic_t_folder,
                R.string.home_location,
                overview.location?.name ?: stringResource(R.string.home_value_not_chosen),
                onClick = if (overview.recoveryPhraseSaved) actions.onChangeLocation else null,
            )
        }
        item {
            ValueRow(
                R.drawable.ic_t_clock,
                R.string.home_schedule,
                stringResource(
                    when (overview.schedule) {
                        BackupSchedule.DAILY_WHILE_CHARGING -> R.string.home_schedule_daily
                        BackupSchedule.MANUAL -> R.string.home_schedule_manual
                    }
                ),
                onClick = { choosingSchedule = true },
            )
        }
        item {
            ValueRow(
                R.drawable.ic_t_puzzle,
                R.string.home_connected_apps,
                if (overview.connectedApps == 0) stringResource(R.string.home_value_none)
                else
                    pluralStringResource(
                        R.plurals.home_apps,
                        overview.connectedApps,
                        overview.connectedApps,
                    ),
                onClick = actions.onOpenApps,
            )
        }
    }
}

@Composable
private fun AddAccountGroup(onAddAccount: () -> Unit, modifier: Modifier = Modifier) {
    PvotListGroup(modifier) {
        item {
            ValueRow(
                R.drawable.ic_t_cloud,
                R.string.home_cloud_account,
                stringResource(R.string.home_cloud_account_add),
                onClick = onAddAccount,
            )
        }
    }
}

@Composable
private fun Header(modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = PvotSpacing.S, vertical = PvotSpacing.M)) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = Build.MODEL,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScheduleSheet(
    visible: Boolean,
    current: BackupSchedule,
    onChoose: (BackupSchedule) -> Unit,
    onDismiss: () -> Unit,
) {
    PvotBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.home_schedule),
    ) {
        BackupSchedule.entries.forEach { schedule ->
            PvotSheetItem(
                title =
                    stringResource(
                        when (schedule) {
                            BackupSchedule.DAILY_WHILE_CHARGING -> R.string.home_schedule_daily
                            BackupSchedule.MANUAL -> R.string.home_schedule_manual
                        }
                    ),
                subtitle =
                    stringResource(
                        when (schedule) {
                            BackupSchedule.DAILY_WHILE_CHARGING ->
                                R.string.home_schedule_daily_summary
                            BackupSchedule.MANUAL -> R.string.home_schedule_manual_summary
                        }
                    ),
                icon =
                    if (schedule == current) {
                        { Icon(painterResource(R.drawable.ic_t_check), contentDescription = null) }
                    } else {
                        null
                    },
                onClick = { onChoose(schedule) },
            )
        }
    }
}
