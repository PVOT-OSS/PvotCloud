// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import android.text.format.Formatter
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.PvotBottomSheet
import com.prauga.pvot.designsystem.components.PvotSheetItem
import com.prauga.pvot.designsystem.components.PvotStatus
import com.prauga.pvot.designsystem.components.PvotTileGrid
import com.prauga.pvot.designsystem.theme.PvotSpacing
import org.prauga.cloud.R
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupOverview
import org.prauga.cloud.core.model.CategoryStatus

/** What the backup holds, one tile per kind; tapping a tile opens its sheet. */
@Composable
internal fun ContentsGrid(
    overview: BackupOverview,
    onEvent: (HomeEvent) -> Unit,
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf<BackupCategory?>(null) }
    var choosingFolders by rememberSaveable { mutableStateOf(false) }
    val backedUp = overview.lastBackup != null
    val noneChosen =
        setOfNotNull(
            BackupCategory.APPS.takeIf { overview.connectedApps == 0 },
            BackupCategory.FOLDERS.takeIf { overview.folders.isEmpty() },
        )
    val tiles =
        overview.categories.map { status ->
            status to tileFor(status, backedUp, status.category in noneChosen)
        }
    PvotTileGrid(
        title =
            stringResource(
                if (overview.lastBackup == null) R.string.home_contents_planned
                else R.string.home_contents_saved
            ),
        status = if (overview.lastBackup == null) PvotStatus.Neutral else PvotStatus.Good,
        modifier = modifier,
    ) {
        tiles.forEach { (status, tile) ->
            tile(
                title = tile.title,
                value = tile.value,
                icon = { Icon(painterResource(tile.icon), contentDescription = null) },
                onClick =
                    if (status.category.available) {
                        { open = status.category }
                    } else {
                        null
                    },
            )
        }
    }
    CategorySheet(
        status = overview.categories.firstOrNull { it.category == open },
        backedUp = backedUp,
        noneChosen = open in noneChosen,
        onEvent = onEvent,
        onChoose = { category ->
            open = null
            if (category == BackupCategory.APPS) onOpenApps() else choosingFolders = true
        },
        onDismiss = { open = null },
    )
    FoldersSheet(
        visible = choosingFolders,
        overview = overview,
        onEvent = onEvent,
        onDismiss = { choosingFolders = false },
    )
}

@Composable
private fun CategorySheet(
    status: CategoryStatus?,
    backedUp: Boolean,
    noneChosen: Boolean,
    onEvent: (HomeEvent) -> Unit,
    onChoose: (BackupCategory) -> Unit,
    onDismiss: () -> Unit,
) {
    var shown by remember { mutableStateOf(status) }
    if (status != null) shown = status
    val current = shown ?: return
    val tile = tileFor(current, backedUp, noneChosen)
    PvotBottomSheet(visible = status != null, onDismissRequest = onDismiss, title = tile.title) {
        Text(
            text = aboutText(current.category) + "\n\n" + savedText(current, backedUp, noneChosen),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier.fillMaxWidth()
                    .padding(horizontal = PvotSpacing.S)
                    .padding(bottom = PvotSpacing.M),
        )
        listOf(true, false).forEach { included ->
            PvotSheetItem(
                title =
                    stringResource(
                        if (included) R.string.category_include else R.string.category_exclude
                    ),
                subtitle =
                    stringResource(
                        if (included) R.string.category_include_summary
                        else R.string.category_exclude_summary
                    ),
                icon = { ChoiceIcon(chosen = included == current.included) },
                onClick = { onEvent(HomeEvent.SetIncluded(current.category, included)) },
            )
        }
        val choose =
            when (current.category) {
                BackupCategory.APPS -> R.string.category_choose_apps
                BackupCategory.FOLDERS -> R.string.category_choose_folders
                else -> null
            }
        if (choose != null) {
            PvotSheetItem(
                title = stringResource(choose),
                icon = { Icon(painterResource(tile.icon), contentDescription = null) },
                onClick = { onChoose(current.category) },
            )
        }
    }
}

@Composable
private fun aboutText(category: BackupCategory): String =
    stringResource(
        when (category) {
            BackupCategory.PHOTOS -> R.string.category_about_photos
            BackupCategory.CONTACTS -> R.string.category_about_contacts
            BackupCategory.CALENDARS -> R.string.category_about_calendars
            BackupCategory.APPS -> R.string.category_about_apps
            BackupCategory.FOLDERS -> R.string.category_about_folders
            BackupCategory.MESSAGES -> R.string.home_value_coming_soon
        }
    )

@Composable
private fun savedText(status: CategoryStatus, backedUp: Boolean, noneChosen: Boolean): String {
    val items =
        status.items
            ?: return stringResource(
                when {
                    noneChosen -> R.string.category_none_chosen
                    backedUp && status.included -> R.string.category_skipped
                    else -> R.string.category_not_saved
                }
            )
    val count = pluralStringResource(R.plurals.home_items, items, items)
    val bytes = status.bytes
    return if (bytes != null && bytes > 0) {
        stringResource(
            R.string.category_saved_size,
            count,
            Formatter.formatShortFileSize(LocalContext.current, bytes),
        )
    } else {
        stringResource(R.string.category_saved, count)
    }
}
