// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import android.text.format.DateUtils
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.components.list.PvotSwitchRow
import org.prauga.cloud.R
import org.prauga.cloud.core.model.PhotoSync

@Composable
internal fun PhotosGroup(
    photos: PhotoSync,
    host: String,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val syncedAt = photos.syncedAt
    val summary =
        when {
            !photos.enabled -> stringResource(R.string.account_photos_off, host)
            syncedAt == null -> stringResource(R.string.account_photos_waiting)
            else ->
                stringResource(
                    R.string.account_photos_on,
                    photos.uploaded,
                    photos.total,
                    DateUtils.getRelativeTimeSpanString(syncedAt.toEpochMilli()).toString(),
                )
        }
    PvotListGroup(modifier, title = stringResource(R.string.account_sync_with, host)) {
        item {
            PvotSwitchRow(
                title = stringResource(R.string.service_photos),
                checked = photos.enabled,
                onCheckedChange = onChange,
                summary = summary,
                icon = { Icon(painterResource(R.drawable.ic_t_photo), contentDescription = null) },
            )
        }
    }
}
