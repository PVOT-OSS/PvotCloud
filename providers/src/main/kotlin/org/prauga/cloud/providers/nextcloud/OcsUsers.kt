// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import kotlinx.serialization.SerializationException
import org.prauga.cloud.providers.AccountProfile
import org.prauga.cloud.providers.StorageUsage
import org.prauga.cloud.providers.lenientJson

internal fun decodeUser(body: String): OcsUserJson? =
    try {
        lenientJson.decodeFromString<OcsEnvelope<OcsUserJson>>(body).ocs.data
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

internal fun OcsUserJson.toProfile(): AccountProfile {
    val limited = quota?.quota?.let { it >= 0 } ?: false
    return AccountProfile(
        displayName = displayname?.takeIf(String::isNotBlank),
        email = email?.takeIf(String::isNotBlank),
        storage =
            StorageUsage(
                usedBytes = quota?.used ?: 0,
                totalBytes = quota?.total?.takeIf { limited },
            ),
    )
}
