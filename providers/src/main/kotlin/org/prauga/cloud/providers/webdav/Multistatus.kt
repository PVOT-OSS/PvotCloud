// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import java.io.IOException
import java.io.StringReader
import javax.xml.parsers.ParserConfigurationException
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

internal object Multistatus {

    fun parse(xml: String): List<DavResource>? {
        if (xml.contains("<!DOCTYPE", ignoreCase = true)) return null
        val handler = Handler()
        return try {
            SAXParserFactory.newInstance()
                .apply { isNamespaceAware = true }
                .newSAXParser()
                .parse(InputSource(StringReader(xml)), handler)
            handler.responses
        } catch (_: SAXException) {
            null
        } catch (_: IOException) {
            null
        } catch (_: ParserConfigurationException) {
            null
        }
    }

    private class Handler : DefaultHandler() {
        val responses = mutableListOf<DavResource>()
        private val path = ArrayDeque<String>()
        private val text = StringBuilder()
        private var href: String? = null
        private var collection = false
        private var found = mutableMapOf<String, String>()
        private var pending = mutableMapOf<String, String>()
        private var pendingCollection = false
        private var status: String? = null
        private val tokens = mutableListOf<String>()

        override fun resolveEntity(publicId: String?, systemId: String?): InputSource =
            InputSource(StringReader(""))

        override fun startElement(
            uri: String,
            localName: String,
            qName: String,
            attributes: Attributes,
        ) {
            val key = "{$uri}$localName"
            when {
                key == RESPONSE -> {
                    href = null
                    collection = false
                    found = mutableMapOf()
                }
                key == PROPSTAT -> {
                    pending = mutableMapOf()
                    pendingCollection = false
                    status = null
                }
                key == COLLECTION && path.lastOrNull() == RESOURCE_TYPE -> pendingCollection = true
            }
            if (path.size >= 2 && path[path.size - 2] == PROP) {
                tokens += attributes.getValue("name") ?: localName
            } else if (path.lastOrNull() == PROP) {
                tokens.clear()
            }
            path.addLast(key)
            text.setLength(0)
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            text.append(ch, start, length)
        }

        override fun endElement(uri: String, localName: String, qName: String) {
            val key = path.removeLast()
            val parent = path.lastOrNull()
            when {
                key == HREF && parent == RESPONSE -> href = text.toString().trim()
                key == STATUS && parent == PROPSTAT -> status = text.toString().trim()
                parent == PROP ->
                    pending[key] = text.toString().trim().ifEmpty { tokens.joinToString(",") }
                key == PROPSTAT && status?.split(' ')?.getOrNull(1) == "200" -> {
                    found.putAll(pending)
                    collection = collection || pendingCollection
                }
                key == RESPONSE -> href?.let { responses += DavResource(it, collection, found) }
            }
            text.setLength(0)
        }
    }

    private const val RESPONSE = "{DAV:}response"
    private const val PROPSTAT = "{DAV:}propstat"
    private const val PROP = "{DAV:}prop"
    private const val HREF = "{DAV:}href"
    private const val STATUS = "{DAV:}status"
    private const val RESOURCE_TYPE = "{DAV:}resourcetype"
    private const val COLLECTION = "{DAV:}collection"
}
