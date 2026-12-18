// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import java.io.IOException
import java.io.StringReader
import javax.xml.parsers.ParserConfigurationException
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

internal data class DavValue(val text: String, val names: List<String>, val hrefs: List<String>)

internal data class DavResponse(
    val href: String,
    val status: Int?,
    val properties: Map<String, DavValue>,
)

internal data class DavMultistatus(val responses: List<DavResponse>, val syncToken: String?) {
    companion object {
        fun parse(xml: String): DavMultistatus? {
            if (xml.contains("<!DOCTYPE", ignoreCase = true)) return null
            val handler = Handler()
            return try {
                SAXParserFactory.newInstance()
                    .apply { isNamespaceAware = true }
                    .newSAXParser()
                    .parse(InputSource(StringReader(xml)), handler)
                DavMultistatus(handler.responses, handler.syncToken)
            } catch (_: SAXException) {
                null
            } catch (_: IOException) {
                null
            } catch (_: ParserConfigurationException) {
                null
            }
        }
    }

    private class Handler : DefaultHandler() {
        val responses = mutableListOf<DavResponse>()
        var syncToken: String? = null
        private val path = ArrayDeque<String>()
        private val text = StringBuilder()
        private var href: String? = null
        private var responseStatus: Int? = null
        private var found = mutableMapOf<String, DavValue>()
        private var pending = mutableMapOf<String, DavValue>()
        private var propstatStatus: Int? = null
        private val names = mutableListOf<String>()
        private val hrefs = mutableListOf<String>()

        override fun resolveEntity(publicId: String?, systemId: String?): InputSource =
            InputSource(StringReader(""))

        override fun startElement(
            uri: String,
            localName: String,
            qName: String,
            attributes: Attributes,
        ) {
            val key = "{$uri}$localName"
            when (key) {
                RESPONSE -> {
                    href = null
                    responseStatus = null
                    found = mutableMapOf()
                }
                PROPSTAT -> {
                    pending = mutableMapOf()
                    propstatStatus = null
                }
            }
            val propDepth = path.size - path.lastIndexOf(PROP)
            if (PROP in path && propDepth == 1) {
                names.clear()
                hrefs.clear()
            } else if (PROP in path) {
                names += attributes.getValue("name") ?: localName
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
            val value = text.toString().trim()
            when {
                parent == PROP -> pending[key] = DavValue(value, names.toList(), hrefs.toList())
                key == HREF && PROP in path -> hrefs += value
                else -> endStructure(key, parent, value)
            }
            text.setLength(0)
        }

        private fun endStructure(key: String, parent: String?, value: String) {
            when {
                key == HREF && parent == RESPONSE -> href = value
                key == STATUS && parent == RESPONSE -> responseStatus = statusCode(value)
                key == STATUS && parent == PROPSTAT -> propstatStatus = statusCode(value)
                key == PROPSTAT && propstatStatus == HTTP_OK -> found.putAll(pending)
                key == RESPONSE -> href?.let { responses += DavResponse(it, responseStatus, found) }
                key == SYNC_TOKEN && parent == MULTISTATUS -> syncToken = value
            }
        }

        private fun statusCode(line: String): Int? = line.split(' ').getOrNull(1)?.toIntOrNull()
    }
}

private const val MULTISTATUS = "{DAV:}multistatus"
private const val RESPONSE = "{DAV:}response"
private const val PROPSTAT = "{DAV:}propstat"
private const val PROP = "{DAV:}prop"
private const val HREF = "{DAV:}href"
private const val STATUS = "{DAV:}status"
private const val SYNC_TOKEN = "{DAV:}sync-token"
private const val HTTP_OK = 200
