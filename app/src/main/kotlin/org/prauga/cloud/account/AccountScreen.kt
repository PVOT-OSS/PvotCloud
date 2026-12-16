// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import android.content.ActivityNotFoundException
import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prauga.pvot.coreui.PvotLoadingContent
import com.prauga.pvot.designsystem.components.PvotCard
import com.prauga.pvot.designsystem.components.PvotDialog
import com.prauga.pvot.designsystem.components.PvotDialogAction
import com.prauga.pvot.designsystem.components.PvotDialogActionStyle
import com.prauga.pvot.designsystem.components.PvotSubScreen
import com.prauga.pvot.designsystem.components.button.PvotButton
import com.prauga.pvot.designsystem.components.button.PvotButtonStyle
import com.prauga.pvot.designsystem.components.list.PvotLetterTile
import com.prauga.pvot.designsystem.components.list.PvotListGroup
import com.prauga.pvot.designsystem.components.list.PvotListRow
import com.prauga.pvot.designsystem.components.progress.PvotProportionBar
import com.prauga.pvot.designsystem.components.progress.PvotProportionBarDefaults
import com.prauga.pvot.designsystem.theme.PvotSpacing
import org.prauga.cloud.R
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.StorageEntry

@Composable
fun AccountScreen(
    accountId: String,
    onBack: () -> Unit,
    onSignInAgain: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel =
        hiltViewModel<AccountViewModel, AccountViewModel.Factory>(key = accountId) {
            it.create(accountId)
        },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirming by rememberSaveable { mutableStateOf(false) }
    var notRevoked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AccountEffect.SignedOut -> if (effect.revoked) onBack() else notRevoked = true
            }
        }
    }
    BackHandler(onBack = onBack)
    AccountContent(
        state = state,
        onBack = onBack,
        onRetry = { viewModel.onEvent(AccountEvent.Retry) },
        onSignInAgain = onSignInAgain,
        onOpenWeb = { url -> openInTab(context, url) },
        onSignOut = { confirming = true },
        modifier = modifier,
    )
    PvotDialog(
        visible = confirming,
        onDismissRequest = { confirming = false },
        title = stringResource(R.string.account_sign_out_title),
        message = stringResource(R.string.account_sign_out_message),
        destructive = true,
    ) {
        PvotDialogAction(
            label = stringResource(R.string.account_sign_out),
            onClick = {
                confirming = false
                viewModel.onEvent(AccountEvent.SignOut)
            },
            style = PvotDialogActionStyle.Destructive,
        )
        PvotDialogAction(
            label = stringResource(R.string.account_keep),
            onClick = { confirming = false },
        )
    }
    PvotDialog(
        visible = notRevoked,
        onDismissRequest = onBack,
        title = stringResource(R.string.account_not_revoked_title),
        message = stringResource(R.string.account_not_revoked_message),
    ) {
        PvotDialogAction(
            label = stringResource(R.string.account_done),
            onClick = onBack,
            style = PvotDialogActionStyle.Primary,
        )
    }
}

@Composable
private fun AccountContent(
    state: AccountUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSignInAgain: () -> Unit,
    onOpenWeb: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val account = state.account
    PvotSubScreen(
        title = stringResource(R.string.account_title),
        onBack = onBack,
        modifier = modifier,
    ) {
        if (account == null) {
            item { PvotLoadingContent(Modifier.fillMaxWidth()) }
            return@PvotSubScreen
        }
        item { AccountHeader(account, Modifier.fillMaxWidth()) }
        if (state.services is Loadable.Loaded) {
            item {
                ServicesGrid(state, account.server.toUri().host.orEmpty(), Modifier.fillMaxWidth())
            }
        }
        item { StorageSummary(account, state.breakdown, Modifier.fillMaxWidth()) }
        item { LargestItems(state.breakdown, onRetry, onSignInAgain, Modifier.fillMaxWidth()) }
        item {
            PvotListGroup(Modifier.fillMaxWidth()) {
                item {
                    PvotListRow(
                        title = stringResource(R.string.account_open_web),
                        supportingText = account.server.toUri().host,
                        leading = { RowIcon(R.drawable.ic_t_world) },
                        onClick = { onOpenWeb(account.server) },
                    )
                }
            }
        }
        item {
            PvotButton(
                text = stringResource(R.string.account_sign_out),
                onClick = onSignOut,
                style = PvotButtonStyle.Tonal,
                enabled = !state.signingOut,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AccountHeader(account: CloudAccount, modifier: Modifier = Modifier) {
    val name = account.displayName ?: account.loginName
    Row(
        modifier = modifier.padding(horizontal = PvotSpacing.S),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PvotSpacing.M),
    ) {
        PvotLetterTile(name = name)
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = account.email ?: account.loginName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StorageSummary(
    account: CloudAccount,
    breakdown: Loadable<List<StorageEntry>>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val storage = account.storage
    val total = storage?.totalBytes
    val parts =
        (breakdown as? Loadable.Loaded)?.let { legend(it.value, storage?.usedBytes) }.orEmpty()
    val colors = PvotProportionBarDefaults.tonalColors()
    PvotCard(modifier) {
        Column(
            Modifier.fillMaxWidth().padding(PvotSpacing.L),
            verticalArrangement = Arrangement.spacedBy(PvotSpacing.M),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.home_storage),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = usedText(context, storage?.usedBytes, total),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val capacity = total?.takeIf { it > 0 } ?: storage?.usedBytes?.takeIf { it > 0 }
            PvotProportionBar(
                segments =
                    if (capacity == null) emptyList()
                    else if (parts.isEmpty()) listOf((storage?.usedBytes ?: 0).toFloat() / capacity)
                    else parts.map { it.bytes.toFloat() / capacity },
                colors = colors,
                modifier = Modifier.fillMaxWidth(),
            )
            if (parts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(PvotSpacing.M),
                    verticalArrangement = Arrangement.spacedBy(PvotSpacing.S),
                ) {
                    parts.forEachIndexed { index, part ->
                        LegendItem(
                            label = part.name ?: stringResource(R.string.account_other),
                            color =
                                colors.segmentColors.getOrElse(index) {
                                    colors.segmentColors.last()
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PvotSpacing.S),
    ) {
        PvotProportionBarDefaults.LegendDot(color)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LargestItems(
    breakdown: Loadable<List<StorageEntry>>,
    onRetry: () -> Unit,
    onSignInAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    when (breakdown) {
        Loadable.Loading -> PvotLoadingContent(modifier)
        Loadable.SignedOut ->
            MessageGroup(
                R.string.home_account_signed_out,
                R.string.account_sign_in_again,
                onSignInAgain,
                modifier,
            )
        Loadable.Unavailable ->
            MessageGroup(
                R.string.account_breakdown_unavailable,
                R.string.account_retry,
                onRetry,
                modifier,
            )
        is Loadable.Loaded ->
            PvotListGroup(modifier, title = stringResource(R.string.account_largest)) {
                breakdown.value.take(MAX_ROWS).forEach { entry ->
                    item {
                        PvotListRow(
                            title = entry.name,
                            leading = {
                                RowIcon(
                                    if (entry.isFolder) R.drawable.ic_t_folder
                                    else R.drawable.ic_t_file
                                )
                            },
                            trailing = {
                                Text(
                                    text = Formatter.formatShortFileSize(context, entry.bytes),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )
                    }
                }
            }
    }
}

@Composable
private fun MessageGroup(
    message: Int,
    action: Int,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PvotListGroup(modifier) {
        item {
            PvotListRow(
                title = stringResource(message),
                supportingText = stringResource(action),
                onClick = onAction,
            )
        }
    }
}

@Composable
private fun RowIcon(@DrawableRes icon: Int) {
    Icon(painterResource(icon), contentDescription = null)
}

private data class LegendPart(val name: String?, val bytes: Long)

private fun legend(entries: List<StorageEntry>, used: Long?): List<LegendPart> {
    val top = entries.filter { it.bytes > 0 }.take(LEGEND_PARTS)
    val other = (used ?: entries.sumOf { it.bytes }) - top.sumOf { it.bytes }
    return top.map { LegendPart(it.name, it.bytes) } +
        listOfNotNull(other.takeIf { it > 0 }?.let { LegendPart(null, it) })
}

@Composable
private fun usedText(context: Context, used: Long?, total: Long?): String =
    when {
        used == null -> stringResource(R.string.home_account_checking)
        total == null ->
            stringResource(R.string.home_account_used, Formatter.formatShortFileSize(context, used))
        else ->
            stringResource(
                R.string.home_storage_used,
                Formatter.formatShortFileSize(context, used),
                Formatter.formatShortFileSize(context, total),
            )
    }

private fun openInTab(context: Context, url: String) {
    try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, url.toUri())
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.sign_in_error_no_browser, Toast.LENGTH_LONG).show()
    }
}

private const val MAX_ROWS = 8
private const val LEGEND_PARTS = 3
