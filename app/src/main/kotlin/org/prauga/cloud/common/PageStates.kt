// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.prauga.pvot.coreui.PvotLoadingContent
import com.prauga.pvot.designsystem.theme.PvotSpacing
import kotlinx.coroutines.delay

/** How far below the top bar a page's loading, empty or error message sits. */
internal val PageStateTop: Dp = PvotSpacing.L * PAGE_STATE_TOP_STEPS

private const val PAGE_STATE_TOP_STEPS = 6
private const val SPINNER_DELAY_MILLIS = 300L
private const val SPINNER_FADE_MILLIS = 150

/** A spinner that waits before fading in, so a quick load shows nothing instead of a flash. */
@Composable
internal fun DelayedLoading(modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPINNER_DELAY_MILLIS)
        shown = true
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        AnimatedVisibility(visible = shown, enter = fadeIn(tween(SPINNER_FADE_MILLIS))) {
            PvotLoadingContent()
        }
    }
}
