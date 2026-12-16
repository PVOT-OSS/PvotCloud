// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.systemaccount

import android.accounts.AbstractAccountAuthenticator
import android.accounts.Account
import android.accounts.AccountAuthenticatorResponse
import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.os.bundleOf
import org.prauga.cloud.MainActivity

internal class CloudAuthenticator(private val context: Context) :
    AbstractAccountAuthenticator(context) {

    override fun addAccount(
        response: AccountAuthenticatorResponse?,
        accountType: String?,
        authTokenType: String?,
        requiredFeatures: Array<out String>?,
        options: Bundle?,
    ): Bundle =
        bundleOf(
            AccountManager.KEY_INTENT to
                Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_ADD_ACCOUNT)
        )

    override fun getAccountRemovalAllowed(
        response: AccountAuthenticatorResponse?,
        account: Account,
    ): Bundle {
        AccountManager.get(context).getUserData(account, SystemAccountMirror.KEY_ID)?.let { id ->
            SignOutWorker.enqueue(context, id)
        }
        return bundleOf(AccountManager.KEY_BOOLEAN_RESULT to true)
    }

    override fun editProperties(
        response: AccountAuthenticatorResponse?,
        accountType: String?,
    ): Bundle = throw UnsupportedOperationException()

    override fun confirmCredentials(
        response: AccountAuthenticatorResponse?,
        account: Account?,
        options: Bundle?,
    ): Bundle? = null

    override fun getAuthToken(
        response: AccountAuthenticatorResponse?,
        account: Account?,
        authTokenType: String?,
        options: Bundle?,
    ): Bundle = throw UnsupportedOperationException()

    override fun getAuthTokenLabel(authTokenType: String?): String? = null

    override fun updateCredentials(
        response: AccountAuthenticatorResponse?,
        account: Account?,
        authTokenType: String?,
        options: Bundle?,
    ): Bundle = throw UnsupportedOperationException()

    override fun hasFeatures(
        response: AccountAuthenticatorResponse?,
        account: Account?,
        features: Array<out String>?,
    ): Bundle = bundleOf(AccountManager.KEY_BOOLEAN_RESULT to false)
}
