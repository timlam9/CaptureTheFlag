package com.lamti.capturetheflag.data.location

import com.lamti.capturetheflag.domain.LatLng
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import platform.CoreLocation.CLActivityTypeFitness
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.darwin.NSObject

class IosLocationRepository(scope: CoroutineScope) : LocationRepository {

    // iOS answers on the thread that made the manager, which needs to be the main one.
    private val manager by lazy {
        CLLocationManager().apply {
            desiredAccuracy = kCLLocationAccuracyBest
            activityType = CLActivityTypeFitness
            pausesLocationUpdatesAutomatically = false
        }
    }

    // The manager doesn't hold its delegate: without this one, the locations would stop after a while.
    private val delegate = LocationDelegate()

    private val locations: Flow<LatLng> = callbackFlow {
        delegate.onLocation = { trySend(it.toLatLng()) }
        manager.delegate = delegate
        manager.startUpdatingLocation()

        awaitClose {
            manager.stopUpdatingLocation()
            manager.delegate = null
            delegate.onLocation = {}
        }
    }.conflate().flowOn(Dispatchers.Main)
        // One GPS for the map, the geofences and the opponents.
        .shareIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 10_000), replay = 1)

    override suspend fun awaitLastLocation(): LatLng =
        withContext(Dispatchers.Main) { manager.location?.toLatLng() } ?: locations.first()

    override fun locationFlow(): Flow<LatLng> = locations

    /** The game follows the player with the phone locked, and iOS shows that it does. */
    suspend fun setBackgroundUpdates(isOn: Boolean) = withContext(Dispatchers.Main) {
        manager.allowsBackgroundLocationUpdates = isOn
        manager.showsBackgroundLocationIndicator = isOn
    }

    private fun CLLocation.toLatLng() = coordinate.useContents { LatLng(latitude, longitude) }
}

private class LocationDelegate : NSObject(), CLLocationManagerDelegateProtocol {

    var onLocation: (CLLocation) -> Unit = {}

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        didUpdateLocations.filterIsInstance<CLLocation>().forEach(onLocation)
    }
}
