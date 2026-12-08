package com.gfreeman.takeme.home.viewmodel.map

import com.gfreeman.takeme.home.model.map.MapRequestError
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.PlaceSearchResult
import org.maplibre.android.geometry.LatLng

/**
 * UI state slice for place search input, progress, and candidate results.
 */
data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<PlaceSearchResult> = emptyList()
)

/**
 * Lifecycle state for route preview and active turn-by-turn navigation.
 *
 * Modeled as a sealed hierarchy so navigation-only fields (such as remaining polyline,
 * camera bearing, and off-route deviation state) can only exist when navigation is active.
 */
sealed interface NavigationUiState {
    data object Idle : NavigationUiState

    data class Preview(
        val startPlace: Place,
        val destinationPlace: Place,
        val routePoints: List<LatLng>
    ) : NavigationUiState

    data class Active(
        val startPlace: Place?,
        val destinationPlace: Place,
        val routePoints: List<LatLng>,
        val remainingRoutePoints: List<LatLng>,
        val bearing: Float?,
        val deviationState: RouteDeviationState = RouteDeviationState.ON_ROUTE
    ) : NavigationUiState
}

val NavigationUiState.hasRoute: Boolean
    get() = this !is NavigationUiState.Idle

val NavigationUiState.isActive: Boolean
    get() = this is NavigationUiState.Active

val NavigationUiState.routePointsOrEmpty: List<LatLng>
    get() = when (this) {
        NavigationUiState.Idle -> emptyList()
        is NavigationUiState.Preview -> routePoints
        is NavigationUiState.Active -> routePoints
    }

internal fun MapRequestError.toRouteErrorMessage(): String = when (this) {
    MapRequestError.NETWORK -> "Could not load route. Check your internet connection."
    MapRequestError.SERVER -> "Routing service unavailable. Please try again."
    MapRequestError.INVALID_RESPONSE -> "Could not load route due to an unexpected response."
}
