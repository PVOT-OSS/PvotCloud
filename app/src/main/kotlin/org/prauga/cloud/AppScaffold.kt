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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.prauga.pvot.designsystem.motion.PvotPageTransitions
import kotlinx.serialization.Serializable
import org.prauga.cloud.account.AccountScreen
import org.prauga.cloud.account.SignInScreen
import org.prauga.cloud.apps.AppsScreen
import org.prauga.cloud.home.HomeScreen
import org.prauga.cloud.restore.RestoreScreen

@Serializable private data object Home : NavKey

@Serializable private data object Apps : NavKey

@Serializable private data object Restore : NavKey

@Serializable private data object SignIn : NavKey

@Serializable private data class Account(val id: String) : NavKey

@Composable
fun AppScaffold(addAccount: Boolean, onShowAddAccount: () -> Unit, modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(Home)
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
    LaunchedEffect(addAccount) {
        if (addAccount) {
            if (backStack.lastOrNull() != SignIn) backStack.add(SignIn)
            onShowAddAccount()
        }
    }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = back,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { PvotPageTransitions.push() },
            popTransitionSpec = { PvotPageTransitions.pop() },
            predictivePopTransitionSpec = { PvotPageTransitions.pop() },
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
            entryProvider = pages(backStack, back, padding.calculateTopPadding()),
        )
    }
}

private fun pages(backStack: NavBackStack<NavKey>, back: () -> Unit, top: Dp) =
    entryProvider<NavKey> {
        entry<Home> {
            Page(top) {
                HomeScreen(
                    onOpenApps = { backStack.add(Apps) },
                    onOpenRestore = { backStack.add(Restore) },
                    onAddAccount = { backStack.add(SignIn) },
                    onOpenAccount = { id -> backStack.add(Account(id)) },
                )
            }
        }
        entry<Apps> {
            Page(top) { AppsScreen(onBack = back) }
        }
        entry<Restore> {
            Page(top) {
                RestoreScreen(onBack = back, onOpenApps = { backStack.add(Apps) })
            }
        }
        entry<SignIn> {
            Page(top) {
                SignInScreen(onBack = back, onSignedIn = back)
            }
        }
        entry<Account> { key ->
            Page(top) {
                AccountScreen(
                    accountId = key.id,
                    onBack = back,
                    onSignInAgain = { backStack.add(SignIn) },
                )
            }
        }
    }

/** A page of the back stack: opaque, so a page sliding over another hides it. */
@Composable
private fun Page(top: Dp, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = top),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
