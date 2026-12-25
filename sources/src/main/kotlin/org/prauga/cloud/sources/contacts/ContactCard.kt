// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources.contacts

/** One contact as written to a vCard; [type] values are vCard TYPE names such as CELL or WORK. */
data class ContactCard(
    val displayName: String,
    val givenName: String? = null,
    val familyName: String? = null,
    val middleName: String? = null,
    val prefix: String? = null,
    val suffix: String? = null,
    val nicknames: List<String> = emptyList(),
    val phones: List<Typed> = emptyList(),
    val emails: List<Typed> = emptyList(),
    val addresses: List<Typed> = emptyList(),
    val organization: String? = null,
    val title: String? = null,
    val birthday: String? = null,
    val websites: List<String> = emptyList(),
    val note: String? = null,
    val photoJpeg: ByteArray? = null,
) {
    data class Typed(val value: String, val type: String?)
}
