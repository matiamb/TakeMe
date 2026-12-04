package com.gfreeman.takeme.home.viewmodel.map

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gfreeman.takeme.home.model.map.MapRepository
import com.gfreeman.takeme.home.model.map.MapRequestError
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.PlaceSearchOutcome
import com.gfreeman.takeme.home.model.map.PlaceSearchResult
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.model.map.RouteOutcome
import com.gfreeman.takeme.home.view.map.MapsManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.geometry.LatLng
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Immutable UI State for the Map Screen.
 */
enum class RouteLoadingSource{
    SEARCH,
    SELECTED_POINT
}
data class MapUiState(
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<PlaceSearchResult> = emptyList(),
    val routePoints: List<LatLng> = emptyList(),
    val remainingRoutePoints: List<LatLng> = emptyList(),
    val isNavigating: Boolean = false,
    val isNavigationActive: Boolean = false,
    val startPlace: Place? = null,
    val destinationPlace: Place? = null,
    val errorMessage: String? = null,
    val navigateToWeather: Point? = null,
    val userLocation: Point? = null,
    val userBearing: Float? = null,
    val selectedPoint: Point? = null,
    val routeLoadingSource: RouteLoadingSource? = null,
    val isCenteringLocation: Boolean = false
){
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
 * HiltViewModel for Map Screen managing map search, routing, and location state.
 */
@HiltViewModel
class MapViewModel @Inject constructor(
    private val mapRepository: MapRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()
    private val _arrivalEvent = MutableSharedFlow<ArrivalEvent>()
    val arrivalEvent = _arrivalEvent.asSharedFlow()
    private val _centerOnLocationEvent = MutableSharedFlow<CenterLocationEvent>()
    val centerOnLocationEvent = _centerOnLocationEvent.asSharedFlow()

    private var locationJob: Job? = null
    private var routeJob: Job? = null
    private var centerLocationJob: Job? = null
    private var arrivalReadingsInRange = 0
    private companion object {
        const val ARRIVAL_RADIUS_METERS = 50.0
        const val REQUIRED_ARRIVAL_READINGS = 2
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    /**
     * Performs place search via Retrofit.
     */
    fun performSearchPlaces() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, errorMessage = null) }
            try {
                val searchAnchor = _uiState.value.userLocation ?: withTimeoutOrNull(1_500L.milliseconds){
                    mapRepository.getCurrentPosition()
                }?.also { freshLocation ->
                    _uiState.update {
                        it.copy(
                            userLocation = freshLocation
                        )
                    }
                }
                when (val outcome = mapRepository.getPlacesFromSearch(query, searchAnchor)) {
                    is PlaceSearchOutcome.Success -> {
                        _uiState.update {
                            it.copy(
                                searchResults = outcome.results,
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
                        _uiState.update {
                            it.copy(
                                searchResults = emptyList(),
                                errorMessage = message
                            )
                        }
                    }
                }
            } finally {
                _uiState.update { it.copy(isSearching = false) }
            }
        }
    }

    /**
     * Fetches route coordinates for a selected destination Place.
     */
    fun selectDestination(destination: Place) {
        loadRoute(destination = destination, RouteLoadingSource.SEARCH)
    }
    /**
     * Fetches route from pre-defined favorite places.
     */
    fun getRouteFromFavs(startPlace: Place, destination: Place) {
        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    errorMessage = null
                )
            }
            val latLngRoute = when (val outcome = mapRepository.getRoute(startPlace, destination)) {
                is RouteOutcome.Success -> outcome.points.map {
                    LatLng(
                        latitude = it.latitude,
                        longitude = it.longitude
                    )
                }
                RouteOutcome.NoRouteFound -> {
                    _uiState.update {
                        it.copy(
                            errorMessage = "Could not find a route to this location"
                        )
                    }
                    return@launch
                }
                is RouteOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            errorMessage = routeErrorMessage(outcome.reason)
                        )
                    }
                    return@launch
                }
            }

            if (latLngRoute.isEmpty()) {
                _uiState.update {
                    it.copy(
                        errorMessage = "Could not load favorite route. Please try again."
                    )
                }
                return@launch
            }

            stopTrackingLocation()
            _uiState.update {
                it.copy(
                    startPlace = startPlace,
                    destinationPlace = destination,
                    routePoints = latLngRoute,
                    remainingRoutePoints = latLngRoute,
                    isNavigating = true,
                    isNavigationActive = false,
                    userBearing = null,
                    searchResults = emptyList(),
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
            arrivalReadingsInRange = 0
            mapRepository.stopLocationUpdates()
            mapRepository.stopCheckingDistanceToRoute(context)
            stopTrackingLocation()
            routeJob?.cancel()
            _uiState.update {
                it.copy(
                    routePoints = emptyList(),
                    remainingRoutePoints = emptyList(),
                    isNavigating = false,
                    isNavigationActive = false,
                    userBearing = null,
                    startPlace = null,
                    destinationPlace = null,
                    selectedPoint = null,
                    routeLoadingSource = null
                )
            }
        }
    }

    fun clearSearchResults() {
        _uiState.update { it.copy(searchResults = emptyList()) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun getCurrentPosition() {
        viewModelScope.launch {
            val currentPosition = mapRepository.getCurrentPosition()
            _uiState.update {
                it.copy(
                    userLocation = currentPosition
                )
            }
        }
    }
    fun onWeatherFabClicked(){
        viewModelScope.launch {
            val currentPosition = mapRepository.getCurrentPosition() ?: _uiState.value.userLocation
            if (currentPosition == null){
                _uiState.update {
                    it.copy(
                        errorMessage = "Unable to get your current location for weather. Check GPS and try again."
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(navigateToWeather = currentPosition)
            }
        }
    }
    fun onWeatherNavigationHandled() {
        _uiState.update { it.copy(navigateToWeather = null) }
    }
    fun startTrackingLocation(){
        locationJob?.cancel()
        arrivalReadingsInRange = 0
        val currentStateSnapshot = _uiState.value
        val initialBearing = currentStateSnapshot.userLocation?.let { loc ->
            NavigationBearingCalculator.initialRouteBearing(
                userLocation = loc,
                route = currentStateSnapshot.remainingRoutePoints
            )
        }
        _uiState.update {
            it.copy(
                isNavigationActive = true,
                userBearing = initialBearing ?: it.userBearing
            )
        }
        var previousPoint: Point? = currentStateSnapshot.userLocation
        locationJob = viewModelScope.launch {
            mapRepository.locationFlow.collect { update ->
                var arrivalEvent: ArrivalEvent? = null
                _uiState.update { currentState ->
                    val destination = currentState.destinationPlace
                    if (destination != null) {
                        val distanceToDestination = MapsManager.calculateDistance(
                            update.point,
                            destination.point
                        )
                        arrivalReadingsInRange =
                            if (distanceToDestination <= ARRIVAL_RADIUS_METERS) {
                                arrivalReadingsInRange + 1
                            } else {
                                0
                            }
                        if (arrivalReadingsInRange >= REQUIRED_ARRIVAL_READINGS) {
                            arrivalEvent = ArrivalEvent(
                                startPlace = currentState.startPlace,
                                destinationPlace = destination
                            )
                        }
                    }
                    val updatedRemainingRoute = RouteProgressCalculator.getRemainingRoute(
                        userLocation = update.point,
                        remainingRoute = currentState.remainingRoutePoints
                    )
                    val resolvedBearing = NavigationBearingCalculator.resolveBearing(
                        previousPoint = previousPoint,
                        currentUpdate = update,
                        lastBearing = currentState.userBearing,
                        remainingRoute = updatedRemainingRoute
                    )
                    if (arrivalEvent != null) {
                        currentState.copy(
                            userLocation = update.point,
                            userBearing = null,
                            routePoints = emptyList(),
                            remainingRoutePoints = emptyList(),
                            isNavigating = false,
                            isNavigationActive = false,
                            startPlace = null,
                            destinationPlace = null
                        )
                    } else {
                        currentState.copy(
                            userLocation = update.point,
                            userBearing = resolvedBearing,
                            remainingRoutePoints = updatedRemainingRoute
                        )
                    }
                }
                previousPoint = update.point
                arrivalEvent?.let { event ->
                    _arrivalEvent.emit(event)
                    stopTrackingLocation()
                }
            }
        }
    }
    fun onMapTapped(point: Point){
        val uiState = _uiState.value
        if (uiState.isNavigating || uiState.isLoadingRoute) return
        if (uiState.searchResults.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    searchResults = emptyList()
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedPoint = point
            )
        }
    }
    fun clearSelectedPoint(){
        routeJob?.cancel()
        _uiState.update {
            it.copy(
                selectedPoint = null,
                routeLoadingSource = null
            )
        }
    }
    fun drawRouteToSelectedPoint(){
        val selectedPoint = _uiState.value.selectedPoint
        if (selectedPoint != null){
            val place = Place("Pinned location", selectedPoint)
            loadRoute(place, RouteLoadingSource.SELECTED_POINT)
        }
    }
    fun onCenterLocationClicked(){
        val currentState = _uiState.value
        val currentLocation = currentState.userLocation
        if ((locationJob?.isActive == true || currentState.isNavigationActive) && currentLocation != null ) {
            viewModelScope.launch {
                _centerOnLocationEvent.emit(
                    CenterLocationEvent(
                        point = currentLocation,
                        enableTracking = true,
                        navigationMode = currentState.isNavigationActive,
                        bearing = currentState.userBearing
                    )
                )
            }
            return
        }
        if (centerLocationJob?.isActive == true) return
        centerLocationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCenteringLocation = true,
                    errorMessage = null
                )
            }
            try {
                val freshLocation = mapRepository.getCurrentPosition(forceFresh = true)
                if (freshLocation != null){
                    _uiState.update {
                        it.copy(
                            userLocation = freshLocation,
                            isCenteringLocation = false,
                            errorMessage = null
                        )
                    }
                    _centerOnLocationEvent.emit(
                        CenterLocationEvent(
                            Point(freshLocation.latitude, freshLocation.longitude),
                            false
                        )
                    )
                } else {
                    _uiState.update {
                        it.copy(
                            isCenteringLocation = false,
                            errorMessage = "Unable to get your current location. Check GPS and try again."
                        )
                    }
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isCenteringLocation = false
                    )
                }
            }
        }
    }
    private fun stopTrackingLocation(){
        locationJob?.cancel()
        locationJob = null
    }
    private fun loadRoute(destination: Place, source: RouteLoadingSource){
        if (routeJob?.isActive == true) return

        routeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedPoint = if (source == RouteLoadingSource.SEARCH) null else it.selectedPoint,
                    errorMessage = null,
                    routeLoadingSource = source
                )
            }
            try {
                val currentPos = mapRepository.getCurrentPosition() ?: _uiState.value.userLocation
                if (currentPos == null){
                    _uiState.update {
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
                        _uiState.update {
                            it.copy(
                                errorMessage = "Could not find a route to this location"
                            )
                        }
                        return@launch
                    }
                    is RouteOutcome.Error -> {
                        _uiState.update {
                            it.copy(
                                errorMessage = routeErrorMessage(outcome.reason)
                            )
                        }
                        return@launch
                    }
                }
                if (latLngRoute.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            errorMessage = "Could not find a route to this location"
                        )
                    }
                    return@launch
                }

                stopTrackingLocation()
                _uiState.update {
                    it.copy(
                        startPlace = start,
                        destinationPlace = destination,
                        routePoints = latLngRoute,
                        userLocation = currentPos,
                        userBearing = null,
                        remainingRoutePoints = latLngRoute,
                        isNavigating = latLngRoute.isNotEmpty(),
                        isNavigationActive = false,
                        searchResults = emptyList(),
                        selectedPoint = null,
                        routeLoadingSource = null
                    )
                }
            } finally {
                _uiState.update {
                    if (it.routeLoadingSource == source) {
                        it.copy(routeLoadingSource = null)
                    } else {
                        it
                    }
                }
            }
        }
    }
    private fun routeErrorMessage(reason: MapRequestError): String = when (reason) {
        MapRequestError.NETWORK -> "Could not load route. Check your internet connection."
        MapRequestError.SERVER -> "Routing service unavailable. Please try again."
        MapRequestError.INVALID_RESPONSE -> "Could not load route due to an unexpected response."
    }

    init {
        getCurrentPosition()
    }
}
