package com.gfreeman.takeme.home.model.favs.remote

import com.gfreeman.takeme.home.model.favs.FavoriteItem
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.Point

const val FIRESTORE_FAVORITE_TYPE_ROUTE = "ROUTE"
const val FIRESTORE_FAVORITE_TYPE_DESTINATION = "DESTINATION"

data class FirestoreFavorite(
    val type: String = FIRESTORE_FAVORITE_TYPE_ROUTE,
    val startName: String? = null,
    val startLat: Double? = null,
    val startLng: Double? = null,
    val destinationName: String = "",
    val destinationLat: Double = 0.0,
    val destinationLng: Double = 0.0,
    val date: String = "",
    val createdAt: Long = 0L
)

fun FirestoreFavorite.toDomain(id: String): FavoriteItem? {
    val destinationPlace = Place(
        displayName = destinationName,
        point = Point(destinationLat, destinationLng)
    )
    return when (type) {
        FIRESTORE_FAVORITE_TYPE_DESTINATION -> FavoriteItem.Destination(
            id = id,
            destinationPlace = destinationPlace,
            date = date
        )
        else -> {
            val lat = startLat ?: return null
            val lng = startLng ?: return null
            FavoriteItem.Route(
                id = id,
                startPlace = Place(
                    displayName = startName.orEmpty(),
                    point = Point(lat, lng)
                ),
                destinationPlace = destinationPlace,
                date = date
            )
        }
    }
}

fun FavoriteItem.toFirestoreDto(
    createdAt: Long = System.currentTimeMillis()
): FirestoreFavorite = when (this) {
    is FavoriteItem.Route -> FirestoreFavorite(
        type = FIRESTORE_FAVORITE_TYPE_ROUTE,
        startName = startPlace.displayName,
        startLat = startPlace.point.latitude,
        startLng = startPlace.point.longitude,
        destinationName = destinationPlace.displayName,
        destinationLat = destinationPlace.point.latitude,
        destinationLng = destinationPlace.point.longitude,
        date = date,
        createdAt = createdAt
    )
    is FavoriteItem.Destination -> FirestoreFavorite(
        type = FIRESTORE_FAVORITE_TYPE_DESTINATION,
        startName = null,
        startLat = null,
        startLng = null,
        destinationName = destinationPlace.displayName,
        destinationLat = destinationPlace.point.latitude,
        destinationLng = destinationPlace.point.longitude,
        date = date,
        createdAt = createdAt
    )
}