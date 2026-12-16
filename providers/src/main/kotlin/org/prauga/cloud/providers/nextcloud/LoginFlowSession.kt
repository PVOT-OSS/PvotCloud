// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import okhttp3.HttpUrl
import org.prauga.cloud.providers.ServerAddress

class LoginFlowSession
internal constructor(
    val server: ServerAddress,
    val loginUrl: HttpUrl,
    internal val pollUrl: HttpUrl,
    internal val token: String,
) {
    override fun toString(): String = "LoginFlowSession(server=$server)"
}
