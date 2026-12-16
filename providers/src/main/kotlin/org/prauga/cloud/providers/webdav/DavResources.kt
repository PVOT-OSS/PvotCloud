// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import okhttp3.HttpUrl

internal fun DavResource.isAt(base: HttpUrl, url: HttpUrl): Boolean =
    base.resolve(href)?.pathSegments?.filter(String::isNotEmpty) ==
        url.pathSegments.filter(String::isNotEmpty)

internal fun DavResource.bytes(): Long =
    ((this[DavProperty.OC_SIZE] ?: this[DavProperty.QUOTA_USED] ?: this[DavProperty.CONTENT_LENGTH])
            ?.toLongOrNull() ?: 0)
        .coerceAtLeast(0)

internal fun DavResource.tokens(property: DavProperty): List<String> =
    this[property].orEmpty().split(',')
