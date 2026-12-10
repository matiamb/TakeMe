package com.gfreeman.takeme.home.viewmodel.map

import com.gfreeman.takeme.home.model.map.LocationUpdate
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.view.map.MapsManager
import org.maplibre.android.geometry.LatLng
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure Kotlin helper for calculating, smoothing, and falling back camera bearings during navigation.
 */
object NavigationBearingCalculator {
    const val MIN_SPEED_FOR_GPS_BEARING_MPS = 1.0f
    const val MIN_DISTANCE_FOR_MOVEMENT_BEARING_METERS = 3.0
    const val INITIAL_ROUTE_LOOKAHEAD_METERS = 15.0
    const val BEARING_SMOOTHING_ALPHA = 0.85f
    private const val MIN_TARGET_DISTANCE_METERS = 0.5

    /**
     * Calculates the forward azimuth (0..360 degrees clockwise from North) from [from] to [to].
     */
    fun bearingBetween(from: Point, to: Point): Float {
        val lat1 = Math.toRadians(from.latitude)
        val lon1 = Math.toRadians(from.longitude)
        val lat2 = Math.toRadians(to.latitude)
        val lon2 = Math.toRadians(to.longitude)

        val dLon = lon2 - lon1
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)

        val bearingDegrees = Math.toDegrees(atan2(y, x)).toFloat()
        return normalizeBearing(bearingDegrees)
    }

    /**
     * Normalizes an angle in degrees into the [0f, 360f) range.
     */
    fun normalizeBearing(degrees: Float): Float = ((degrees % 360f) + 360f) % 360f

    /**
     * Smoothly interpolates between [previousBearing] and [targetBearing] along the shortest angular arc.
     */
    fun smoothBearing(
        previousBearing: Float,
        targetBearing: Float,
        alpha: Float = BEARING_SMOOTHING_ALPHA
    ): Float {
        val prev = normalizeBearing(previousBearing)
        val target = normalizeBearing(targetBearing)
        var delta = ((target - prev + 540f) % 360f) - 180f
        if (delta <= -180f) delta += 360f
        return normalizeBearing(prev + delta * alpha)
    }

    /**
     * Computes an initial bearing facing down [route] from [userLocation] when navigation begins.
     */
    fun initialRouteBearing(userLocation: Point, route: List<LatLng>): Float? {
        if (route.isEmpty()) return null

        val lookahead = route.firstOrNull { vertex ->
            MapsManager.calculateDistance(
                userLocation,
                Point(vertex.latitude, vertex.longitude)
            ) >= INITIAL_ROUTE_LOOKAHEAD_METERS
        }

        val targetLatLng = lookahead ?: route.last()
        val targetPoint = Point(targetLatLng.latitude, targetLatLng.longitude)
        if (MapsManager.calculateDistance(userLocation, targetPoint) <= MIN_TARGET_DISTANCE_METERS) {
            return null
        }
        return bearingBetween(userLocation, targetPoint)
    }

    /**
     * Resolves the best navigation bearing using GPS heading, movement vector, last held bearing, or route ahead.
     */
    fun resolveBearing(
        previousPoint: Point?,
        currentUpdate: LocationUpdate,
        lastBearing: Float?,
        remainingRoute: List<LatLng>
    ): Float? {
        val movedMeters = previousPoint?.let {
            MapsManager.calculateDistance(it, currentUpdate.point)
        } ?: 0.0

        val isMovingFastEnough = currentUpdate.speedMetersPerSecond != null &&
            currentUpdate.speedMetersPerSecond >= MIN_SPEED_FOR_GPS_BEARING_MPS
        val hasMovedEnough = movedMeters >= MIN_DISTANCE_FOR_MOVEMENT_BEARING_METERS

        if (currentUpdate.bearing != null && (isMovingFastEnough || hasMovedEnough)) {
            val rawBearing = normalizeBearing(currentUpdate.bearing)
            return lastBearing?.let { smoothBearing(it, rawBearing) } ?: rawBearing
        }

        if (previousPoint != null && hasMovedEnough) {
            val rawBearing = bearingBetween(previousPoint, currentUpdate.point)
            return lastBearing?.let { smoothBearing(it, rawBearing) } ?: rawBearing
        }

        if (lastBearing != null) {
            return lastBearing
        }

        return initialRouteBearing(currentUpdate.point, remainingRoute)
    }
}
