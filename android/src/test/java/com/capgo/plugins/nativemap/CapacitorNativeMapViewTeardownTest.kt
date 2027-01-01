package com.capgo.plugins.nativemap

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.getcapacitor.JSObject
import com.getcapacitor.PluginCall
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.internal.IGoogleMapDelegate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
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

    private fun newMapView(status: Int = ConnectionResult.SUCCESS): CapacitorNativeMapView {
        val config =
                NativeMapConfig(
                        JSONObject(
                                """{"width":100,"height":100,"x":0,"y":0,"zoom":1,"center":{"lat":0,"lng":0}}"""
                        )
                )
        return CapacitorNativeMapView("teardown-map", config, CapacitorNativeMapPlugin(), context) { status }
    }

    @Test
    fun unavailablePlayServicesFailsBeforeRegistration() {
        for (status in listOf(ConnectionResult.SERVICE_MISSING, ConnectionResult.SERVICE_DISABLED,
                ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED, ConnectionResult.SERVICE_INVALID)) {
            assertThrows(NativeMapNotAvailable::class.java) { newMapView(status) }
        }
    }

    @Test
    fun destroyBeforeInitializationRejectsWithoutDestroyingAnUncreatedView() {
        val view = newMapView()
        val pending = startPendingCreate(view)
        view.onDestroy()
        shadowOf(Looper.getMainLooper()).idle()
        assertRejectedWithNotAvailable(pending)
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

    @Test
    fun duplicateCreateWaitsForExistingMapAndRejectsOnTeardown() {
        val view = newMapView()
        val plugin = view.delegate
        val mapsField = plugin.javaClass.getDeclaredField("maps").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val maps = mapsField.get(plugin) as MutableMap<String, CapacitorNativeMapView>
        maps[view.id] = view
        val data = JSObject().apply {
            put("id", view.id)
            put("config", JSObject("""{"width":100,"height":100,"x":0,"y":0,"zoom":1,"center":{"lat":0,"lng":0}}"""))
        }
        val call = object : PluginCall(null, "NativeMap", "1", "create", data) {
            var resolved = false
            var rejected = false
            override fun resolve() { resolved = true }
            override fun reject(message: String?, code: String?) { rejected = true }
        }

        plugin.create(call)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(call.resolved)
        assertFalse(call.rejected)

        view.onDestroy()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(call.rejected)
        assertFalse(call.resolved)
    }
}
