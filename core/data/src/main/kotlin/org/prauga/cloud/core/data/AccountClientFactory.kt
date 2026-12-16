// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import javax.inject.Inject
import okhttp3.OkHttpClient
import org.prauga.cloud.providers.AccountClient
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.nextcloud.OcsAccountClient
import org.prauga.cloud.providers.webdav.WebDavAccountClient

class AccountClientFactory @Inject constructor(private val client: OkHttpClient) {
    fun create(credentials: AccountCredentials): AccountClient =
        when (credentials.kind) {
            ProviderKind.NEXTCLOUD,
            ProviderKind.OWNCLOUD -> OcsAccountClient(credentials, client)
            ProviderKind.WEBDAV -> WebDavAccountClient(credentials, client)
        }
}
