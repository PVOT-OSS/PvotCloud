// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.backup

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.prauga.cloud.core.data.BackupScheduler
import org.prauga.cloud.core.data.BackupStatusRepository
import org.prauga.cloud.core.model.BackupSchedule

/** Keeps the daily backup job in step with the chosen schedule and backup location. */
@Singleton
class BackupScheduleSync
@Inject
constructor(
    private val repository: BackupStatusRepository,
    private val scheduler: BackupScheduler,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            repository.overview
                .map { overview ->
                    val location = overview.location
                    if (location == null || !overview.recoveryPhraseSaved) null
                    else Plan(overview.schedule, location.onNetwork)
                }
                .distinctUntilChanged()
                .collect { plan ->
                    if (plan == null) scheduler.cancelSchedule()
                    else scheduler.schedule(plan.schedule, plan.needsNetwork)
                }
        }
    }

    private data class Plan(val schedule: BackupSchedule, val needsNetwork: Boolean)
}
