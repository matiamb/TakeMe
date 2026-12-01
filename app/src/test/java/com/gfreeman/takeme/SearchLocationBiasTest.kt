package com.gfreeman.takeme

import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.PlaceSearchResult
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.model.map.SearchLocationBias
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SearchLocationBiasTest {

    @Test
    fun `buildViewbox formats four coordinates in minLon maxLat maxLon minLat order`() {
        val center = Point(latitude = -31.4201, longitude = -64.1888)

        val viewbox = SearchLocationBias.buildViewbox(center = center)
        val parts = viewbox.split(",")

        assertEquals(4, parts.size)

        val minLon = parts[0].toDouble()
        val maxLat = parts[1].toDouble()
        val maxLon = parts[2].toDouble()
        val minLat = parts[3].toDouble()

        assertTrue(minLon < center.longitude)
        assertTrue(center.longitude < maxLon)
        assertTrue(minLat < center.latitude)
        assertTrue(center.latitude < maxLat)

        val expectedLatSpan = 2 * (SearchLocationBias.DEFAULT_RADIUS_KM / 111.0)
        assertEquals(expectedLatSpan, maxLat - minLat, 0.001)
    }

    @Test
    fun `buildViewbox uses dot decimals regardless of default locale`() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("es-AR"))
            val viewbox = SearchLocationBias.buildViewbox(
                center = Point(latitude = -31.4201, longitude = -64.1888)
            )
            val parts = viewbox.split(",")

            assertEquals(4, parts.size)
            assertTrue(parts.all { it.toDoubleOrNull() != null })
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `sortByDistance orders places from closest to farthest`() {
        val referencePoint = Point(latitude = -31.4201, longitude = -64.1888)
        val farPlace = Place(
            displayName = "Far Place",
            point = Point(latitude = -34.6037, longitude = -58.3816)
        )
        val nearPlace = Place(
            displayName = "Near Place",
            point = Point(latitude = -31.4250, longitude = -64.1900)
        )
        val mediumPlace = Place(
            displayName = "Medium Place",
            point = Point(latitude = -31.5000, longitude = -64.2000)
        )

        val result = SearchLocationBias.sortByDistance(
            places = listOf(farPlace, nearPlace, mediumPlace),
            referencePoint = referencePoint
        )

        assertEquals(listOf(nearPlace, mediumPlace, farPlace), result.map { it.place })
        assertTrue(result.all { it.distanceMeters != null })
    }

    @Test
    fun `sortByDistance returns empty list when input is empty`() {
        val result = SearchLocationBias.sortByDistance(
            places = emptyList(),
            referencePoint = Point(latitude = -31.4201, longitude = -64.1888)
        )

        assertEquals(emptyList<PlaceSearchResult>(), result)
    }
}
