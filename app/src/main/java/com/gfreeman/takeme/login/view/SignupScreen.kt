package com.gfreeman.takeme.login.view

import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gfreeman.takeme.R
import com.gfreeman.takeme.login.viewmodel.SignupViewModel

/**
 * SignupScreen Composable.
 */
@Composable
fun SignupScreen(
    viewModel: SignupViewModel,
    onSignupSuccess: () -> Unit,
    onLoginClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.errorMessageRes, uiState.isSignupSuccess) {
        uiState.errorMessageRes?.let { msgRes ->
            Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
            viewModel.clearErrorMessage()
        }
        if (uiState.isSignupSuccess) {
            Toast.makeText(
                context,
                R.string.signup_success_message,
                Toast.LENGTH_SHORT
            ).show()
            onSignupSuccess()
        }
    }

    AuthScreenContainer {
        AuthHeader(title = stringResource(R.string.signup_title))

        Spacer(modifier = Modifier.height(32.dp))

        AuthEmailField(
            email = uiState.email,
            onEmailChange = { viewModel.onEmailChanged(it) }
        )

        Spacer(modifier = Modifier.height(16.dp))

        AuthPasswordField(
            password = uiState.password,
            isPasswordVisible = uiState.isPasswordVisible,
            onPasswordChange = { viewModel.onPasswordChanged(it) },
            onTogglePasswordVisibility = { viewModel.onTogglePasswordVisibility() }
        )

        Spacer(modifier = Modifier.height(24.dp))

        AuthPrimaryButton(
            text = stringResource(R.string.auth_signup_action),
            isLoading = uiState.isLoading,
            onClick = { viewModel.signUp() }
        )

        Spacer(modifier = Modifier.height(24.dp))

        AuthFooter(
            promptText = stringResource(R.string.signup_have_account_prompt),
            actionText = stringResource(R.string.auth_login_action),
            onActionClick = onLoginClick
        )
    }
}
