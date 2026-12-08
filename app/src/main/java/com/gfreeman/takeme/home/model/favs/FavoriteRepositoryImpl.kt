package com.gfreeman.takeme.home.model.favs

import android.database.sqlite.SQLiteException
import android.util.Log
import com.gfreeman.takeme.home.model.db.FavoritesDao
import com.gfreeman.takeme.home.model.db.entities.FavoriteRouteEntity
import com.gfreeman.takeme.home.model.db.entities.toDomain
import com.gfreeman.takeme.home.model.db.entities.toRoomEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Production implementation of FavoriteRepository using Room Database.
 *
 * HILT CONSTRUCTOR INJECTION & MAIN-SAFETY:
 * 1. Injecting FavoritesDao cleanly via constructor (no init DB building!).
 * 2. All suspend functions use withContext(ioDispatcher) for main-safety.
 */
class FavoriteRepositoryImpl @Inject constructor(
    private val favoritesDao: FavoritesDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : FavoriteRepository {
    override fun observeFavorites(): Flow<List<FavoriteRoute>>{
        return favoritesDao.observeFavorites().map { entities ->
            entities.map { entity -> entity.toDomain() }
        }
    }

    override suspend fun deleteFavoriteRoute(id: String): ResultDBOperation = withContext(ioDispatcher) {
        val roomId = id.toIntOrNull() ?: return@withContext ResultError
        val favorite = favoritesDao.findFavById(roomId)
        if (favorite != null) {
            deleteFavorite(favorite)
        } else {
            ResultError
        }
    }

    override suspend fun findFavById(id: String): FavoriteRoute? = withContext(ioDispatcher) {
        val roomId = id.toIntOrNull() ?: return@withContext null
        favoritesDao.findFavById(roomId)?.toDomain()
    }

    override suspend fun saveFavoriteRoute(favoriteRoute: FavoriteRoute): String? =
        withContext(ioDispatcher){
            try {
                favoritesDao.addFavorite(favoriteRoute.toRoomEntity()).toString()
            } catch (e: SQLiteException){
                return@withContext null
            } catch (e: IllegalStateException){
                return@withContext null
            }
        }


    private fun deleteFavorite(favorite: FavoriteRouteEntity): ResultDBOperation = try {
        favoritesDao.deleteFavorite(favorite)
        ResultOk
    } catch (e: SQLiteException) {
        Log.e("FavoriteRepositoryImpl", "SQLite error deleting favorite route", e)
        ResultError
    } catch (e: IllegalStateException) {
        Log.e("FavoriteRepositoryImpl", "Database unavailable while deleting favorite route", e)
        ResultError
    }
}
