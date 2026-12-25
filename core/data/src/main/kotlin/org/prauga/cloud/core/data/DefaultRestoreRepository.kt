// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.prauga.cloud.core.datastore.BackupSettingsDataSource
import org.prauga.cloud.core.keys.RecoveryPhraseStore
import org.prauga.cloud.core.model.BrowseItem
import org.prauga.cloud.core.model.RestoreOpen
import org.prauga.cloud.core.model.RestoreSummary
import org.prauga.cloud.core.model.SnapshotInfo
import org.prauga.cloud.repo.Id
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.RepositoryException
import org.prauga.cloud.repo.ZstdCompressor
import org.prauga.cloud.repo.index.MasterIndex
import org.prauga.cloud.repo.restore.Restore
import org.prauga.cloud.repo.snapshot.Snapshots
import org.prauga.cloud.repo.tree.Node
import org.prauga.cloud.repo.tree.NodeType
import org.prauga.cloud.sdk.host.AppBackup
import org.prauga.cloud.storage.DocumentTree
import org.prauga.cloud.storage.SafDocumentTree

class DefaultRestoreRepository
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val settings: BackupSettingsDataSource,
    private val phraseStore: RecoveryPhraseStore,
    private val backends: BackupBackends,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : RestoreRepository {

    private var repository: Repository? = null
    private var restore: Restore? = null
    private var trees: Map<String, Id> = emptyMap()

    override suspend fun open(): RestoreOpen =
        withContext(ioDispatcher) {
            val location = settings.settings.first().location
            val words = phraseStore.load()
            if (location == null || words == null) return@withContext RestoreOpen.NOT_SET_UP
            try {
                val backend =
                    backends.forLocation(location) ?: return@withContext RestoreOpen.UNREACHABLE
                val opened = Repository.open(backend, ZstdCompressor(), words.joinToString(" "))
                repository = opened
                restore = Restore(opened, MasterIndex.load(opened))
                RestoreOpen.OPENED
            } catch (_: RepositoryException.WrongPassword) {
                RestoreOpen.WRONG_PHRASE
            } catch (_: RepositoryException) {
                RestoreOpen.UNREACHABLE
            } catch (_: IOException) {
                RestoreOpen.UNREACHABLE
            } catch (_: SecurityException) {
                RestoreOpen.UNREACHABLE
            }
        }

    override suspend fun snapshots(): List<SnapshotInfo> =
        withContext(ioDispatcher) {
            val opened = repository ?: return@withContext emptyList()
            val entries = Snapshots(opened).list().asReversed()
            trees = entries.associate { it.id.hex to it.snapshot.tree }
            entries.map {
                SnapshotInfo(
                    it.id.hex,
                    it.snapshot.time.toInstant(),
                    it.snapshot.hostname.orEmpty(),
                )
            }
        }

    override suspend fun children(snapshotId: String, path: String): List<BrowseItem> =
        withContext(ioDispatcher) {
            val reader = restore ?: return@withContext emptyList()
            val tree = trees[snapshotId] ?: return@withContext emptyList()
            reader
                .list(tree, path)
                .orEmpty()
                .filter { path.isNotEmpty() || it.name != AppBackup.APPS }
                .filter { it.type == NodeType.DIR || it.type == NodeType.FILE }
                .map {
                    BrowseItem(
                        name = it.name,
                        path = if (path.isEmpty()) it.name else "$path/${it.name}",
                        isDirectory = it.type == NodeType.DIR,
                        size = it.size,
                    )
                }
                .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
        }

    override suspend fun restore(
        snapshotId: String,
        paths: Set<String>,
        targetTreeUri: String,
        onProgress: (restored: Int) -> Unit,
    ): RestoreSummary =
        withContext(ioDispatcher) {
            val reader = restore ?: return@withContext RestoreSummary(0, paths.size)
            val tree = trees[snapshotId] ?: return@withContext RestoreSummary(0, paths.size)
            val target = SafDocumentTree(context.contentResolver, Uri.parse(targetTreeUri))
            val copier = Copier(reader, target, onProgress)
            paths.forEach { path ->
                val parent = path.substringBeforeLast('/', "")
                val node =
                    reader.list(tree, parent)?.firstOrNull {
                        it.name == path.substringAfterLast('/')
                    }
                if (node == null) copier.failed++ else copier.copy(node, target.rootId)
            }
            RestoreSummary(copier.restored, copier.failed)
        }

    override suspend fun extract(snapshotId: String, path: String): File? =
        withContext(ioDispatcher) {
            val reader = restore ?: return@withContext null
            val tree = trees[snapshotId] ?: return@withContext null
            val node =
                reader.list(tree, path.substringBeforeLast('/', "")).orEmpty().firstOrNull {
                    it.name == path.substringAfterLast('/') && it.type == NodeType.FILE
                } ?: return@withContext null
            val directory = File(context.cacheDir, IMPORT_DIR)
            directory.deleteRecursively()
            val target = File(directory, node.name)
            try {
                directory.mkdirs()
                reader.open(node).use { input -> target.outputStream().use { input.copyTo(it) } }
                target
            } catch (_: IOException) {
                null
            } catch (_: RepositoryException) {
                null
            }
        }

    override suspend fun hasAppData(snapshotId: String): Boolean =
        withContext(ioDispatcher) {
            val reader = restore ?: return@withContext false
            val tree = trees[snapshotId] ?: return@withContext false
            reader.list(tree, "").orEmpty().any { it.name == AppBackup.APPS }
        }

    override fun close() {
        repository = null
        restore = null
        trees = emptyMap()
    }

    private class Copier(
        private val reader: Restore,
        private val target: DocumentTree,
        private val onProgress: (Int) -> Unit,
    ) {
        var restored = 0
        var failed = 0

        fun copy(node: Node, parentId: String) {
            try {
                when (node.type) {
                    NodeType.DIR -> {
                        val directory = target.createDirectory(parentId, node.name)
                        val subtree = node.subtree ?: return
                        reader.list(subtree, "").orEmpty().forEach { copy(it, directory) }
                    }
                    NodeType.FILE -> {
                        val file = target.createFile(parentId, node.name)
                        reader.open(node).use { target.writeFrom(file, it) }
                        restored++
                        onProgress(restored)
                    }
                    else -> Unit
                }
            } catch (_: IOException) {
                failed++
            } catch (_: RepositoryException) {
                failed++
            }
        }
    }

    private companion object {
        const val IMPORT_DIR = "import"
    }
}
