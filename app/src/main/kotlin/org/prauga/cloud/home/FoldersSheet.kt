// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.PvotBottomSheet
import com.prauga.pvot.designsystem.components.PvotSheetItem
import org.prauga.cloud.R
import org.prauga.cloud.core.model.BackupOverview

/** The folders added to the backup: tap one to take it out, or add another. */
@Composable
internal fun FoldersSheet(
    visible: Boolean,
    overview: BackupOverview,
    onEvent: (HomeEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) onEvent(HomeEvent.AddFolder(uri.toString()))
        }
    PvotBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.home_folders),
    ) {
        overview.folders.forEach { folder ->
            PvotSheetItem(
                title = folder.name,
                subtitle = stringResource(R.string.home_folders_remove),
                icon = { Icon(painterResource(R.drawable.ic_t_folder), contentDescription = null) },
                onClick = { onEvent(HomeEvent.RemoveFolder(folder.uri)) },
            )
        }
        PvotSheetItem(
            title = stringResource(R.string.home_folders_add),
            subtitle = stringResource(R.string.home_folders_add_summary),
            icon = { Icon(painterResource(R.drawable.ic_t_folder), contentDescription = null) },
            onClick = { pick.launch(null) },
        )
    }
}
