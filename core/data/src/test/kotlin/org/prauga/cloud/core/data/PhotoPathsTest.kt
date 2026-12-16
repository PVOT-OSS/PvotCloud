// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import assertk.assertThat
import assertk.assertions.isEqualTo
import java.time.Instant
import org.junit.Test
import org.prauga.cloud.sources.MediaItem

class PhotoPathsTest {
    @Test
    fun cameraPhotos_dropTheStorageRoot() {
        assertThat(item("DCIM/Camera/", "IMG_1.jpg").cloudPath()).isEqualTo("Camera/IMG_1.jpg")
    }

    @Test
    fun screenshots_dropTheStorageRoot() {
        assertThat(item("Pictures/Screenshots/", "a.png").cloudPath())
            .isEqualTo("Screenshots/a.png")
    }

    @Test
    fun otherFolders_keepTheirPath() {
        assertThat(item("WhatsApp/Media/", "v.mp4").cloudPath()).isEqualTo("WhatsApp/Media/v.mp4")
    }

    @Test
    fun aFileAtTheRoot_isJustItsName() {
        assertThat(item("", "b.jpg").cloudPath()).isEqualTo("b.jpg")
    }

    private fun item(path: String, name: String) =
        MediaItem(
            id = 1,
            relativePath = path,
            name = name,
            size = 1,
            modified = Instant.EPOCH,
            video = false,
        )
}
