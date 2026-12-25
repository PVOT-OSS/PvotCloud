// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.permissions

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** A permission request that [PermissionRationale] explains before Android asks. */
@Stable
internal class PermissionRequest(
    val pending: List<String>,
    val ask: (Array<String>) -> Unit,
    val onContinue: () -> Unit,
    val onSkip: () -> Unit,
)

/**
 * Asks for the permissions not granted yet, each at most once while the screen is shown, then calls
 * [onDone] whatever the answer: the work goes ahead with what it was allowed.
 */
@Composable
internal fun rememberPermissionRequest(onDone: () -> Unit): PermissionRequest {
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var pending by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            onDone()
        }
    return PermissionRequest(
        pending = pending,
        ask = { permissions ->
            val missing = permissions.filter {
                it !in asked &&
                    ContextCompat.checkSelfPermission(context, it) !=
                        PackageManager.PERMISSION_GRANTED
            }
            if (missing.isEmpty()) onDone() else pending = missing
        },
        onContinue = {
            val missing = pending
            asked = asked + missing
            pending = emptyList()
            launcher.launch(missing.toTypedArray())
        },
        onSkip = {
            asked = asked + pending
            pending = emptyList()
            onDone()
        },
    )
}
