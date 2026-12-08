package com.gfreeman.takeme.home.model.db
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.gfreeman.takeme.home.model.db.converters.PlaceConverter
import com.gfreeman.takeme.home.model.db.entities.FavoriteRouteEntity

@Database(entities = [FavoriteRouteEntity::class], version = DB_VERSION)
@TypeConverters(PlaceConverter::class)
abstract class FavoritesDatabase : RoomDatabase() {
    abstract fun favoritesDao(): FavoritesDao
}

const val DB_VERSION = 1
const val DB_NAME = "favorites"