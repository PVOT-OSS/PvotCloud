// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.systemaccount

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.prauga.cloud.R
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.data.IoDispatcher
import org.prauga.cloud.core.model.CloudAccount

@Singleton
class SystemAccountMirror
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val repository: CloudAccountRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    private val manager = AccountManager.get(context)
    private val type = context.getString(R.string.account_type)

    fun start(scope: CoroutineScope) {
        scope.launch { repository.accounts.collect { withContext(io) { reconcile(it) } } }
    }

    private fun reconcile(accounts: List<CloudAccount>) {
        val wanted = accounts.associateBy { it.id }
        val existing =
            manager.getAccountsByType(type).associateBy { manager.getUserData(it, KEY_ID) }
        existing.filterKeys { it !in wanted }.values.forEach { manager.removeAccountExplicitly(it) }
        wanted
            .filterKeys { it !in existing }
            .values
            .forEach { account ->
                manager.addAccountExplicitly(
                    Account(nameOf(account), type),
                    null,
                    bundleOf(KEY_ID to account.id),
                )
            }
    }

    private fun nameOf(account: CloudAccount): String =
        account.email ?: "${account.loginName}@${account.server.toUri().host.orEmpty()}"

    companion object {
        const val KEY_ID = "account_id"
    }
}
