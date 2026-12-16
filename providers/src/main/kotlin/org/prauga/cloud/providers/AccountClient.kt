// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import org.prauga.cloud.repo.Backend

interface AccountClient {
    suspend fun profile(): ProviderResult<AccountProfile>

    suspend fun storageBreakdown(): ProviderResult<List<StorageItem>>

    suspend fun services(): ProviderResult<List<ServiceSummary>>

    suspend fun backupBackend(folder: String): ProviderResult<Backend>

    suspend fun filesFolder(folder: String): ProviderResult<RemoteFolder>

    suspend fun revoke(): ProviderResult<Unit>
}
