// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources.folders

import org.junit.Assert.assertEquals
import org.junit.Test
import org.prauga.cloud.repo.source.SourceDirectory
import org.prauga.cloud.storage.DocumentEntry
import org.prauga.cloud.storage.DocumentTree

class FolderSourceTest {

    private class FakeTree(
        override val rootId: String,
        private val dirs: Map<String, List<String>>,
    ) : DocumentTree {
        override fun children(directoryId: String) =
            dirs[directoryId].orEmpty().map {
                DocumentEntry(
                    id = it,
                    name = it.substringAfterLast('/'),
                    isDirectory = it in dirs,
                    size = 10,
                )
            }

        override fun createDirectory(parentId: String, name: String) = error("read only")

        override fun createFile(parentId: String, name: String) = error("read only")

        override fun write(documentId: String, data: ByteArray) = error("read only")

        override fun read(documentId: String) = ByteArray(0)

        override fun rename(documentId: String, name: String) = error("read only")

        override fun delete(documentId: String) = error("read only")
    }

    private fun SourceDirectory.names(): List<String> = children().map { it.name }

    private val documents =
        FakeTree(
            "Documents",
            mapOf(
                "Documents" to listOf("Documents/Backups", "Documents/Work", "Documents/a.txt"),
                "Documents/Backups" to listOf("Documents/Backups/config"),
                "Documents/Work" to listOf("Documents/Work/b.txt"),
            ),
        )

    @Test
    fun theBackupFolderInsideAChosenFolderIsLeftOut() {
        val root =
            FolderSource.tree(listOf("Documents" to documents), skip = setOf("Documents/Backups"))

        val folder = root.children().single() as SourceDirectory
        assertEquals(listOf("Work", "a.txt"), folder.names())
    }

    @Test
    fun aChosenFolderThatIsTheBackupFolderIsLeftOut() {
        val root = FolderSource.tree(listOf("Documents" to documents), skip = setOf("Documents"))

        assertEquals(emptyList<String>(), root.names())
    }

    @Test
    fun everythingIsKeptWithNothingToSkip() {
        val folder = FolderSource.tree(listOf("Documents" to documents)).children().single()

        assertEquals(listOf("Backups", "Work", "a.txt"), (folder as SourceDirectory).names())
    }

    @Test
    fun theTallyCountsTheFilesTheBackupLists() {
        val tally = FolderTally()
        val folder =
            FolderSource.tree(
                    listOf("Documents" to documents),
                    skip = setOf("Documents/Backups"),
                    tally,
                )
                .children()
                .single() as SourceDirectory

        folder.children().filterIsInstance<SourceDirectory>().forEach { it.children() }

        assertEquals(2, tally.files)
        assertEquals(20L, tally.bytes)
    }
}
