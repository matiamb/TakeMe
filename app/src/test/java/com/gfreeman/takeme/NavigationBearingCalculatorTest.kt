package com.gfreeman.takeme

import com.gfreeman.takeme.home.model.map.LocationUpdate
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.viewmodel.map.NavigationBearingCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.maplibre.android.geometry.LatLng

class NavigationBearingCalculatorTest {

    @Test
    fun `bearingBetween computes cardinal directions accurately`() {
        val origin = Point(-31.0, -64.0)

        val north = NavigationBearingCalculator.bearingBetween(origin, Point(-30.999, -64.0))
        val east = NavigationBearingCalculator.bearingBetween(origin, Point(-31.0, -63.999))
        val south = NavigationBearingCalculator.bearingBetween(origin, Point(-31.001, -64.0))
        val west = NavigationBearingCalculator.bearingBetween(origin, Point(-31.0, -64.001))

        assertEquals(0f, north, 0.5f)
        assertEquals(90f, east, 0.5f)
        assertEquals(180f, south, 0.5f)
        assertEquals(270f, west, 0.5f)
    }

    @Test
    fun `resolveBearing falls back to movement vector when GPS bearing is missing`() {
        val prev = Point(-31.0000, -64.0000)
        // ~111m east
        val next = Point(-31.0000, -63.9988)
        val update = LocationUpdate(
            point = next,
            bearing = null,
            speedMetersPerSecond = null
        )

        val resolved = NavigationBearingCalculator.resolveBearing(
            previousPoint = prev,
            currentUpdate = update,
            lastBearing = null,
            remainingRoute = emptyList()
        )

        assertNotNull(resolved)
        assertEquals(90f, resolved!!, 0.5f)
    }

    @Test
    fun `resolveBearing holds lastBearing when stationary even if GPS reports 0 bearing`() {
        val prev = Point(-31.0, -64.0)
        val update = LocationUpdate(
            point = Point(-31.0, -64.0),
            bearing = 0f,
            speedMetersPerSecond = 0f
        )

        val resolved = NavigationBearingCalculator.resolveBearing(
            previousPoint = prev,
            currentUpdate = update,
            lastBearing = 215f,
            remainingRoute = emptyList()
        )

        assertEquals(215f, resolved!!, 0.01f)
    }

    @Test
    fun `initialRouteBearing looks ahead along remainingRoute when starting from rest`() {
        val userLocation = Point(-31.0000, -64.0000)
        val route = listOf(
            LatLng(-31.0000, -64.0000),
            LatLng(-31.0000, -63.99995), // ~4.8m east (below 15m lookahead)
            LatLng(-30.9995, -64.0000)   // ~55m north (first >= 15m lookahead)
        )

        val initialBearing = NavigationBearingCalculator.initialRouteBearing(userLocation, route)

        assertNotNull(initialBearing)
        assertEquals(0f, initialBearing!!, 1.0f)
    }

    @Test
    fun `initialRouteBearing returns null for empty route`() {
        assertNull(
            NavigationBearingCalculator.initialRouteBearing(
                Point(-31.0, -64.0),
                emptyList()
            )
        )
    }
}
