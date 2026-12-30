package com.gfreeman.takeme.home.model.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.gfreeman.takeme.home.model.favs.FavoriteItem
import com.gfreeman.takeme.home.model.map.Place

@Entity(tableName = TABLE_FAVORITE)
data class FavoriteEntity(
    @ColumnInfo(name = COLUMN_TYPE)
    val type: String,
    @ColumnInfo(name = COLUMN_START_PLACE)
    val startPlace: Place?,
    @ColumnInfo(name = COLUMN_DESTINATION_PLACE)
    val destinationPlace: Place,
    @ColumnInfo(name = COLUMN_DATE)
    val date: String = "",
    @ColumnInfo(name = COLUMN_CREATED_AT)
    val createdAt: Long = 0L,
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = COLUMN_ID)
    val id: Int = 0
)

const val TABLE_FAVORITE = "favorite"
const val COLUMN_ID = "id"
const val COLUMN_TYPE = "type"
const val COLUMN_START_PLACE = "start_place"
const val COLUMN_DESTINATION_PLACE = "destination_place"
const val COLUMN_DATE = "date"
const val COLUMN_CREATED_AT = "created_at"
const val FAVORITE_TYPE_ROUTE = "ROUTE"
const val FAVORITE_TYPE_DESTINATION = "DESTINATION"

fun FavoriteEntity.toDomain(): FavoriteItem? = when (type) {
    FAVORITE_TYPE_DESTINATION -> FavoriteItem.Destination(
        id = id.toString(),
        destinationPlace = destinationPlace,
        date = date
    )
    else -> startPlace?.let { start ->
        FavoriteItem.Route(
            id = id.toString(),
            startPlace = start,
            destinationPlace = destinationPlace,
            date = date
        )
    }
}

fun FavoriteItem.toRoomEntity(
    createdAt: Long = System.currentTimeMillis()
): FavoriteEntity = when (this) {
    is FavoriteItem.Route -> FavoriteEntity(
        type = FAVORITE_TYPE_ROUTE,
        startPlace = startPlace,
        destinationPlace = destinationPlace,
        date = date,
        createdAt = createdAt,
        id = id.toIntOrNull() ?: 0
    )
    is FavoriteItem.Destination -> FavoriteEntity(
        type = FAVORITE_TYPE_DESTINATION,
        startPlace = null,
        destinationPlace = destinationPlace,
        date = date,
        createdAt = createdAt,
        id = id.toIntOrNull() ?: 0
    )
}