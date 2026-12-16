// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.prauga.pvot.designsystem.components.PvotDialog
import com.prauga.pvot.designsystem.components.PvotDialogAction
import com.prauga.pvot.designsystem.components.PvotDialogActionStyle
import org.prauga.cloud.R

@Composable
internal fun SignOutDialogs(
    confirming: Boolean,
    notRevoked: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onDone: () -> Unit,
) {
    PvotDialog(
        visible = confirming,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.account_sign_out_title),
        message = stringResource(R.string.account_sign_out_message),
        destructive = true,
    ) {
        PvotDialogAction(
            label = stringResource(R.string.account_sign_out),
            onClick = onConfirm,
            style = PvotDialogActionStyle.Destructive,
        )
        PvotDialogAction(label = stringResource(R.string.account_keep), onClick = onDismiss)
    }
    PvotDialog(
        visible = notRevoked,
        onDismissRequest = onDone,
        title = stringResource(R.string.account_not_revoked_title),
        message = stringResource(R.string.account_not_revoked_message),
    ) {
        PvotDialogAction(
            label = stringResource(R.string.account_done),
            onClick = onDone,
            style = PvotDialogActionStyle.Primary,
        )
    }
}
