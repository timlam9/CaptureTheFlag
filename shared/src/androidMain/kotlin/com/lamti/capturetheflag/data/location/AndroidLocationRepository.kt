package com.lamti.capturetheflag.data.location

import android.annotation.SuppressLint
import android.os.Looper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.lamti.capturetheflag.domain.LatLng
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

@SuppressLint("MissingPermission")
class AndroidLocationRepository(private val client: FusedLocationProviderClient) : LocationRepository {

    override suspend fun awaitLastLocation(): LatLng =
        client.lastLocation.await()?.let { LatLng(it.latitude, it.longitude) } ?: locationFlow().first()

    override fun locationFlow(): Flow<LatLng> = callbackFlow {
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { trySend(LatLng(it.latitude, it.longitude)) }
            }
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 100)
            .setMinUpdateIntervalMillis(50)
            .setMaxUpdateDelayMillis(100)
            .build()
        client.requestLocationUpdates(request, callback, Looper.getMainLooper()).addOnFailureListener { close(it) }

        awaitClose { client.removeLocationUpdates(callback) }
    }.conflate()
}
