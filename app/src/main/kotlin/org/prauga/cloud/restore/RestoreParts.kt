// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud.restore

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.PvotScreen
import com.prauga.pvot.designsystem.components.PvotScreenDefaults
import com.prauga.pvot.designsystem.components.PvotScreenScaffold
import com.prauga.pvot.designsystem.components.button.PvotButton
import com.prauga.pvot.designsystem.navigation.PvotTopBar
import com.prauga.pvot.designsystem.navigation.rememberPvotTopBarCompact
import com.prauga.pvot.designsystem.theme.PvotSpacing
import org.prauga.cloud.R

/** The restore button: how many items it restores, or how far a restore has got. */
@Composable
internal fun RestoreButton(state: RestoreUiState, onClick: () -> Unit) {
    PvotButton(
        text =
            if (state.restoring) {
                pluralStringResource(R.plurals.restore_restoring, state.restored, state.restored)
            } else {
                pluralStringResource(
                    R.plurals.restore_action,
                    state.selected.size,
                    state.selected.size,
                )
            },
        onClick = onClick,
        enabled = !state.restoring,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The backup's own top folders by the names people know them by; other names as they are. */
@Composable
internal fun folderLabel(path: String): String {
    val top = path.substringBefore('/')
    val label =
        when (top) {
            "media" -> R.string.restore_folder_media
            "contacts" -> R.string.restore_folder_contacts
            "calendars" -> R.string.restore_folder_calendars
            "folders" -> R.string.restore_folder_folders
            else -> null
        }
    return if (label != null && top == path) stringResource(label) else path.substringAfterLast('/')
}

@Composable
internal fun snapshotLabel(millis: Long): String =
    DateUtils.formatDateTime(
        LocalContext.current,
        millis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )

/** The restore pages' frame: a folding top bar, the list, and the restore button under it. */
@Composable
internal fun RestoreFrame(
    title: String,
    onBack: () -> Unit,
    button: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val state = rememberLazyListState()
    val compact = rememberPvotTopBarCompact(state)
    val density = LocalDensity.current
    var buttonHeight by remember { mutableIntStateOf(0) }
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    PvotScreenScaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { PvotTopBar(title, onBack = onBack, compact = compact) },
        bottomBar = {
            if (button != null) {
                Box(
                    Modifier.fillMaxWidth()
                        .onSizeChanged { buttonHeight = it.height }
                        .navigationBarsPadding()
                        .padding(PvotSpacing.L)
                ) {
                    button()
                }
            }
        },
    ) { padding ->
        val bottom = if (button != null) with(density) { buttonHeight.toDp() } else navigationBar
        PvotScreen(
            state = state,
            contentPadding =
                PvotScreenDefaults.contentPadding(
                    top = padding.calculateTopPadding() + PvotSpacing.S,
                    bottom = bottom + PvotSpacing.L,
                ),
            content = content,
        )
    }
}
