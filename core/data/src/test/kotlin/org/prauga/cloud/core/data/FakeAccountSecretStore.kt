// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import org.prauga.cloud.core.keys.AccountSecretStore

class FakeAccountSecretStore : AccountSecretStore {
    val secrets = mutableMapOf<String, String>()

    override suspend fun save(accountId: String, secret: String) {
        secrets[accountId] = secret
    }

    override suspend fun load(accountId: String): String? = secrets[accountId]

    override suspend fun delete(accountId: String) {
        secrets.remove(accountId)
    }
}
