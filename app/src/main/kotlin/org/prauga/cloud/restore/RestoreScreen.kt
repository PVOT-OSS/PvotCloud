// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.restore

import android.content.ActivityNotFoundException
import android.content.Intent
import android.text.format.DateUtils
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prauga.pvot.coreui.PvotEmptyContent
import com.prauga.pvot.coreui.PvotErrorContent
import com.prauga.pvot.coreui.PvotLoadingContent
import com.prauga.pvot.designsystem.components.PvotDialog
import com.prauga.pvot.designsystem.components.PvotDialogAction
import com.prauga.pvot.designsystem.components.PvotDialogActionStyle
import com.prauga.pvot.designsystem.components.PvotScreen
import com.prauga.pvot.designsystem.components.button.PvotButton
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.components.list.PvotListRow
import com.prauga.pvot.designsystem.navigation.PvotTopBar
import com.prauga.pvot.designsystem.theme.PvotSpacing
import kotlinx.coroutines.flow.Flow
import org.prauga.cloud.R
import org.prauga.cloud.core.model.BrowseItem
import org.prauga.cloud.core.model.RestoreOpen

@Composable
fun RestoreScreen(
    onBack: () -> Unit,
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RestoreViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ImportEffects(viewModel.effect)
    val back = {
        if (state.snapshot == null && !state.restoring) onBack()
        else viewModel.onEvent(RestoreEvent.Back)
    }
    BackHandler(enabled = state.snapshot != null || state.restoring, onBack = back)
    val pickTarget =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) viewModel.onEvent(RestoreEvent.RestoreTo(uri.toString()))
        }
    Column(modifier.fillMaxSize()) {
        PvotTopBar(title = title(state), onBack = back)
        RestoreBody(state, viewModel::onEvent, onOpenApps, Modifier.weight(1f))
        if (state.snapshot != null && state.selected.isNotEmpty()) {
            PvotButton(
                text =
                    if (state.restoring) {
                        pluralStringResource(
                            R.plurals.restore_restoring,
                            state.restored,
                            state.restored,
                        )
                    } else {
                        pluralStringResource(
                            R.plurals.restore_action,
                            state.selected.size,
                            state.selected.size,
                        )
                    },
                onClick = { pickTarget.launch(null) },
                enabled = !state.restoring,
                modifier = Modifier.fillMaxWidth().padding(PvotSpacing.L),
            )
        }
    }
    val summary = state.summary
    PvotDialog(
        visible = summary != null,
        onDismissRequest = { viewModel.onEvent(RestoreEvent.DismissSummary) },
        title = stringResource(R.string.restore_done_title),
        message =
            summary?.let {
                if (it.failed == 0) {
                    pluralStringResource(R.plurals.restore_done, it.restored, it.restored)
                } else {
                    stringResource(R.string.restore_done_with_failures, it.restored, it.failed)
                }
            },
    ) {
        PvotDialogAction(
            label = stringResource(R.string.restore_ok),
            style = PvotDialogActionStyle.Primary,
            onClick = { viewModel.onEvent(RestoreEvent.DismissSummary) },
        )
    }
}

@Composable
private fun title(state: RestoreUiState): String =
    when {
        state.snapshot == null -> stringResource(R.string.restore_title)
        state.path.isEmpty() -> snapshotLabel(state.snapshot.time.toEpochMilli())
        else -> state.path.substringAfterLast('/')
    }

@Composable
private fun RestoreBody(
    state: RestoreUiState,
    onEvent: (RestoreEvent) -> Unit,
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val failure = state.failure
    when {
        state.loading -> PvotLoadingContent(modifier)
        failure != null ->
            PvotErrorContent(
                title = stringResource(R.string.restore_failed_title),
                message =
                    stringResource(
                        when (failure) {
                            RestoreOpen.NOT_SET_UP -> R.string.restore_failed_not_set_up
                            RestoreOpen.WRONG_PHRASE -> R.string.restore_failed_phrase
                            RestoreOpen.UNREACHABLE,
                            RestoreOpen.OPENED -> R.string.restore_failed_unreachable
                        }
                    ),
                onRetry = { onEvent(RestoreEvent.Retry) },
                modifier = modifier,
            )
        state.snapshot == null -> SnapshotList(state, onEvent, modifier)
        state.items.isEmpty() ->
            PvotEmptyContent(
                stringResource(
                    if (state.path.isEmpty()) R.string.restore_only_apps
                    else R.string.restore_empty_folder
                ),
                modifier,
            )
        else -> FolderList(state, onEvent, onOpenApps, modifier)
    }
}

@Composable
private fun SnapshotList(
    state: RestoreUiState,
    onEvent: (RestoreEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.snapshots.isEmpty()) {
        PvotEmptyContent(stringResource(R.string.restore_no_snapshots), modifier)
        return
    }
    PvotScreen(modifier.fillMaxSize()) {
        item {
            PvotListGroup(
                Modifier.fillMaxWidth(),
                title = stringResource(R.string.restore_snapshots),
            ) {
                state.snapshots.forEach { snapshot ->
                    item {
                        PvotListRow(
                            title = snapshotLabel(snapshot.time.toEpochMilli()),
                            supportingText = snapshot.hostname,
                            leading = { RowIcon(R.drawable.ic_t_clock) },
                            onClick = { onEvent(RestoreEvent.OpenSnapshot(snapshot.id)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderList(
    state: RestoreUiState,
    onEvent: (RestoreEvent) -> Unit,
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    PvotScreen(modifier.fillMaxSize()) {
        if (state.path.isEmpty()) {
            item { RestorePhoneGroup(state, onEvent, onOpenApps, Modifier.fillMaxWidth()) }
        }
        item {
            PvotListGroup(Modifier.fillMaxWidth()) {
                state.items.forEach { entry ->
                    item {
                        val chosen = entry.path in state.selected
                        PvotListRow(
                            title = entry.name,
                            supportingText =
                                when {
                                    entry.isDirectory -> null
                                    importable(entry) -> stringResource(R.string.restore_tap_import)
                                    else -> Formatter.formatShortFileSize(context, entry.size)
                                },
                            leading = { RowIcon(icon(entry)) },
                            trailing =
                                if (chosen) {
                                    { RowIcon(R.drawable.ic_t_check) }
                                } else {
                                    null
                                },
                            selected = chosen,
                            onClick = {
                                when {
                                    entry.isDirectory ->
                                        onEvent(RestoreEvent.OpenFolder(entry.path))
                                    importable(entry) -> onEvent(RestoreEvent.Import(entry.path))
                                    else -> onEvent(RestoreEvent.Toggle(entry.path))
                                }
                            },
                            onLongClick = { onEvent(RestoreEvent.Toggle(entry.path)) },
                        )
                    }
                }
            }
        }
    }
}

private fun importable(entry: BrowseItem): Boolean = mimeType(entry.name) != null

private fun mimeType(name: String): String? =
    when (name.substringAfterLast('.', "").lowercase()) {
        "vcf" -> "text/x-vcard"
        "ics" -> "text/calendar"
        else -> null
    }

@Composable
private fun ImportEffects(effects: Flow<RestoreEffect>) {
    val context = LocalContext.current
    val failed = stringResource(R.string.restore_import_failed)
    val noApp = stringResource(R.string.restore_import_no_app)
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                RestoreEffect.ImportFailed ->
                    Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
                is RestoreEffect.Open -> {
                    val uri =
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.import",
                            effect.file,
                        )
                    val view =
                        Intent(Intent.ACTION_VIEW)
                            .setDataAndType(uri, mimeType(effect.file.name))
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    try {
                        context.startActivity(view)
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, noApp, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}

private fun icon(entry: BrowseItem): Int =
    if (entry.isDirectory) R.drawable.ic_t_folder else R.drawable.ic_t_file

@Composable
private fun RowIcon(res: Int) {
    Icon(painterResource(res), contentDescription = null, modifier = Modifier.size(24.dp))
}

@Composable
private fun snapshotLabel(millis: Long): String =
    DateUtils.formatDateTime(
        LocalContext.current,
        millis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR,
    )
