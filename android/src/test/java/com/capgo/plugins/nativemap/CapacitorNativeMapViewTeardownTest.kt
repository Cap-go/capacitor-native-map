package com.capgo.plugins.nativemap

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.internal.IGoogleMapDelegate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CapacitorNativeMapViewTeardownTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun newMapView(): CapacitorNativeMapView {
        val config =
                NativeMapConfig(
                        JSONObject(
                                """{"width":100,"height":100,"x":0,"y":0,"zoom":1,"center":{"lat":0,"lng":0}}"""
                        )
                )
        return CapacitorNativeMapView("teardown-map", config, CapacitorNativeMapPlugin(), context)
    }

    private fun stubGoogleMap(): GoogleMap {
        val delegate =
                Proxy.newProxyInstance(
                        IGoogleMapDelegate::class.java.classLoader,
                        arrayOf(IGoogleMapDelegate::class.java),
                ) { _, _, _ -> null } as IGoogleMapDelegate
        return GoogleMap(delegate)
    }

    /** Starts the same wait that [CapacitorNativeMapPlugin.create] performs, without blocking. */
    private fun startPendingCreate(view: CapacitorNativeMapView): Deferred<Unit> =
            CoroutineScope(Dispatchers.Unconfined).async { view.awaitMapReady() }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun assertRejectedWithNotAvailable(pendingCreate: Deferred<Unit>) {
        assertTrue("pending create() must settle", pendingCreate.isCompleted)
        assertTrue(pendingCreate.getCompletionExceptionOrNull() is NativeMapNotAvailable)
    }

    @Test
    fun lifecycleOnDestroyBeforeMapReady_rejectsPendingCreateEvenIfMapReadyArrivesLate() {
        val view = newMapView()
        // Run initMap(): MapView is created and started, but onMapReady has not fired yet.
        shadowOf(Looper.getMainLooper()).idle()

        val pendingCreate = startPendingCreate(view)
        assertFalse(pendingCreate.isCompleted)

        view.onDestroy()
        assertRejectedWithNotAvailable(pendingCreate)

        view.onMapReady(stubGoogleMap())
        assertRejectedWithNotAvailable(pendingCreate)
        assertRejectedWithNotAvailable(startPendingCreate(view))

        view.onDestroy()
        assertRejectedWithNotAvailable(startPendingCreate(view))
    }
}
