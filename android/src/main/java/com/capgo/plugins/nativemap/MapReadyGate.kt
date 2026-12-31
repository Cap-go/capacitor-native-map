package com.capgo.plugins.nativemap

import kotlinx.coroutines.CompletableDeferred

/**
 * Signals when [CapacitorNativeMapView] has a usable [com.google.android.gms.maps.GoogleMap]
 * (`onMapReady`). [create] and the view's initial [render] both await this gate.
 */
internal class MapReadyGate {
    private val deferred = CompletableDeferred<Unit>()

    fun completeReady() {
        if (!deferred.isCompleted) {
            deferred.complete(Unit)
        }
    }

    fun completeFailed(error: NativeMapsError) {
        if (!deferred.isCompleted) {
            deferred.completeExceptionally(error)
        }
    }

    suspend fun awaitReady() {
        deferred.await()
    }
}
