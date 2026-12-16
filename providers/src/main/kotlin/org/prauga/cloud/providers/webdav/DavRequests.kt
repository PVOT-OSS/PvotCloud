// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

internal fun searchBody(
    scope: String,
    contentTypes: List<String>,
    properties: List<DavProperty>,
): String {
    val prefixes = prefixes(properties)
    val dav = prefixes.getValue(DavProperty.DAV)
    val likes =
        contentTypes.joinToString("") {
            "<$dav:like><$dav:prop><$dav:getcontenttype/></$dav:prop><$dav:literal>${escape(it)}</$dav:literal></$dav:like>"
        }
    val where = if (contentTypes.size > 1) "<$dav:or>$likes</$dav:or>" else likes
    return "<?xml version=\"1.0\" encoding=\"utf-8\"?><$dav:searchrequest ${declarations(prefixes)}><$dav:basicsearch>" +
        "<$dav:select><$dav:prop>${props(properties, prefixes)}</$dav:prop></$dav:select>" +
        "<$dav:from><$dav:scope><$dav:href>${escape(scope)}</$dav:href><$dav:depth>infinity</$dav:depth></$dav:scope></$dav:from>" +
        "<$dav:where>$where</$dav:where><$dav:orderby/></$dav:basicsearch></$dav:searchrequest>"
}

private fun prefixes(properties: List<DavProperty>): Map<String, String> =
    (properties.map { it.namespace } + DavProperty.DAV).distinct().withIndex().associate {
        (index, namespace) ->
        namespace to "n$index"
    }

private fun declarations(prefixes: Map<String, String>): String =
    prefixes.entries.joinToString(" ") { (namespace, prefix) -> "xmlns:$prefix=\"$namespace\"" }

private fun props(properties: List<DavProperty>, prefixes: Map<String, String>): String =
    properties.joinToString("") { "<${prefixes.getValue(it.namespace)}:${it.name}/>" }

private fun escape(text: String): String =
    text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

internal fun propfindBody(properties: List<DavProperty>): String {
    val prefixes = prefixes(properties)
    val dav = prefixes.getValue(DavProperty.DAV)
    return "<?xml version=\"1.0\" encoding=\"utf-8\"?><$dav:propfind ${declarations(prefixes)}>" +
        "<$dav:prop>${props(properties, prefixes)}</$dav:prop></$dav:propfind>"
}
