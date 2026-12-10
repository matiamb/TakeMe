package com.gfreeman.takeme.home.model.map

data class PlaceSearchResult (
    val place: Place,
    val distanceMeters: Double? = null
)