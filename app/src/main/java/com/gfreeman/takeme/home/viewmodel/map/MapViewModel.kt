package com.gfreeman.takeme.home.viewmodel.map

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gfreeman.takeme.home.model.map.LocationUpdate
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
    val isCenteringLocation: Boolean = false,
    val routeDeviationState: RouteDeviationState = RouteDeviationState.ON_ROUTE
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
    private var rerouteJob: Job? = null
    private var centerLocationJob: Job? = null
    private var arrivalReadingsInRange = 0
    private var consecutiveOffRouteReadings = 0
    private data class ArrivalCheckResult(
        val isNearDestination: Boolean,
        val arrivalEvent: ArrivalEvent?
    )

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
                    selectedPoint = null,
                    routeDeviationState = RouteDeviationState.ON_ROUTE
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
                    routeLoadingSource = null,
                    routeDeviationState = RouteDeviationState.ON_ROUTE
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
    /**
     * Starts active turn-by-turn location tracking for the currently loaded route.
     * Resets navigation counters, aligns the initial camera heading, and delegates each live GPS
     * fix from [MapRepository.locationFlow] to [handleLocationUpdate].
     */
    fun startTrackingLocation() {
        locationJob?.cancel()
        arrivalReadingsInRange = 0
        resetOffRouteTracking()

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
                userBearing = initialBearing ?: it.userBearing,
                routeDeviationState = RouteDeviationState.ON_ROUTE
            )
        }

        var previousPoint: Point? = currentStateSnapshot.userLocation
        locationJob = viewModelScope.launch {
            mapRepository.locationFlow.collect { update ->
                handleLocationUpdate(update, previousPoint)
                previousPoint = update.point
            }
        }
    }

    /**
     * Requests a new route from the user's current position to the existing destination when the
     * user taps "Recalculate" on the off-route banner.
     *
     * Keeps live GPS tracking, camera mode, the old route, and the original [MapUiState.startPlace]
     * intact until a valid replacement route arrives.
     */
    fun recalculateRoute() {
        val state = _uiState.value
        if (!state.isNavigationActive || rerouteJob?.isActive == true) return
        val origin = state.userLocation ?: return
        val destination = state.destinationPlace ?: return

        _uiState.update {
            it.copy(
                routeDeviationState = RouteDeviationState.RECALCULATING,
                errorMessage = null
            )
        }

        rerouteJob = viewModelScope.launch {
            try {
                // Temporary Place for the API call only; uiState.startPlace stays unchanged.
                val outcome = mapRepository.getRoute(
                    startPlace = Place("Current position", origin),
                    destination = destination
                )

                // Ignore stale responses if the user cancelled, arrived, or changed destination.
                val latestState = _uiState.value
                if (!latestState.isNavigationActive || latestState.destinationPlace != destination) {
                    return@launch
                }

                when (outcome) {
                    is RouteOutcome.Success -> applyRecalculatedRoute(
                        points = outcome.points,
                        fallbackOrigin = origin,
                        latestLocation = latestState.userLocation
                    )
                    RouteOutcome.NoRouteFound -> {
                        handleRerouteFailure("Could not find a new route to your destination")
                    }
                    is RouteOutcome.Error -> {
                        handleRerouteFailure(routeErrorMessage(outcome.reason))
                    }
                }
            } finally {
                // Safety net so cancellation can never leave the banner stuck in RECALCULATING.
                _uiState.update { current ->
                    if (current.routeDeviationState == RouteDeviationState.RECALCULATING) {
                        current.copy(
                            routeDeviationState = fallbackDeviationState(current.isNavigationActive)
                        )
                    } else {
                        current
                    }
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
    /**
     * Processes a single live GPS fix: checks arrival, advances route progress and camera bearing,
     * evaluates off-route state, publishes the updated UI state, and triggers arrival if confirmed.
     */
    private suspend fun handleLocationUpdate(update: LocationUpdate, previousPoint: Point?) {
        // Read a snapshot outside `_uiState.update` so mutable counters aren't mutated inside the lambda.
        val snapshot = _uiState.value
        val arrivalCheck = checkArrival(update.point, snapshot)
        val updatedRemainingRoute = RouteProgressCalculator.getRemainingRoute(
            userLocation = update.point,
            remainingRoute = snapshot.remainingRoutePoints
        )
        val resolvedBearing = NavigationBearingCalculator.resolveBearing(
            previousPoint = previousPoint,
            currentUpdate = update,
            lastBearing = snapshot.userBearing,
            remainingRoute = updatedRemainingRoute
        )
        val nextDeviationState = resolveDeviationState(
            userLocation = update.point,
            updatedRemainingRoute = updatedRemainingRoute,
            currentDeviationState = snapshot.routeDeviationState,
            arrivalCheck = arrivalCheck
        )

        publishLocationUpdate(
            point = update.point,
            bearing = resolvedBearing,
            remainingRoute = updatedRemainingRoute,
            deviationState = nextDeviationState,
            hasArrived = arrivalCheck.arrivalEvent != null
        )

        arrivalCheck.arrivalEvent?.let { event ->
            _arrivalEvent.emit(event)
            stopTrackingLocation()
        }
    }

    /**
     * Checks whether [currentPoint] is within [ARRIVAL_RADIUS_METERS] of the destination and
     * builds an [ArrivalEvent] once [REQUIRED_ARRIVAL_READINGS] consecutive readings match.
     */
    private fun checkArrival(currentPoint: Point, snapshot: MapUiState): ArrivalCheckResult {
        val destination = snapshot.destinationPlace
        val distanceToDestination = destination?.let {
            MapsManager.calculateDistance(currentPoint, it.point)
        }
        val isNearDestination =
            distanceToDestination != null && distanceToDestination <= ARRIVAL_RADIUS_METERS

        arrivalReadingsInRange = if (isNearDestination) arrivalReadingsInRange + 1 else 0

        val arrivalEvent = if (destination != null && arrivalReadingsInRange >= REQUIRED_ARRIVAL_READINGS) {
            ArrivalEvent(
                startPlace = snapshot.startPlace,
                destinationPlace = destination
            )
        } else {
            null
        }
        return ArrivalCheckResult(
            isNearDestination = isNearDestination,
            arrivalEvent = arrivalEvent
        )
    }

    /**
     * Computes the next [RouteDeviationState] for a GPS update using [OffRouteDetector].
     * Arrival always takes priority near the destination, and an active [rerouteJob] keeps
     * [RouteDeviationState.RECALCULATING] visible until the request finishes.
     */
    private fun resolveDeviationState(
        userLocation: Point,
        updatedRemainingRoute: List<LatLng>,
        currentDeviationState: RouteDeviationState,
        arrivalCheck: ArrivalCheckResult
    ): RouteDeviationState {
        if (arrivalCheck.arrivalEvent != null) {
            consecutiveOffRouteReadings = 0
            return RouteDeviationState.ON_ROUTE
        }
        if (arrivalCheck.isNearDestination) {
            consecutiveOffRouteReadings = 0
            return if (rerouteJob?.isActive == true) {
                RouteDeviationState.RECALCULATING
            } else {
                RouteDeviationState.ON_ROUTE
            }
        }

        val evaluation = OffRouteDetector.evaluate(
            userLocation = userLocation,
            remainingRoute = updatedRemainingRoute,
            consecutiveOffRouteReadings = consecutiveOffRouteReadings
        )
        consecutiveOffRouteReadings = evaluation.consecutiveOffRouteReadings

        return when {
            rerouteJob?.isActive == true -> RouteDeviationState.RECALCULATING
            evaluation.isOffRoute -> RouteDeviationState.OFF_ROUTE
            evaluation.consecutiveOffRouteReadings == 0 -> RouteDeviationState.ON_ROUTE
            // Still debouncing (1–2 off-route readings): keep the current UI state unchanged.
            else -> currentDeviationState
        }
    }

    /**
     * Publishes a processed GPS fix to [_uiState], either clearing navigation fields on arrival
     * or updating the live position, camera bearing, remaining polyline, and deviation banner state.
     */
    private fun publishLocationUpdate(
        point: Point,
        bearing: Float?,
        remainingRoute: List<LatLng>,
        deviationState: RouteDeviationState,
        hasArrived: Boolean
    ) {
        _uiState.update { currentState ->
            if (hasArrived) {
                currentState.copy(
                    userLocation = point,
                    userBearing = null,
                    routePoints = emptyList(),
                    remainingRoutePoints = emptyList(),
                    isNavigating = false,
                    isNavigationActive = false,
                    startPlace = null,
                    destinationPlace = null,
                    routeDeviationState = RouteDeviationState.ON_ROUTE
                )
            } else {
                currentState.copy(
                    userLocation = point,
                    userBearing = bearing,
                    remainingRoutePoints = remainingRoute,
                    routeDeviationState = deviationState
                )
            }
        }
    }

    /**
     * Validates a recalculated route response, trims it against the user's latest GPS position
     * (in case they moved during the network call), and swaps it into [_uiState] seamlessly.
     */
    private fun applyRecalculatedRoute(
        points: List<Point>,
        fallbackOrigin: Point,
        latestLocation: Point?
    ) {
        val latLngRoute = points.map {
            LatLng(latitude = it.latitude, longitude = it.longitude)
        }
        if (latLngRoute.size < 2) {
            handleRerouteFailure("Could not find a new route to your destination")
            return
        }

        val currentPos = latestLocation ?: fallbackOrigin
        val trimmed = RouteProgressCalculator.getRemainingRoute(
            userLocation = currentPos,
            remainingRoute = latLngRoute
        )
        val updatedRemaining = if (trimmed.size >= 2) trimmed else latLngRoute

        consecutiveOffRouteReadings = 0
        _uiState.update { current ->
            current.copy(
                routePoints = latLngRoute,
                remainingRoutePoints = updatedRemaining,
                userBearing = current.userBearing
                    ?: NavigationBearingCalculator.initialRouteBearing(
                        userLocation = currentPos,
                        route = updatedRemaining
                    ),
                routeDeviationState = RouteDeviationState.ON_ROUTE
            )
        }
    }

    /**
     * Stops live GPS tracking and cancels any in-flight route recalculation.
     */
    private fun stopTrackingLocation() {
        locationJob?.cancel()
        locationJob = null
        resetOffRouteTracking()
    }

    /**
     * Cancels any running recalculation job and resets the consecutive off-route reading counter.
     * Called whenever navigation starts, stops, cancels, or loads a brand-new route.
     */
    private fun resetOffRouteTracking() {
        rerouteJob?.cancel()
        rerouteJob = null
        consecutiveOffRouteReadings = 0
    }

    /**
     * Determines which non-loading deviation state should be displayed after a recalculation fails
     * or is interrupted: stays [RouteDeviationState.OFF_ROUTE] if navigation is still active and
     * the user is still off-route, otherwise returns [RouteDeviationState.ON_ROUTE].
     */
    private fun fallbackDeviationState(isNavigationActive: Boolean): RouteDeviationState =
        if (isNavigationActive && consecutiveOffRouteReadings >= OffRouteDetector.REQUIRED_OFF_ROUTE_READINGS) {
            RouteDeviationState.OFF_ROUTE
        } else {
            RouteDeviationState.ON_ROUTE
        }

    /**
     * Keeps active navigation running with the existing route when recalculation fails,
     * restoring the banner state via [fallbackDeviationState] and surfacing [message] as a toast.
     */
    private fun handleRerouteFailure(message: String) {
        _uiState.update { current ->
            current.copy(
                routeDeviationState = fallbackDeviationState(current.isNavigationActive),
                errorMessage = message
            )
        }
    }

    /**
     * Loads a new route in preview mode (`isNavigationActive = false`) from the user's current
     * location to [destination], showing the loading indicator associated with [source].
     */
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
                        routeLoadingSource = null,
                        routeDeviationState = RouteDeviationState.ON_ROUTE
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
