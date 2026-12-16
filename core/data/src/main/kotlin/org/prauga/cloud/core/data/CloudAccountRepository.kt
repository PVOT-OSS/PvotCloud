// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import kotlinx.coroutines.flow.Flow
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudResult
import org.prauga.cloud.core.model.CloudServiceSummary
import org.prauga.cloud.core.model.RefreshOutcome
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.core.model.SignOutOutcome
import org.prauga.cloud.core.model.StorageEntry

interface CloudAccountRepository {
    val accounts: Flow<List<CloudAccount>>

    suspend fun startSignIn(address: String): SignInStart

    suspend fun finishSignIn(): SignInOutcome

    suspend fun signInWithPassword(loginName: String, password: String): SignInOutcome

    fun cancelSignIn()

    suspend fun refresh(accountId: String): RefreshOutcome

    suspend fun storageBreakdown(accountId: String): CloudResult<List<StorageEntry>>

    suspend fun services(accountId: String): CloudResult<List<CloudServiceSummary>>

    suspend fun setPhotosEnabled(accountId: String, enabled: Boolean)

    suspend fun signOut(accountId: String): SignOutOutcome
}
