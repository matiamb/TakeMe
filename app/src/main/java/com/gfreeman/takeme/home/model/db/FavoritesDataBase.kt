package com.gfreeman.takeme.home.model.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gfreeman.takeme.home.model.db.converters.PlaceConverter
import com.gfreeman.takeme.home.model.db.entities.FAVORITE_TYPE_ROUTE
import com.gfreeman.takeme.home.model.db.entities.FavoriteEntity
import com.gfreeman.takeme.home.model.db.entities.TABLE_FAVORITE

@Database(entities = [FavoriteEntity::class], version = DB_VERSION)
@TypeConverters(PlaceConverter::class)
abstract class FavoritesDatabase : RoomDatabase() {
    abstract fun favoritesDao(): FavoritesDao
}

const val DB_VERSION = 2
const val DB_NAME = "favorites"

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `favorite_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `type` TEXT NOT NULL,
                `start_place` TEXT,
                `destination_place` TEXT NOT NULL,
                `date` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `favorite_new` (`id`, `type`, `start_place`, `destination_place`, `date`, `created_at`)
            SELECT `id`, '$FAVORITE_TYPE_ROUTE', `start_place`, `destination_place`, `date`, 0
            FROM `$TABLE_FAVORITE`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `$TABLE_FAVORITE`")
        db.execSQL("ALTER TABLE `favorite_new` RENAME TO `$TABLE_FAVORITE`")
    }
}