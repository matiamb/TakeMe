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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.gfreeman.takeme.R
import com.gfreeman.takeme.home.model.map.Place
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.viewmodel.map.ArrivalEvent
import com.gfreeman.takeme.home.viewmodel.map.MapViewModel
import com.gfreeman.takeme.home.viewmodel.map.NavigationUiState
import com.gfreeman.takeme.home.viewmodel.map.RouteDeviationState
import com.gfreeman.takeme.home.viewmodel.map.RouteLoadingSource
import com.gfreeman.takeme.home.viewmodel.map.SearchUiState
import com.gfreeman.takeme.home.viewmodel.map.hasRoute
import com.gfreeman.takeme.home.viewmodel.map.isActive
import kotlinx.coroutines.flow.Flow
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
    val hasRoute = navigation.hasRoute
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    fun withLocationPermission(action: () -> Unit) {
        if (PermissionUtils.hasLocationPermission(context)) {
            action()
        } else {
            onRequestPermission()
        }
    }

    MapScreenEffects(
        errorMessage = uiState.errorMessage,
        navigateToWeather = uiState.navigateToWeather,
        isNavigationActive = navigation.isActive,
        arrivalEvent = viewModel.arrivalEvent,
        onClearMessages = { viewModel.clearMessages() },
        onNavigateToWeather = onNavigateToWeather,
        onWeatherNavigationHandled = { viewModel.onWeatherNavigationHandled() },
        onArrived = onArrived
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            FabColumn(
                showCancelButton = hasRoute || uiState.selectedPoint != null,
                isCenteringLocation = uiState.isCenteringLocation,
                onCancelRoute = {
                    if (hasRoute) {
                        viewModel.cancelRoute(context)
                    } else {
                        viewModel.clearSelectedPoint()
                    }
                },
                onWeatherFabClicked = {
                    withLocationPermission { viewModel.onWeatherFabClicked() }
                },
                onMyLocationClicked = {
                    withLocationPermission { viewModel.onCenterLocationClicked() }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            MapCanvas(
                navigation = navigation,
                userLocation = uiState.userLocation,
                selectedPoint = uiState.selectedPoint,
                centerOnLocationEvent = viewModel.centerOnLocationEvent,
                onMapTapped = { point ->
                    focusManager.clearFocus()
                    viewModel.onMapTapped(point)
                },
                modifier = Modifier.fillMaxSize()
            )

            // Floating Search Overlay
            MapSearchBar(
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
                    withLocationPermission { viewModel.selectDestination(place) }
                },
                onSearchDestination = {
                    viewModel.performSearchPlaces()
                },
                modifier = Modifier.padding(paddingValues)
            )

            MapBottomOverlay(
                navigation = navigation,
                selectedPoint = uiState.selectedPoint,
                routeLoadingSource = uiState.routeLoadingSource,
                onDirectionsClick = {
                    withLocationPermission {
                        if (uiState.selectedPoint != null) {
                            viewModel.drawRouteToSelectedPoint()
                        }
                    }
                },
                onStartNavigationClick = {
                    withLocationPermission { viewModel.startTrackingLocation() }
                },
                onRecalculateClick = { viewModel.recalculateRoute() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            )
        }
    }
}

@Composable
private fun MapScreenEffects(
    errorMessage: String?,
    navigateToWeather: Point?,
    isNavigationActive: Boolean,
    arrivalEvent: Flow<ArrivalEvent>,
    onClearMessages: () -> Unit,
    onNavigateToWeather: (Point) -> Unit,
    onWeatherNavigationHandled: () -> Unit,
    onArrived: (Place?, Place) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val currentOnArrived by rememberUpdatedState(onArrived)

    LaunchedEffect(errorMessage) {
        errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            onClearMessages()
        }
    }
    LaunchedEffect(navigateToWeather) {
        navigateToWeather?.let { pos ->
            onNavigateToWeather(pos)
            onWeatherNavigationHandled()
        }
    }
    LaunchedEffect(arrivalEvent) {
        arrivalEvent.collect { event ->
            currentOnArrived(event.startPlace, event.destinationPlace)
        }
    }
    DisposableEffect(view, isNavigationActive) {
        view.keepScreenOn = isNavigationActive
        onDispose {
            view.keepScreenOn = false
        }
    }
}

@Composable
private fun MapBottomOverlay(
    navigation: NavigationUiState,
    selectedPoint: Point?,
    routeLoadingSource: RouteLoadingSource?,
    onDirectionsClick: () -> Unit,
    onStartNavigationClick: () -> Unit,
    onRecalculateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeNavigation = navigation as? NavigationUiState.Active
    val isNavigationActive = activeNavigation != null
    val hasRoute = navigation.hasRoute
    val deviationState = activeNavigation?.deviationState ?: RouteDeviationState.ON_ROUTE

    // Keep the last visible deviation state so the banner animates out smoothly when
    // transitioning back to ON_ROUTE instead of vanishing on the first exit frame.
    var lastDeviationState by remember { mutableStateOf(RouteDeviationState.OFF_ROUTE) }
    if (deviationState != RouteDeviationState.ON_ROUTE) {
        lastDeviationState = deviationState
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = !hasRoute && selectedPoint != null,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            MapActionFab(
                text = "Directions",
                onClick = onDirectionsClick,
                isLoading = routeLoadingSource == RouteLoadingSource.SELECTED_POINT
            )
        }
        AnimatedVisibility(
            visible = navigation is NavigationUiState.Preview,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            MapActionFab(
                text = "Start",
                onClick = onStartNavigationClick
            )
        }
        AnimatedVisibility(
            visible = isNavigationActive && deviationState != RouteDeviationState.ON_ROUTE,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            OffRouteBanner(
                deviationState = lastDeviationState,
                onRecalculateClick = onRecalculateClick
            )
        }
    }
}

@Composable
fun MapSearchBar(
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
