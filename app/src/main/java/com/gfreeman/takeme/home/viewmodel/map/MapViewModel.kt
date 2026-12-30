package com.gfreeman.takeme.home.viewmodel.map

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.model.favs.FavoriteItem
import com.gfreeman.takeme.home.model.favs.FavoriteRepository
import com.gfreeman.takeme.home.model.map.MapRepository
import com.gfreeman.takeme.home.model.map.MapRequestError
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.PlaceSearchOutcome
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.model.map.RouteOutcome
import com.gfreeman.takeme.home.model.map.formatPlaceDisplayName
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    val isSelectedPointSaved: Boolean = false,
    val isPreviewDestinationSaved: Boolean = false,
    val saveDestinationDialog: SaveDestinationDialogState? = null,
    val routeLoadingSource: RouteLoadingSource? = null,
    val isCenteringLocation: Boolean = false,
    @StringRes val userMessageRes: Int? = null,
    @StringRes val errorMessageRes: Int? = null,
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
    private val navigationTracker: NavigationTracker,
    private val favoriteRepository: FavoriteRepository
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
                    errorMessageRes = null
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
                                errorMessageRes = if (outcome.results.isEmpty()) {
                                    R.string.map_error_no_places_found
                                } else {
                                    null
                                }
                            )
                        }
                    }
                    is PlaceSearchOutcome.Error -> {
                        @StringRes val messageRes = when (outcome.reason) {
                            MapRequestError.NETWORK -> R.string.map_error_search_network
                            MapRequestError.SERVER -> R.string.map_error_search_server
                            MapRequestError.INVALID_RESPONSE -> R.string.map_error_search_invalid_response
                        }
                        _localState.update {
                            it.copy(
                                search = it.search.copy(results = emptyList()),
                                errorMessageRes = messageRes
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
    fun selectDestination(destination: Place, defaultStartName: String) {
        loadRoute(
            destination = destination,
            source = RouteLoadingSource.SEARCH,
            defaultStartName = defaultStartName
        )
    }

    /**
     * Fetches route from pre-defined favorite places.
     */
    fun getRouteFromFavs(startPlace: Place, destination: Place) {
        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            _localState.update { it.copy(errorMessageRes = null) }
            val latLngRoute = when (val outcome = mapRepository.getRoute(startPlace, destination)) {
                is RouteOutcome.Success -> outcome.points.map {
                    LatLng(
                        latitude = it.latitude,
                        longitude = it.longitude
                    )
                }
                RouteOutcome.NoRouteFound -> {
                    _localState.update {
                        it.copy(errorMessageRes = R.string.map_error_route_not_found)
                    }
                    return@launch
                }
                is RouteOutcome.Error -> {
                    _localState.update {
                        it.copy(errorMessageRes = outcome.reason.toRouteErrorMessageRes())
                    }
                    return@launch
                }
            }

            if (latLngRoute.isEmpty()) {
                _localState.update {
                    it.copy(errorMessageRes = R.string.map_error_favorite_route_load)
                }
                return@launch
            }

            navigationTracker.setPreviewRoute(
                startPlace = startPlace,
                destinationPlace = destination,
                routePoints = latLngRoute,
                isFromFavorites = true
            )
            _localState.update {
                it.copy(
                    search = it.search.copy(results = emptyList()),
                    selectedPoint = null,
                    isSelectedPointSaved = false,
                    isPreviewDestinationSaved = false
                )
            }
        }
    }

    /**
     * Fetches a route from the user's current position to a saved favorite destination.
     */
    fun getRouteToFavoriteDestination(destination: Place, defaultStartName: String) {
        loadRoute(
            destination = destination,
            source = null,
            defaultStartName = defaultStartName,
            cancelExisting = true,
            isFromFavorites = true
        )
    }

    /**
     * Cancels active navigation and clears drawn route.
     */
    fun cancelRoute() {
        routeJob?.cancel()
        navigationTracker.clearRoute()
        _localState.update {
            it.copy(
                selectedPoint = null,
                isSelectedPointSaved = false,
                isPreviewDestinationSaved = false,
                routeLoadingSource = null
            )
        }
    }

    fun clearSearchResults() {
        _localState.update { it.copy(search = it.search.copy(results = emptyList())) }
    }

    fun clearMessages() {
        _localState.update { it.copy(userMessageRes = null, errorMessageRes = null) }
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
                        errorMessageRes = R.string.map_error_weather_location_unavailable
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
        _localState.update { it.copy(isPreviewDestinationSaved = false) }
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
        _localState.update { it.copy(errorMessageRes = null) }
        navigationTracker.recalculateRoute(
            scope = viewModelScope,
            fallbackOrigin = _localState.value.userLocation,
            onError = { messageRes ->
                _localState.update { it.copy(errorMessageRes = messageRes) }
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
        _localState.update {
            it.copy(
                selectedPoint = point,
                isSelectedPointSaved = false
            )
        }
    }

    fun clearSelectedPoint() {
        routeJob?.cancel()
        _localState.update {
            it.copy(
                selectedPoint = null,
                isSelectedPointSaved = false,
                routeLoadingSource = null
            )
        }
    }

    fun drawRouteToSelectedPoint(
        defaultStartName: String,
        defaultDestinationName: String
    ) {
        val selectedPoint = _localState.value.selectedPoint
        if (selectedPoint != null) {
            val place = Place(defaultDestinationName, selectedPoint)
            loadRoute(
                destination = place,
                source = RouteLoadingSource.SELECTED_POINT,
                defaultStartName = defaultStartName
            )
        }
    }

    fun onSaveSelectedPointClicked(defaultDestinationName: String) {
        val selectedPoint = _localState.value.selectedPoint ?: return
        onSaveDestinationClicked(Place(defaultDestinationName, selectedPoint))
    }

    fun onSavePreviewDestinationClicked() {
        val preview = navigationTracker.state.value as? NavigationUiState.Preview ?: return
        onSaveDestinationClicked(preview.destinationPlace)
    }

    fun onSaveDestinationClicked(place: Place) {
        _localState.update {
            it.copy(saveDestinationDialog = SaveDestinationDialogState(place = place))
        }
    }

    fun onSaveDestinationNameChanged(name: String) {
        _localState.update { state ->
            val dialog = state.saveDestinationDialog ?: return@update state
            state.copy(saveDestinationDialog = dialog.copy(nameInput = name))
        }
    }

    fun dismissSaveDestinationDialog() {
        _localState.update { state ->
            if (state.saveDestinationDialog?.isSaving == true) {
                state
            } else {
                state.copy(saveDestinationDialog = null)
            }
        }
    }

    fun confirmSaveFavoriteDestination() {
        val dialog = _localState.value.saveDestinationDialog ?: return
        if (dialog.isSaving) return

        val resolvedName = dialog.nameInput.trim().ifEmpty {
            formatPlaceDisplayName(dialog.place.displayName).ifEmpty { dialog.place.displayName }
        }
        val destinationPlace = dialog.place.copy(displayName = resolvedName)

        viewModelScope.launch {
            _localState.update { state ->
                state.copy(
                    saveDestinationDialog = state.saveDestinationDialog?.copy(isSaving = true)
                )
            }
            try {
                val currentDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                val savedId = favoriteRepository.saveFavorite(
                    FavoriteItem.Destination(
                        destinationPlace = destinationPlace,
                        date = currentDate
                    )
                )
                if (savedId != null) {
                    val isPreview = navigationTracker.state.value is NavigationUiState.Preview
                    _localState.update {
                        it.copy(
                            saveDestinationDialog = null,
                            isSelectedPointSaved = if (it.selectedPoint != null) true else it.isSelectedPointSaved,
                            isPreviewDestinationSaved = if (isPreview) true else it.isPreviewDestinationSaved,
                            userMessageRes = R.string.favorite_destination_saved_message
                        )
                    }
                } else {
                    _localState.update { state ->
                        state.copy(
                            saveDestinationDialog = state.saveDestinationDialog?.copy(isSaving = false),
                            errorMessageRes = R.string.favorite_destination_save_error
                        )
                    }
                }
            } finally {
                _localState.update { state ->
                    if (state.saveDestinationDialog?.isSaving == true) {
                        state.copy(saveDestinationDialog = state.saveDestinationDialog.copy(isSaving = false))
                    } else {
                        state
                    }
                }
            }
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
                    errorMessageRes = null
                )
            }
            try {
                val freshLocation = mapRepository.getCurrentPosition(forceFresh = true)
                if (freshLocation != null) {
                    _localState.update {
                        it.copy(
                            userLocation = freshLocation,
                            isCenteringLocation = false,
                            errorMessageRes = null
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
                            errorMessageRes = R.string.map_error_location_unavailable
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
    private fun loadRoute(
        destination: Place,
        source: RouteLoadingSource?,
        defaultStartName: String,
        cancelExisting: Boolean = false,
        isFromFavorites: Boolean = false
    ) {
        if (cancelExisting) {
            routeJob?.cancel()
        } else if (routeJob?.isActive == true) {
            return
        }

        routeJob = viewModelScope.launch {
            val keepSelectedPoint = source == RouteLoadingSource.SELECTED_POINT
            _localState.update {
                it.copy(
                    selectedPoint = if (keepSelectedPoint) it.selectedPoint else null,
                    isSelectedPointSaved = if (keepSelectedPoint) it.isSelectedPointSaved else false,
                    errorMessageRes = null,
                    routeLoadingSource = source
                )
            }
            try {
                val currentPos = mapRepository.getCurrentPosition() ?: _localState.value.userLocation
                if (currentPos == null) {
                    _localState.update {
                        it.copy(
                            errorMessageRes = R.string.map_error_location_unavailable
                        )
                    }
                    return@launch
                }
                val start = Place(defaultStartName, currentPos)
                val latLngRoute = when (val outcome = mapRepository.getRoute(start, destination)) {
                    is RouteOutcome.Success -> outcome.points.map {
                        LatLng(
                            latitude = it.latitude,
                            longitude = it.longitude
                        )
                    }
                    RouteOutcome.NoRouteFound -> {
                        _localState.update {
                            it.copy(errorMessageRes = R.string.map_error_route_not_found)
                        }
                        return@launch
                    }
                    is RouteOutcome.Error -> {
                        _localState.update {
                            it.copy(errorMessageRes = outcome.reason.toRouteErrorMessageRes())
                        }
                        return@launch
                    }
                }
                if (latLngRoute.isEmpty()) {
                    _localState.update {
                        it.copy(errorMessageRes = R.string.map_error_route_not_found)
                    }
                    return@launch
                }

                navigationTracker.setPreviewRoute(
                    startPlace = start,
                    destinationPlace = destination,
                    routePoints = latLngRoute,
                    isFromFavorites = isFromFavorites
                )
                _localState.update {
                    it.copy(
                        userLocation = currentPos,
                        search = it.search.copy(results = emptyList()),
                        selectedPoint = null,
                        isSelectedPointSaved = false,
                        isPreviewDestinationSaved = if (source == RouteLoadingSource.SELECTED_POINT) {
                            it.isSelectedPointSaved
                        } else {
                            false
                        },
                        routeLoadingSource = null
                    )
                }
            } finally {
                if (source != null) {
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
    }

    init {
        getCurrentPosition()
    }
}
