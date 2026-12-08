package com.gfreeman.takeme

import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.viewmodel.map.OffRouteDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.android.geometry.LatLng

class OffRouteDetectorTest {

    // Straight ~1.1 km North-South segment
    private val straightRoute = listOf(
        LatLng(-31.0000, -64.0000),
        LatLng(-30.9900, -64.0000)
    )

    @Test
    fun `stays on route at the midpoint of a long straight segment`() {
        // ~556 m from both endpoints, 0 m from the segment itself
        val midpoint = Point(latitude = -30.9950, longitude = -64.0000)

        val result = OffRouteDetector.evaluate(
            userLocation = midpoint,
            remainingRoute = straightRoute,
            consecutiveOffRouteReadings = 0
        )

        assertNotNull(result.distanceToRouteMeters)
        assertTrue(result.distanceToRouteMeters!! < 1.0)
        assertFalse(result.isOffRoute)
        assertEquals(0, result.consecutiveOffRouteReadings)
    }

    @Test
    fun `flags off route only after three consecutive readings beyond threshold`() {
        // ~190 m east of the segment midpoint (beyond 100 m threshold)
        val offRoutePoint = Point(latitude = -30.9950, longitude = -63.9980)

        val first = OffRouteDetector.evaluate(offRoutePoint, straightRoute, 0)
        assertFalse(first.isOffRoute)
        assertEquals(1, first.consecutiveOffRouteReadings)

        val second = OffRouteDetector.evaluate(
            offRoutePoint,
            straightRoute,
            first.consecutiveOffRouteReadings
        )
        assertFalse(second.isOffRoute)
        assertEquals(2, second.consecutiveOffRouteReadings)

        val third = OffRouteDetector.evaluate(
            offRoutePoint,
            straightRoute,
            second.consecutiveOffRouteReadings
        )
        assertTrue(third.isOffRoute)
        assertEquals(3, third.consecutiveOffRouteReadings)
    }

    @Test
    fun `resets counter and clears off route when user rejoins the route`() {
        // ~48 m east of the segment midpoint (within 100 m threshold)
        val rejoinedPoint = Point(latitude = -30.9950, longitude = -63.9995)

        val result = OffRouteDetector.evaluate(
            userLocation = rejoinedPoint,
            remainingRoute = straightRoute,
            consecutiveOffRouteReadings = OffRouteDetector.REQUIRED_OFF_ROUTE_READINGS
        )

        assertFalse(result.isOffRoute)
        assertEquals(0, result.consecutiveOffRouteReadings)
    }

    @Test
    fun `handles empty route safely without flagging off route`() {
        val result = OffRouteDetector.evaluate(
            userLocation = Point(latitude = -31.0, longitude = -64.0),
            remainingRoute = emptyList(),
            consecutiveOffRouteReadings = 2
        )

        assertNull(result.distanceToRouteMeters)
        assertFalse(result.isOffRoute)
        assertEquals(0, result.consecutiveOffRouteReadings)
    }
}
