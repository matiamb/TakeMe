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
                authRepository.login(email, password),
                userMessage = "Welcome!"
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
            handleAuthResponse(
                authRepository.sendPasswordResetEmail(email),
                isLoginSuccess = false,
                userMessage = "If an account exists for that email, a password reset link has been sent."
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, userMessage = null) }
    }
    private fun handleAuthResponse(
        result: AuthResponse,
        isLoginSuccess: Boolean = true,
        userMessage: String? = null
    ) {
        when (result) {
            AuthResponse.Success -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoginSuccess = isLoginSuccess,
                        userMessage = userMessage
                        )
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
}
