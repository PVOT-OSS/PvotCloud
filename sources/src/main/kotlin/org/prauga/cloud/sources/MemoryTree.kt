// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.time.OffsetDateTime
import org.prauga.cloud.repo.source.SourceDirectory
import org.prauga.cloud.repo.source.SourceEntry
import org.prauga.cloud.repo.source.SourceFile

internal class GeneratedDirectory(
    override val name: String,
    private val entries: List<SourceEntry>,
    override val modTime: OffsetDateTime = OffsetDateTime.now(),
) : SourceDirectory {
    override fun children(): List<SourceEntry> = entries
}

/** A file whose bytes are made only when the backup reads it. */
internal class GeneratedFile(
    override val name: String,
    override val modTime: OffsetDateTime = OffsetDateTime.now(),
    private val bytes: () -> ByteArray,
) : SourceFile {
    override fun open(): InputStream = ByteArrayInputStream(bytes())
}
