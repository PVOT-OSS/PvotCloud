// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.testing

import kotlinx.coroutines.flow.MutableStateFlow
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudResult
import org.prauga.cloud.core.model.CloudServiceSummary
import org.prauga.cloud.core.model.RefreshOutcome
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.core.model.SignOutOutcome
import org.prauga.cloud.core.model.StorageEntry

class FakeCloudAccountRepository(initial: List<CloudAccount> = emptyList()) :
    CloudAccountRepository {
    override val accounts = MutableStateFlow(initial)

    override suspend fun startSignIn(address: String): SignInStart = SignInStart.NotSupported

    override suspend fun finishSignIn(): SignInOutcome = SignInOutcome.Expired

    override suspend fun signInWithPassword(loginName: String, password: String): SignInOutcome =
        SignInOutcome.Refused

    override fun cancelSignIn() = Unit

    override suspend fun refresh(accountId: String): RefreshOutcome = RefreshOutcome.UPDATED

    override suspend fun storageBreakdown(accountId: String): CloudResult<List<StorageEntry>> =
        CloudResult.Failed

    override suspend fun services(accountId: String): CloudResult<List<CloudServiceSummary>> =
        CloudResult.Failed

    override suspend fun setPhotosEnabled(accountId: String, enabled: Boolean) = Unit

    override suspend fun signOut(accountId: String): SignOutOutcome = SignOutOutcome.REVOKED
}
