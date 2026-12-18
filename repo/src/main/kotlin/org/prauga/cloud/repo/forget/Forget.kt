// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.repo.forget

import org.prauga.cloud.repo.snapshot.Snapshots

class Forget(private val snapshots: Snapshots) {

    /** Deletes only snapshot files; unreferenced packs stay until a prune. */
    fun run(policy: RetentionPolicy, dryRun: Boolean = false): RetentionResult {
        val result = policy.apply(snapshots.list())
        if (!dryRun) result.remove.forEach { snapshots.delete(it.id) }
        return result
    }
}
