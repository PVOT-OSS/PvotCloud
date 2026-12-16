// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import kotlinx.serialization.Serializable

@Serializable internal data class LoginFlowStartJson(val poll: PollJson, val login: String)

@Serializable internal data class PollJson(val token: String, val endpoint: String)

@Serializable
internal data class LoginFlowGrantJson(
    val server: String,
    val loginName: String,
    val appPassword: String,
)
