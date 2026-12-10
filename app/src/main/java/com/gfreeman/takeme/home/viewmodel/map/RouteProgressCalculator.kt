package com.gfreeman.takeme.home.viewmodel.map

import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.view.map.MapsManager
import org.maplibre.android.geometry.LatLng

object RouteProgressCalculator{
    const val ROUTE_MATCH_RADIUS_METERS = 50.0

    fun getRemainingRoute(
        userLocation: Point,
        remainingRoute: List<LatLng>
    ): List<LatLng> {
        if (remainingRoute.isEmpty()) return emptyList()
        var nearestIndex = 0
        var shortestDistance = Double.MAX_VALUE
        for (index in remainingRoute.indices) {
            val routePoint = remainingRoute[index]

            val pointOnRoute = Point(
                latitude = routePoint.latitude,
                longitude = routePoint.longitude
            )

            val distance = MapsManager.calculateDistance(
                userLocation,
                pointOnRoute
            )

            if (distance < shortestDistance) {
                shortestDistance = distance
                nearestIndex = index
            }
        }
        if (shortestDistance > ROUTE_MATCH_RADIUS_METERS) {
            return remainingRoute
        }
        return remainingRoute.drop(nearestIndex)
    }
}
