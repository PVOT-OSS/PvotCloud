// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.permissions

import android.Manifest
import android.os.Build
import org.prauga.cloud.core.model.BackupCategory

/** What reading photos and videos for a backup needs, and the notification that reports it. */
internal fun mediaPermissions(): Array<String> =
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                Manifest.permission.ACCESS_MEDIA_LOCATION,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.ACCESS_MEDIA_LOCATION,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_MEDIA_LOCATION,
            )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

/** What a backup of [categories] needs: photos only when they are chosen, and so on. */
internal fun backupPermissions(categories: Collection<BackupCategory>): Array<String> {
    val needed = mutableListOf<String>()
    if (BackupCategory.PHOTOS in categories) needed += mediaPermissions()
    if (BackupCategory.CONTACTS in categories) needed += Manifest.permission.READ_CONTACTS
    if (BackupCategory.CALENDARS in categories) needed += Manifest.permission.READ_CALENDAR
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        needed += Manifest.permission.POST_NOTIFICATIONS
    }
    return needed.distinct().toTypedArray()
}
