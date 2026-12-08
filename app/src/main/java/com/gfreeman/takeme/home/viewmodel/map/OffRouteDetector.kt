package com.gfreeman.takeme.home.viewmodel.map

import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.view.map.MapsManager
import org.maplibre.android.geometry.LatLng
import kotlin.math.cos

data class OffRouteEvaluation(
    val consecutiveOffRouteReadings: Int,
    val isOffRoute: Boolean,
    val distanceToRouteMeters: Double?
)

/**
 * Pure Kotlin helper that measures point-to-segment distance from a route polyline
 * and debounces out-of-route detection across consecutive GPS updates.
 */
object OffRouteDetector {
    const val OFF_ROUTE_THRESHOLD_METERS = 100.0
    const val REQUIRED_OFF_ROUTE_READINGS = 3
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /**
     * Calculates the shortest surface distance in meters from [point] to the segment [segmentStart]..[segmentEnd].
     */
    fun distanceToSegmentMeters(
        point: Point,
        segmentStart: LatLng,
        segmentEnd: LatLng
    ): Double {
        val midLatRadians = Math.toRadians((segmentStart.latitude + segmentEnd.latitude) / 2.0)
        val metersPerDegLat = Math.toRadians(1.0) * EARTH_RADIUS_METERS
        val metersPerDegLon = metersPerDegLat * cos(midLatRadians)

        val dx = (segmentEnd.longitude - segmentStart.longitude) * metersPerDegLon
        val dy = (segmentEnd.latitude - segmentStart.latitude) * metersPerDegLat
        val px = (point.longitude - segmentStart.longitude) * metersPerDegLon
        val py = (point.latitude - segmentStart.latitude) * metersPerDegLat

        val segmentLengthSquared = dx * dx + dy * dy
        val projectionFactor = if (segmentLengthSquared == 0.0) {
            0.0
        } else {
            ((px * dx + py * dy) / segmentLengthSquared).coerceIn(0.0, 1.0)
        }

        val closestPoint = Point(
            latitude = segmentStart.latitude + projectionFactor * (segmentEnd.latitude - segmentStart.latitude),
            longitude = segmentStart.longitude + projectionFactor * (segmentEnd.longitude - segmentStart.longitude)
        )
        return MapsManager.calculateDistance(point, closestPoint)
    }

    /**
     * Calculates the shortest distance in meters from [userLocation] to any segment of [route],
     * or returns null when [route] is empty.
     */
    fun distanceToRouteMeters(
        userLocation: Point,
        route: List<LatLng>
    ): Double? {
        if (route.isEmpty()) return null
        if (route.size == 1) {
            val onlyPoint = route[0]
            return MapsManager.calculateDistance(
                userLocation,
                Point(latitude = onlyPoint.latitude, longitude = onlyPoint.longitude)
            )
        }

        var shortestDistance = Double.MAX_VALUE
        for (index in 0 until route.lastIndex) {
            val distance = distanceToSegmentMeters(
                point = userLocation,
                segmentStart = route[index],
                segmentEnd = route[index + 1]
            )
            if (distance < shortestDistance) {
                shortestDistance = distance
            }
        }
        return shortestDistance
    }

    /**
     * Evaluates whether [userLocation] has deviated from [remainingRoute], updating the consecutive
     * off-route reading counter and setting [OffRouteEvaluation.isOffRoute] after [REQUIRED_OFF_ROUTE_READINGS].
     */
    fun evaluate(
        userLocation: Point,
        remainingRoute: List<LatLng>,
        consecutiveOffRouteReadings: Int
    ): OffRouteEvaluation {
        val distance = distanceToRouteMeters(userLocation, remainingRoute)
            ?: return OffRouteEvaluation(
                consecutiveOffRouteReadings = 0,
                isOffRoute = false,
                distanceToRouteMeters = null
            )

        if (distance <= OFF_ROUTE_THRESHOLD_METERS) {
            return OffRouteEvaluation(
                consecutiveOffRouteReadings = 0,
                isOffRoute = false,
                distanceToRouteMeters = distance
            )
        }

        val nextCount = consecutiveOffRouteReadings + 1
        return OffRouteEvaluation(
            consecutiveOffRouteReadings = nextCount,
            isOffRoute = nextCount >= REQUIRED_OFF_ROUTE_READINGS,
            distanceToRouteMeters = distance
        )
    }
}
