package com.gfreeman.takeme.home.model.favs

import com.gfreeman.takeme.home.model.map.Place

sealed interface FavoriteItem {
    val id: String
    val destinationPlace: Place
    val date: String

    data class Route(
        override val id: String = "",
        val startPlace: Place,
        override val destinationPlace: Place,
        override val date: String = ""
    ) : FavoriteItem

    data class Destination(
        override val id: String = "",
        override val destinationPlace: Place,
        override val date: String = ""
    ) : FavoriteItem
}