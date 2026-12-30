package com.gfreeman.takeme.login.view

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gfreeman.takeme.R
import com.gfreeman.takeme.login.model.GoogleLoginProvider
import com.gfreeman.takeme.login.model.GoogleSignInError
import com.gfreeman.takeme.login.model.GoogleSignInResult
import com.gfreeman.takeme.login.viewmodel.LoginViewModel
import kotlinx.coroutines.launch

/**
 * LoginScreen Composable.
 */
@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onLoginSuccess: () -> Unit,
    onSkipClick: () -> Unit,
    onSignUpClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val googleLoginProvider = remember { GoogleLoginProvider() }

    // Observe error or info messages
    LaunchedEffect(uiState.errorMessageRes, uiState.userMessageRes) {
        uiState.errorMessageRes?.let { msgRes ->
            Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
        uiState.userMessageRes?.let { msgRes ->
            Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.isLoginSuccess) {
        if (uiState.isLoginSuccess) {
            onLoginSuccess()
        }
    }

    AuthScreenContainer {
        AuthHeader(title = stringResource(R.string.app_name))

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

        Spacer(modifier = Modifier.height(8.dp))

        // Forgot Password
        TextButton(
            onClick = { viewModel.sendPasswordResetEmail() },
            enabled = !uiState.isLoading,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(
                text = stringResource(R.string.login_forgot_password),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        AuthPrimaryButton(
            text = stringResource(R.string.auth_login_action),
            isLoading = uiState.isLoading,
            onClick = { viewModel.login() }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Skip Button
        OutlinedButton(
            onClick = onSkipClick,
            enabled = !uiState.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(
                text = stringResource(R.string.login_skip_guest),
                color = Color.Black
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        LoginOrDivider()

        Spacer(modifier = Modifier.height(24.dp))

        SocialButtons(
            onGoogleClicked = {
                val activity = context.findActivity()
                if (activity == null) {
                    viewModel.onGoogleSignInError(GoogleSignInError.FAILED)
                    return@SocialButtons
                }

                viewModel.onGoogleSignInStarted()
                coroutineScope.launch {
                    when (val result = googleLoginProvider.getGoogleIdToken(activity)) {
                        is GoogleSignInResult.Success -> {
                            viewModel.loginWithGoogle(result.idToken)
                        }
                        GoogleSignInResult.Cancelled -> {
                            viewModel.onGoogleSignInCancelled()
                        }
                        is GoogleSignInResult.Error -> {
                            viewModel.onGoogleSignInError(result.reason)
                        }
                    }
                }
            },
            onFacebookClicked = {},
            enabled = !uiState.isLoading
        )

        Spacer(modifier = Modifier.height(16.dp))

        AuthFooter(
            promptText = stringResource(R.string.login_no_account_prompt),
            actionText = stringResource(R.string.auth_signup_action),
            onActionClick = onSignUpClick
        )
    }
}

@Composable
private fun LoginOrDivider(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.login_or_divider),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary
        )
    }
}
@Composable
private fun SocialButtons(
    onGoogleClicked: () -> Unit,
    onFacebookClicked: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
){
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        IconButton(
            onClick = onGoogleClicked,
            enabled = enabled
        ) {
            Image(
                painter = painterResource(id = R.drawable.icon_google),
                contentDescription = stringResource(R.string.login_google_cd),
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        IconButton(
            onClick = onFacebookClicked,
            enabled = enabled
        ) {
            Image(
                painter = painterResource(id = R.drawable.icon_facebook),
                contentDescription = stringResource(R.string.login_facebook_cd),
                modifier = Modifier.size(44.dp)
            )
        }
    }
}
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
