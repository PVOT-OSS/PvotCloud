// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

interface AccountClient {
    suspend fun profile(): ProviderResult<AccountProfile>

    suspend fun storageBreakdown(): ProviderResult<List<StorageItem>>

    suspend fun revoke(): ProviderResult<Unit>
}
