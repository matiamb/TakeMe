package com.gfreeman.takeme.home.model.favs

import com.gfreeman.takeme.home.model.db.entities.FavoriteRoute
import kotlinx.coroutines.flow.Flow

/**
 * Clean Architecture Repository interface for Favorites.
 *
 * WHY USE AN INTERFACE FOR REPOSITORIES:
 * 1. Testability: Allows swapping Room DB for a FakeRepository in ViewModel Unit Tests.
 * 2. Decoupling: ViewModel depends on an abstraction (interface), not a concrete DB implementation.
 */
interface FavoriteRepository {
    fun observeFavorites(): Flow<List<FavoriteRoute>>
    suspend fun deleteFavoriteRoute(id: Int): ResultDBOperation
    suspend fun findFavById(id: Int): FavoriteRoute
    suspend fun saveFavoriteRoute(favoriteRoute: FavoriteRoute): Int
}

sealed class ResultDBOperation
data object ResultOk : ResultDBOperation()
data object ResultError : ResultDBOperation()
