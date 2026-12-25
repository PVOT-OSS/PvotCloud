// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.prauga.cloud.account.AccountScreen
import org.prauga.cloud.account.SignInScreen
import org.prauga.cloud.apps.AppsScreen
import org.prauga.cloud.home.HomeScreen
import org.prauga.cloud.restore.RestoreScreen

@Composable
fun AppScaffold(addAccount: Boolean, onShowAddAccount: () -> Unit, modifier: Modifier = Modifier) {
    var destination by rememberSaveable { mutableStateOf(Destination.HOME) }
    var accountId by rememberSaveable { mutableStateOf<String?>(null) }
    val home = { destination = Destination.HOME }
    LaunchedEffect(addAccount) {
        if (addAccount) {
            destination = Destination.SIGN_IN
            onShowAddAccount()
        }
    }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) { padding ->
        Box(
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(top = padding.calculateTopPadding()),
            contentAlignment = Alignment.Center,
        ) {
            when (destination) {
                Destination.HOME ->
                    HomeScreen(
                        onOpenApps = { destination = Destination.APPS },
                        onOpenRestore = { destination = Destination.RESTORE },
                        onAddAccount = { destination = Destination.SIGN_IN },
                        onOpenAccount = { id ->
                            accountId = id
                            destination = Destination.ACCOUNT
                        },
                    )
                Destination.APPS -> AppsScreen(onBack = home)
                Destination.RESTORE ->
                    RestoreScreen(onBack = home, onOpenApps = { destination = Destination.APPS })
                Destination.SIGN_IN -> SignInScreen(onBack = home, onSignedIn = home)
                Destination.ACCOUNT ->
                    accountId?.let { id ->
                        AccountScreen(
                            accountId = id,
                            onBack = home,
                            onSignInAgain = { destination = Destination.SIGN_IN },
                        )
                    } ?: home()
            }
        }
    }
}

private enum class Destination {
    HOME,
    APPS,
    RESTORE,
    SIGN_IN,
    ACCOUNT,
}
