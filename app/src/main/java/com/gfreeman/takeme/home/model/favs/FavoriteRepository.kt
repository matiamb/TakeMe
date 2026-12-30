package com.gfreeman.takeme.home.model.favs

import kotlinx.coroutines.flow.Flow

/**
 * Clean Architecture Repository interface for Favorites.
 *
 * WHY USE AN INTERFACE FOR REPOSITORIES:
 * 1. Testability: Allows swapping Room DB for a FakeRepository in ViewModel Unit Tests.
 * 2. Decoupling: ViewModel depends on an abstraction (interface), not a concrete DB implementation.
 */
interface FavoriteRepository {
    fun observeFavorites(): Flow<List<FavoriteItem>>
    suspend fun deleteFavorite(id: String): ResultDBOperation
    suspend fun findFavoriteById(id: String): FavoriteItem?
    suspend fun saveFavorite(favorite: FavoriteItem): String?
}

sealed class ResultDBOperation
data object ResultOk : ResultDBOperation()
data object ResultError : ResultDBOperation()
