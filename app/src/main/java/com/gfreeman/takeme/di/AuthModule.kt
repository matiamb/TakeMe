package com.gfreeman.takeme.di

import android.content.Context
import com.gfreeman.takeme.home.model.profile.ProfileRepository
import com.gfreeman.takeme.home.model.profile.ProfileRepositoryImpl
import com.gfreeman.takeme.login.model.AuthRepository
import com.gfreeman.takeme.login.model.AuthRepositoryImpl
import com.google.firebase.auth.FirebaseAuth
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AuthModule {
    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideAuthRepository(
        @ApplicationContext context: Context,
        firebaseAuth: FirebaseAuth
    ): AuthRepository =
        AuthRepositoryImpl(
            context,
            firebaseAuth
        )
    /**
     * Provides ProfileRepository implementation.
     */
    @Provides
    @Singleton
    fun provideProfileRepository(
        @ApplicationContext context: Context,
        firebaseAuth: FirebaseAuth
    ): ProfileRepository {
        return ProfileRepositoryImpl(context, firebaseAuth)
    }
}