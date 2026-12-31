package com.lamti.capturetheflag.data.location

import com.lamti.capturetheflag.domain.LatLng
import com.lamti.capturetheflag.domain.isInRangeOf
import com.lamti.capturetheflag.domain.session.GeofenceEvents
import com.lamti.capturetheflag.utils.GEOFENCE_LOGGER_TAG
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Geofences checked with every location of the player. iOS can't watch areas as small as a flag's by
 * itself, and the game follows the location all the time anyway.
 */
class LiveGeofencing(
    private val locationRepository: LocationRepository,
    private val events: GeofenceEvents,
    private val scope: CoroutineScope
) : GeofencingRepository {

    private data class Geofence(val position: LatLng, val radius: Float)

    private val geofences = mutableMapOf<String, Geofence>()
    private var entered = emptySet<String>()
    private var job: Job? = null

    override fun addGeofence(position: LatLng, id: String, radius: Float) {
        geofences[id] = Geofence(position, radius)
    }

    override fun addGeofences() {
        job?.cancel()
        entered = emptySet()
        job = locationRepository.locationFlow()
            .onEach(::onLocation)
            .catch { Napier.e("[$GEOFENCE_LOGGER_TAG] Geofences stopped: ${it.message}") }
            .launchIn(scope)
    }

    override fun removeGeofences() {
        job?.cancel()
        job = null
        geofences.clear()
        entered = emptySet()
        events.clear()
    }

    private fun onLocation(location: LatLng) {
        val current = geofences.filterValues { location.isInRangeOf(it.position, it.radius) }.keys.toSet()
        val exited = entered - current
        val new = current - entered
        entered = current
        if (exited.isNotEmpty()) events.onExited(exited)
        if (new.isNotEmpty()) events.onEntered(new)
    }
}
