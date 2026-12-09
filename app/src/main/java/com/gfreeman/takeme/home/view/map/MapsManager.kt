package com.gfreeman.takeme.home.view.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.graphics.toColorInt
import com.gfreeman.takeme.R
//import com.google.android.gms.maps.CameraUpdateFactory
//import com.google.android.gms.maps.GoogleMap
//import com.google.android.gms.maps.model.CameraPosition
//import com.google.android.gms.maps.model.LatLng
//import com.google.android.gms.maps.model.MarkerOptions
//import com.google.android.gms.maps.model.PolylineOptions
import com.gfreeman.takeme.home.model.map.Point
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentConstants
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.OnLocationCameraTransitionListener
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.LineString
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object MapsManager {
    private const val DISTANCE_TO_BE_OUT_OF_ROUTE = 100
    private const val SELECTED_PIN_SOURCE_ID = "selected-pin-source"
    private const val SELECTED_PIN_LAYER_ID = "selected-pin-layer"
    private const val DESTINATION_ICON_ID = "destination-icon"
    private const val ROUTE_CASING_LAYER_ID = "route-casing-layer"
    private const val NAV_CAMERA_ZOOM = 17.0
    private const val NAV_CAMERA_TILT = 45.0
    private const val NAV_CAMERA_TRANSITION_MS = 600L
    private const val NAV_PADDING_TRANSITION_MS = 400L
    private const val NAV_TOP_PADDING_RATIO = 0.40
//    private fun bearingBetweenLocations(latLng1: LatLng, latLng2: LatLng): Double {
//        // Convert latitude and longitude to radians
//        val lat1 = latLng1.latitude * PI / 180.0
//        val long1 = latLng1.longitude * PI / 180.0
//        val lat2 = latLng2.latitude * PI / 180.0
//        val long2 = latLng2.longitude * PI / 180.0
//
//        // Calculate difference in longitude
//        val dLon = (long2 - long1)
//
//        // Calculate components of the bearing formula
//        val y = sin(dLon) * cos(lat2)
//        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
//
//        // Calculate bearing using atan2
//        var brng = atan2(y, x)
//        brng = Math.toDegrees(brng)
//
//        // Ensure bearing is within range 0 to 360 degrees
//        brng = (brng + 360) % 360
//
//        return brng
//    }
    fun addRouteToMap(route: List<LatLng>, currentStyle: Style, context: Context){
        //currentMap.clear()
        if (route.isEmpty()){
            return
        }
        val routeFeature = createRouteFeature(
            route = route
        )

        // Fuente GeoJSON
        val geoJsonSource = GeoJsonSource(
            "route-source",
            routeFeature
        )

        // Eliminar ruta anterior si existe
        currentStyle.removeLayer("route-layer")
        currentStyle.removeLayer(ROUTE_CASING_LAYER_ID)
        currentStyle.removeSource("route-source")
        currentStyle.removeLayer("destination-layer")
        currentStyle.removeSource("destination-source")

        currentStyle.addSource(geoJsonSource)
        // Dibujar línea con borde oscuro y relleno claro para mantener legibles los nombres de calles
        val casingLayer = LineLayer(
            ROUTE_CASING_LAYER_ID,
            "route-source"
        ).withProperties(
            PropertyFactory.lineColor("#2B6CB0"),
            PropertyFactory.lineWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(12, 7f),
                    Expression.stop(17, 15f)
                )
            ),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.lineOpacity(0.85f)
        )
        val lineLayer = LineLayer(
            "route-layer",
            "route-source"
        ).withProperties(
            PropertyFactory.lineColor("#BFE0FF"),
            PropertyFactory.lineWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(12, 4.5f),
                    Expression.stop(17, 12f)
                )
            ),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.lineOpacity(0.85f)
        )

        val routeAnchorId = findRouteAnchorLayerId(currentStyle)
        if (routeAnchorId != null) {
            currentStyle.addLayerBelow(casingLayer, routeAnchorId)
            currentStyle.addLayerBelow(lineLayer, routeAnchorId)
        } else {
            currentStyle.addLayer(casingLayer)
            currentStyle.addLayer(lineLayer)
        }

    ensurePinIconLoaded(currentStyle, context)

    val destinationCoordinate = route.last()

    val destinationFeature = Feature.fromGeometry(
        org.maplibre.geojson.Point.fromLngLat(
            destinationCoordinate.longitude,
            destinationCoordinate.latitude
        )
    )
    currentStyle.addSource(
        GeoJsonSource("destination-source", destinationFeature)
    )

    val symbolLayer = SymbolLayer("destination-layer", "destination-source").withProperties(
        PropertyFactory.iconImage(DESTINATION_ICON_ID),
        PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
        PropertyFactory.iconSize(1.5f),
        PropertyFactory.iconAllowOverlap(true),
        PropertyFactory.iconIgnorePlacement(true)
    )
        findLocationAnchorLayerId(currentStyle)?.let { anchorId ->
            currentStyle.addLayerBelow(symbolLayer, anchorId)
        } ?: currentStyle.addLayer(symbolLayer)

}
fun fitCameraToRoute(map: MapLibreMap, route: List<LatLng>, context: Context) {
    if (route.isEmpty()) return

    // Release tracking mode so LocationComponent doesn't fight the camera zoom-out
    if (map.locationComponent.isLocationComponentActivated) {
        map.locationComponent.cameraMode = CameraMode.NONE
    }

    if (route.size == 1) {
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(route.first(), 15.0))
        return
    }

    val bounds = LatLngBounds.Builder()
        .includes(route)
        .build()

    val density = context.resources.displayMetrics.density
    val sidePadding = (64 * density).toInt()
    val topPadding = (110 * density).toInt() // Extra space so MapSearchBar doesn't cover the route
    val bottomPadding = (64 * density).toInt()

    map.animateCamera(
        CameraUpdateFactory.newLatLngBounds(
            bounds,
            sidePadding,
            topPadding,
            sidePadding,
            bottomPadding
        ),
        1000 // smooth 1-second animation
    )
}
    fun calculateDistance(point1: Point, point2: Point): Double {
        val earthRadius = 6371 // Earth's radius in kilometers
        val lat1 = Math.toRadians(point1.latitude)
        val lon1 = Math.toRadians(point1.longitude)
        val lat2 = Math.toRadians(point2.latitude)
        val lon2 = Math.toRadians(point2.longitude)
        val dLat = lat2 - lat1
        val dLon = lon2 - lon1
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        val distanceInKm = earthRadius * c // Distance in kilometers
        return distanceInKm * 1000
    }
//    fun isOutsideOfRoute(currentPoint: Point, route: List<Point>): Boolean {
//        val nearestPoint = if (route.isEmpty()) -1 else findNearestPointIndex(
//            currentPoint,
//            route.map { LatLng(it.latitude, it.longitude) })
//        return nearestPoint >= 0 && calculateDistance(
//            currentPoint,
//            route[nearestPoint]
//        ) > DISTANCE_TO_BE_OUT_OF_ROUTE
//    }
//    private fun findNearestPointIndex(userLocation: Point, route: List<LatLng>): Int {
//        var nearestIndex = -1
//        var shortestDistance = Double.MAX_VALUE
//        for (i in route.indices) {
//            val distance =
//                calculateDistance(userLocation, Point(route[i].latitude, route[i].longitude))
//            //Log.i("Mati", "Distance from MapsManager: $distance/m")
//            if (distance < shortestDistance) {
//                shortestDistance = distance
//                nearestIndex = i
//            }
//        }
//        return nearestIndex
//    }
    /**
     * Enables MapLibre GL location puck (blue dot) and pulsing ring.
     */
    @SuppressLint("MissingPermission")
    fun enableLocationComponent(map: MapLibreMap, style: Style, context: Context) {
        val hasFine = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) return

        try {
            val locationComponent = map.locationComponent

            if (!locationComponent.isLocationComponentActivated) {
                val options = LocationComponentOptions.builder(context)
                    .pulseEnabled(true)
                    .build()

                val activationOptions = LocationComponentActivationOptions
                    .builder(context, style)
                    .locationComponentOptions(options)
                    .useDefaultLocationEngine(false)
                    .build()

                locationComponent.activateLocationComponent(activationOptions)
            }

            locationComponent.isLocationComponentEnabled = true
            locationComponent.cameraMode = CameraMode.TRACKING
            locationComponent.renderMode = RenderMode.NORMAL
        } catch (e: SecurityException) {
            Log.w("MapsManager", "Location permission missing while enabling location component", e)
        } catch (e: IllegalStateException) {
            Log.w("MapsManager", "Map style not ready while enabling location component", e)
        }
    }
    fun updateLocationPuck(
        map: MapLibreMap,
        style: Style,
        location: Point,
        context: Context,
        bearing: Float? = null
    ){
        if (!PermissionUtils.hasLocationPermission(context)) return
        val locationComponent = map.locationComponent
        if (!locationComponent.isLocationComponentActivated) enableLocationComponent(
            map,
            style,
            context
        )
        val locationObject = Location("fused")
        locationObject.latitude = location.latitude
        locationObject.longitude = location.longitude
        if (bearing != null) {
            locationObject.bearing = bearing
        }
        locationObject.time = System.currentTimeMillis()
        locationObject.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        if (locationComponent.isLocationComponentActivated){
            locationComponent.forceLocationUpdate(locationObject)
        }
    }

    private fun navigationPadding(map: MapLibreMap, context: Context): DoubleArray {
        val height = if (map.height > 0f) {
            map.height.toDouble()
        } else {
            context.resources.displayMetrics.heightPixels.toDouble()
        }
        return doubleArrayOf(0.0, height * NAV_TOP_PADDING_RATIO, 0.0, 0.0)
    }

    /**
     * Switches the map into tilted, course-up GPS tracking mode with the puck in the lower third.
     */
    fun enterNavigationCamera(
        map: MapLibreMap,
        style: Style,
        location: Point,
        bearing: Float?,
        context: Context
    ) {
        updateLocationPuck(map, style, location, context, bearing)
        val locationComponent = map.locationComponent
        if (!locationComponent.isLocationComponentActivated) return

        locationComponent.renderMode = RenderMode.GPS
        val navPadding = navigationPadding(map, context)

        if (locationComponent.cameraMode == CameraMode.TRACKING_GPS) {
            locationComponent.zoomWhileTracking(NAV_CAMERA_ZOOM, NAV_CAMERA_TRANSITION_MS)
            locationComponent.tiltWhileTracking(NAV_CAMERA_TILT, NAV_CAMERA_TRANSITION_MS)
            locationComponent.paddingWhileTracking(navPadding, NAV_CAMERA_TRANSITION_MS)
        } else {
            locationComponent.setCameraMode(
                CameraMode.TRACKING_GPS,
                NAV_CAMERA_TRANSITION_MS,
                NAV_CAMERA_ZOOM,
                bearing?.toDouble(),
                NAV_CAMERA_TILT,
                object : OnLocationCameraTransitionListener {
                    override fun onLocationCameraTransitionFinished(cameraMode: Int) {
                        if (cameraMode == CameraMode.TRACKING_GPS) {
                            locationComponent.zoomWhileTracking(NAV_CAMERA_ZOOM, NAV_PADDING_TRANSITION_MS)
                            locationComponent.tiltWhileTracking(NAV_CAMERA_TILT, NAV_PADDING_TRANSITION_MS)
                            locationComponent.paddingWhileTracking(navPadding, NAV_PADDING_TRANSITION_MS)
                        }
                    }

                    override fun onLocationCameraTransitionCanceled(cameraMode: Int) {}
                }
            )
        }
    }

    /**
     * Restores the location puck and camera tilt, bearing, and padding after active navigation ends.
     */
    fun exitNavigationCamera(map: MapLibreMap) {
        if (map.locationComponent.isLocationComponentActivated) {
            map.locationComponent.renderMode = RenderMode.NORMAL
            map.locationComponent.cameraMode = CameraMode.NONE
        }
        val resetCamera = CameraPosition.Builder(map.cameraPosition)
            .tilt(0.0)
            .bearing(0.0)
            .padding(0.0, 0.0, 0.0, 0.0)
            .build()
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(resetCamera),
            NAV_CAMERA_TRANSITION_MS.toInt()
        )
    }
    fun centerOnFreshLocation(
        map: MapLibreMap,
        style: Style,
        location: Point,
        context: Context,
        enableTracking: Boolean = false
    ) {
        updateLocationPuck(map = map, style, location, context)
        val locationComponent = map.locationComponent
        if (locationComponent.isLocationComponentActivated && enableTracking){
            if (locationComponent.cameraMode == CameraMode.TRACKING){
                locationComponent.zoomWhileTracking(15.5, 600L)
            } else {
                locationComponent.setCameraMode(
                    CameraMode.TRACKING,
                    600L,
                    15.5,
                    null,
                    null,
                    null
                )
                updateLocationPuck(map, style, location, context)
            }
        } else{
            if (locationComponent.isLocationComponentActivated){
                locationComponent.cameraMode = CameraMode.NONE

            }
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(location.latitude, location.longitude), 15.5),
                600
            )
        }
    }
    fun clearRoute(currentStyle: Style){
        currentStyle.removeLayer("route-layer")
        currentStyle.removeLayer(ROUTE_CASING_LAYER_ID)
        currentStyle.removeSource("route-source")
        currentStyle.removeLayer("destination-layer")
        currentStyle.removeSource("destination-source")
    }

    fun updateRouteOnMap(route: List<LatLng>, currentStyle: Style) {
        if (route.size < 2) return

        val source = currentStyle.getSourceAs<GeoJsonSource>("route-source")
            ?: return

        source.setGeoJson(createRouteFeature(route))
    }

    fun showSelectedPin(point: LatLng, style: Style, context: Context){
        ensurePinIconLoaded(style, context)
        val feature = Feature.fromGeometry(
            org.maplibre.geojson.Point.fromLngLat(point.longitude, point.latitude)
        )
        val existingSource = style.getSourceAs<GeoJsonSource>(SELECTED_PIN_SOURCE_ID)
        if (existingSource != null) existingSource.setGeoJson(feature) else {
            style.addSource(GeoJsonSource(SELECTED_PIN_SOURCE_ID, feature))
            val symbolLayer = SymbolLayer(SELECTED_PIN_LAYER_ID, SELECTED_PIN_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(DESTINATION_ICON_ID),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconSize(1.5f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
            style.addLayer(symbolLayer)
        }
    }

    fun clearSelectedPin(style: Style){
        style.removeLayer(SELECTED_PIN_LAYER_ID)
        style.removeSource(SELECTED_PIN_SOURCE_ID)
    }

    private fun createRouteFeature(route: List<LatLng>): Feature {
        val routeCoordinates = route.map { routePoint ->
            org.maplibre.geojson.Point.fromLngLat(
                routePoint.longitude,
                routePoint.latitude
            )
        }

        val lineString = LineString.fromLngLats(routeCoordinates)

        return Feature.fromGeometry(lineString)
    }
    private fun findLocationAnchorLayerId(style: Style): String? {
        val locationLayers = listOf(
            LocationComponentConstants.PULSING_CIRCLE_LAYER,
            LocationComponentConstants.ACCURACY_LAYER,
            LocationComponentConstants.SHADOW_LAYER,
            LocationComponentConstants.BACKGROUND_LAYER,
            LocationComponentConstants.FOREGROUND_LAYER
        )
        return locationLayers.firstOrNull { style.getLayer(it) != null }
    }

    private fun findRouteAnchorLayerId(style: Style): String? {
        val labelLayer = style.layers.firstOrNull { layer ->
            layer is SymbolLayer &&
                !layer.id.startsWith("mapbox-location-") &&
                layer.id != "destination-layer" &&
                layer.id != SELECTED_PIN_LAYER_ID &&
                !layer.textField.isNull
        }
        return labelLayer?.id ?: findLocationAnchorLayerId(style)
    }

    private fun ensurePinIconLoaded(currentStyle: Style, context: Context){
        if (currentStyle.getImage(DESTINATION_ICON_ID) == null) {
            ContextCompat.getDrawable(context, R.drawable.baseline_location_pin_24)?.let { drawable ->
                val tinted = DrawableCompat.wrap(drawable).mutate()
                DrawableCompat.setTint(tinted, "#FF504AD3".toColorInt())
                currentStyle.addImage(DESTINATION_ICON_ID, tinted)
            }
        }
    }
}