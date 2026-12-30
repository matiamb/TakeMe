package com.gfreeman.takeme.di

import android.content.Context
import androidx.room.Room
import com.gfreeman.takeme.home.model.db.DB_NAME
import com.gfreeman.takeme.home.model.db.FavoritesDao
import com.gfreeman.takeme.home.model.db.FavoritesDatabase
import com.gfreeman.takeme.home.model.db.MIGRATION_1_2
import com.gfreeman.takeme.home.model.favs.FavoriteRepository
import com.gfreeman.takeme.home.model.favs.FavoriteRepositoryImpl
import com.gfreeman.takeme.home.model.favs.remote.FirestoreFavoritesDataSource
import com.gfreeman.takeme.home.model.map.MapRepository
import com.gfreeman.takeme.home.model.map.MapRepositoryImpl
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt Dependency Injection Module for Database & Repository dependencies.
 * Installed in SingletonComponent so dependencies live for the entire Application lifecycle.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /**
     * Provides MapRepository implementation.
     */
    @Provides
    @Singleton
    fun provideMapRepository(
        @ApplicationContext context: Context
    ): MapRepository {
        return MapRepositoryImpl(
            context = context
        )
    }

    /**
     * Provides a single instance of Room FavoritesDatabase.
     */
    @Provides
    @Singleton
    fun provideFavoritesDatabase(
        @ApplicationContext context: Context
    ): FavoritesDatabase {
        return Room.databaseBuilder(
            context,
            FavoritesDatabase::class.java,
            DB_NAME
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    /**
     * Provides FavoritesDao extracted from FavoritesDatabase.
     */
    @Provides
    @Singleton
    fun provideFavoritesDao(
        database: FavoritesDatabase
    ): FavoritesDao {
        return database.favoritesDao()
    }

    /**
     * Provides FavoriteRepository implementation using the provided FavoritesDao.
     */
    @Provides
    @Singleton
    fun provideFavoriteRepository(
        favoritesDao: FavoritesDao,
        firestoreDataSource: FirestoreFavoritesDataSource,
        firebaseAuth: FirebaseAuth
    ): FavoriteRepository {
        return FavoriteRepositoryImpl(
            favoritesDao,
            firestoreDataSource,
            firebaseAuth
        )
    }
    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()
    @Provides
    @Singleton
    fun provideFirestoreFavoritesDataSource(
        firestore: FirebaseFirestore
    ): FirestoreFavoritesDataSource = FirestoreFavoritesDataSource(firestore)
}
