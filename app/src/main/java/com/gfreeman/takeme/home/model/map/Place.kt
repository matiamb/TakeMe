package com.gfreeman.takeme.home.model.map

import java.io.Serializable

data class Place(
    var displayName: String,
    val point: Point
): Serializable

fun formatPlaceDisplayName(displayName: String?): String =
    displayName
        ?.split(",")
        ?.take(3)
        ?.joinToString(",")
        ?.trim()
        .orEmpty()