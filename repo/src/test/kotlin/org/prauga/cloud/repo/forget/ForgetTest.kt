// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.repo.forget

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.prauga.cloud.repo.Id
import org.prauga.cloud.repo.InMemoryBackend
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.ZstdCompressor
import org.prauga.cloud.repo.crypto.KdfParams
import org.prauga.cloud.repo.snapshot.Snapshot
import org.prauga.cloud.repo.snapshot.Snapshots

class ForgetTest {

    private val repository =
        Repository.create(
            InMemoryBackend(),
            ZstdCompressor(),
            "phrase",
            "phone",
            "user",
            KdfParams(1024, 8, 1),
        )
    private val snapshots = Snapshots(repository)

    private fun save(time: String): Id =
        snapshots.save(
            Snapshot(
                OffsetDateTime.parse(time),
                Id.hash(time.toByteArray()),
                listOf("/media"),
                "phone",
            )
        )

    @Test
    fun deletesSnapshotsOutsideThePolicy() {
        save("2026-12-01T10:00Z")
        val kept = save("2026-12-02T10:00Z")

        val result = Forget(snapshots).run(RetentionPolicy(last = 1))

        assertEquals(listOf(kept), snapshots.list().map { it.id })
        assertEquals(1, result.remove.size)
    }

    @Test
    fun dryRunDeletesNothing() {
        save("2026-12-01T10:00Z")
        save("2026-12-02T10:00Z")

        val result = Forget(snapshots).run(RetentionPolicy(last = 1), dryRun = true)

        assertEquals(2, snapshots.list().size)
        assertEquals(1, result.remove.size)
    }
}
