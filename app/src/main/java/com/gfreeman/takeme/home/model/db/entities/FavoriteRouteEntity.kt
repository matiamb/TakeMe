package com.gfreeman.takeme.home.model.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.gfreeman.takeme.home.model.favs.FavoriteRoute
import com.gfreeman.takeme.home.model.map.Place

@Entity(tableName = TABLE_FAVORITE)

data class FavoriteRouteEntity(
    @ColumnInfo(name = COLUMN_START_PLACE)
    val startPlace: Place,
    @ColumnInfo(name = COLUMN_DESTINATION_PLACE)
    val destinationPlace: Place,
    @ColumnInfo(name = COLUMN_DATE)
    val date: String = ""
){
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = COLUMN_ID)
    var id: Int = 0

}

const val TABLE_FAVORITE = "favorite"
const val COLUMN_ID = "id"
const val COLUMN_START_PLACE = "start_place"
const val COLUMN_DESTINATION_PLACE = "destination_place"
const val COLUMN_DATE = "date"
fun FavoriteRouteEntity.toDomain(): FavoriteRoute {
    return FavoriteRoute(
        id = id.toString(),
        startPlace = startPlace,
        destinationPlace = destinationPlace,
        date = date
    )
}

fun FavoriteRoute.toRoomEntity(): FavoriteRouteEntity {
    val entity = FavoriteRouteEntity(
        startPlace = startPlace,
        destinationPlace = destinationPlace,
        date = date
    )
    entity.id = id.toIntOrNull() ?: 0
    return entity
}