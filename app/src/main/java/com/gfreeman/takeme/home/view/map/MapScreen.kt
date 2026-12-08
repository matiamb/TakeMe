package com.gfreeman.takeme.home.view.map

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.viewmodel.map.MapViewModel
import com.gfreeman.takeme.home.viewmodel.map.NavigationUiState
import com.gfreeman.takeme.home.viewmodel.map.RouteDeviationState
import com.gfreeman.takeme.home.viewmodel.map.RouteLoadingSource
import com.gfreeman.takeme.home.viewmodel.map.SearchUiState
import com.gfreeman.takeme.home.viewmodel.map.hasRoute
import com.gfreeman.takeme.home.viewmodel.map.routePointsOrEmpty
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import java.util.Locale
import kotlin.math.roundToInt

/**
 * MapScreen Composable using Material 3 Scaffold layout.
 */
@Composable
fun MapScreen(
    viewModel: MapViewModel,
    onNavigateToWeather: (Point) -> Unit,
    onRequestPermission: () -> Unit,
    onArrived: (Place?, Place) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navigation = uiState.navigation
    val activeNavigation = navigation as? NavigationUiState.Active
    val isNavigationActive = activeNavigation != null
    val hasRoute = navigation.hasRoute
    val routePoints = navigation.routePointsOrEmpty
    val remainingRoutePoints = activeNavigation?.remainingRoutePoints ?: routePoints
    val userBearing = activeNavigation?.bearing
    val deviationState = activeNavigation?.deviationState ?: RouteDeviationState.ON_ROUTE
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapsManager = MapsManager

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var currentStyle by remember { mutableStateOf<Style?>(null) }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply {
            onCreate(null)
        }
    }
    var hasCenteredOnce by remember { mutableStateOf(false) }
    var wasNavigationActive by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    // Toast error observer
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    // Update polyline route on map whenever routePoints changes
    LaunchedEffect(routePoints, currentStyle, mapLibreMap) {
        val style = currentStyle
        val map = mapLibreMap
        if (map != null && style != null && routePoints.isNotEmpty()) {
            val routeToDraw = if (isNavigationActive && remainingRoutePoints.size >= 2) {
                remainingRoutePoints
            } else {
                routePoints
            }
            MapsManager.addRouteToMap(routeToDraw, style, context)
            if (!isNavigationActive) {
                MapsManager.fitCameraToRoute(map, route = routePoints, context = context)
            }
        } else if (style != null && style.getSourceAs<GeoJsonSource>("route-source") != null) {
            MapsManager.clearRoute(style)
        }
    }
    //updates the route blueline to the user movements
    LaunchedEffect(remainingRoutePoints, currentStyle) {
        val style = currentStyle
        if (style != null && remainingRoutePoints.size >= 2) {
            MapsManager.updateRouteOnMap(remainingRoutePoints, style)
        }
    }
    LaunchedEffect(isNavigationActive, mapLibreMap, currentStyle) {
        val map = mapLibreMap
        val style = currentStyle
        if (map != null && style != null) {
            if (isNavigationActive) {
                uiState.userLocation?.let { loc ->
                    mapsManager.enterNavigationCamera(map, style, loc, userBearing, context)
                }
                wasNavigationActive = true
            } else if (wasNavigationActive) {
                mapsManager.exitNavigationCamera(map)
                wasNavigationActive = false
            }
        }
    }
    LaunchedEffect(uiState.navigateToWeather) {
        uiState.navigateToWeather?.let { pos ->
            onNavigateToWeather(pos)
            viewModel.onWeatherNavigationHandled()
        }
    }
    LaunchedEffect(mapLibreMap, currentStyle, uiState.userLocation, userBearing) {
        val map = mapLibreMap
        val style = currentStyle
        val userLoc = uiState.userLocation
        if(map != null && style != null && userLoc != null) {
            mapsManager.updateLocationPuck(map, style, userLoc, context, userBearing)
        }
        if (map != null && style != null && routePoints.isEmpty() && !hasCenteredOnce) {
            mapsManager.enableLocationComponent(map, style, context)
            if (userLoc != null) {
                map.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(userLoc.latitude, userLoc.longitude),
                        15.0
                    )
                )
                hasCenteredOnce = true
            }
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.arrivalEvent.collect { event ->
            onArrived(event.startPlace, event.destinationPlace)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.centerOnLocationEvent.collect { event ->
            val map = mapLibreMap
            val style = currentStyle
            if (map != null && style != null){
                if (event.navigationMode) {
                    mapsManager.enterNavigationCamera(map, style, event.point, event.bearing, context)
                } else {
                    mapsManager.centerOnFreshLocation(map, style, event.point, context,
                        event.enableTracking)
                }
                hasCenteredOnce = true
            }
        }
    }
    LaunchedEffect(uiState.selectedPoint, currentStyle) {
        val style = currentStyle ?: return@LaunchedEffect
        val point = uiState.selectedPoint
        if (point != null){
            MapsManager.showSelectedPin(
                point = LatLng(point.latitude, point.longitude),
                style,
                context
            )
        } else {
            MapsManager.clearSelectedPin(style)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            FabColumn(
                showCancelButton = hasRoute || uiState.selectedPoint != null,
                isCenteringLocation = uiState.isCenteringLocation,
                onCancelRoute = {
                    if (hasRoute){
                        viewModel.cancelRoute(context)
                    } else {
                        viewModel.clearSelectedPoint()
                    }
                },
                onWeatherFabClicked = {
                    if (PermissionUtils.hasLocationPermission(context)){
                        viewModel.onWeatherFabClicked()
                    } else {
                        onRequestPermission()
                    }
                },
                onMyLocationClicked = {
                    if (PermissionUtils.hasLocationPermission(context)){
                        viewModel.onCenterLocationClicked()
                    } else {
                        onRequestPermission()
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // 1. MapLibre Map Embedded via AndroidView
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    mapView.apply {
                        getMapAsync { map ->
                            map.setStyle("https://tiles.openfreemap.org/styles/liberty") { style ->
                                mapLibreMap = map
                                currentStyle = style
                                val userLoc = uiState.userLocation
                                // Enable location blue dot and pulse ring
                                mapsManager.enableLocationComponent(map, style, context)
                                if (!isNavigationActive) {
                                    if (userLoc == null){
                                        map.cameraPosition = CameraPosition.Builder()
                                            .target(
                                                LatLng(
                                                    0.0,
                                                    0.0
                                                )
                                            )
                                            .build()
                                    } else {
                                        map.cameraPosition = CameraPosition.Builder()
                                            .target(
                                                LatLng(
                                                    userLoc.latitude,
                                                    userLoc.longitude
                                                )
                                            )
                                            .zoom(15.0)
                                            .build()
                                        hasCenteredOnce = true
                                    }
                                }

                            }
                        }
                    }
                }
            )
            // listener for taps on the map
            DisposableEffect(mapLibreMap) {
                val map = mapLibreMap ?: return@DisposableEffect onDispose {}
                val listener = MapLibreMap.OnMapClickListener { latLng ->
                    focusManager.clearFocus()
                    viewModel.onMapTapped(Point(latLng.latitude, latLng.longitude))
                    true
                }
                map.addOnMapClickListener(listener)
                onDispose {
                    map.removeOnMapClickListener(listener)
                }
            }
            // 2. Lifecycle Management for MapView
            DisposableEffect(lifecycleOwner, mapView) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> mapView.onStart()
                        Lifecycle.Event.ON_RESUME -> mapView.onResume()
                        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                        Lifecycle.Event.ON_STOP -> mapView.onStop()
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        mapView.onPause()
                    }
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        mapView.onStop()
                    }
                    mapView.onDestroy()
                }
            }
            val view = LocalView.current
            DisposableEffect(view, isNavigationActive) {
                view.keepScreenOn = isNavigationActive
                onDispose {
                    view.keepScreenOn = false
                }
            }

            // 3. Floating Search Overlay
            SearchBar(
                searchState = uiState.search,
                isLoadingSearchRoute = uiState.routeLoadingSource == RouteLoadingSource.SEARCH,
                isLoadingRoute = uiState.isLoadingRoute,
                onValueChange = { text ->
                    viewModel.onSearchQueryChanged(text)
                },
                onClearSearchClicked = {
                    viewModel.onSearchQueryChanged("")
                    viewModel.clearSearchResults()
                },
                onDestinationSelected = { place ->
                    if (PermissionUtils.hasLocationPermission(context)){
                        viewModel.selectDestination(place)
                    } else {
                        onRequestPermission()
                    }
                },
                onSearchDestination = {
                    viewModel.performSearchPlaces()
                },
                modifier = Modifier.padding(paddingValues)
            )
            AnimatedVisibility(
                visible = !hasRoute && uiState.selectedPoint != null,
                enter = fadeIn() + slideInVertically { it  },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            ){
                MapActionFab(
                    text = "Directions",
                    onClick = {
                        if (PermissionUtils.hasLocationPermission(context)) {
                            val point = uiState.selectedPoint
                            if (point != null){
                                viewModel.drawRouteToSelectedPoint()
                            }
                        } else {
                            onRequestPermission()
                        }
                    },
                    isLoading = uiState.routeLoadingSource == RouteLoadingSource.SELECTED_POINT
                )
            }
            AnimatedVisibility(
                visible = navigation is NavigationUiState.Preview,
                enter = fadeIn() + slideInVertically { it  },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            ){
                MapActionFab(
                    text = "Start",
                    onClick = {
                        viewModel.startTrackingLocation()
                    }
                )
            }
            // Keep the last visible deviation state so the banner animates out smoothly when
            // transitioning back to ON_ROUTE instead of vanishing on the first exit frame.
            var lastDeviationState by remember { mutableStateOf(RouteDeviationState.OFF_ROUTE) }
            if (deviationState != RouteDeviationState.ON_ROUTE) {
                lastDeviationState = deviationState
            }
            AnimatedVisibility(
                visible = isNavigationActive &&
                    deviationState != RouteDeviationState.ON_ROUTE,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            ) {
                OffRouteBanner(
                    deviationState = lastDeviationState,
                    onRecalculateClick = { viewModel.recalculateRoute() }
                )
            }
        }
    }
}

@Composable
fun SearchBar(
    searchState: SearchUiState,
    isLoadingSearchRoute: Boolean,
    isLoadingRoute: Boolean,
    onValueChange: (String) -> Unit,
    onClearSearchClicked: () -> Unit,
    onDestinationSelected: (Place) -> Unit,
    onSearchDestination: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        val focusManager = LocalFocusManager.current
        OutlinedTextField(
            value = searchState.query,
            onValueChange = { text ->
                onValueChange(text)
            },
            placeholder = { Text("Search places or destination...") },
            leadingIcon = {
                if (searchState.isSearching || isLoadingSearchRoute) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Icon",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            },
            trailingIcon = {
                if (searchState.query.isNotEmpty()) {
                    IconButton(onClick = onClearSearchClicked) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Clear Search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                onSearchDestination()
                focusManager.clearFocus()
            }),
            modifier = Modifier.fillMaxWidth()
        )

        // Search Results Dropdown List
        AnimatedVisibility(
            visible = searchState.results.isNotEmpty() && !isLoadingRoute,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    items(searchState.results) { result ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isLoadingRoute) {
                                    onDestinationSelected(result.place)
                                    focusManager.clearFocus()
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = result.place.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            result.distanceMeters?.let { meters ->
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = formatDistance(meters),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun FabColumn(
    showCancelButton: Boolean,
    isCenteringLocation: Boolean,
    onCancelRoute: () -> Unit,
    onWeatherFabClicked: () -> Unit,
    onMyLocationClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    //To eliminate extra padding on small fabs which makes gaps uneven
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides(0.dp) ) {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier
        ) {
            // Cancel Route FAB
            if (showCancelButton) {
                SmallFloatingActionButton(
                    onClick = onCancelRoute,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_map_cancel_route),
                        contentDescription = "Cancel Route"
                    )
                }
            }
            SmallFloatingActionButton(
                onClick = { if (!isCenteringLocation) onMyLocationClicked() },
            ) {
                if (isCenteringLocation){
                    val composition by rememberLottieComposition(
                        LottieCompositionSpec.RawRes(R.raw.location_loading)
                    )
                    LottieAnimation(
                        composition = composition,
                        iterations = LottieConstants.IterateForever,
                        modifier = Modifier
                            .size(36.dp)
                    )
                } else{
                    Icon(
                        painterResource(R.drawable.ic_my_location_24),
                        contentDescription = "My location"
                    )
                }
            }

            // Weather Forecast FAB
            FloatingActionButton(
                onClick = onWeatherFabClicked
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_forecast_sunny),
                    contentDescription = "Weather Forecast",
                    tint = null,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}
@Composable
fun MapActionFab(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false
){
    ExtendedFloatingActionButton(
        onClick = { if (!isLoading) onClick() },
        expanded = !isLoading,
        icon = {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Icon(
                    painterResource(R.drawable.ic_navigation_24),
                    contentDescription = text
                )
            }
        },
        text = {
            Text(
                text = text
            )
        },
        modifier = modifier
    )
}

/**
 * Non-blocking navigation banner shown when the user deviates from the active route or while
 * a replacement route is being recalculated.
 */
@Composable
private fun OffRouteBanner(
    deviationState: RouteDeviationState,
    onRecalculateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (deviationState) {
                RouteDeviationState.OFF_ROUTE -> {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Off route",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onRecalculateClick,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(text = "Recalculate")
                    }
                }
                RouteDeviationState.RECALCULATING -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Recalculating route...",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                RouteDeviationState.ON_ROUTE -> Unit
            }
        }
    }
}

private fun formatDistance(distanceMeters: Double): String {
    val roundedMeters = distanceMeters.roundToInt()
    return when {
        roundedMeters < 1000 -> "$roundedMeters m"
        distanceMeters < 10_000.0 -> String.format(Locale.getDefault(), "%.1f km", distanceMeters / 1000.0)
        else -> "${(distanceMeters / 1000.0).roundToInt()} km"
    }
}
