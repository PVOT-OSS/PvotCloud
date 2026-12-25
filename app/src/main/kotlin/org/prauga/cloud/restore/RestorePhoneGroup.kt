// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.restore

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.components.list.PvotListRow
import org.prauga.cloud.R

/**
 * Everything a new phone needs from a snapshot, in order: its files, then contacts and calendars
 * for their apps to import, then app data, which each app restores from Apps.
 */
@Composable
internal fun RestorePhoneGroup(
    state: RestoreUiState,
    onEvent: (RestoreEvent) -> Unit,
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pickTarget =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) onEvent(RestoreEvent.RestoreAllTo(uri.toString()))
        }
    PvotListGroup(modifier, title = stringResource(R.string.restore_phone)) {
        if (state.items.any { it.path !in listOf("contacts", "calendars") }) {
            item {
                PvotListRow(
                    title = stringResource(R.string.restore_phone_files),
                    supportingText = stringResource(R.string.restore_phone_files_summary),
                    leading = { RowIcon(R.drawable.ic_t_folder) },
                    enabled = !state.restoring,
                    onClick = { pickTarget.launch(null) },
                )
            }
        }
        state.importable.forEach { file ->
            item {
                PvotListRow(
                    title = stringResource(R.string.restore_phone_import, file.name),
                    leading = {
                        RowIcon(
                            if (file.name.endsWith(".vcf")) R.drawable.ic_t_user
                            else R.drawable.ic_t_calendar
                        )
                    },
                    onClick = { onEvent(RestoreEvent.Import(file.path)) },
                )
            }
        }
        if (state.hasAppData) {
            item {
                PvotListRow(
                    title = stringResource(R.string.restore_phone_apps),
                    supportingText = stringResource(R.string.restore_phone_apps_summary),
                    leading = { RowIcon(R.drawable.ic_t_puzzle) },
                    onClick = onOpenApps,
                )
            }
        }
    }
}

@Composable
private fun RowIcon(res: Int) {
    Icon(painterResource(res), contentDescription = null, modifier = Modifier.size(24.dp))
}
