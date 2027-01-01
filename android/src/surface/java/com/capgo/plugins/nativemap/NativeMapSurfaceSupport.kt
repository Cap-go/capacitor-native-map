package com.capgo.plugins.nativemap

import android.app.Activity
import android.content.Context
import app.capgo.nativesurface.core.NativeSurfaceManager
import app.capgo.nativesurface.core.NativeSurfaceRegistry
import app.capgo.nativesurface.plugin.CapacitorNativeSurfacePlugin
import com.getcapacitor.Bridge
import com.google.android.gms.maps.GoogleMap
import java.lang.ref.WeakReference

/** Native Surface wiring, compiled in when the app sets plugins.NativeMap.nativeSurface to true. */
internal object NativeMapSurfaceSupport {
    fun register(context: Context, activity: Activity?, bridge: Bridge?) {
        // Apps turn this on with plugins.NativeMap.nativeSurface; they never register NativeSurface themselves.
        CapacitorNativeSurfacePlugin.ensureRegistered(bridge)
        NativeSurfaceManager.setApplicationContext(context)
        val host = WeakReference(activity)
        NativeSurfaceRegistry.registerProducer("native-map") { NativeMapSurfaceProducer(host.get()) }
        NativeSurfaceRegistry.registerViewProvider(NativeMapViewProvider.shared)
    }

    fun attachGoogleMap(id: String, map: GoogleMap) = NativeMapSurfaceProducer.attachGoogleMap(id, map)

    fun detachGoogleMap(id: String) = NativeMapSurfaceProducer.detachGoogleMap(id)

    fun onStart() = NativeMapViewProvider.shared.onStart()

    fun onResume() = NativeMapViewProvider.shared.onResume()

    fun onPause() = NativeMapViewProvider.shared.onPause()

    fun onStop() = NativeMapViewProvider.shared.onStop()

    fun onDestroy() = NativeMapViewProvider.shared.onDestroy()
}
