package com.gfreeman.takeme.login.model

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.gfreeman.takeme.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

enum class GoogleSignInError {
    NO_GOOGLE_ACCOUNT,
    INVALID_CREDENTIAL,
    UNEXPECTED_CREDENTIAL_TYPE,
    FAILED
}

class GoogleLoginProvider {
    suspend fun getGoogleIdToken(activity: Activity): GoogleSignInResult{
        val webClientId = activity.getString(R.string.default_web_client_id)
        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        try {
            val result = CredentialManager.create(activity).getCredential(
            context = activity,
            request = request
            )
            if (result.credential is CustomCredential &&
                result.credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                val idToken = GoogleIdTokenCredential.createFrom(result.credential.data).idToken
                return GoogleSignInResult.Success(idToken)
            } else {
                return GoogleSignInResult.Error(GoogleSignInError.UNEXPECTED_CREDENTIAL_TYPE)
            }
        } catch (e: GetCredentialCancellationException) {
            return GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException){
            return GoogleSignInResult.Error(GoogleSignInError.NO_GOOGLE_ACCOUNT)
        } catch (e: GoogleIdTokenParsingException){
            return GoogleSignInResult.Error(GoogleSignInError.INVALID_CREDENTIAL)
        } catch (e: GetCredentialException){
            return GoogleSignInResult.Error(GoogleSignInError.FAILED)
        }
    }
}
sealed interface GoogleSignInResult{
    data class Success(val idToken: String) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Error(val reason: GoogleSignInError) : GoogleSignInResult
}