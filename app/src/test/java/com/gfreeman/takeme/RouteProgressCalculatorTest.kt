package com.gfreeman.takeme

import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.viewmodel.map.RouteProgressCalculator
import org.junit.Assert.assertEquals

import org.junit.Test
import org.maplibre.android.geometry.LatLng

class RouteProgressCalculatorTest {
    @Test
    fun `removes points before the nearest route vertex`() {
        val route = listOf(
            LatLng(-31.0000, -64.0000),
            LatLng(-30.9990, -64.0000),
            LatLng(-30.9980, -64.0000)
        )

        val userLocation = Point(
            latitude = -30.9990,
            longitude = -64.0000
        )

        val result = RouteProgressCalculator.getRemainingRoute(
            userLocation = userLocation,
            remainingRoute = route
        )

        assertEquals(route.drop(1), result)
    }
    @Test
    fun `keeps the route unchanged when the user is far from it`() {
        val route = listOf(
            LatLng(-31.0000, -64.0000),
            LatLng(-30.9990, -64.0000),
            LatLng(-30.9980, -64.0000)
        )

        val userLocation = Point(
            latitude = -31.0100,
            longitude = -64.0000
        )

        val result = RouteProgressCalculator.getRemainingRoute(
            userLocation = userLocation,
            remainingRoute = route
        )

        assertEquals(route, result)
    }
}