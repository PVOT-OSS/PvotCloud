// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.PvotBottomSheet
import com.prauga.pvot.designsystem.components.PvotSheetItem
import org.prauga.cloud.R
import org.prauga.cloud.core.model.BackupOverview
import org.prauga.cloud.core.model.BackupSchedule

@Composable
internal fun FoldersRow(overview: BackupOverview, onEvent: (HomeEvent) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    FoldersSheet(
        visible = editing,
        overview = overview,
        onEvent = onEvent,
        onDismiss = { editing = false },
    )
    ValueRow(
        R.drawable.ic_t_folder,
        R.string.home_folders,
        if (overview.folders.isEmpty()) stringResource(R.string.home_value_none)
        else
            pluralStringResource(
                R.plurals.home_folders_count,
                overview.folders.size,
                overview.folders.size,
            ),
        onClick = { editing = true },
    )
}

@Composable
internal fun ScheduleRow(overview: BackupOverview, onEvent: (HomeEvent) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    ScheduleSheet(
        visible = choosing,
        current = overview.schedule,
        onChoose = {
            choosing = false
            onEvent(HomeEvent.SetSchedule(it))
        },
        onDismiss = { choosing = false },
    )
    ValueRow(
        R.drawable.ic_t_clock,
        R.string.home_schedule,
        stringResource(
            when (overview.schedule) {
                BackupSchedule.DAILY_WHILE_CHARGING -> R.string.home_schedule_daily
                BackupSchedule.MANUAL -> R.string.home_schedule_manual
            }
        ),
        onClick = { choosing = true },
    )
}

@Composable
internal fun ScheduleSheet(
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
                icon = { ChoiceIcon(chosen = schedule == current) },
                onClick = { onChoose(schedule) },
            )
        }
    }
}

/** Marks the chosen option of a sheet, and keeps the others lined up with it. */
@Composable
internal fun ChoiceIcon(chosen: Boolean) {
    Icon(
        painterResource(if (chosen) R.drawable.ic_t_check else R.drawable.ic_t_circle),
        contentDescription = null,
    )
}
