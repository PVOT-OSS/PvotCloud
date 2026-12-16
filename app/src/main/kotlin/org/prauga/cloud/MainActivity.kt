// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.prauga.pvot.designsystem.platform.PvotBaseActivity
import com.prauga.pvot.designsystem.theme.PvotAppTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : PvotBaseActivity() {
    private var addAccount by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addAccount = savedInstanceState == null && intent?.action == ACTION_ADD_ACCOUNT
        setPvotContent {
            PvotAppTheme {
                AppScaffold(addAccount = addAccount, onShowAddAccount = { addAccount = false })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_ADD_ACCOUNT) addAccount = true
    }

    companion object {
        const val ACTION_ADD_ACCOUNT = "org.prauga.cloud.action.ADD_ACCOUNT"
    }
}
