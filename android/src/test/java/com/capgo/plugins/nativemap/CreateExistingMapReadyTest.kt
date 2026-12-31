package com.capgo.plugins.nativemap

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.getcapacitor.Bridge
import com.getcapacitor.JSObject
import com.getcapacitor.PluginCall
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.internal.IGoogleMapDelegate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

/**
 * `create()` for a map id that already exists (without `forceCreate`) must not resolve before
 * that map is ready, and must reject if that map is torn down first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CreateExistingMapReadyTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val mapId = "existing-map"

    /** Records how the plugin settles the call instead of sending it over the bridge. */
    private class RecordingCall(data: JSObject) : PluginCall(null, "CapgoNativeMap", "cb", "create", data) {
        var resolved = false
        var rejectedCode: String? = null
        var released = false

        override fun resolve() {
            resolved = true
        }

        override fun reject(msg: String?, code: String?, ex: Exception?, data: JSObject?) {
            rejectedCode = code
        }

        override fun release(bridge: Bridge?) {
            released = true
        }
    }

    private val config =
            JSONObject("""{"width":100,"height":100,"x":0,"y":0,"zoom":1,"center":{"lat":0,"lng":0}}""")

    private fun createCall(): RecordingCall =
            RecordingCall(
                    JSObject().apply {
                        put("id", mapId)
                        put("config", JSObject(config.toString()))
                    }
            )

    private fun pluginWithPendingMap(): Pair<CapacitorNativeMapPlugin, CapacitorNativeMapView> {
        val plugin = CapacitorNativeMapPlugin()
        val view = CapacitorNativeMapView(mapId, NativeMapConfig(config), plugin, context)
        plugin.maps[mapId] = view
        // Run initMap(): the map view is started but onMapReady has not fired yet.
        idleMain()
        return plugin to view
    }

    private fun stubGoogleMap(): GoogleMap {
        val delegate =
                Proxy.newProxyInstance(
                        IGoogleMapDelegate::class.java.classLoader,
                        arrayOf(IGoogleMapDelegate::class.java),
                ) { _, _, _ -> null } as IGoogleMapDelegate
        return GoogleMap(delegate)
    }

    private fun idleMain() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun createForExistingNotReadyMap_waitsForMapReady() {
        val (plugin, view) = pluginWithPendingMap()

        val call = createCall()
        plugin.create(call)
        idleMain()

        assertFalse("create() must not resolve before the existing map is ready", call.resolved)
        assertNull(call.rejectedCode)

        view.onMapReady(stubGoogleMap())
        idleMain()

        assertEquals(true, call.resolved)
        assertNull(call.rejectedCode)
        assertEquals(true, call.released)
    }

    @Test
    fun createForExistingNotReadyMap_rejectsWhenThatMapIsTornDown() {
        val (plugin, view) = pluginWithPendingMap()

        val call = createCall()
        plugin.create(call)
        idleMain()
        assertFalse(call.resolved)

        view.onDestroy()
        idleMain()

        assertFalse(call.resolved)
        assertEquals(NativeMapErrors.GOOGLE_MAP_NOT_AVAILABLE.name, call.rejectedCode)
        assertEquals(true, call.released)
    }

    @Test
    fun createForExistingReadyMap_resolves() {
        val (plugin, view) = pluginWithPendingMap()
        view.onMapReady(stubGoogleMap())
        idleMain()

        val call = createCall()
        plugin.create(call)
        idleMain()

        assertEquals(true, call.resolved)
        assertNull(call.rejectedCode)
    }
}
