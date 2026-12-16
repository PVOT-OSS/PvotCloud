// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.systemaccount

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import org.prauga.cloud.core.data.CloudAccountRepository

@HiltWorker
class SignOutWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: CloudAccountRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ACCOUNT_ID) ?: return Result.failure()
        repository.signOut(id)
        return Result.success()
    }

    companion object {
        private const val KEY_ACCOUNT_ID = "account_id"

        fun enqueue(context: Context, accountId: String) {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(
                    "sign_out_$accountId",
                    ExistingWorkPolicy.KEEP,
                    OneTimeWorkRequestBuilder<SignOutWorker>()
                        .setInputData(workDataOf(KEY_ACCOUNT_ID to accountId))
                        .build(),
                )
        }
    }
}
