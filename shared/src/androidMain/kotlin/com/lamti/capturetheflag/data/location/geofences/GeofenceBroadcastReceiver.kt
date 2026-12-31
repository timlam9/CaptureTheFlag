package com.lamti.capturetheflag.data.location.geofences

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofenceStatusCodes
import com.google.android.gms.location.GeofencingEvent
import com.lamti.capturetheflag.domain.session.GeofenceEvents
import com.lamti.capturetheflag.utils.GEOFENCE_LOGGER_TAG
import io.github.aakira.napier.Napier
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class GeofenceBroadcastReceiver : BroadcastReceiver(), KoinComponent {

    private val events: GeofenceEvents by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) {
            Napier.e("[$GEOFENCE_LOGGER_TAG] Error: ${GeofenceStatusCodes.getStatusCodeString(event.errorCode)}")
            return
        }
        val ids = event.triggeringGeofences.orEmpty().map { it.requestId }.toSet()
        when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> events.onEntered(ids)
            Geofence.GEOFENCE_TRANSITION_EXIT -> events.onExited(ids)
        }
    }
}
