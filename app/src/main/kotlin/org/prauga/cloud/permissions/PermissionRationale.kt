// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.permissions

import android.Manifest
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.PvotDialog
import com.prauga.pvot.designsystem.components.PvotDialogAction
import com.prauga.pvot.designsystem.components.PvotDialogActionStyle
import org.prauga.cloud.R

/** Says why each permission in [request] is needed, before Android's own prompt. */
@Composable
internal fun PermissionRationale(request: PermissionRequest) {
    val reasons =
        request.pending.mapNotNull(::reasonFor).distinct().sortedBy(REASON_ORDER::indexOf).map {
            stringResource(it)
        }
    PvotDialog(
        visible = request.pending.isNotEmpty(),
        onDismissRequest = request.onSkip,
        title = stringResource(R.string.permissions_title),
        message =
            (listOf(stringResource(R.string.permissions_intro)) + reasons).joinToString("\n\n"),
    ) {
        PvotDialogAction(
            label = stringResource(R.string.permissions_continue),
            onClick = request.onContinue,
            style = PvotDialogActionStyle.Primary,
        )
        PvotDialogAction(
            label = stringResource(R.string.permissions_not_now),
            onClick = request.onSkip,
        )
    }
}

@StringRes
private fun reasonFor(permission: String): Int? =
    when (permission) {
        Manifest.permission.READ_CONTACTS -> R.string.permissions_contacts
        Manifest.permission.READ_CALENDAR -> R.string.permissions_calendars
        Manifest.permission.POST_NOTIFICATIONS -> R.string.permissions_notifications
        Manifest.permission.ACCESS_MEDIA_LOCATION -> R.string.permissions_location
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        Manifest.permission.READ_EXTERNAL_STORAGE -> R.string.permissions_photos
        else -> null
    }

private val REASON_ORDER =
    listOf(
        R.string.permissions_photos,
        R.string.permissions_location,
        R.string.permissions_contacts,
        R.string.permissions_calendars,
        R.string.permissions_notifications,
    )
