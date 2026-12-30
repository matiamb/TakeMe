package com.gfreeman.takeme.home.view.map

import android.widget.Toast
import androidx.annotation.StringRes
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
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
import androidx.compose.ui.res.stringResource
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
import com.gfreeman.takeme.home.model.map.formatPlaceDisplayName
import com.gfreeman.takeme.home.view.fav.SaveFavoriteDialog
import com.gfreeman.takeme.home.viewmodel.map.ArrivalEvent
import com.gfreeman.takeme.home.viewmodel.map.MapViewModel
import com.gfreeman.takeme.home.viewmodel.map.NavigationUiState
import com.gfreeman.takeme.home.viewmodel.map.RouteDeviationState
import com.gfreeman.takeme.home.viewmodel.map.RouteLoadingSource
import com.gfreeman.takeme.home.viewmodel.map.SearchUiState
import com.gfreeman.takeme.home.viewmodel.map.hasRoute
import com.gfreeman.takeme.home.viewmodel.map.isActive
import kotlinx.coroutines.flow.Flow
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
    val myLocationLabel = stringResource(R.string.map_my_location)
    val pinnedLocationLabel = stringResource(R.string.map_pinned_location)

    fun withLocationPermission(action: () -> Unit) {
        if (PermissionUtils.hasLocationPermission(context)) {
            action()
        } else {
            onRequestPermission()
        }
    }

    MapScreenEffects(
        userMessageRes = uiState.userMessageRes,
        errorMessageRes = uiState.errorMessageRes,
        navigateToWeather = uiState.navigateToWeather,
        isNavigationActive = navigation.isActive,
        arrivalEvent = viewModel.arrivalEvent,
        onClearMessages = { viewModel.clearMessages() },
        onNavigateToWeather = onNavigateToWeather,
        onWeatherNavigationHandled = { viewModel.onWeatherNavigationHandled() },
        onArrived = onArrived
    )

    uiState.saveDestinationDialog?.let { dialogState ->
        SaveFavoriteDialog(
            title = stringResource(R.string.favorite_destination_dialog_title),
            destinationNameInput = dialogState.nameInput,
            destinationPlaceholder = formatPlaceDisplayName(dialogState.place.displayName),
            onDestinationNameChanged = { viewModel.onSaveDestinationNameChanged(it) },
            onSave = { viewModel.confirmSaveFavoriteDestination() },
            onDismiss = { viewModel.dismissSaveDestinationDialog() },
            isSaving = dialogState.isSaving
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            FabColumn(
                showCancelButton = hasRoute || uiState.selectedPoint != null,
                isCenteringLocation = uiState.isCenteringLocation,
                onCancelRoute = {
                    if (hasRoute) {
                        viewModel.cancelRoute()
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
                    withLocationPermission {
                        viewModel.selectDestination(place, myLocationLabel)
                    }
                },
                onSearchDestination = {
                    viewModel.performSearchPlaces()
                },
                modifier = Modifier.padding(paddingValues)
            )

            MapBottomOverlay(
                navigation = navigation,
                selectedPoint = uiState.selectedPoint,
                isSelectedPointSaved = uiState.isSelectedPointSaved,
                isPreviewDestinationSaved = uiState.isPreviewDestinationSaved,
                routeLoadingSource = uiState.routeLoadingSource,
                onDirectionsClick = {
                    withLocationPermission {
                        if (uiState.selectedPoint != null) {
                            viewModel.drawRouteToSelectedPoint(
                                defaultStartName = myLocationLabel,
                                defaultDestinationName = pinnedLocationLabel
                            )
                        }
                    }
                },
                onSaveSelectedPointClick = {
                    viewModel.onSaveSelectedPointClicked(pinnedLocationLabel)
                },
                onSavePreviewDestinationClick = {
                    viewModel.onSavePreviewDestinationClicked()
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
    @StringRes userMessageRes: Int?,
    @StringRes errorMessageRes: Int?,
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

    LaunchedEffect(userMessageRes, errorMessageRes) {
        userMessageRes?.let { msgRes ->
            Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
            onClearMessages()
        }
        errorMessageRes?.let { msgRes ->
            Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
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
    isSelectedPointSaved: Boolean,
    isPreviewDestinationSaved: Boolean,
    routeLoadingSource: RouteLoadingSource?,
    onDirectionsClick: () -> Unit,
    onSaveSelectedPointClick: () -> Unit,
    onSavePreviewDestinationClick: () -> Unit,
    onStartNavigationClick: () -> Unit,
    onRecalculateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewNavigation = navigation as? NavigationUiState.Preview
    val activeNavigation = navigation as? NavigationUiState.Active
    val isNavigationActive = activeNavigation != null
    val hasRoute = navigation.hasRoute
    val deviationState = activeNavigation?.deviationState ?: RouteDeviationState.ON_ROUTE

    // Keep the last visible preview/deviation state so exit animations don't flicker on the first exit frame.
    var showPreviewFavoriteButton by remember { mutableStateOf(false) }
    if (previewNavigation != null) {
        showPreviewFavoriteButton = !previewNavigation.isFromFavorites
    }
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
            val isLoadingSelectedPoint = routeLoadingSource == RouteLoadingSource.SELECTED_POINT
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MapActionFab(
                    text = stringResource(R.string.map_action_directions),
                    onClick = onDirectionsClick,
                    isLoading = isLoadingSelectedPoint
                )
                SaveFavoriteFab(
                    isSaved = isSelectedPointSaved,
                    onClick = { if (!isLoadingSelectedPoint) onSaveSelectedPointClick() }
                )
            }
        }
        AnimatedVisibility(
            visible = previewNavigation != null,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MapActionFab(
                    text = stringResource(R.string.map_action_start),
                    onClick = onStartNavigationClick
                )
                if (showPreviewFavoriteButton) {
                    SaveFavoriteFab(
                        isSaved = isPreviewDestinationSaved,
                        onClick = onSavePreviewDestinationClick
                    )
                }
            }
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
            placeholder = { Text(stringResource(R.string.map_search_placeholder)) },
            leadingIcon = {
                if (searchState.isSearching || isLoadingSearchRoute) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            },
            trailingIcon = {
                if (searchState.query.isNotEmpty()) {
                    IconButton(onClick = onClearSearchClicked) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.map_clear_search_cd)
                        )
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
                        contentDescription = stringResource(R.string.map_cancel_route_cd)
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
                        contentDescription = stringResource(R.string.map_my_location_cd)
                    )
                }
            }

            // Weather Forecast FAB
            FloatingActionButton(
                onClick = onWeatherFabClicked
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_forecast_sunny),
                    contentDescription = stringResource(R.string.map_weather_forecast_cd),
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

@Composable
private fun SaveFavoriteFab(
    isSaved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
    ) {
        Icon(
            imageVector = if (isSaved) {
                Icons.Default.Favorite
            } else {
                Icons.Default.FavoriteBorder
            },
            contentDescription = stringResource(R.string.favorite_destination_save_cd),
            tint = if (isSaved) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
        )
    }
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
                        text = stringResource(R.string.map_off_route_label),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onRecalculateClick,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(text = stringResource(R.string.map_action_recalculate))
                    }
                }
                RouteDeviationState.RECALCULATING -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.map_recalculating_route),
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

@Composable
private fun formatDistance(distanceMeters: Double): String {
    val roundedMeters = distanceMeters.roundToInt()
    return when {
        roundedMeters < 1000 -> stringResource(R.string.map_distance_meters, roundedMeters)
        distanceMeters < 10_000.0 -> stringResource(R.string.map_distance_km_decimal, distanceMeters / 1000.0)
        else -> stringResource(R.string.map_distance_km_whole, (distanceMeters / 1000.0).roundToInt())
    }
}
