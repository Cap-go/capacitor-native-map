package com.capgo.plugins.nativemap

import android.app.Activity
import android.content.Context
import com.getcapacitor.Bridge
import com.google.android.gms.maps.GoogleMap

/** Built without Native Surface: set plugins.NativeMap.nativeSurface to true and run cap sync to add it. */
@Suppress("UNUSED_PARAMETER")
internal object NativeMapSurfaceSupport {
    fun register(context: Context, activity: Activity?, bridge: Bridge?) {}

    fun attachGoogleMap(id: String, map: GoogleMap) {}

    fun detachGoogleMap(id: String) {}

    fun onStart() {}

    fun onResume() {}

    fun onPause() {}

    fun onStop() {}

    fun onDestroy() {}
}
