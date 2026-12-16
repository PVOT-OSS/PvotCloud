// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import kotlinx.serialization.Serializable

@Serializable
internal data class StatusJson(
    val installed: Boolean = false,
    val maintenance: Boolean = false,
    val versionstring: String? = null,
    val productname: String? = null,
    val extendedSupport: Boolean? = null,
)
