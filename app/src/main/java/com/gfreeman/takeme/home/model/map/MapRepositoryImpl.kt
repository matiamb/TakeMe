package com.gfreeman.takeme.home.model.map

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

private const val DEFAULT_MAX_LOCATION_AGE_MILLIS = 15_000L
private const val LOCATION_TIMEOUT_MILLIS = 10_000L
/**
 * Implementation of MapRepository for location search and routing.
 */
class MapRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : MapRepository {

    private var fusedLocationClient: FusedLocationProviderClient? = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    override val locationFlow: Flow<Point> = callbackFlow {
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            2000L
        ).build()

        val callback = object : LocationCallback(){
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    trySend(Point(loc.latitude, loc.longitude))
                }
            }
        }
        fusedLocationClient?.requestLocationUpdates(
            request,
            callback,
            Looper.getMainLooper()
        )
        awaitClose {
            fusedLocationClient?.removeLocationUpdates(callback)
        }
    }

    override suspend fun getPlacesFromSearch(placeToSearch: String, nearLocation: Point?): List<PlaceSearchResult> = withContext(ioDispatcher) {
        try {
            val viewbox = nearLocation?.let { SearchLocationBias.buildViewbox(it) }
            val bounded = if (viewbox != null) 0 else null

            val searchResult = ApiServiceProvider.searchServiceApi.getPlacesFromSearch(
                placeToSearch = placeToSearch,
                viewbox = viewbox,
                bounded = bounded
            )
                .body()?.map {
                    val convertedLong = it.long.toDouble()
                    val convertedLat = it.lat.toDouble()
                    Place(
                        displayName = it.displayName,
                        point = Point(latitude = convertedLat, longitude = convertedLong)
                    )
                } ?: emptyList()
            if (nearLocation != null) {
                return@withContext  SearchLocationBias.sortByDistance(searchResult, nearLocation)
            } else {
                return@withContext searchResult.map { place -> PlaceSearchResult(
                    place
                ) }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    override suspend fun getRoute(startPlace: Place, destination: Place): List<Point> = withContext(ioDispatcher) {
        try {
            val myLocation = Point(startPlace.point.latitude, startPlace.point.longitude)
            val destPoint = destination.point
            val coordinates = "${myLocation.longitude},${myLocation.latitude};${destPoint.longitude},${destPoint.latitude}"
            val rawRouteResponse = ApiServiceProvider.routesServiceApi.getRoute(coordinates = coordinates)
            if (rawRouteResponse.isSuccessful) {
                mapRoute(rawRouteResponse.body()?.routes?.firstOrNull()?.geometry?.coordinates)
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun mapRoute(coordinates: List<List<Double>>?): List<Point> =
        coordinates?.map { coordinate ->
            Point(
                latitude = coordinate.last(),
                longitude = coordinate.first()
            )
        } ?: emptyList()

    @OptIn(ExperimentalCoroutinesApi::class)
    @SuppressLint("MissingPermission")
    override suspend fun getCurrentPosition(forceFresh: Boolean): Point? =
        withContext(ioDispatcher) {
            val client = fusedLocationClient ?: return@withContext null
            try {
                val loc = CurrentLocationRequest.Builder()
                    .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                    .setMaxUpdateAgeMillis(if (forceFresh) 0L else DEFAULT_MAX_LOCATION_AGE_MILLIS)
                    .setDurationMillis(LOCATION_TIMEOUT_MILLIS)
                    .build()
                val cancellationTokenSource = CancellationTokenSource()
                val freshLoc = withTimeoutOrNull(10_000L.milliseconds) {
                    client.getCurrentLocation(
                        loc,
                        cancellationTokenSource.token
                    ).await(cancellationTokenSource)
                }
                when{
                    freshLoc != null -> {
                        return@withContext  Point(freshLoc.latitude, freshLoc.longitude)
                    }
                    !forceFresh -> {
                        return@withContext client.lastLocation.await()?.let { Point(it.latitude, it.longitude) }
                    }
                    else -> {
                        return@withContext null
                    }
                }
                //freshLoc?.let { Point(it.latitude, it.longitude) }
            } catch (e: SecurityException) {
                Log.w("MapRepositoryImpl", "Location permission missing", e)
                null
            } catch (e: ApiException) {
                Log.w("MapRepositoryImpl", "Failed to obtain location from Play Services", e)
                null
            }
        }

    override suspend fun initFusedLocationProviderClient() {
        withContext(ioDispatcher){
            fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        }
    }

    override suspend fun startLocationUpdates() {
        withContext(ioDispatcher){
            initFusedLocationProviderClient()
        }
    }

    override suspend fun stopLocationUpdates() {
        // Stop location updates
    }

    override suspend fun stopCheckingDistanceToRoute(context: Context) {
        // Stop checking distance
    }
}
