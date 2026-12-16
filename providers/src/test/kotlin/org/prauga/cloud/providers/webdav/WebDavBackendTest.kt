// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.TlsServer
import org.prauga.cloud.repo.FileType
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.StorageFullException
import org.prauga.cloud.repo.ZstdCompressor
import org.prauga.cloud.repo.backup.Backup
import org.prauga.cloud.repo.crypto.KdfParams
import org.prauga.cloud.repo.index.MasterIndex
import org.prauga.cloud.repo.restore.Restore
import org.prauga.cloud.repo.source.MemoryDirectory
import org.prauga.cloud.repo.source.MemoryFile
import org.prauga.cloud.repo.tree.NodeType

class WebDavBackendTest {
    private val tls = TlsServer()
    private val dav = FakeDavServer()
    private val waits = mutableListOf<Long>()

    @Before
    fun setUp() {
        tls.server.dispatcher = dav
        tls.start()
    }

    @After
    fun tearDown() {
        tls.close()
    }

    @Test
    fun save_createsFoldersUploadsAndMovesIntoPlace() {
        backend().save(FileType.PACK, PACK, byteArrayOf(1, 2, 3))

        assertThat(dav.folders)
            .containsExactlyInAnyOrder(
                "/",
                "/Pvot%20Cloud/",
                "/Pvot%20Cloud/data/",
                "/Pvot%20Cloud/data/ab/",
            )
        assertThat(dav.files.keys).containsExactlyInAnyOrder("/Pvot%20Cloud/data/ab/$PACK")
        assertArrayEquals(byteArrayOf(1, 2, 3), backend().load(FileType.PACK, PACK))
    }

    @Test
    fun save_ofAFileThatIsThere_keepsItAndLeavesNoTemporaryFile() {
        val testSubject = backend()
        testSubject.save(FileType.INDEX, NAME, byteArrayOf(1))

        testSubject.save(FileType.INDEX, NAME, byteArrayOf(1))

        assertThat(dav.files.keys).containsExactlyInAnyOrder("/Pvot%20Cloud/index/$NAME")
    }

    @Test
    fun existsListAndDelete_followTheRepositoryLayout() {
        val testSubject = backend()
        testSubject.save(FileType.PACK, PACK, byteArrayOf(1))
        testSubject.save(FileType.PACK, "cd" + PACK.drop(2), byteArrayOf(2))
        testSubject.save(FileType.SNAPSHOT, NAME, byteArrayOf(3))

        assertThat(testSubject.exists(FileType.SNAPSHOT, NAME)).isTrue()
        assertThat(testSubject.list(FileType.PACK))
            .containsExactlyInAnyOrder(PACK, "cd" + PACK.drop(2))
        assertThat(testSubject.list(FileType.KEY)).isEmpty()

        testSubject.delete(FileType.SNAPSHOT, NAME)
        testSubject.delete(FileType.SNAPSHOT, NAME)

        assertThat(testSubject.exists(FileType.SNAPSHOT, NAME)).isFalse()
    }

    @Test(expected = StorageFullException::class)
    fun fullAccount_saysSo() {
        dav.full = true

        backend().save(FileType.SNAPSHOT, NAME, byteArrayOf(9))
    }

    @Test
    fun list_onAServerThatRefusesDeepListings_walksFolderByFolder() {
        val testSubject = backend()
        testSubject.save(FileType.PACK, PACK, byteArrayOf(1))
        dav.refuseInfinity = true

        assertThat(testSubject.list(FileType.PACK)).containsExactlyInAnyOrder(PACK)
    }

    @Test(expected = FileNotFoundException::class)
    fun load_ofAMissingFile_isNotFound() {
        backend().load(FileType.SNAPSHOT, NAME)
    }

    @Test
    fun busyServer_isRetriedWithBackoff() {
        dav.failNext["PUT"] = 2

        backend().save(FileType.SNAPSHOT, NAME, byteArrayOf(9))

        assertThat(waits).isEqualTo(listOf(1_000L, 2_000L))
        assertThat(dav.files.keys).containsExactlyInAnyOrder("/Pvot%20Cloud/snapshots/$NAME")
    }

    @Test(expected = IOException::class)
    fun serverThatStaysDown_failsAfterTheLastAttempt() {
        dav.failNext["PUT"] = 10

        backend().save(FileType.SNAPSHOT, NAME, byteArrayOf(9))
    }

    @Test
    fun aWholeBackup_restoresByteForByteThroughWebDav() {
        val photo = Random(1).nextBytes(3 * 1024 * 1024)
        val note = "remember the phrase".toByteArray()
        val source =
            MemoryDirectory(
                "root",
                listOf(
                    MemoryDirectory("DCIM", listOf(MemoryFile("IMG_1.jpg", photo))),
                    MemoryFile("note.txt", note),
                ),
            )
        val repository =
            Repository.create(
                backend(),
                ZstdCompressor(),
                "phrase",
                "phone",
                "user",
                KdfParams(1024, 8, 1),
            )
        val tree = Backup(repository, MasterIndex.empty()).run(source, "phone", listOf("/")).tree

        val reopened = Repository.open(backend(), ZstdCompressor(), "phrase")
        val restore = Restore(reopened, MasterIndex.load(reopened))
        val restored =
            restore
                .entries(tree)
                .filter { it.node.type == NodeType.FILE }
                .associate { it.path to restore.open(it.node).readBytes() }

        assertThat(restored.keys).containsExactlyInAnyOrder("DCIM/IMG_1.jpg", "note.txt")
        assertArrayEquals(photo, restored.getValue("DCIM/IMG_1.jpg"))
        assertArrayEquals(note, restored.getValue("note.txt"))
        assertThat(dav.files.keys.none { ".tmp-" in it }).isTrue()
    }

    private fun backend() =
        WebDavBackend(
            tls.client,
            "Basic token",
            tls.address.resolve("Pvot Cloud/"),
            pause = { waits += it },
        )

    private companion object {
        const val NAME = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        const val PACK = "ab23456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    }
}
