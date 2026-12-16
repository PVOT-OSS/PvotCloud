// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.PvotStatus
import com.prauga.pvot.designsystem.components.PvotTileGrid
import org.prauga.cloud.R
import org.prauga.cloud.core.model.CloudService

@Composable
internal fun ServicesGrid(state: AccountUiState, host: String, modifier: Modifier = Modifier) {
    val services = state.services as? Loadable.Loaded ?: return
    val context = LocalContext.current
    val tiles =
        services.value.map { summary ->
            val look = summary.service.look()
            Triple(
                stringResource(look.title),
                if (summary.service == CloudService.TRASH) {
                    Formatter.formatShortFileSize(context, summary.bytes ?: 0)
                } else {
                    pluralStringResource(look.count, summary.items, summary.items)
                },
                look.icon,
            )
        }
    PvotTileGrid(
        title = stringResource(R.string.account_saved_to, host),
        status = PvotStatus.Good,
        modifier = modifier,
    ) {
        tiles.forEach { (title, value, icon) ->
            tile(
                title = title,
                value = value,
                icon = { Icon(painterResource(icon), contentDescription = null) },
            )
        }
    }
}

private data class ServiceLook(
    @StringRes val title: Int,
    @PluralsRes val count: Int,
    @DrawableRes val icon: Int,
)

private fun CloudService.look(): ServiceLook =
    when (this) {
        CloudService.PHOTOS ->
            ServiceLook(R.string.service_photos, R.plurals.service_items, R.drawable.ic_t_photo)
        CloudService.DOCUMENTS ->
            ServiceLook(
                R.string.service_documents,
                R.plurals.service_files,
                R.drawable.ic_t_file_text,
            )
        CloudService.SPREADSHEETS ->
            ServiceLook(
                R.string.service_spreadsheets,
                R.plurals.service_files,
                R.drawable.ic_t_table,
            )
        CloudService.PRESENTATIONS ->
            ServiceLook(
                R.string.service_presentations,
                R.plurals.service_files,
                R.drawable.ic_t_presentation,
            )
        CloudService.CONTACTS ->
            ServiceLook(R.string.service_contacts, R.plurals.service_contacts, R.drawable.ic_t_user)
        CloudService.CALENDARS ->
            ServiceLook(
                R.string.service_calendars,
                R.plurals.service_events,
                R.drawable.ic_t_calendar,
            )
        CloudService.TASKS ->
            ServiceLook(R.string.service_tasks, R.plurals.service_tasks, R.drawable.ic_t_list_check)
        CloudService.NOTES ->
            ServiceLook(R.string.service_notes, R.plurals.service_notes, R.drawable.ic_t_notes)
        CloudService.TRASH ->
            ServiceLook(R.string.service_trash, R.plurals.service_items, R.drawable.ic_t_trash)
    }
