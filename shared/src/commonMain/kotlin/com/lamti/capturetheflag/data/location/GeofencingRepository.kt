package com.lamti.capturetheflag.data.location

import com.lamti.capturetheflag.domain.LatLng

interface GeofencingRepository {

    fun addGeofence(position: LatLng, id: String, radius: Float)

    fun addGeofences()

    fun removeGeofences()
}
