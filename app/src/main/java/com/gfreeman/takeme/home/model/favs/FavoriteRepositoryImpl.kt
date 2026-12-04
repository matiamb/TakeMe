package com.gfreeman.takeme.home.model.favs

import android.database.sqlite.SQLiteException
import android.util.Log
import com.gfreeman.takeme.home.model.db.FavoritesDao
import com.gfreeman.takeme.home.model.db.entities.FavoriteRoute
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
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
        return favoritesDao.observeFavorites()
    }

    override suspend fun deleteFavoriteRoute(id: Int): ResultDBOperation = withContext(ioDispatcher) {
        val favorite = favoritesDao.findFavById(id)
        if (favorite != null) {
            deleteFavorite(favorite)
        } else {
            ResultError
        }
    }

    override suspend fun findFavById(id: Int): FavoriteRoute = withContext(ioDispatcher) {
        favoritesDao.findFavById(id)
    }

    override suspend fun saveFavoriteRoute(favoriteRoute: FavoriteRoute): Int =
        withContext(ioDispatcher){
            favoritesDao.addFavorite(favoriteRoute).toInt()
        }


    private fun deleteFavorite(favorite: FavoriteRoute): ResultDBOperation = try {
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
