package com.gfreeman.takeme.home.model.map

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * Clean Architecture Repository interface for Map & Navigation operations.
 *
 * MAIN-SAFETY DIRECTIVE:
 * Every suspend method defined in this interface MUST be main-safe.
 */
interface MapRepository {
    val locationFlow: Flow<LocationUpdate>
    suspend fun getPlacesFromSearch(placeToSearch: String, nearLocation: Point? = null): PlaceSearchOutcome
    suspend fun getRoute(startPlace: Place, destination: Place): RouteOutcome
    suspend fun getCurrentPosition(forceFresh: Boolean = false): Point?
    suspend fun initFusedLocationProviderClient()
    suspend fun startLocationUpdates()
    suspend fun stopLocationUpdates()
    suspend fun stopCheckingDistanceToRoute(context: Context)
}

enum class MapRequestError {
    NETWORK,
    SERVER,
    INVALID_RESPONSE
}

sealed interface PlaceSearchOutcome {
    data class Success(val results: List<PlaceSearchResult>) : PlaceSearchOutcome
    data class Error(val reason: MapRequestError) : PlaceSearchOutcome
}

sealed interface RouteOutcome {
    data class Success(val points: List<Point>) : RouteOutcome
    data object NoRouteFound : RouteOutcome
    data class Error(val reason: MapRequestError) : RouteOutcome
}
