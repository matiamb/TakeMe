package com.gfreeman.takeme.home.model.map

/**
 * Live GPS location update containing coordinates and optional motion telemetry.
 */
data class LocationUpdate(
    val point: Point,
    val bearing: Float? = null,
    val speedMetersPerSecond: Float? = null
)
