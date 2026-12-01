package com.gfreeman.takeme.home.model.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.gfreeman.takeme.home.model.db.entities.FavoriteRoute
import com.gfreeman.takeme.home.model.db.entities.TABLE_FAVORITE
import kotlinx.coroutines.flow.Flow
import org.w3c.dom.Text

@Dao
interface FavoritesDao {

    @Query("SELECT * FROM $TABLE_FAVORITE")
    fun observeFavorites(): Flow<List<FavoriteRoute>>

    @Insert
    fun addFavorite(favorite: FavoriteRoute): Long

    @Delete
    fun deleteFavorite(favorite: FavoriteRoute)

    @Query("SELECT * FROM $TABLE_FAVORITE WHERE id = :id")
    fun findFavById(id: Int): FavoriteRoute
}