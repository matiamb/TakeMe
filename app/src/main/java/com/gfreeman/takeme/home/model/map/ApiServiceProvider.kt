package com.gfreeman.takeme.home.model.map

import com.gfreeman.takeme.home.model.map.api.RoutesServiceApi
import com.gfreeman.takeme.home.model.map.api.SearchServiceApi
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiServiceProvider {
    private const val SEARCH_SERVICE_BASE_URL = "https://nominatim.openstreetmap.org"
    private const val ROUTES_SERVICE_BASE_URL = "https://router.project-osrm.org"

    val searchServiceApi: SearchServiceApi = getRetrofitInstance(SEARCH_SERVICE_BASE_URL)
        .create(SearchServiceApi::class.java)

    val routesServiceApi: RoutesServiceApi = getRetrofitInstance(ROUTES_SERVICE_BASE_URL)
        .create(RoutesServiceApi::class.java)

    private fun getRetrofitInstance(baseUrl: String): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
}