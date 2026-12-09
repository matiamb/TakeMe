package com.gfreeman.takeme.login.view

import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

    LaunchedEffect(uiState.errorMessage, uiState.isSignupSuccess) {
        uiState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearErrorMessage()
        }
        if (uiState.isSignupSuccess) {
            Toast.makeText(context, "Account created successfully!", Toast.LENGTH_SHORT).show()
            onSignupSuccess()
        }
    }

    AuthScreenContainer {
        AuthHeader(title = "Create Account")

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
            text = "Sign Up",
            isLoading = uiState.isLoading,
            onClick = { viewModel.signUp() }
        )

        Spacer(modifier = Modifier.height(24.dp))

        AuthFooter(
            promptText = "Already have an account?",
            actionText = "Log In",
            onActionClick = onLoginClick
        )
    }
}
