package com.gfreeman.takeme.login.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gfreeman.takeme.login.model.AuthError
import com.gfreeman.takeme.login.model.AuthRepository
import com.gfreeman.takeme.login.model.AuthResponse
import com.gfreeman.takeme.login.model.GoogleSignInError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Immutable UI State for the Login Screen.
 */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val userMessage: String? = null,
    val isLoginSuccess: Boolean = false
)

/**
 * HiltViewModel for Login Screen managing authentication state and actions.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChanged(email: String) {
        _uiState.update { it.copy(email = email) }
    }

    fun onPasswordChanged(password: String) {
        _uiState.update { it.copy(password = password) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun login() {
        val email = _uiState.value.email.trim()
        val password = _uiState.value.password

        if (email.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please complete both email and password") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            handleAuthResponse(
                authRepository.login(email, password)
            )
        }
    }
    fun loginWithGoogle(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            handleAuthResponse(authRepository.loginWithGoogle(idToken))
        }
    }
    fun onGoogleSignInStarted() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
    }

    fun onGoogleSignInCancelled() {
        _uiState.update { it.copy(isLoading = false) }
    }

    fun onGoogleSignInError(error: GoogleSignInError) {
        _uiState.update {
            it.copy(
                isLoading = false,
                errorMessage = error.toUserMessage()
            )
        }
    }
    fun sendPasswordResetEmail() {
        val email = _uiState.value.email.trim()
        if (email.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please complete the email field with your email") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val success = authRepository.sendPasswordResetEmail(email)
            if (success) {
                _uiState.update { it.copy(isLoading = false, userMessage = "Password reset email sent!") }
            } else {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Email could not be sent") }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, userMessage = null) }
    }
    private fun handleAuthResponse(result: AuthResponse) {
        when (result) {
            AuthResponse.Success -> {
                _uiState.update {
                    it.copy(isLoading = false, isLoginSuccess = true)
                }
            }
            is AuthResponse.Error -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.reason.toUserMessage()
                    )
                }
            }
        }
    }
    private fun AuthError.toUserMessage(): String = when (this) {
        AuthError.INVALID_CREDENTIALS -> "Invalid email or password. Please try again."
        AuthError.INVALID_EMAIL -> "Please enter a valid email address."
        AuthError.EMAIL_ALREADY_IN_USE -> "An account with this email already exists."
        AuthError.WEAK_PASSWORD -> "Password must be at least 6 characters."
        AuthError.TOO_MANY_REQUESTS -> "Too many attempts. Please try again later."
        AuthError.NETWORK -> "No internet connection. Please check your network and try again."
        AuthError.UNKNOWN -> "Authentication failed. Please try again."
    }

    private fun GoogleSignInError.toUserMessage(): String = when (this) {
        GoogleSignInError.NO_GOOGLE_ACCOUNT -> "No Google account found on this device."
        GoogleSignInError.INVALID_CREDENTIAL -> "Could not verify your Google credentials. Please try again."
        GoogleSignInError.UNEXPECTED_CREDENTIAL_TYPE -> "Received an unexpected credential from Google."
        GoogleSignInError.FAILED -> "Google sign-in failed. Please try again."
    }
}
