package com.gfreeman.takeme.home.model.favs.remote

import com.gfreeman.takeme.home.model.favs.FavoriteRoute
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.Point

data class FirestoreFavoriteRoute(
    val startName: String = "",
    val startLat: Double = 0.0,
    val startLng: Double = 0.0,
    val destinationName: String = "",
    val destinationLat: Double = 0.0,
    val destinationLng: Double = 0.0,
    val date: String = "",
    val createdAt: Long = 0L
)
fun FirestoreFavoriteRoute.toDomain(id: String): FavoriteRoute {
    val startPlace = Place(
        displayName = startName,
        Point(startLat, startLng)
    )
    val destinationPlace = Place(
        displayName = destinationName,
        Point(destinationLat, destinationLng)
    )
    return FavoriteRoute(
        id = id,
        startPlace = startPlace,
        destinationPlace = destinationPlace,
        date = date
    )
}
fun FavoriteRoute.toFirestoreDto(
    createdAt: Long = System.currentTimeMillis()
): FirestoreFavoriteRoute{
    return FirestoreFavoriteRoute(
        startName = startPlace.displayName,
        startLat = startPlace.point.latitude,
        startLng = startPlace.point.longitude,
        destinationName = destinationPlace.displayName,
        destinationLat = destinationPlace.point.latitude,
        destinationLng = destinationPlace.point.longitude,
        date = date,
        createdAt = createdAt
    )
}