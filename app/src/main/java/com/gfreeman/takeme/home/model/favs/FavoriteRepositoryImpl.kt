package com.gfreeman.takeme.home.model.favs

import android.database.sqlite.SQLiteException
import android.util.Log
import com.gfreeman.takeme.home.model.db.FavoritesDao
import com.gfreeman.takeme.home.model.db.entities.FavoriteEntity
import com.gfreeman.takeme.home.model.db.entities.toDomain
import com.gfreeman.takeme.home.model.db.entities.toRoomEntity
import com.gfreeman.takeme.home.model.favs.remote.FirestoreFavoritesDataSource
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Production implementation of FavoriteRepository using Cloud Firestore for signed-in users
 * and Room Database for guest users.
 *
 * HILT CONSTRUCTOR INJECTION & MAIN-SAFETY:
 * 1. Injects FavoritesDao, FirestoreFavoritesDataSource, and FirebaseAuth via constructor.
 * 2. All suspend functions use withContext(ioDispatcher) for main-safety.
 */
class FavoriteRepositoryImpl @Inject constructor(
    private val favoritesDao: FavoritesDao,
    private val firestoreDataSource: FirestoreFavoritesDataSource,
    private val firebaseAuth: FirebaseAuth,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : FavoriteRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeFavorites(): Flow<List<FavoriteItem>>{
        return observeCurrentUserId().flatMapLatest { uid ->
            if (uid == null) {
                favoritesDao.observeFavorites().map { entities ->
                    entities.mapNotNull { entity -> entity.toDomain() }
                }
            } else {
                firestoreDataSource.observeFavorites(uid)
            }
        }
    }

    override suspend fun deleteFavorite(id: String): ResultDBOperation {
        val uid = firebaseAuth.currentUser?.uid
        return if (uid != null){
            firestoreDataSource.deleteFavorite(uid, id)
        } else {
            withContext(ioDispatcher) {
                val roomId = id.toIntOrNull() ?: return@withContext ResultError
                val favorite = favoritesDao.findFavById(roomId)
                if (favorite != null) {
                    deleteFavoriteEntity(favorite)
                } else {
                    ResultError
                }
            }
        }
    }

    override suspend fun findFavoriteById(id: String): FavoriteItem? {
        val uid = firebaseAuth.currentUser?.uid
        return if (uid != null){
            firestoreDataSource.findFavoriteById(uid, id)
        } else {
            withContext(ioDispatcher) {
                val roomId = id.toIntOrNull() ?: return@withContext null
                return@withContext favoritesDao.findFavById(roomId)?.toDomain()
            }
        }
    }

    override suspend fun saveFavorite(favorite: FavoriteItem): String? {
        val uid = firebaseAuth.currentUser?.uid
        return if (uid != null){
            firestoreDataSource.saveFavorite(uid, favorite)
        } else {
            withContext(ioDispatcher) {
                try {
                    return@withContext favoritesDao.addFavorite(favorite.toRoomEntity()).toString()
                } catch (e: SQLiteException) {
                    Log.e("FavoriteRepositoryImpl", "SQLite error saving favorite", e)
                    return@withContext null
                } catch (e: IllegalStateException) {
                    Log.e("FavoriteRepositoryImpl", "Database unavailable while saving favorite", e)
                    return@withContext null
                }
            }
        }
    }
    private fun deleteFavoriteEntity(favorite: FavoriteEntity): ResultDBOperation = try {
        favoritesDao.deleteFavorite(favorite)
        ResultOk
    } catch (e: SQLiteException) {
        Log.e("FavoriteRepositoryImpl", "SQLite error deleting favorite", e)
        ResultError
    } catch (e: IllegalStateException) {
        Log.e("FavoriteRepositoryImpl", "Database unavailable while deleting favorite", e)
        ResultError
    }

    private fun observeCurrentUserId(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.uid)
        }
        firebaseAuth.addAuthStateListener(listener)

        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }.distinctUntilChanged()
}
