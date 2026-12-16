// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

data class DavResource(
    val href: String,
    val isCollection: Boolean,
    val properties: Map<String, String>,
) {
    operator fun get(property: DavProperty): String? = properties[property.key]
}
