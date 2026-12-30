package com.gfreeman.takeme.home.viewmodel.map

import androidx.annotation.StringRes
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.model.map.LocationUpdate
import com.gfreeman.takeme.home.model.map.MapRepository
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.model.map.RouteOutcome
import com.gfreeman.takeme.home.view.map.MapsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.maplibre.android.geometry.LatLng
import javax.inject.Inject

/**
 * Owns the stateful navigation session: preview route state, live GPS tracking,
 * arrival detection, remaining-route trimming, camera bearing resolution,
 * off-route detection, and manual route recalculation.
 *
 * Unscoped so Hilt provides one dedicated instance per [MapViewModel].
 */
class NavigationTracker @Inject constructor(
    private val mapRepository: MapRepository
) {
    private val _state = MutableStateFlow<NavigationUiState>(NavigationUiState.Idle)
    val state: StateFlow<NavigationUiState> = _state.asStateFlow()

    private val _arrivalEvent = MutableSharedFlow<ArrivalEvent>()
    val arrivalEvent: SharedFlow<ArrivalEvent> = _arrivalEvent.asSharedFlow()

    private var locationJob: Job? = null
    private var rerouteJob: Job? = null
    private var arrivalReadingsInRange = 0
    private var consecutiveOffRouteReadings = 0
    private var latestTrackedLocation: Point? = null

    private data class ArrivalCheckResult(
        val isNearDestination: Boolean,
        val arrivalEvent: ArrivalEvent?
    )

    private companion object {
        const val ARRIVAL_RADIUS_METERS = 50.0
        const val REQUIRED_ARRIVAL_READINGS = 2
    }

    /**
     * Loads a route in preview mode, stopping any previous active tracking session.
     */
    fun setPreviewRoute(
        startPlace: Place,
        destinationPlace: Place,
        routePoints: List<LatLng>,
        isFromFavorites: Boolean = false
    ) {
        stopTracking()
        _state.value = NavigationUiState.Preview(
            startPlace = startPlace,
            destinationPlace = destinationPlace,
            routePoints = routePoints,
            isFromFavorites = isFromFavorites
        )
    }

    /**
     * Starts live turn-by-turn location tracking for the currently loaded route.
     *
     * Collects [MapRepository.locationFlow] inside [scope] so tracking cancels automatically
     * with the caller's lifecycle, and forwards each GPS fix to [onLocationUpdated].
     */
    fun startTracking(
        scope: CoroutineScope,
        initialUserLocation: Point?,
        onLocationUpdated: (Point) -> Unit
    ) {
        val initialActiveState = when (val current = _state.value) {
            NavigationUiState.Idle -> return
            is NavigationUiState.Preview -> {
                val initialBearing = initialUserLocation?.let { loc ->
                    NavigationBearingCalculator.initialRouteBearing(
                        userLocation = loc,
                        route = current.routePoints
                    )
                }
                NavigationUiState.Active(
                    startPlace = current.startPlace,
                    destinationPlace = current.destinationPlace,
                    routePoints = current.routePoints,
                    remainingRoutePoints = current.routePoints,
                    bearing = initialBearing,
                    deviationState = RouteDeviationState.ON_ROUTE
                )
            }
            is NavigationUiState.Active -> {
                val initialBearing = initialUserLocation?.let { loc ->
                    NavigationBearingCalculator.initialRouteBearing(
                        userLocation = loc,
                        route = current.remainingRoutePoints
                    )
                }
                current.copy(
                    bearing = initialBearing ?: current.bearing,
                    deviationState = RouteDeviationState.ON_ROUTE
                )
            }
        }

        stopTracking()
        _state.value = initialActiveState
        latestTrackedLocation = initialUserLocation

        var previousPoint: Point? = initialUserLocation
        locationJob = scope.launch {
            mapRepository.locationFlow.collect { update ->
                latestTrackedLocation = update.point
                handleLocationUpdate(
                    update = update,
                    previousPoint = previousPoint,
                    onLocationUpdated = onLocationUpdated
                )
                previousPoint = update.point
            }
        }
    }

    /**
     * Requests a replacement route from the user's current position to the active destination.
     *
     * Preserves live GPS tracking, the existing route, and the original [NavigationUiState.Active.startPlace]
     * until a valid replacement route arrives.
     */
    fun recalculateRoute(
        scope: CoroutineScope,
        fallbackOrigin: Point?,
        onError: (Int) -> Unit
    ) {
        val active = _state.value as? NavigationUiState.Active ?: return
        if (rerouteJob?.isActive == true) return
        val origin = latestTrackedLocation ?: fallbackOrigin ?: return

        _state.update { current ->
            if (current is NavigationUiState.Active) {
                current.copy(deviationState = RouteDeviationState.RECALCULATING)
            } else {
                current
            }
        }

        rerouteJob = scope.launch {
            try {
                // Temporary Place for the API call only; active.startPlace stays unchanged.
                val outcome = mapRepository.getRoute(
                    startPlace = Place("Current position", origin),
                    destination = active.destinationPlace
                )

                // Ignore stale responses if the user canceled, arrived, or changed destination.
                val latestState = _state.value
                if (latestState !is NavigationUiState.Active ||
                    latestState.destinationPlace != active.destinationPlace
                ) {
                    return@launch
                }

                when (outcome) {
                    is RouteOutcome.Success -> applyRecalculatedRoute(
                        points = outcome.points,
                        fallbackOrigin = origin,
                        onError = onError
                    )
                    RouteOutcome.NoRouteFound -> {
                        handleRerouteFailure(
                            messageRes = R.string.map_error_reroute_not_found,
                            onError = onError
                        )
                    }
                    is RouteOutcome.Error -> {
                        handleRerouteFailure(
                            messageRes = outcome.reason.toRouteErrorMessageRes(),
                            onError = onError
                        )
                    }
                }
            } finally {
                // Safety net so cancellation can never leave the banner stuck in RECALCULATING.
                _state.update { current ->
                    if (current is NavigationUiState.Active &&
                        current.deviationState == RouteDeviationState.RECALCULATING
                    ) {
                        current.copy(deviationState = fallbackDeviationState())
                    } else {
                        current
                    }
                }
            }
        }
    }

    /**
     * Stops live GPS tracking, cancels any in-flight route recalculation, and resets counters.
     */
    fun stopTracking() {
        locationJob?.cancel()
        locationJob = null
        arrivalReadingsInRange = 0
        latestTrackedLocation = null
        resetOffRouteTracking()
    }

    /**
     * Stops tracking and clears the current route back to [NavigationUiState.Idle].
     */
    fun clearRoute() {
        stopTracking()
        _state.value = NavigationUiState.Idle
    }

    /**
     * Processes a single live GPS fix: checks arrival, trims the remaining route, resolves
     * camera bearing, evaluates off-route deviation, notifies [onLocationUpdated], and either
     * completes navigation on arrival or publishes the updated [NavigationUiState.Active].
     */
    private suspend fun handleLocationUpdate(
        update: LocationUpdate,
        previousPoint: Point?,
        onLocationUpdated: (Point) -> Unit
    ) {
        val active = _state.value as? NavigationUiState.Active ?: return
        val arrivalCheck = checkArrival(update.point, active)
        val updatedRemainingRoute = RouteProgressCalculator.getRemainingRoute(
            userLocation = update.point,
            remainingRoute = active.remainingRoutePoints
        )
        val resolvedBearing = NavigationBearingCalculator.resolveBearing(
            previousPoint = previousPoint,
            currentUpdate = update,
            lastBearing = active.bearing,
            remainingRoute = updatedRemainingRoute
        )
        val nextDeviationState = resolveDeviationState(
            userLocation = update.point,
            updatedRemainingRoute = updatedRemainingRoute,
            currentDeviationState = active.deviationState,
            arrivalCheck = arrivalCheck
        )

        onLocationUpdated(update.point)

        if (arrivalCheck.arrivalEvent != null) {
            _state.value = NavigationUiState.Idle
            // Emit before stopTracking() because stopTracking() cancels this collector coroutine.
            _arrivalEvent.emit(arrivalCheck.arrivalEvent)
            stopTracking()
        } else {
            _state.update { current ->
                if (current is NavigationUiState.Active) {
                    current.copy(
                        remainingRoutePoints = updatedRemainingRoute,
                        bearing = resolvedBearing,
                        deviationState = nextDeviationState
                    )
                } else {
                    current
                }
            }
        }
    }

    /**
     * Checks whether [currentPoint] is within [ARRIVAL_RADIUS_METERS] of the active destination
     * and produces an [ArrivalEvent] once [REQUIRED_ARRIVAL_READINGS] consecutive fixes match.
     */
    private fun checkArrival(
        currentPoint: Point,
        active: NavigationUiState.Active
    ): ArrivalCheckResult {
        val destination = active.destinationPlace
        val distanceToDestination = MapsManager.calculateDistance(currentPoint, destination.point)
        val distanceToRouteEnd = active.routePoints.lastOrNull()?.let { end ->
            MapsManager.calculateDistance(currentPoint, Point(end.latitude, end.longitude))
        }
        val effectiveDistance = minOf(distanceToDestination, distanceToRouteEnd ?: Double.POSITIVE_INFINITY)
        val isNearDestination = effectiveDistance <= ARRIVAL_RADIUS_METERS

        arrivalReadingsInRange = if (isNearDestination) arrivalReadingsInRange + 1 else 0

        val arrivalEvent = if (arrivalReadingsInRange >= REQUIRED_ARRIVAL_READINGS) {
            ArrivalEvent(
                startPlace = active.startPlace,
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
     * Arrival near the destination always takes priority, and an active [rerouteJob] keeps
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
     * Validates a recalculated route response (requiring at least 2 points), trims it against
     * the latest tracked GPS position in case the user moved during the request, and swaps it
     * into [NavigationUiState.Active] while preserving the original start place.
     */
    private fun applyRecalculatedRoute(
        points: List<Point>,
        fallbackOrigin: Point,
        onError: (Int) -> Unit
    ) {
        val latLngRoute = points.map {
            LatLng(latitude = it.latitude, longitude = it.longitude)
        }
        if (latLngRoute.size < 2) {
            handleRerouteFailure(
                messageRes = R.string.map_error_reroute_not_found,
                onError = onError
            )
            return
        }

        val currentPos = latestTrackedLocation ?: fallbackOrigin
        val trimmed = RouteProgressCalculator.getRemainingRoute(
            userLocation = currentPos,
            remainingRoute = latLngRoute
        )
        val updatedRemaining = if (trimmed.size >= 2) trimmed else latLngRoute

        consecutiveOffRouteReadings = 0
        _state.update { current ->
            if (current is NavigationUiState.Active) {
                current.copy(
                    routePoints = latLngRoute,
                    remainingRoutePoints = updatedRemaining,
                    bearing = current.bearing
                        ?: NavigationBearingCalculator.initialRouteBearing(
                            userLocation = currentPos,
                            route = updatedRemaining
                        ),
                    deviationState = RouteDeviationState.ON_ROUTE
                )
            } else {
                current
            }
        }
    }

    /**
     * Cancels any running recalculation job and resets the consecutive off-route counter.
     * Called whenever tracking starts, stops, cancels, or loads a brand-new preview route.
     */
    private fun resetOffRouteTracking() {
        rerouteJob?.cancel()
        rerouteJob = null
        consecutiveOffRouteReadings = 0
    }

    /**
     * Determines which non-loading deviation state should be restored after a recalculation
     * fails or is cancelled: stays [RouteDeviationState.OFF_ROUTE] if the user is still
     * confirmed off-route, otherwise returns [RouteDeviationState.ON_ROUTE].
     */
    private fun fallbackDeviationState(): RouteDeviationState =
        if (consecutiveOffRouteReadings >= OffRouteDetector.REQUIRED_OFF_ROUTE_READINGS) {
            RouteDeviationState.OFF_ROUTE
        } else {
            RouteDeviationState.ON_ROUTE
        }

    /**
     * Keeps active navigation running with the existing route when recalculation fails,
     * restoring the banner state via [fallbackDeviationState] and surfacing [messageRes] via [onError].
     */
    private fun handleRerouteFailure(@StringRes messageRes: Int, onError: (Int) -> Unit) {
        _state.update { current ->
            if (current is NavigationUiState.Active) {
                current.copy(deviationState = fallbackDeviationState())
            } else {
                current
            }
        }
        onError(messageRes)
    }
}
