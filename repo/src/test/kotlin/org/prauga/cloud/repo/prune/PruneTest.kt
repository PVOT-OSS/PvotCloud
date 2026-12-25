// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.repo.prune

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.prauga.cloud.repo.FileType
import org.prauga.cloud.repo.InMemoryBackend
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.ZstdCompressor
import org.prauga.cloud.repo.backup.Backup
import org.prauga.cloud.repo.check.Check
import org.prauga.cloud.repo.crypto.KdfParams
import org.prauga.cloud.repo.index.MasterIndex
import org.prauga.cloud.repo.restore.Restore
import org.prauga.cloud.repo.snapshot.Snapshots
import org.prauga.cloud.repo.source.MemoryDirectory
import org.prauga.cloud.repo.source.MemoryFile
import org.prauga.cloud.repo.tree.NodeType

class PruneTest {
    private val backend = InMemoryBackend()

    init {
        Repository.create(
            backend,
            ZstdCompressor(),
            PASSWORD,
            "phone",
            "user",
            KdfParams(1024, 8, 1),
        )
    }

    private fun open() = Repository.open(backend, ZstdCompressor(), PASSWORD)

    private fun backup(vararg files: MemoryFile) {
        val repository = open()
        Backup(repository, MasterIndex.load(repository), packSize = PACK_SIZE)
            .run(MemoryDirectory("root", files.toList()), "phone", listOf("/"))
    }

    @Test
    fun removesPacksOnlyForgottenSnapshotsUsed() {
        val old = Random(1).nextBytes(2 * 1024 * 1024)
        val kept = Random(2).nextBytes(1024 * 1024)
        backup(MemoryFile("old.bin", old))
        backup(MemoryFile("kept.bin", kept))
        val repository = open()
        val snapshots = Snapshots(repository)
        snapshots.delete(snapshots.list().first().id)
        val packsBefore = repository.list(FileType.PACK).size

        val result = Prune(repository, MasterIndex.load(repository)).run()

        val reopened = open()
        val index = MasterIndex.load(reopened)
        assertTrue(result.removedPacks > 0)
        assertEquals(packsBefore - result.removedPacks, reopened.list(FileType.PACK).size)
        assertEquals(reopened.list(FileType.PACK).size, index.packIds.size)
        assertTrue(Check(reopened, index).run().problems.isEmpty())
        val restore = Restore(reopened, index)
        val file =
            restore.entries(Snapshots(reopened).list().single().snapshot.tree).single {
                it.node.type == NodeType.FILE
            }
        assertTrue(kept.contentEquals(restore.open(file.node).readBytes()))
    }

    @Test
    fun leavesARepositoryWithNothingUnusedAlone() {
        backup(MemoryFile("a.bin", Random(3).nextBytes(512 * 1024)))
        val repository = open()
        val indexFiles = repository.list(FileType.INDEX)

        val result = Prune(repository, MasterIndex.load(repository)).run()

        assertEquals(0, result.removedPacks)
        assertEquals(indexFiles, repository.list(FileType.INDEX))
    }

    private companion object {
        const val PASSWORD = "phrase"
        const val PACK_SIZE = 256 * 1024
    }
}
