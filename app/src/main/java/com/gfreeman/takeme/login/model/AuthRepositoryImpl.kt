package com.gfreeman.takeme.login.model

import android.content.Context
import android.content.SharedPreferences
import android.preference.PreferenceManager
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Repository implementation for Auth operations.
 *
 * MAIN-SAFETY:
 * Uses withContext(ioDispatcher) so ViewModel can call auth operations safely from any thread.
 */
class AuthRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firebaseAuth: FirebaseAuth,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AuthRepository {

    override suspend fun login(email: String, password: String): AuthResponse = withContext(ioDispatcher) {
        try {
            firebaseAuth.signInWithEmailAndPassword(email, password).await()
            AuthResponse.Success
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResponse.Error(AuthError.INVALID_CREDENTIALS)
        } catch (e: FirebaseNetworkException) {
            AuthResponse.Error(AuthError.NETWORK)
        } catch (e: FirebaseTooManyRequestsException) {
            AuthResponse.Error(AuthError.TOO_MANY_REQUESTS)
        } catch (e: FirebaseException) {
            AuthResponse.Error(AuthError.UNKNOWN)
        }
    }

    override suspend fun loginWithGoogle(idToken: String): AuthResponse =
        withContext(ioDispatcher){
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                firebaseAuth.signInWithCredential(credential).await()
                AuthResponse.Success
            } catch (e: FirebaseAuthInvalidCredentialsException) {
                AuthResponse.Error(AuthError.INVALID_CREDENTIALS)
            } catch (e: FirebaseNetworkException){
                AuthResponse.Error(AuthError.NETWORK)
            } catch (e: FirebaseTooManyRequestsException){
                AuthResponse.Error(AuthError.TOO_MANY_REQUESTS)
            } catch (e: FirebaseException){
                AuthResponse.Error(AuthError.UNKNOWN)
            }
        }


    override suspend fun signup(email: String, password: String): AuthResponse = withContext(ioDispatcher) {
        try {
            firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            AuthResponse.Success
        } catch (e: FirebaseAuthWeakPasswordException){
            AuthResponse.Error(AuthError.WEAK_PASSWORD)
        } catch (e: FirebaseAuthInvalidCredentialsException){
            AuthResponse.Error(AuthError.INVALID_EMAIL)
        } catch (e: FirebaseAuthUserCollisionException){
            AuthResponse.Error(AuthError.EMAIL_ALREADY_IN_USE)
        } catch (e: FirebaseNetworkException){
            AuthResponse.Error(AuthError.NETWORK)
        } catch (e: FirebaseException){
            AuthResponse.Error(AuthError.UNKNOWN)
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): AuthResponse = withContext(ioDispatcher) {
        try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            AuthResponse.Success
        } catch (e: FirebaseAuthInvalidCredentialsException){
            AuthResponse.Error(AuthError.INVALID_EMAIL)
        } catch (e: FirebaseNetworkException){
            AuthResponse.Error(AuthError.NETWORK)
        } catch (e: FirebaseException){
            AuthResponse.Error(AuthError.UNKNOWN)
        }
    }
    override fun isUserLoggedIn(): Boolean = firebaseAuth.currentUser != null
}
