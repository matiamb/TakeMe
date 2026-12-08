package com.gfreeman.takeme.home.model.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.gfreeman.takeme.home.model.db.entities.FavoriteRouteEntity
import com.gfreeman.takeme.home.model.db.entities.TABLE_FAVORITE
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoritesDao {

    @Query("SELECT * FROM $TABLE_FAVORITE")
    fun observeFavorites(): Flow<List<FavoriteRouteEntity>>

    @Insert
    fun addFavorite(favorite: FavoriteRouteEntity): Long

    @Delete
    fun deleteFavorite(favorite: FavoriteRouteEntity)

    @Query("SELECT * FROM $TABLE_FAVORITE WHERE id = :id")
    fun findFavById(id: Int): FavoriteRouteEntity?
}