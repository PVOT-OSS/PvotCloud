// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

class AccountCredentials(
    val server: ServerAddress,
    val kind: ProviderKind,
    val loginName: String,
    val secret: String,
) {
    override fun equals(other: Any?): Boolean =
        other is AccountCredentials &&
            other.server == server &&
            other.kind == kind &&
            other.loginName == loginName &&
            other.secret == secret

    override fun hashCode(): Int = listOf(server, kind, loginName, secret).hashCode()

    override fun toString(): String = "AccountCredentials(server=$server, kind=$kind)"
}
