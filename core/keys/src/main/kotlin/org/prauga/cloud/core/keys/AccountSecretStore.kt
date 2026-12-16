// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.keys

interface AccountSecretStore {
    suspend fun save(accountId: String, secret: String)

    suspend fun load(accountId: String): String?

    suspend fun delete(accountId: String)
}
