package com.gfreeman.takeme.login.model

const val FAKE_LOGIN_PREFERENCES_KEY = "FAKE_LOGIN_PREFERENCES_KEY"
enum class AuthError {
    INVALID_CREDENTIALS,
    INVALID_EMAIL,
    EMAIL_ALREADY_IN_USE,
    WEAK_PASSWORD,
    TOO_MANY_REQUESTS,
    NETWORK,
    UNKNOWN
}

/**
 * Clean Architecture Repository interface for Authentication.
 */
interface AuthRepository {
    suspend fun login(email: String, password: String): AuthResponse
    suspend fun loginWithGoogle(idToken: String): AuthResponse
    suspend fun signup(email: String, password: String): Boolean
    suspend fun sendPasswordResetEmail(email: String): Boolean
    fun saveSession()
}
sealed interface AuthResponse{
    data object Success : AuthResponse
    data class Error(
        val reason: AuthError
    ) : AuthResponse
}
