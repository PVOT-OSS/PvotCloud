// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.PvotBottomSheet
import com.prauga.pvot.designsystem.theme.PvotSpacing
import org.prauga.cloud.R

/** Shows the recovery [phrase] while it is not null, with screenshots blocked. */
@Composable
internal fun PhraseSheet(phrase: String?, onDismiss: () -> Unit) {
    val words = phrase?.split(' ')
    val activity = LocalActivity.current
    DisposableEffect(words != null) {
        if (words != null) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    PvotBottomSheet(
        visible = words != null,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.home_phrase_title),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(PvotSpacing.L),
            verticalArrangement = Arrangement.spacedBy(PvotSpacing.S),
        ) {
            Text(
                text = stringResource(R.string.home_phrase_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            words.orEmpty().forEachIndexed { index, word ->
                Text(
                    text = stringResource(R.string.home_phrase_word, index + 1, word),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
