// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud.sdk.agent

import org.xmlpull.v1.XmlPullParser

/**
 * The app's Android backup rules (`data_extraction_rules.xml` or `backup_rules.xml`), applied to an
 * app data archive. As in Android, any include limits the backup to what is included, and excludes
 * then take paths back out.
 */
internal class BackupRules(private val includes: List<Rule>, private val excludes: List<Rule>) {

    internal data class Rule(val domain: String, val path: String) {
        fun covers(domain: String, path: String): Boolean =
            this.domain == domain &&
                (this.path.isEmpty() || path == this.path || path.startsWith(this.path + "/"))
    }

    fun keeps(domain: String, path: String): Boolean =
        (includes.isEmpty() || includes.any { it.covers(domain, path) }) &&
            excludes.none { it.covers(domain, path) }

    companion object {
        val NONE = BackupRules(emptyList(), emptyList())

        /** Maps an Android rule's domain and path to the archive's own domains. */
        fun rules(androidDomain: String, androidPath: String): List<Rule> {
            val path = androidPath.trim('/').removePrefix("./").let { if (it == ".") "" else it }
            return when (androidDomain) {
                "file" -> listOf(Rule(ArchiveDomain.FILE, path))
                "database" -> listOf(Rule(ArchiveDomain.DATABASE, path))
                "sharedpref" -> listOf(Rule(ArchiveDomain.SHARED_PREFS, path))
                "external" -> listOf(Rule(ArchiveDomain.EXTERNAL, path))
                "root" -> rootRules(path)
                "device_root" -> listOf(Rule(ArchiveDomain.DEVICE, path))
                "device_file" -> listOf(Rule(ArchiveDomain.DEVICE, join("files", path)))
                "device_database" -> listOf(Rule(ArchiveDomain.DEVICE, join("databases", path)))
                "device_sharedpref" ->
                    listOf(Rule(ArchiveDomain.DEVICE, join("shared_prefs", path)))
                else -> emptyList()
            }
        }

        /** Reads the `cloud-backup` part of extraction rules, or all of full backup content. */
        fun parse(parser: XmlPullParser): BackupRules {
            val reader = Reader()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> reader.start(parser)
                    XmlPullParser.END_TAG ->
                        if (parser.name == "cloud-backup") reader.counted = false
                }
                event = parser.next()
            }
            return BackupRules(reader.includes, reader.excludes)
        }

        private fun rootRules(path: String): List<Rule> {
            val top = path.substringBefore('/')
            val rest = path.substringAfter('/', "")
            return when (top) {
                "" ->
                    listOf(
                        Rule(ArchiveDomain.FILE, ""),
                        Rule(ArchiveDomain.DATABASE, ""),
                        Rule(ArchiveDomain.SHARED_PREFS, ""),
                        Rule(ArchiveDomain.ROOT, ""),
                    )
                "files" -> listOf(Rule(ArchiveDomain.FILE, rest))
                "databases" -> listOf(Rule(ArchiveDomain.DATABASE, rest))
                "shared_prefs" -> listOf(Rule(ArchiveDomain.SHARED_PREFS, rest))
                else -> listOf(Rule(ArchiveDomain.ROOT, path))
            }
        }

        private fun join(dir: String, path: String) = if (path.isEmpty()) dir else "$dir/$path"
    }

    private class Reader {
        val includes = mutableListOf<Rule>()
        val excludes = mutableListOf<Rule>()
        var counted = false

        fun start(parser: XmlPullParser) {
            when (parser.name) {
                "full-backup-content",
                "cloud-backup" -> counted = true
                "device-transfer",
                "cross-platform-transfer" -> counted = false
                "include" -> if (counted) includes += found(parser)
                "exclude" -> if (counted) excludes += found(parser)
            }
        }

        private fun found(parser: XmlPullParser): List<Rule> =
            rules(
                parser.getAttributeValue(null, "domain").orEmpty(),
                parser.getAttributeValue(null, "path").orEmpty(),
            )
    }
}
