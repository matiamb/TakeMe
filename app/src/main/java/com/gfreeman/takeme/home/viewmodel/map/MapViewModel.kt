package com.gfreeman.takeme.home.viewmodel.map

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gfreeman.takeme.home.model.map.MapRepository
import com.gfreeman.takeme.home.model.map.MapRequestError
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.PlaceSearchOutcome
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.model.map.RouteOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.geometry.LatLng
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Identifies which UI control initiated the current route request so only its spinner is shown.
 */
enum class RouteLoadingSource {
    SEARCH,
    SELECTED_POINT
}

/**
 * Tracks whether the user is following the active route during live navigation:
 * - [ON_ROUTE]: normal navigation, no off-route banner shown.
 * - [OFF_ROUTE]: confirmed outside the route threshold; shows the Recalculate banner.
 * - [RECALCULATING]: user tapped Recalculate and a new route request is in flight.
 */
enum class RouteDeviationState {
    ON_ROUTE,
    OFF_ROUTE,
    RECALCULATING
}

/**
 * Immutable UI State for the Map Screen.
 */
data class MapUiState(
    val search: SearchUiState = SearchUiState(),
    val navigation: NavigationUiState = NavigationUiState.Idle,
    val userLocation: Point? = null,
    val selectedPoint: Point? = null,
    val routeLoadingSource: RouteLoadingSource? = null,
    val isCenteringLocation: Boolean = false,
    val errorMessage: String? = null,
    val navigateToWeather: Point? = null
) {
    val isLoadingRoute: Boolean
        get() = routeLoadingSource != null
}

data class ArrivalEvent(
    val startPlace: Place?,
    val destinationPlace: Place
)

data class CenterLocationEvent(
    val point: Point,
    val enableTracking: Boolean,
    val navigationMode: Boolean = false,
    val bearing: Float? = null
)

/**
 * HiltViewModel for Map Screen coordinating search, map pins, centering, weather navigation,
 * and route loading while delegating live turn-by-turn tracking to [NavigationTracker].
 */
@HiltViewModel
class MapViewModel @Inject constructor(
    private val mapRepository: MapRepository,
    private val navigationTracker: NavigationTracker
) : ViewModel() {

    private val _localState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = combine(
        _localState,
        navigationTracker.state
    ) { local, navigation ->
        local.copy(navigation = navigation)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapUiState()
    )

    val arrivalEvent = navigationTracker.arrivalEvent

    private val _centerOnLocationEvent = MutableSharedFlow<CenterLocationEvent>()
    val centerOnLocationEvent = _centerOnLocationEvent.asSharedFlow()

    private var searchJob: Job? = null
    private var routeJob: Job? = null
    private var centerLocationJob: Job? = null

    fun onSearchQueryChanged(query: String) {
        _localState.update { it.copy(search = it.search.copy(query = query)) }
    }

    /**
     * Performs place search via Retrofit.
     */
    fun performSearchPlaces() {
        val query = _localState.value.search.query.trim()
        if (query.isEmpty()) return

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _localState.update {
                it.copy(
                    search = it.search.copy(isSearching = true),
                    errorMessage = null
                )
            }
            try {
                val searchAnchor = _localState.value.userLocation
                    ?: withTimeoutOrNull(1_500L.milliseconds) {
                        mapRepository.getCurrentPosition()
                    }?.also { freshLocation ->
                        _localState.update { it.copy(userLocation = freshLocation) }
                    }
                when (val outcome = mapRepository.getPlacesFromSearch(query, searchAnchor)) {
                    is PlaceSearchOutcome.Success -> {
                        _localState.update {
                            it.copy(
                                search = it.search.copy(results = outcome.results),
                                errorMessage = if (outcome.results.isEmpty()) "No places found" else null
                            )
                        }
                    }
                    is PlaceSearchOutcome.Error -> {
                        val message = when (outcome.reason) {
                            MapRequestError.NETWORK -> "Search failed. Check your internet connection."
                            MapRequestError.SERVER -> "Search service unavailable. Please try again."
                            MapRequestError.INVALID_RESPONSE -> "Search failed due to an unexpected response."
                        }
                        _localState.update {
                            it.copy(
                                search = it.search.copy(results = emptyList()),
                                errorMessage = message
                            )
                        }
                    }
                }
            } finally {
                if (searchJob == coroutineContext[Job]) {
                    _localState.update { it.copy(search = it.search.copy(isSearching = false)) }
                }
            }
        }
    }

    /**
     * Fetches route coordinates for a selected destination Place.
     */
    fun selectDestination(destination: Place) {
        loadRoute(destination = destination, source = RouteLoadingSource.SEARCH)
    }

    /**
     * Fetches route from pre-defined favorite places.
     */
    fun getRouteFromFavs(startPlace: Place, destination: Place) {
        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            _localState.update { it.copy(errorMessage = null) }
            val latLngRoute = when (val outcome = mapRepository.getRoute(startPlace, destination)) {
                is RouteOutcome.Success -> outcome.points.map {
                    LatLng(
                        latitude = it.latitude,
                        longitude = it.longitude
                    )
                }
                RouteOutcome.NoRouteFound -> {
                    _localState.update {
                        it.copy(errorMessage = "Could not find a route to this location")
                    }
                    return@launch
                }
                is RouteOutcome.Error -> {
                    _localState.update {
                        it.copy(errorMessage = outcome.reason.toRouteErrorMessage())
                    }
                    return@launch
                }
            }

            if (latLngRoute.isEmpty()) {
                _localState.update {
                    it.copy(errorMessage = "Could not load favorite route. Please try again.")
                }
                return@launch
            }

            navigationTracker.setPreviewRoute(
                startPlace = startPlace,
                destinationPlace = destination,
                routePoints = latLngRoute
            )
            _localState.update {
                it.copy(
                    search = it.search.copy(results = emptyList()),
                    selectedPoint = null
                )
            }
        }
    }

    /**
     * Cancels active navigation and clears drawn route.
     */
    fun cancelRoute(context: Context) {
        viewModelScope.launch {
            routeJob?.cancel()
            mapRepository.stopLocationUpdates()
            mapRepository.stopCheckingDistanceToRoute(context)
            navigationTracker.clearRoute()
            _localState.update {
                it.copy(
                    selectedPoint = null,
                    routeLoadingSource = null
                )
            }
        }
    }

    fun clearSearchResults() {
        _localState.update { it.copy(search = it.search.copy(results = emptyList())) }
    }

    fun clearMessages() {
        _localState.update { it.copy(errorMessage = null) }
    }

    fun getCurrentPosition() {
        viewModelScope.launch {
            val currentPosition = mapRepository.getCurrentPosition()
            _localState.update { it.copy(userLocation = currentPosition) }
        }
    }

    fun onWeatherFabClicked() {
        viewModelScope.launch {
            val currentPosition = mapRepository.getCurrentPosition() ?: _localState.value.userLocation
            if (currentPosition == null) {
                _localState.update {
                    it.copy(
                        errorMessage = "Unable to get your current location for weather. Check GPS and try again."
                    )
                }
                return@launch
            }
            _localState.update { it.copy(navigateToWeather = currentPosition) }
        }
    }

    fun onWeatherNavigationHandled() {
        _localState.update { it.copy(navigateToWeather = null) }
    }

    /**
     * Starts live turn-by-turn location tracking for the currently loaded route.
     */
    fun startTrackingLocation() {
        navigationTracker.startTracking(
            scope = viewModelScope,
            initialUserLocation = _localState.value.userLocation,
            onLocationUpdated = { point ->
                _localState.update { it.copy(userLocation = point) }
            }
        )
    }

    /**
     * Requests a replacement route from the user's current position when they tap "Recalculate".
     */
    fun recalculateRoute() {
        if (navigationTracker.state.value !is NavigationUiState.Active) return
        _localState.update { it.copy(errorMessage = null) }
        navigationTracker.recalculateRoute(
            scope = viewModelScope,
            fallbackOrigin = _localState.value.userLocation,
            onError = { message ->
                _localState.update { it.copy(errorMessage = message) }
            }
        )
    }

    fun onMapTapped(point: Point) {
        val localState = _localState.value
        if (navigationTracker.state.value.hasRoute || localState.isLoadingRoute) return
        if (localState.search.results.isNotEmpty()) {
            _localState.update {
                it.copy(search = it.search.copy(results = emptyList()))
            }
            return
        }
        _localState.update { it.copy(selectedPoint = point) }
    }

    fun clearSelectedPoint() {
        routeJob?.cancel()
        _localState.update {
            it.copy(
                selectedPoint = null,
                routeLoadingSource = null
            )
        }
    }

    fun drawRouteToSelectedPoint() {
        val selectedPoint = _localState.value.selectedPoint
        if (selectedPoint != null) {
            val place = Place("Pinned location", selectedPoint)
            loadRoute(place, RouteLoadingSource.SELECTED_POINT)
        }
    }

    fun onCenterLocationClicked() {
        val currentLocation = _localState.value.userLocation
        val activeNavigation = navigationTracker.state.value as? NavigationUiState.Active
        if (activeNavigation != null && currentLocation != null) {
            viewModelScope.launch {
                _centerOnLocationEvent.emit(
                    CenterLocationEvent(
                        point = currentLocation,
                        enableTracking = true,
                        navigationMode = true,
                        bearing = activeNavigation.bearing
                    )
                )
            }
            return
        }
        if (centerLocationJob?.isActive == true) return
        centerLocationJob = viewModelScope.launch {
            _localState.update {
                it.copy(
                    isCenteringLocation = true,
                    errorMessage = null
                )
            }
            try {
                val freshLocation = mapRepository.getCurrentPosition(forceFresh = true)
                if (freshLocation != null) {
                    _localState.update {
                        it.copy(
                            userLocation = freshLocation,
                            isCenteringLocation = false,
                            errorMessage = null
                        )
                    }
                    _centerOnLocationEvent.emit(
                        CenterLocationEvent(
                            point = Point(freshLocation.latitude, freshLocation.longitude),
                            enableTracking = false
                        )
                    )
                } else {
                    _localState.update {
                        it.copy(
                            isCenteringLocation = false,
                            errorMessage = "Unable to get your current location. Check GPS and try again."
                        )
                    }
                }
            } finally {
                _localState.update { it.copy(isCenteringLocation = false) }
            }
        }
    }

    /**
     * Loads a new route in preview mode from the user's current location to [destination],
     * showing the loading indicator associated with [source].
     */
    private fun loadRoute(destination: Place, source: RouteLoadingSource) {
        if (routeJob?.isActive == true) return

        routeJob = viewModelScope.launch {
            _localState.update {
                it.copy(
                    selectedPoint = if (source == RouteLoadingSource.SEARCH) null else it.selectedPoint,
                    errorMessage = null,
                    routeLoadingSource = source
                )
            }
            try {
                val currentPos = mapRepository.getCurrentPosition() ?: _localState.value.userLocation
                if (currentPos == null) {
                    _localState.update {
                        it.copy(
                            errorMessage = "Unable to get your current location. Check GPS and try again."
                        )
                    }
                    return@launch
                }
                val start = Place("MyPosition", currentPos)
                val latLngRoute = when (val outcome = mapRepository.getRoute(start, destination)) {
                    is RouteOutcome.Success -> outcome.points.map {
                        LatLng(
                            latitude = it.latitude,
                            longitude = it.longitude
                        )
                    }
                    RouteOutcome.NoRouteFound -> {
                        _localState.update {
                            it.copy(errorMessage = "Could not find a route to this location")
                        }
                        return@launch
                    }
                    is RouteOutcome.Error -> {
                        _localState.update {
                            it.copy(errorMessage = outcome.reason.toRouteErrorMessage())
                        }
                        return@launch
                    }
                }
                if (latLngRoute.isEmpty()) {
                    _localState.update {
                        it.copy(errorMessage = "Could not find a route to this location")
                    }
                    return@launch
                }

                navigationTracker.setPreviewRoute(
                    startPlace = start,
                    destinationPlace = destination,
                    routePoints = latLngRoute
                )
                _localState.update {
                    it.copy(
                        userLocation = currentPos,
                        search = it.search.copy(results = emptyList()),
                        selectedPoint = null,
                        routeLoadingSource = null
                    )
                }
            } finally {
                _localState.update {
                    if (it.routeLoadingSource == source) {
                        it.copy(routeLoadingSource = null)
                    } else {
                        it
                    }
                }
            }
        }
    }

    init {
        getCurrentPosition()
    }
}
