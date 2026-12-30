package com.gfreeman.takeme.home.model.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.gfreeman.takeme.home.model.db.entities.COLUMN_CREATED_AT
import com.gfreeman.takeme.home.model.db.entities.COLUMN_ID
import com.gfreeman.takeme.home.model.db.entities.FavoriteEntity
import com.gfreeman.takeme.home.model.db.entities.TABLE_FAVORITE
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoritesDao {

    @Query("SELECT * FROM $TABLE_FAVORITE ORDER BY $COLUMN_CREATED_AT DESC, $COLUMN_ID DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Insert
    fun addFavorite(favorite: FavoriteEntity): Long

    @Delete
    fun deleteFavorite(favorite: FavoriteEntity)

    @Query("SELECT * FROM $TABLE_FAVORITE WHERE id = :id")
    fun findFavById(id: Int): FavoriteEntity?
}