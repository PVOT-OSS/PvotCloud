// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.permissions

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Asks for the permissions not granted yet, each at most once while the screen is shown, then calls
 * [onDone] whatever the answer: the work goes ahead with what it was allowed.
 */
@Composable
internal fun rememberPermissionRequest(onDone: () -> Unit): (Array<String>) -> Unit {
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            onDone()
        }
    return { permissions ->
        val missing = permissions.filter {
            it !in asked &&
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            onDone()
        } else {
            asked = asked + missing
            launcher.launch(missing.toTypedArray())
        }
    }
}
