// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import org.prauga.cloud.core.model.CloudProvider
import org.prauga.cloud.core.model.CloudResult
import org.prauga.cloud.core.model.CloudService
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.ServiceKind

internal inline fun <T, R> ProviderResult<T>.toCloudResult(transform: (T) -> R): CloudResult<R> =
    when (this) {
        is ProviderResult.Success -> CloudResult.Loaded(transform(value))
        ProviderResult.SignedOut -> CloudResult.SignedOut
        ProviderResult.Unreachable -> CloudResult.Unreachable
        is ProviderResult.Failed -> CloudResult.Failed
    }

internal fun ProviderKind.toModel(): CloudProvider =
    when (this) {
        ProviderKind.NEXTCLOUD -> CloudProvider.NEXTCLOUD
        ProviderKind.OWNCLOUD -> CloudProvider.OWNCLOUD
        ProviderKind.WEBDAV -> CloudProvider.WEBDAV
    }

internal fun ServiceKind.toModel(): CloudService =
    when (this) {
        ServiceKind.PHOTOS -> CloudService.PHOTOS
        ServiceKind.DOCUMENTS -> CloudService.DOCUMENTS
        ServiceKind.SPREADSHEETS -> CloudService.SPREADSHEETS
        ServiceKind.PRESENTATIONS -> CloudService.PRESENTATIONS
        ServiceKind.CONTACTS -> CloudService.CONTACTS
        ServiceKind.CALENDARS -> CloudService.CALENDARS
        ServiceKind.TASKS -> CloudService.TASKS
        ServiceKind.NOTES -> CloudService.NOTES
        ServiceKind.TRASH -> CloudService.TRASH
    }

internal fun CloudProvider.toKind(): ProviderKind =
    when (this) {
        CloudProvider.NEXTCLOUD -> ProviderKind.NEXTCLOUD
        CloudProvider.OWNCLOUD -> ProviderKind.OWNCLOUD
        CloudProvider.WEBDAV -> ProviderKind.WEBDAV
    }
