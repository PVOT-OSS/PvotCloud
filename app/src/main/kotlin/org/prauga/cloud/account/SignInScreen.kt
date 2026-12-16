// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prauga.pvot.coreui.PvotLoadingContent
import com.prauga.pvot.designsystem.components.PvotCard
import com.prauga.pvot.designsystem.components.PvotSubScreen
import com.prauga.pvot.designsystem.components.button.PvotButton
import com.prauga.pvot.designsystem.components.button.PvotButtonStyle
import com.prauga.pvot.designsystem.components.textfield.PvotTextField
import com.prauga.pvot.designsystem.theme.PvotSpacing
import org.prauga.cloud.MainActivity
import org.prauga.cloud.R

@Composable
fun SignInScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SignInViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val browser =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is SignInEffect.OpenBrowser ->
                    try {
                        browser.launch(loginTab(context, effect.url))
                    } catch (_: ActivityNotFoundException) {
                        viewModel.onEvent(SignInEvent.NoBrowser)
                    }
                SignInEffect.SignedIn -> {
                    closeLoginTab(context)
                    onSignedIn()
                }
            }
        }
    }
    val leave = {
        viewModel.onEvent(SignInEvent.Cancel)
        onBack()
    }
    BackHandler(onBack = leave)
    SignInContent(state = state, onEvent = viewModel::onEvent, onBack = leave, modifier = modifier)
}

@Composable
private fun SignInContent(
    state: SignInUiState,
    onEvent: (SignInEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PvotSubScreen(
        title = stringResource(R.string.sign_in_title),
        onBack = onBack,
        modifier = modifier,
    ) {
        item {
            Text(
                text = stringResource(R.string.sign_in_message),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = PvotSpacing.S),
            )
        }
        if (state.phase == SignInPhase.WAITING) {
            item { WaitingCard(onEvent, Modifier.fillMaxWidth()) }
        } else if (state.host != null) {
            item { PasswordForm(state, onEvent, Modifier.fillMaxWidth()) }
        } else {
            item { AddressForm(state, onEvent, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun AddressForm(
    state: SignInUiState,
    onEvent: (SignInEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val checking = state.phase == SignInPhase.CHECKING
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PvotSpacing.M)) {
        PvotTextField(
            value = state.address,
            onValueChange = { onEvent(SignInEvent.AddressChanged(it)) },
            label = stringResource(R.string.sign_in_address),
            placeholder = stringResource(R.string.sign_in_address_hint),
            supportingText = state.error?.let { stringResource(it.message()) },
            isError = state.error != null,
            enabled = !checking,
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Go,
                    autoCorrectEnabled = false,
                ),
            keyboardActions = KeyboardActions(onGo = { onEvent(SignInEvent.Continue) }),
            modifier = Modifier.fillMaxWidth(),
        )
        if (checking) {
            PvotLoadingContent(Modifier.align(Alignment.CenterHorizontally))
        } else {
            PvotButton(
                text = stringResource(R.string.sign_in_continue),
                onClick = { onEvent(SignInEvent.Continue) },
                enabled = state.address.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PasswordForm(
    state: SignInUiState,
    onEvent: (SignInEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val busy = state.phase == SignInPhase.SIGNING_IN
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PvotSpacing.M)) {
        Text(
            text = stringResource(R.string.sign_in_password_message, state.host.orEmpty()),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = PvotSpacing.S),
        )
        PvotTextField(
            value = state.login,
            onValueChange = { onEvent(SignInEvent.LoginChanged(it)) },
            label = stringResource(R.string.sign_in_login),
            enabled = !busy,
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                    autoCorrectEnabled = false,
                ),
            modifier = Modifier.fillMaxWidth(),
        )
        PvotTextField(
            value = state.password,
            onValueChange = { onEvent(SignInEvent.PasswordChanged(it)) },
            label = stringResource(R.string.sign_in_password),
            supportingText = state.error?.let { stringResource(it.message()) },
            isError = state.error != null,
            enabled = !busy,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions =
                KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onEvent(SignInEvent.SignInWithPassword) }),
            modifier = Modifier.fillMaxWidth(),
        )
        if (busy) {
            PvotLoadingContent(Modifier.align(Alignment.CenterHorizontally))
        } else {
            PvotButton(
                text = stringResource(R.string.sign_in_sign_in),
                onClick = { onEvent(SignInEvent.SignInWithPassword) },
                enabled = state.login.isNotBlank() && state.password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            )
            PvotButton(
                text = stringResource(R.string.sign_in_cancel),
                onClick = { onEvent(SignInEvent.Cancel) },
                style = PvotButtonStyle.Text,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WaitingCard(onEvent: (SignInEvent) -> Unit, modifier: Modifier = Modifier) {
    PvotCard(modifier) {
        Column(
            Modifier.fillMaxWidth().padding(PvotSpacing.L),
            verticalArrangement = Arrangement.spacedBy(PvotSpacing.M),
        ) {
            Text(
                text = stringResource(R.string.sign_in_waiting_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.sign_in_waiting_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PvotLoadingContent(Modifier.align(Alignment.CenterHorizontally))
            PvotButton(
                text = stringResource(R.string.sign_in_open_again),
                onClick = { onEvent(SignInEvent.OpenAgain) },
                style = PvotButtonStyle.Tonal,
                modifier = Modifier.fillMaxWidth(),
            )
            PvotButton(
                text = stringResource(R.string.sign_in_cancel),
                onClick = { onEvent(SignInEvent.Cancel) },
                style = PvotButtonStyle.Text,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun loginTab(context: Context, url: String): Intent {
    val height = (context.resources.displayMetrics.heightPixels * TAB_HEIGHT).toInt()
    return CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setInitialActivityHeightPx(height, CustomTabsIntent.ACTIVITY_HEIGHT_FIXED)
        .build()
        .intent
        .setData(url.toUri())
}

// The login page never redirects back, so the tab above this activity is cleared once the server
// says yes.
private fun closeLoginTab(context: Context) {
    context.startActivity(
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    )
}

private fun SignInError.message(): Int =
    when (this) {
        SignInError.INVALID_ADDRESS -> R.string.sign_in_error_address
        SignInError.UNREACHABLE -> R.string.sign_in_error_unreachable
        SignInError.IN_MAINTENANCE -> R.string.sign_in_error_maintenance
        SignInError.NOT_SUPPORTED -> R.string.sign_in_error_not_supported
        SignInError.NOT_FOUND -> R.string.sign_in_error_not_found
        SignInError.EXPIRED -> R.string.sign_in_error_expired
        SignInError.REFUSED -> R.string.sign_in_error_refused
        SignInError.NO_BROWSER -> R.string.sign_in_error_no_browser
        SignInError.WRONG_PASSWORD -> R.string.sign_in_error_wrong_password
    }

private const val TAB_HEIGHT = 0.9f
