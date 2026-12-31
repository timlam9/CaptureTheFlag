package com.lamti.capturetheflag.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLng(val latitude: Double, val longitude: Double)

fun emptyPosition() = LatLng(0.0, 0.0)

fun LatLng.isInRangeOf(position: LatLng, range: Float): Boolean = distanceTo(position) <= range

/** Meters between two points of the Earth's ellipsoid. Exact enough for the few kilometers of a game. */
fun LatLng.distanceTo(position: LatLng): Double {
    val middleLatitude = (latitude + position.latitude) / 2 * PI / 180
    val curvature = 1 - ECCENTRICITY_SQUARED * sin(middleLatitude).pow(2)
    val metersPerRadianNorth = EQUATOR_RADIUS * (1 - ECCENTRICITY_SQUARED) / curvature.pow(1.5)
    val metersPerRadianEast = EQUATOR_RADIUS / sqrt(curvature) * cos(middleLatitude)
    val north = (position.latitude - latitude) * PI / 180 * metersPerRadianNorth
    // The shortest way, also across the 180th meridian.
    val degreesEast = ((position.longitude - longitude) % 360 + 540) % 360 - 180
    val east = degreesEast * PI / 180 * metersPerRadianEast
    return sqrt(north * north + east * east)
}

private const val EQUATOR_RADIUS = 6_378_137.0
private const val ECCENTRICITY_SQUARED = 0.00669437999014
