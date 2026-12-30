package com.gfreeman.takeme.login.viewmodel

import androidx.annotation.StringRes
import com.gfreeman.takeme.R
import com.gfreeman.takeme.login.model.AuthError
import com.gfreeman.takeme.login.model.GoogleSignInError

@StringRes
fun AuthError.toUserMessageRes(): Int = when (this) {
    AuthError.INVALID_CREDENTIALS -> R.string.auth_error_invalid_credentials
    AuthError.INVALID_EMAIL -> R.string.auth_error_invalid_email
    AuthError.EMAIL_ALREADY_IN_USE -> R.string.auth_error_email_already_in_use
    AuthError.WEAK_PASSWORD -> R.string.auth_error_weak_password
    AuthError.TOO_MANY_REQUESTS -> R.string.auth_error_too_many_requests
    AuthError.NETWORK -> R.string.auth_error_network
    AuthError.UNKNOWN -> R.string.auth_error_unknown
}

@StringRes
fun GoogleSignInError.toUserMessageRes(): Int = when (this) {
    GoogleSignInError.NO_GOOGLE_ACCOUNT -> R.string.auth_google_error_no_account
    GoogleSignInError.INVALID_CREDENTIAL -> R.string.auth_google_error_invalid_credential
    GoogleSignInError.UNEXPECTED_CREDENTIAL_TYPE -> R.string.auth_google_error_unexpected_credential_type
    GoogleSignInError.FAILED -> R.string.auth_google_error_failed
}
