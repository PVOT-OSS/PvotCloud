// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import android.os.Build
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prauga.pvot.coreui.PvotErrorContent
import com.prauga.pvot.coreui.UiState
import com.prauga.pvot.designsystem.components.PvotScreen
import com.prauga.pvot.designsystem.components.PvotScreenDefaults
import com.prauga.pvot.designsystem.components.PvotScreenScaffold
import com.prauga.pvot.designsystem.components.button.PvotButton
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.navigation.PvotTopBar
import com.prauga.pvot.designsystem.navigation.rememberPvotTopBarCompact
import com.prauga.pvot.designsystem.theme.PvotSpacing
import java.time.Instant
import org.prauga.cloud.R
import org.prauga.cloud.common.DelayedLoading
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupOverview
import org.prauga.cloud.core.model.VerifyOutcome
import org.prauga.cloud.onboarding.OnboardingFlow
import org.prauga.cloud.permissions.PermissionRationale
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
    val backUpNow = { askThenBackUp.ask(backupPermissions(included(state))) }
    HomeContent(
        state = state,
        onEvent = viewModel::onEvent,
        onSetUp = { settingUp = true },
        onBackUpNow = backUpNow,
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
        onRestore = {
            settingUp = false
            moving = false
            onOpenRestore()
        },
        onClose = {
            settingUp = false
            moving = false
        },
        onBackUpNow = {
            settingUp = false
            backUpNow()
        },
    )
    PermissionRationale(askThenBackUp)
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
        UiState.Loading -> DelayedLoading(modifier.fillMaxSize())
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
    HomeFrame(modifier.fillMaxSize()) {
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
        item { StatusCard(overview, running, Modifier.fillMaxWidth()) }
        if (!setUp) {
            item { WideButton(stringResource(R.string.home_set_up), onSetUp) }
        } else if (running == null) {
            item { WideButton(stringResource(R.string.home_back_up_now), onBackUpNow) }
        }
        item { ContentsGrid(overview, onEvent, actions.onOpenApps) }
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
            SettingsGroup(overview, actions, onEvent, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun WideButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PvotButton(text = text, onClick = onClick, modifier = modifier.fillMaxWidth())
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
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PvotListGroup(modifier) {
        item {
            ValueRow(
                R.drawable.ic_t_folder,
                R.string.home_location,
                overview.location?.name ?: stringResource(R.string.home_value_not_chosen),
                onClick = if (overview.recoveryPhraseSaved) actions.onChangeLocation else null,
            )
        }
        item { ScheduleRow(overview, onEvent) }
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

/** Home's frame: the app's large title over the phone's name, folding into a bar on scroll. */
@Composable
private fun HomeFrame(modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    val state = rememberLazyListState()
    val compact = rememberPvotTopBarCompact(state)
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    PvotScreenScaffold(
        modifier = modifier,
        // Frosting Home's long list cost about 4 ms a frame on mid-range phones; the bar stays
        // opaque.
        sampleContent = false,
        topBar = {
            PvotTopBar(
                title = stringResource(R.string.app_name),
                subtitle = Build.MODEL,
                compact = compact,
            )
        },
    ) { padding ->
        PvotScreen(
            state = state,
            contentPadding =
                PvotScreenDefaults.contentPadding(
                    top = padding.calculateTopPadding() + PvotSpacing.S,
                    bottom = bottom + PvotSpacing.L,
                ),
            content = content,
        )
    }
}

private fun included(state: UiState<HomeData>): List<BackupCategory> =
    (state as? UiState.Success)
        ?.data
        ?.overview
        ?.categories
        .orEmpty()
        .filter { it.included }
        .map { it.category }
