// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import kotlinx.coroutines.flow.Flow
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.RefreshOutcome
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.core.model.SignOutOutcome

interface CloudAccountRepository {
    val accounts: Flow<List<CloudAccount>>

    suspend fun startSignIn(address: String): SignInStart

    suspend fun finishSignIn(): SignInOutcome

    fun cancelSignIn()

    suspend fun refresh(accountId: String): RefreshOutcome

    suspend fun signOut(accountId: String): SignOutOutcome
}
