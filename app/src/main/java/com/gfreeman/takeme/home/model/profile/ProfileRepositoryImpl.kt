package com.gfreeman.takeme.home.model.profile

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Implementation of ProfileRepository backed by Firebase Auth and Credential Manager.
 */
class ProfileRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firebaseAuth: FirebaseAuth,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ProfileRepository {

    override fun getUserData(): UserProfile {
        val currentUser = firebaseAuth.currentUser
        if (currentUser != null) {
            val name = currentUser.displayName?.takeIf {
                it.isNotBlank()
            } ?: currentUser.email?.substringBefore("@") ?: ""
            val email = currentUser.email ?: ""
            val pic = currentUser.photoUrl?.toString()
            return UserProfile(
                name = name,
                email = email,
                profilePic = pic,
                isGuest = false
            )
        } else {
            return UserProfile(
                name = "",
                email = "",
                profilePic = null,
                isGuest = true
            )
        }
    }

    override suspend fun logOut() {
        withContext(ioDispatcher) {
            firebaseAuth.signOut()
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: ClearCredentialException) {
                // Non-fatal: Firebase sign-out already succeeded; clearing cached credentials is best-effort.
            }
        }
    }
}
