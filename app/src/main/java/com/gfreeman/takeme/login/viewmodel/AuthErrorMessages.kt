package com.gfreeman.takeme.login.viewmodel

import com.gfreeman.takeme.login.model.AuthError
import com.gfreeman.takeme.login.model.GoogleSignInError

fun AuthError.toUserMessage(): String = when (this) {
    AuthError.INVALID_CREDENTIALS -> "Invalid email or password. Please try again."
    AuthError.INVALID_EMAIL -> "Please enter a valid email address."
    AuthError.EMAIL_ALREADY_IN_USE -> "An account with this email already exists."
    AuthError.WEAK_PASSWORD -> "Password must be at least 6 characters."
    AuthError.TOO_MANY_REQUESTS -> "Too many attempts. Please try again later."
    AuthError.NETWORK -> "No internet connection. Please check your network and try again."
    AuthError.UNKNOWN -> "Authentication failed. Please try again."
}

fun GoogleSignInError.toUserMessage(): String = when (this) {
    GoogleSignInError.NO_GOOGLE_ACCOUNT -> "No Google account found on this device."
    GoogleSignInError.INVALID_CREDENTIAL -> "Could not verify your Google credentials. Please try again."
    GoogleSignInError.UNEXPECTED_CREDENTIAL_TYPE -> "Received an unexpected credential from Google."
    GoogleSignInError.FAILED -> "Google sign-in failed. Please try again."
}
