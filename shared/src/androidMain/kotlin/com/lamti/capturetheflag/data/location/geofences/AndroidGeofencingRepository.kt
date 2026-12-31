package com.lamti.capturetheflag.data.location.geofences

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.lamti.capturetheflag.data.location.GeofencingRepository
import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.session.GeofenceEvents
import com.lamti.capturetheflag.utils.GEOFENCE_LOGGER_TAG
import io.github.aakira.napier.Napier

class AndroidGeofencingRepository(
    context: Context,
    private val client: GeofencingClient,
    private val events: GeofenceEvents
) : GeofencingRepository {

    private val pendingIntent: PendingIntent by lazy {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_UPDATE_CURRENT
        PendingIntent.getBroadcast(context, 0, Intent(context, GeofenceBroadcastReceiver::class.java), flag)
    }
    private val geofences = mutableMapOf<String, Geofence>()

    override fun addGeofence(position: LatLng, id: String, radius: Float) {
        geofences[id] = Geofence.Builder()
            .setRequestId(id)
            .setCircularRegion(position.latitude, position.longitude, radius)
            .setExpirationDuration(GEOFENCE_EXPIRATION_IN_MILLISECONDS)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
            .build()
    }

    @SuppressLint("MissingPermission")
    override fun addGeofences() {
        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofences(geofences.values.toList())
            .build()
        client.addGeofences(request, pendingIntent)
            .addOnSuccessListener { Napier.d("[$GEOFENCE_LOGGER_TAG] Geofences are added") }
            .addOnFailureListener { Napier.e("[$GEOFENCE_LOGGER_TAG] Geofences failed to be added: ${it.message}") }
    }

    override fun removeGeofences() {
        geofences.clear()
        events.clear()
        client.removeGeofences(pendingIntent)
            .addOnFailureListener { Napier.e("[$GEOFENCE_LOGGER_TAG] Geofences failed to be removed: ${it.message}") }
    }

    private companion object {

        const val GEOFENCE_EXPIRATION_IN_MILLISECONDS: Long = 3 * 60 * 60 * 1000
    }
}
