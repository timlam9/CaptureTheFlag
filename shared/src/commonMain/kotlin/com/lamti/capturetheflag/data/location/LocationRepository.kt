package com.lamti.capturetheflag.data.location

import com.lamti.capturetheflag.domain.LatLng
import kotlinx.coroutines.flow.Flow

interface LocationRepository {

    /** A phone has no last location when it's new or its GPS was just turned on, so it waits for the first one. */
    suspend fun awaitLastLocation(): LatLng

    fun locationFlow(): Flow<LatLng>
}
