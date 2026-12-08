package com.gfreeman.takeme.home.model.favs

import com.gfreeman.takeme.home.model.map.Place

data class FavoriteRoute(
    val id: String = "",
    val startPlace: Place,
    val destinationPlace: Place,
    val date: String = ""
)