// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.repo.prune

import org.prauga.cloud.repo.FileType
import org.prauga.cloud.repo.Id
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.index.MasterIndex
import org.prauga.cloud.repo.pack.BlobType
import org.prauga.cloud.repo.snapshot.Snapshots
import org.prauga.cloud.repo.tree.Tree

/**
 * Deletes packs that no snapshot uses any more. Packs that are only partly used are kept whole;
 * nothing is repacked. The new index is written before the old index files and the packs are
 * deleted, so an interruption leaves at worst unindexed packs, which the next backup re-indexes.
 *
 * Run it only when nothing else writes to the repository at the same time: a backup running
 * elsewhere may be about to use blobs that look unused here.
 */
class Prune(private val repository: Repository, private val index: MasterIndex) {

    fun run(): PruneResult {
        val used = usedBlobs()
        val unused =
            index.packIds.filter { pack ->
                index.blobsIn(pack).orEmpty().none { Key(it.type, it.id) in used }
            }
        if (unused.isEmpty()) return PruneResult(removedPacks = 0, keptPacks = index.packIds.size)
        val kept = MasterIndex.empty()
        (index.packIds - unused.toSet()).forEach { pack ->
            kept.addPack(pack, index.blobsIn(pack).orEmpty())
        }
        val oldIndexFiles = repository.list(FileType.INDEX)
        kept.save(repository)
        oldIndexFiles.forEach { repository.delete(FileType.INDEX, it) }
        unused.forEach { repository.delete(FileType.PACK, it.hex) }
        return PruneResult(removedPacks = unused.size, keptPacks = kept.packIds.size)
    }

    private data class Key(val type: BlobType, val id: Id)

    private fun usedBlobs(): Set<Key> {
        val used = HashSet<Key>()
        val pending = ArrayDeque<Id>()
        Snapshots(repository).list().forEach { pending += it.snapshot.tree }
        while (pending.isNotEmpty()) {
            val tree = pending.removeFirst()
            val location = index.lookup(BlobType.TREE, tree)
            if (used.add(Key(BlobType.TREE, tree)) && location != null) {
                Tree.decode(repository.readBlob(location.packId, location.blob)).nodes.forEach {
                    node ->
                    node.content?.forEach { used += Key(BlobType.DATA, it) }
                    node.subtree?.let(pending::addLast)
                }
            }
        }
        return used
    }
}

data class PruneResult(val removedPacks: Int, val keptPacks: Int)
