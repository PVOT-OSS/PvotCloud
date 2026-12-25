// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.getSystemService
import org.prauga.cloud.R

/**
 * Asks for the phone's screen lock, then runs [onPass]. A phone without a screen lock has nothing
 * to ask for, so it runs [onPass] straight away.
 */
@Composable
internal fun rememberDeviceCheck(onPass: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val passed by rememberUpdatedState(onPass)
    val title = stringResource(R.string.home_phrase_check_title)
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) passed()
        }
    return {
        val keyguard = context.getSystemService<KeyguardManager>()
        @Suppress("DEPRECATION")
        val intent =
            keyguard?.takeIf { it.isDeviceSecure }?.createConfirmDeviceCredentialIntent(title, null)
        if (intent == null) passed() else launcher.launch(intent)
    }
}
