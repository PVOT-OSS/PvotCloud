// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import kotlinx.serialization.Serializable

@Serializable internal data class OcsEnvelope<T>(val ocs: OcsBody<T>)

@Serializable internal data class OcsBody<T>(val data: T)

@Serializable
internal data class OcsUserJson(
    val id: String? = null,
    val displayname: String? = null,
    val email: String? = null,
    val quota: OcsQuotaJson? = null,
)

@Serializable
internal data class OcsQuotaJson(
    val used: Long = 0,
    val total: Long? = null,
    val quota: Long? = null,
)
