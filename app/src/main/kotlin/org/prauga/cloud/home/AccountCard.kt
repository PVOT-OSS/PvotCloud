// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.net.toUri
import com.prauga.pvot.designsystem.components.PvotCard
import com.prauga.pvot.designsystem.components.PvotStatus
import com.prauga.pvot.designsystem.components.PvotStatusDot
import com.prauga.pvot.designsystem.components.list.PvotLetterTile
import com.prauga.pvot.designsystem.components.progress.PvotProportionBar
import com.prauga.pvot.designsystem.theme.PvotSpacing
import org.prauga.cloud.R
import org.prauga.cloud.core.model.CloudStorage

@Composable
internal fun AccountCard(
    summary: AccountSummary,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val account = summary.account
    val name = account.displayName ?: account.loginName
    val label = stringResource(R.string.home_account_open)
    val clickable =
        onClick?.let { modifier.clickable(onClickLabel = label, onClick = it) } ?: modifier
    PvotCard(clickable) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(PvotSpacing.L),
            verticalArrangement = Arrangement.spacedBy(PvotSpacing.M),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PvotSpacing.M),
            ) {
                PvotLetterTile(name = name)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = account.email ?: account.server.toUri().host.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (summary.needsSignIn) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PvotSpacing.S),
                ) {
                    PvotStatusDot(PvotStatus.Error)
                    Text(
                        text = stringResource(R.string.home_account_signed_out),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                StorageUsage(account.storage)
            }
        }
    }
}

@Composable
private fun StorageUsage(storage: CloudStorage?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val total = storage?.totalBytes
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PvotSpacing.S)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.home_storage),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text =
                    when {
                        storage == null -> stringResource(R.string.home_account_checking)
                        total == null ->
                            stringResource(
                                R.string.home_account_used,
                                Formatter.formatShortFileSize(context, storage.usedBytes),
                            )
                        else ->
                            stringResource(
                                R.string.home_storage_used,
                                Formatter.formatShortFileSize(context, storage.usedBytes),
                                Formatter.formatShortFileSize(context, total),
                            )
                    },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val share =
            if (storage == null || total == null || total <= 0) 0f
            else (storage.usedBytes.toFloat() / total).coerceIn(0f, 1f)
        PvotProportionBar(segments = listOf(share), modifier = Modifier.fillMaxWidth())
    }
}
