package com.gfreeman.takeme.home.model.map

import com.gfreeman.takeme.home.view.map.MapsManager
import java.util.Locale
import kotlin.math.cos

object SearchLocationBias {
    const val DEFAULT_RADIUS_KM = 50.0
    private const val KM_PER_DEGREE_LAT = 111.0
    // To prevent division by 0
    private const val MIN_COS_LAT = 0.01
    fun buildViewbox(center: Point, radiusKm: Double = DEFAULT_RADIUS_KM): String {
        val latDelta = radiusKm / KM_PER_DEGREE_LAT
        val cosLat = cos(Math.toRadians(center.latitude)).coerceAtLeast(MIN_COS_LAT)
        val lonDelta = radiusKm / (KM_PER_DEGREE_LAT * cosLat)
        val minLat = (center.latitude - latDelta).coerceIn(-90.0, 90.0)
        val maxLat = (center.latitude + latDelta).coerceIn(-90.0, 90.0)
        val minLon = (center.longitude - lonDelta).coerceIn(-180.0, 180.0)
        val maxLon = (center.longitude + lonDelta).coerceIn(-180.0, 180.0)
        return String.format(Locale.US, "%.6f,%.6f,%.6f,%.6f", minLon, maxLat, maxLon, minLat)
    }
    fun sortByDistance(places: List<Place>, referencePoint: Point): List<PlaceSearchResult>{
        val placeSearchResult = places.map { place ->
            PlaceSearchResult(
                place,
                MapsManager.calculateDistance(referencePoint, place.point)
            )
        }
        return placeSearchResult.sortedBy { it.distanceMeters }
    }
}
