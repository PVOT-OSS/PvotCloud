// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import java.io.IOException
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import org.prauga.cloud.core.datastore.MaintenanceDataSource
import org.prauga.cloud.repo.Repository
import org.prauga.cloud.repo.RepositoryException
import org.prauga.cloud.repo.forget.Forget
import org.prauga.cloud.repo.forget.RetentionPolicy
import org.prauga.cloud.repo.index.MasterIndex
import org.prauga.cloud.repo.prune.Prune
import org.prauga.cloud.repo.snapshot.Snapshots

/**
 * Thins out old snapshots and deletes the data only they used, at most once a week. It skips a
 * backup that other phones also write to, since a prune could remove data one of them is about to
 * use. A failure here leaves the backup as it was; the next run tries again.
 */
class BackupMaintenance @Inject constructor(private val maintenance: MaintenanceDataSource) {

    suspend fun afterBackup(repository: Repository, hostname: String, now: Instant) {
        val last = maintenance.lastCleanUp()
        if (last != null && Duration.between(last, now) < INTERVAL) return
        val cleaned =
            try {
                cleanUp(repository, hostname)
            } catch (_: IOException) {
                false
            } catch (_: RepositoryException) {
                false
            }
        if (cleaned) maintenance.recordCleanUp(now)
    }

    private fun cleanUp(repository: Repository, hostname: String): Boolean {
        val snapshots = Snapshots(repository)
        if (snapshots.list().any { it.snapshot.hostname != hostname }) return false
        Forget(snapshots).run(POLICY)
        Prune(repository, MasterIndex.load(repository)).run()
        return true
    }

    private companion object {
        val INTERVAL: Duration = Duration.ofDays(7)
        val POLICY = RetentionPolicy(last = 3, daily = 7, weekly = 4, monthly = 12)
    }
}
