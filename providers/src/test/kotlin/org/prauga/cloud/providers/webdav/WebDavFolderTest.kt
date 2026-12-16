// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import java.io.ByteArrayInputStream
import java.time.Instant
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.TlsServer

class WebDavFolderTest {
    private val tls = TlsServer()
    private val dav = FakeDavServer()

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
    fun upload_createsFoldersAndKeepsTheModificationTime() {
        val photo = byteArrayOf(1, 2, 3, 4)

        folder().upload(
            "Camera/IMG 1.jpg",
            photo.size.toLong(),
            Instant.ofEpochSecond(1_700_000_000),
        ) {
            ByteArrayInputStream(photo)
        }

        assertArrayEquals(photo, dav.files.getValue("/Photos/Camera/IMG%201.jpg"))
        assertThat(dav.mtimes.values.toList()).isEqualTo(listOf("1700000000"))
        assertThat(dav.files.keys.none { ".pvot-upload-" in it }).isTrue()
    }

    @Test
    fun files_listsEverythingBelowWithSizes() {
        val testSubject = folder()
        testSubject.upload("Camera/a.jpg", 2, Instant.EPOCH) {
            ByteArrayInputStream(byteArrayOf(1, 2))
        }
        testSubject.upload("Screenshots/b.png", 1, Instant.EPOCH) {
            ByteArrayInputStream(byteArrayOf(1))
        }

        assertThat(testSubject.files().entries.map { it.key to it.value })
            .containsExactlyInAnyOrder("Camera/a.jpg" to 2L, "Screenshots/b.png" to 1L)
    }

    @Test
    fun upload_afterABusyServer_opensTheFileAgain() {
        dav.failNext["PUT"] = 1
        var opened = 0

        folder().upload("a.jpg", 1, Instant.EPOCH) {
            opened++
            ByteArrayInputStream(byteArrayOf(7))
        }

        assertThat(opened).isEqualTo(2)
        assertArrayEquals(byteArrayOf(7), dav.files.getValue("/Photos/a.jpg"))
    }

    @Test
    fun upload_onAServerWithAtomicPuts_writesTheFinalNameDirectly() {
        val testSubject =
            WebDavFolder(
                tls.client,
                "Basic token",
                tls.address.resolve("Photos/"),
                atomicPut = true,
                pause = {},
            )

        testSubject.upload("Camera/c.jpg", 1, Instant.EPOCH) {
            ByteArrayInputStream(byteArrayOf(5))
        }

        assertThat(dav.puts).isEqualTo(listOf("/Photos/Camera/c.jpg"))
        assertArrayEquals(byteArrayOf(5), dav.files.getValue("/Photos/Camera/c.jpg"))
    }

    private fun folder() =
        WebDavFolder(tls.client, "Basic token", tls.address.resolve("Photos/"), pause = {})
}
