package com.gfreeman.takeme.home.view.map

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gfreeman.takeme.home.model.map.Point
import com.gfreeman.takeme.home.viewmodel.map.CenterLocationEvent
import com.gfreeman.takeme.home.viewmodel.map.NavigationUiState
import com.gfreeman.takeme.home.viewmodel.map.isActive
import com.gfreeman.takeme.home.viewmodel.map.routePointsOrEmpty
import kotlinx.coroutines.flow.Flow
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import java.util.concurrent.atomic.AtomicBoolean

private const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

/**
 * Hosts the imperative MapLibre [MapView], manages its Android lifecycle and tap listener,
 * and synchronizes declarative map/navigation state with [MapsManager].
 */
@Composable
fun MapCanvas(
    navigation: NavigationUiState,
    userLocation: Point?,
    selectedPoint: Point?,
    centerOnLocationEvent: Flow<CenterLocationEvent>,
    onMapTapped: (Point) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnMapTapped by rememberUpdatedState(onMapTapped)
    val latestUserLocation by rememberUpdatedState(userLocation)
    val latestIsNavigationActive by rememberUpdatedState(navigation.isActive)

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var currentStyle by remember { mutableStateOf<Style?>(null) }
    val isMapDisposed = remember { AtomicBoolean(false) }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply {
            onCreate(null)
        }
    }
    var hasCenteredOnce by remember { mutableStateOf(false) }

    MapCanvasEffects(
        mapLibreMap = mapLibreMap,
        currentStyle = currentStyle,
        navigation = navigation,
        userLocation = userLocation,
        selectedPoint = selectedPoint,
        centerOnLocationEvent = centerOnLocationEvent,
        hasCenteredOnce = hasCenteredOnce,
        onCenteredOnce = { hasCenteredOnce = true },
        context = context
    )

    // 1. MapLibre Map Embedded via AndroidView
    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    if (isMapDisposed.get()) return@getMapAsync
                    map.setStyle(MAP_STYLE_URL) { style ->
                        if (isMapDisposed.get()) return@setStyle
                        mapLibreMap = map
                        currentStyle = style
                        val userLoc = latestUserLocation
                        // Enable location blue dot and pulse ring
                        MapsManager.enableLocationComponent(map, style, context)
                        if (!latestIsNavigationActive) {
                            if (userLoc == null) {
                                map.cameraPosition = CameraPosition.Builder()
                                    .target(LatLng(0.0, 0.0))
                                    .build()
                            } else {
                                map.cameraPosition = CameraPosition.Builder()
                                    .target(LatLng(userLoc.latitude, userLoc.longitude))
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

    // Listener for taps on the map
    DisposableEffect(mapLibreMap) {
        val map = mapLibreMap ?: return@DisposableEffect onDispose {}
        val listener = MapLibreMap.OnMapClickListener { latLng ->
            currentOnMapTapped(Point(latLng.latitude, latLng.longitude))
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
            isMapDisposed.set(true)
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
}

@Composable
private fun MapCanvasEffects(
    mapLibreMap: MapLibreMap?,
    currentStyle: Style?,
    navigation: NavigationUiState,
    userLocation: Point?,
    selectedPoint: Point?,
    centerOnLocationEvent: Flow<CenterLocationEvent>,
    hasCenteredOnce: Boolean,
    onCenteredOnce: () -> Unit,
    context: Context
) {
    val activeNavigation = navigation as? NavigationUiState.Active
    val isNavigationActive = activeNavigation != null
    val routePoints = navigation.routePointsOrEmpty
    val remainingRoutePoints = activeNavigation?.remainingRoutePoints ?: routePoints
    val userBearing = activeNavigation?.bearing

    var wasNavigationActive by remember { mutableStateOf(false) }

    val latestMap by rememberUpdatedState(mapLibreMap)
    val latestStyle by rememberUpdatedState(currentStyle)
    val latestOnCenteredOnce by rememberUpdatedState(onCenteredOnce)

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

    // Updates the route blue line to the user movements
    LaunchedEffect(remainingRoutePoints, currentStyle) {
        val style = currentStyle
        if (style != null && remainingRoutePoints.size >= 2) {
            MapsManager.updateRouteOnMap(remainingRoutePoints, style)
        }
    }

    // Enter or exit tilted course-up navigation camera mode
    LaunchedEffect(isNavigationActive, mapLibreMap, currentStyle) {
        val map = mapLibreMap
        val style = currentStyle
        if (map != null && style != null) {
            if (isNavigationActive) {
                userLocation?.let { loc ->
                    MapsManager.enterNavigationCamera(map, style, loc, userBearing, context)
                }
                wasNavigationActive = true
            } else if (wasNavigationActive) {
                MapsManager.exitNavigationCamera(map)
                wasNavigationActive = false
            }
        }
    }

    // Update location puck and perform one-time initial camera center
    LaunchedEffect(mapLibreMap, currentStyle, userLocation, userBearing) {
        val map = mapLibreMap
        val style = currentStyle
        if (map != null && style != null && userLocation != null) {
            MapsManager.updateLocationPuck(map, style, userLocation, context, userBearing)
        }
        if (map != null && style != null && routePoints.isEmpty() && !hasCenteredOnce) {
            MapsManager.enableLocationComponent(map, style, context)
            if (userLocation != null) {
                map.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(userLocation.latitude, userLocation.longitude),
                        15.0
                    )
                )
                onCenteredOnce()
            }
        }
    }

    // Center camera when user taps "My Location"
    LaunchedEffect(centerOnLocationEvent) {
        centerOnLocationEvent.collect { event ->
            val map = latestMap
            val style = latestStyle
            if (map != null && style != null) {
                if (event.navigationMode) {
                    MapsManager.enterNavigationCamera(map, style, event.point, event.bearing, context)
                } else {
                    MapsManager.centerOnFreshLocation(
                        map,
                        style,
                        event.point,
                        context,
                        event.enableTracking
                    )
                }
                latestOnCenteredOnce()
            }
        }
    }

    // Show or clear the tapped destination pin
    LaunchedEffect(selectedPoint, currentStyle) {
        val style = currentStyle ?: return@LaunchedEffect
        if (selectedPoint != null) {
            MapsManager.showSelectedPin(
                point = LatLng(selectedPoint.latitude, selectedPoint.longitude),
                style,
                context
            )
        } else {
            MapsManager.clearSelectedPin(style)
        }
    }
}
