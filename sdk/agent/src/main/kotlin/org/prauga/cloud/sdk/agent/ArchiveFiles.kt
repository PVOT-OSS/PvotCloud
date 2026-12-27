// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud.sdk.agent

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File

internal data class ArchiveEntry(val domain: String, val path: String, val file: File)

/** Lists the files an app data archive holds, skipping links and half-written copies. */
internal object ArchiveFiles {
    const val PARTIAL = "pvotcloud-partial"

    fun walk(domain: String, dir: File, prefix: String = ""): List<ArchiveEntry> =
        dir.walkTopDown()
            .onEnter { !it.isSymlink() }
            .filter { it.isFile && !it.isSymlink() && !it.name.endsWith(PARTIAL) }
            .map { file ->
                val relative = file.relativeTo(dir).invariantSeparatorsPath
                ArchiveEntry(domain, if (prefix.isEmpty()) relative else "$prefix/$relative", file)
            }
            .sortedBy { it.path }
            .toList()

    /** Device-protected storage under [dir], without SQLite's journal files. */
    fun deviceStorage(
        dir: File,
        excluded: Set<String>,
        databasesDir: String,
        journals: List<String>,
    ): List<ArchiveEntry> =
        dir.listFiles()
            .orEmpty()
            .filter { it.isDirectory && it.name !in excluded }
            .sortedBy { it.name }
            .flatMap { walk(ArchiveDomain.DEVICE, it, it.name) }
            .filterNot { entry ->
                entry.path.startsWith("$databasesDir/") && journals.any { entry.path.endsWith(it) }
            }

    private fun File.isSymlink(): Boolean =
        try {
            OsConstants.S_ISLNK(Os.lstat(path).st_mode)
        } catch (_: ErrnoException) {
            false
        }
}
