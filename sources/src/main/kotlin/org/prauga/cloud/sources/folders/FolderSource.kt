// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources.folders

import java.io.InputStream
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import org.prauga.cloud.repo.source.SourceDirectory
import org.prauga.cloud.repo.source.SourceEntry
import org.prauga.cloud.repo.source.SourceFile
import org.prauga.cloud.sources.GeneratedDirectory
import org.prauga.cloud.storage.DocumentEntry
import org.prauga.cloud.storage.DocumentTree

/**
 * The folders the user chose, each read through its document tree, under `folders/`. Documents in
 * [skip] are left out, so a chosen folder that holds the backup itself doesn't copy it into itself.
 * [tally] counts the files as the backup lists them.
 */
object FolderSource {
    private const val ROOT_NAME = "folders"

    fun tree(
        folders: List<Pair<String, DocumentTree>>,
        skip: Set<String> = emptySet(),
        tally: FolderTally = FolderTally(),
    ): SourceDirectory {
        val taken = mutableSetOf<String>()
        return GeneratedDirectory(
            ROOT_NAME,
            folders
                .filter { (_, tree) -> tree.rootId !in skip }
                .map { (name, tree) ->
                    Folder(
                        unique(name, taken),
                        Walk(tree, skip, tally),
                        tree.rootId,
                        OffsetDateTime.now(),
                    )
                },
        )
    }

    private fun unique(name: String, taken: MutableSet<String>): String {
        var candidate = name
        var n = 2
        while (!taken.add(candidate)) candidate = "$name ($n)".also { n++ }
        return candidate
    }

    private fun time(millis: Long): OffsetDateTime =
        Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC)

    private class Walk(val tree: DocumentTree, val skip: Set<String>, val tally: FolderTally)

    private class Folder(
        override val name: String,
        private val walk: Walk,
        private val id: String,
        override val modTime: OffsetDateTime,
    ) : SourceDirectory {
        override fun children(): List<SourceEntry> =
            walk.tree.children(id).filter { it.id !in walk.skip }.map { entry -> entry(entry) }

        private fun entry(entry: DocumentEntry): SourceEntry =
            if (entry.isDirectory) {
                Folder(entry.name, walk, entry.id, time(entry.lastModified))
            } else {
                walk.tally.add(entry.size)
                Document(entry, walk.tree)
            }
    }

    private class Document(private val entry: DocumentEntry, private val tree: DocumentTree) :
        SourceFile {
        override val name: String = entry.name
        override val modTime: OffsetDateTime = time(entry.lastModified)
        override val size: Long? = entry.size.takeIf { entry.lastModified > 0 }

        override fun open(): InputStream = tree.openInput(entry.id)
    }
}
