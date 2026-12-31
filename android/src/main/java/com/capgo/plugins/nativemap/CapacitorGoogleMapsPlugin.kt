/*
 * Portions Copyright (c) 2020-present Ionic, licensed under the MIT License.
 * Adapted for @capgo/capacitor-native-map (MPL-2.0).
 */
package com.capgo.plugins.nativemap

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.RectF
import android.util.Log
import android.view.MotionEvent
import android.view.View
import androidx.annotation.VisibleForTesting
import app.capgo.nativesurface.core.NativeSurfaceManager
import app.capgo.nativesurface.core.NativeSurfaceRegistry
import com.getcapacitor.*
import com.getcapacitor.annotation.CapacitorPlugin
import com.getcapacitor.annotation.Permission
import com.getcapacitor.annotation.PermissionCallback
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.OnMapsSdkInitializedCallback
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@CapacitorPlugin(
        name = "NativeMap",
        permissions =
                [
                        Permission(
                                strings = [Manifest.permission.ACCESS_FINE_LOCATION],
                                alias = CapacitorNativeMapPlugin.LOCATION
                        ),
                ],
)
class CapacitorNativeMapPlugin : Plugin(), OnMapsSdkInitializedCallback {
    @VisibleForTesting
    internal var maps: HashMap<String, CapacitorNativeMapView> = HashMap()
    private var cachedTouchEvents: HashMap<String, MutableList<MotionEvent>> = HashMap()
    private val tag: String = "CAP-NATIVE-MAP"
    private var touchEnabled: HashMap<String, Boolean> = HashMap()

    companion object {
        const val LOCATION = "location"
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun load() {
        super.load()

        NativeSurfaceManager.setApplicationContext(this.context)
        val host = java.lang.ref.WeakReference(activity)
        NativeSurfaceRegistry.registerProducer("native-map") { NativeMapSurfaceProducer(host.get()) }
        NativeSurfaceRegistry.registerViewProvider(NativeMapViewProvider.shared)

        MapsInitializer.initialize(this.context, MapsInitializer.Renderer.LATEST, this)


        this.bridge.webView.setOnTouchListener(
                object : View.OnTouchListener {
                    override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                        if (event != null) {
                            if (event.source == -1) {
                                return v?.onTouchEvent(event) ?: true
                            }

                            val touchX = event.x
                            val touchY = event.y

                            for ((id, map) in maps) {
                                if (touchEnabled[id] == false) {
                                    continue
                                }
                                if (!map.isMapVisible) {
                                    continue
                                }
                                val mapRect = map.getMapBounds()
                                if (mapRect.contains(touchX.toInt(), touchY.toInt())) {
                                    if (event.action == MotionEvent.ACTION_DOWN) {
                                        if (cachedTouchEvents[id] == null) {
                                            cachedTouchEvents[id] = mutableListOf<MotionEvent>()
                                        }

                                        cachedTouchEvents[id]?.clear()
                                    }

                                    val motionEvent = MotionEvent.obtain(event)
                                    cachedTouchEvents[id]?.add(motionEvent)

                                    val payload = JSObject()
                                    payload.put("x", touchX / map.config.devicePixelRatio)
                                    payload.put("y", touchY / map.config.devicePixelRatio)
                                    payload.put("mapId", map.id)
                                    payload.put("toBack", map.toBack)

                                    notifyListeners("isMapInFocus", payload)
                                    return true
                                }
                            }
                        }

                        return v?.onTouchEvent(event) ?: true
                    }
                }
        )
    }

    override fun onMapsSdkInitialized(renderer: MapsInitializer.Renderer) {
        when (renderer) {
            MapsInitializer.Renderer.LATEST -> Logger.debug("Capacitor Google Maps", "Latest Google Maps renderer enabled")
            MapsInitializer.Renderer.LEGACY -> Logger.debug("Capacitor Google Maps", "Legacy Google Maps renderer enabled - Cloud based map styling and advanced drawing not available")
        }
    }

    override fun handleOnStart() {
        super.handleOnStart()
        maps.forEach { it.value.onStart() }
        NativeMapViewProvider.shared.onStart()
    }

    override fun handleOnResume() {
        super.handleOnResume()
        maps.forEach { it.value.onResume() }
        NativeMapViewProvider.shared.onResume()
    }

    override fun handleOnPause() {
        super.handleOnPause()
        maps.forEach { it.value.onPause() }
        NativeMapViewProvider.shared.onPause()
    }

    override fun handleOnStop() {
        super.handleOnStop()
        maps.forEach { it.value.onStop() }
        NativeMapViewProvider.shared.onStop()
    }

    override fun handleOnDestroy() {
        super.handleOnDestroy()
        maps.forEach { it.value.onDestroy() }
        NativeMapViewProvider.shared.onDestroy()
    }

    @PluginMethod
    fun create(call: PluginCall) {
        try {
            val id = call.getString("id")

            if (null == id || id.isEmpty()) {
                throw InvalidMapIdError()
            }

            val configObject =
                    call.getObject("config")
                            ?: throw InvalidArgumentsError("config object is missing")

            val forceCreate = call.getBoolean("forceCreate", false)!!

            val config = NativeMapConfig(configObject)

            val existingMap = maps[id]
            if (existingMap != null) {
                if (!forceCreate) {
                    resolveWhenMapReady(call, id, existingMap)
                    return
                }

                val oldMap = maps.remove(id)
                oldMap?.destroy()
            }

            val toBack = call.getBoolean("toBack", false)!!
            val newMap = CapacitorNativeMapView(id, config, this)
            newMap.toBack = toBack
            maps[id] = newMap

            resolveWhenMapReady(call, id, newMap)
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    /**
     * Resolves [call] once [map] is ready, or rejects it if [map] is torn down or replaced under
     * [id] first. Used for new maps and for an existing map id reused without `forceCreate`.
     */
    private fun resolveWhenMapReady(call: PluginCall, id: String, map: CapacitorNativeMapView) {
        call.setKeepAlive(true)
        CoroutineScope(Dispatchers.Main).launch {
            try {
                map.awaitMapReady()
                if (maps[id] !== map) {
                    throw NativeMapNotAvailable()
                }
                call.resolve()
            } catch (e: NativeMapsError) {
                handleError(call, e)
            } catch (e: Exception) {
                handleError(call, e)
            } finally {
                call.release(bridge)
            }
        }
    }

    @PluginMethod
    fun destroy(call: PluginCall) {
        try {
            val id = call.getString("id")

            if (null == id || id.isEmpty()) {
                throw InvalidMapIdError()
            }

            val removedMap = maps.remove(id) ?: throw MapNotFoundError()
            removedMap.destroy()

            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun updateLayout(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id] ?: throw MapNotFoundError()

            val x = call.getInt("x", map.config.x)!!
            val y = call.getInt("y", map.config.y)!!
            val width = call.getInt("width", map.config.width)!!
            val height = call.getInt("height", map.config.height)!!

            map.updateLayout(x, y, width, height)
            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun show(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()
            val map = maps[id] ?: throw MapNotFoundError()
            map.applyMapVisibility(true)
            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun hide(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()
            val map = maps[id] ?: throw MapNotFoundError()
            map.applyMapVisibility(false)
            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun enableTouch(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()
            touchEnabled[id] = true
            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun disableTouch(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()
            touchEnabled[id] = false
            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun addTileOverlay(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val tileOverlayObj = call.getObject("tileOverlay", null)
            tileOverlayObj ?: throw InvalidArgumentsError("tileOverlay object is missing")

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val tileOverlay = CapacitorNativeMapViewTileOverlay(tileOverlayObj)
            map.addTileOverlay(tileOverlay) { result ->
                val tileOverlayId = result.getOrThrow()

                val res = JSObject()
                res.put("id", tileOverlayId)
                call.resolve(res)
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun removeTileOverlay(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val tileOverlayId = call.getString("tileOverlayId")
            tileOverlayId ?: throw InvalidArgumentsError("tileOverlayId is invalid or missing")

            val map = maps[id]
            map ?: throw MapNotFoundError()

            map.removeTileOverlay(tileOverlayId) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun addMarker(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val markerObj = call.getObject("marker", null)
            markerObj ?: throw InvalidArgumentsError("marker object is missing")

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val marker = CapacitorNativeMapViewMarker(markerObj)
            map.addMarker(marker) { result ->
                val markerId = result.getOrThrow()

                val res = JSObject()
                res.put("id", markerId)
                call.resolve(res)
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun addMarkers(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val markerObjectArray = call.getArray("markers", null)
            markerObjectArray ?: throw InvalidArgumentsError("markers array is missing")

            if (markerObjectArray.length() == 0) {
                throw InvalidArgumentsError("markers array requires at least one marker")
            }

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val markers: MutableList<CapacitorNativeMapViewMarker> = mutableListOf()

            for (i in 0 until markerObjectArray.length()) {
                val markerObj = markerObjectArray.getJSONObject(i)
                val marker = CapacitorNativeMapViewMarker(markerObj)

                markers.add(marker)
            }

            map.addMarkers(markers) { result ->
                val ids = result.getOrThrow()

                val jsonIDs = JSONArray()
                ids.forEach { jsonIDs.put(it) }

                val res = JSObject()
                res.put("ids", jsonIDs)
                call.resolve(res)
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun addPolygons(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val polygonsObjectArray = call.getArray("polygons", null)
            polygonsObjectArray ?: throw InvalidArgumentsError("polygons array is missing")

            if (polygonsObjectArray.length() == 0) {
                throw InvalidArgumentsError("polygons requires at least one shape")
            }

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val polygons: MutableList<CapacitorNativeMapPolygon> = mutableListOf()

            for (i in 0 until polygonsObjectArray.length()) {
                val polygonObj = polygonsObjectArray.getJSONObject(i)
                val polygon = CapacitorNativeMapPolygon(polygonObj)

                polygons.add(polygon)
            }

            map.addPolygons(polygons) { result ->
                val ids = result.getOrThrow()

                val jsonIDs = JSONArray()
                ids.forEach { jsonIDs.put(it) }

                val res = JSObject()
                res.put("ids", jsonIDs)
                call.resolve(res)
            }

        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun removePolygons(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val shapeIdsArray = call.getArray("polygonIds")
            shapeIdsArray ?: throw InvalidArgumentsError("polygonIds are invalid or missing")

            if (shapeIdsArray.length() == 0) {
                throw InvalidArgumentsError("polygonIds requires at least one shape id")
            }

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val shapeIds: MutableList<String> = mutableListOf()

            for (i in 0 until shapeIdsArray.length()) {
                val shapeId = shapeIdsArray.getString(i)
                shapeIds.add(shapeId)
            }

            map.removePolygons(shapeIds) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun addCircles(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val circlesObjectArray = call.getArray("circles", null)
            circlesObjectArray ?: throw InvalidArgumentsError("circles array is missing")

            if (circlesObjectArray.length() == 0) {
                throw InvalidArgumentsError("circles array requires at least one circle")
            }

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val circles: MutableList<CapacitorNativeMapCircle> = mutableListOf()

            for (i in 0 until circlesObjectArray.length()) {
                val circleObj = circlesObjectArray.getJSONObject(i)
                val circle = CapacitorNativeMapCircle(circleObj)

                circles.add(circle)
            }

            map.addCircles(circles) { result ->
                val ids = result.getOrThrow()

                val jsonIDs = JSONArray()
                ids.forEach { jsonIDs.put(it) }

                val res = JSObject()
                res.put("ids", jsonIDs)
                call.resolve(res)
            }

        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
     fun addPolylines(call: PluginCall) {
         try  {
             val id = call.getString("id")
             id ?: throw InvalidMapIdError()

             val polylinesObjectArray = call.getArray("polylines", null)
             polylinesObjectArray ?: throw InvalidArgumentsError("polylines array is missing")

             if (polylinesObjectArray.length() == 0) {
                 throw InvalidArgumentsError("polylines requires at least one line")
             }

             val map = maps[id]
             map ?: throw MapNotFoundError()

             val polylines: MutableList<CapacitorNativeMapViewPolyline> = mutableListOf()

             for (i in 0 until polylinesObjectArray.length()) {
                 val polylineObj = polylinesObjectArray.getJSONObject(i)
                 val polyline = CapacitorNativeMapViewPolyline(polylineObj)

                 polylines.add(polyline)
             }

             map.addPolylines(polylines) { result ->
                 val ids = result.getOrThrow()

                 val jsonIDs = JSONArray()
                 ids.forEach { jsonIDs.put(it) }

                 val res = JSObject()
                 res.put("ids", jsonIDs)
                 call.resolve(res)
             }

         } catch (e: NativeMapsError) {
             handleError(call, e)
         } catch (e: Exception) {
             handleError(call, e)
         }
     }

    @PluginMethod
    fun removeCircles(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val circleIdsArray = call.getArray("circleIds")
            circleIdsArray ?: throw InvalidArgumentsError("circleIds are invalid or missing")

            if (circleIdsArray.length() == 0) {
                throw InvalidArgumentsError("circleIds requires at least one circle id")
            }

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val circleIds: MutableList<String> = mutableListOf()

            for (i in 0 until circleIdsArray.length()) {
                val circleId = circleIdsArray.getString(i)
                circleIds.add(circleId)
            }

            map.removeCircles(circleIds) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun enableClustering(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val minClusterSize = call.getInt("minClusterSize")

            val map = maps[id]
            map ?: throw MapNotFoundError()

            map.enableClustering(minClusterSize,  { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            })
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun disableClustering(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            map.disableClustering { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun removeMarker(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val markerId = call.getString("markerId")
            markerId ?: throw InvalidArgumentsError("markerId is invalid or missing")

            val map = maps[id]
            map ?: throw MapNotFoundError()

            map.removeMarker(markerId) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun removeMarkers(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val markerIdsArray = call.getArray("markerIds")
            markerIdsArray ?: throw InvalidArgumentsError("markerIds are invalid or missing")

            if (markerIdsArray.length() == 0) {
                throw InvalidArgumentsError("markerIds requires at least one marker id")
            }

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val markerIds: MutableList<String> = mutableListOf()

            for (i in 0 until markerIdsArray.length()) {
                val markerId = markerIdsArray.getString(i)
                markerIds.add(markerId)
            }

            map.removeMarkers(markerIds) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun removePolylines(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val lineIdsArray = call.getArray("polylineIds")
            lineIdsArray ?: throw InvalidArgumentsError("polylineIds are invalid or missing")

            if (lineIdsArray.length() == 0) {
                throw InvalidArgumentsError("polylineIds requires at least one line id")
            }

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val lineIds: MutableList<String> = mutableListOf()

            for (i in 0 until lineIdsArray.length()) {
                val markerId = lineIdsArray.getString(i)
                lineIds.add(markerId)
            }

            map.removePolylines(lineIds) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun setCamera(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val cameraConfigObject =
                    call.getObject("config")
                            ?: throw InvalidArgumentsError("config object is missing")

            val config = NativeMapCameraConfig(cameraConfigObject)

            map.setCamera(config) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun getMapType(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            map.getMapType() { type, err ->

                if (err != null) {
                    throw err
                }
                val data = JSObject()
                data.put("type", type)
                call.resolve(data)
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun setMapType(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val mapType =
                    call.getString("mapType") ?: throw InvalidArgumentsError("mapType is missing")

            map.setMapType(mapType) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun enableIndoorMaps(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val enabled =
                    call.getBoolean("enabled") ?: throw InvalidArgumentsError("enabled is missing")

            map.enableIndoorMaps(enabled) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun enableTrafficLayer(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val enabled =
                    call.getBoolean("enabled") ?: throw InvalidArgumentsError("enabled is missing")

            map.enableTrafficLayer(enabled) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun enableCurrentLocation(call: PluginCall) {
        if (getPermissionState(LOCATION) != PermissionState.GRANTED) {
            requestAllPermissions(call, "enableCurrentLocationCallback")
        } else {
            internalEnableCurrentLocation(call)
        }
    }

    @PermissionCallback
    fun enableCurrentLocationCallback(call: PluginCall) {
        if (getPermissionState(LOCATION) == PermissionState.GRANTED) {
            internalEnableCurrentLocation(call)
        } else {
            call.reject("location permission was denied")
        }
    }

    @PluginMethod
    fun setPadding(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val paddingObj =
                    call.getObject("padding") ?: throw InvalidArgumentsError("padding is missing")

            val padding = NativeMapPadding(paddingObj)

            map.setPadding(padding) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun enableAccessibilityElements(call: PluginCall) {
        call.unavailable("this call is not available on android")
    }

    @PluginMethod
    fun onScroll(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val boundsObj =
                    call.getObject("mapBounds")
                            ?: throw InvalidArgumentsError("mapBounds object is missing")

            val bounds = boundsObjectToRect(boundsObj)

            map.updateRender(bounds)

            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun onResize(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val boundsObj =
                    call.getObject("mapBounds")
                            ?: throw InvalidArgumentsError("mapBounds object is missing")

            val bounds = boundsObjectToRect(boundsObj)

            map.updateRender(bounds)

            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun onDisplay(call: PluginCall) {
        call.unavailable("this call is not available on android")
    }

    @PluginMethod
    fun dispatchMapEvent(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val focus = call.getBoolean("focus", false)!!

            val events = cachedTouchEvents[id]
            if (events != null) {
                while(events.size > 0) {
                    val event = events.first()
                    if (focus) {
                        map.dispatchTouchEvent(event)
                    } else {
                        this.bridge.webView.onTouchEvent(event)
                    }
                    events.removeAt(0)
                }
            }

            call.resolve()
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun getMapBounds(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            CoroutineScope(Dispatchers.Main).launch {
                try {
                    val bounds = map.getLatLngBounds()
                    val data = getLatLngBoundsJSObject(bounds)
                    call.resolve(data)
                } catch (e: NativeMapsError) {
                    handleError(call, e)
                } catch (e: Exception) {
                    handleError(call, e)
                }
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun mapBoundsContains(call: PluginCall) {
        try {
            val boundsObject =
                call.getObject("bounds") ?: throw InvalidArgumentsError("bounds is missing")
            val pointObject =
                call.getObject("point") ?: throw InvalidArgumentsError("point is missing")
            val bounds = createLatLngBounds(boundsObject)
            val point = createLatLng(pointObject)

            CoroutineScope(Dispatchers.Main).launch {
                try {
                    val contains = bounds.contains(point)
                    val data = JSObject()
                    data.put("contains", contains)
                    call.resolve(data)
                } catch (e: NativeMapsError) {
                    handleError(call, e)
                } catch (e: Exception) {
                    handleError(call, e)
                }
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun fitBounds(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val boundsObject =
                call.getObject("bounds") ?: throw InvalidArgumentsError("bounds is missing")

            val padding = call.getInt("padding", 0)!!
            val bounds = createLatLngBounds(boundsObject)

            CoroutineScope(Dispatchers.Main).launch {
                try {
                    val density = bridge.context.resources.displayMetrics.density
                    val scaledPadding = (padding * density).toInt()
                    map.fitBounds(bounds, scaledPadding)
                    call.resolve()
                } catch (e: NativeMapsError) {
                    handleError(call, e)
                } catch (e: Exception) {
                    handleError(call, e)
                }
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    @PluginMethod
    fun mapBoundsExtend(call: PluginCall) {
        try {
            val boundsObject =
                call.getObject("bounds") ?: throw InvalidArgumentsError("bounds is missing")
            val pointObject =
                call.getObject("point") ?: throw InvalidArgumentsError("point is missing")
            val bounds = createLatLngBounds(boundsObject)
            val point = createLatLng(pointObject)

            CoroutineScope(Dispatchers.Main).launch {
                try {
                    val newBounds = bounds.including(point)
                    val data = JSObject()
                    data.put("bounds", getLatLngBoundsJSObject(newBounds))
                    call.resolve(data)
                } catch (e: NativeMapsError) {
                    handleError(call, e)
                } catch (e: Exception) {
                    handleError(call, e)
                }
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    private fun createLatLng(point: JSObject): LatLng {
        return LatLng(
            point.getDouble("lat"),
            point.getDouble("lng")
        )
    }

    private fun createLatLngBounds(boundsObject: JSObject): LatLngBounds {
        val southwestObject = boundsObject.getJSObject("southwest")!!
        val southwestLatLng = createLatLng(southwestObject)

        val northeastObject = boundsObject.getJSObject("northeast")!!
        val northeastLatLng = createLatLng(northeastObject)

        return LatLngBounds(southwestLatLng, northeastLatLng)
    }

    private fun internalEnableCurrentLocation(call: PluginCall) {
        try {
            val id = call.getString("id")
            id ?: throw InvalidMapIdError()

            val map = maps[id]
            map ?: throw MapNotFoundError()

            val enabled =
                    call.getBoolean("enabled") ?: throw InvalidArgumentsError("enabled is missing")

            map.enableCurrentLocation(enabled) { err ->
                if (err != null) {
                    throw err
                }

                call.resolve()
            }
        } catch (e: NativeMapsError) {
            handleError(call, e)
        } catch (e: Exception) {
            handleError(call, e)
        }
    }

    fun notify(event: String, data: JSObject) {
        notifyListeners(event, data)
    }

    private fun handleError(call: PluginCall, e: Exception) {
        val error: NativeMapErrorObject = getErrorObject(e)
        Log.w(tag, error.toString())
        call.reject(error.message, error.code.toString(), e)
    }

    private fun handleError(call: PluginCall, e: NativeMapsError) {
        val error: NativeMapErrorObject = getErrorObject(e)
        Log.w(tag, error.toString())
        call.reject(error.message, error.code.toString())
    }

    private fun boundsObjectToRect(jsonObject: JSONObject): RectF {
        if (!jsonObject.has("width")) {
            throw InvalidArgumentsError(
                    "NativeMapConfig object is missing the required 'width' property"
            )
        }

        if (!jsonObject.has("height")) {
            throw InvalidArgumentsError(
                    "NativeMapConfig object is missing the required 'height' property"
            )
        }

        if (!jsonObject.has("x")) {
            throw InvalidArgumentsError(
                    "NativeMapConfig object is missing the required 'x' property"
            )
        }

        if (!jsonObject.has("y")) {
            throw InvalidArgumentsError(
                    "NativeMapConfig object is missing the required 'y' property"
            )
        }

        val width = jsonObject.getDouble("width")
        val height = jsonObject.getDouble("height")
        val x = jsonObject.getDouble("x")
        val y = jsonObject.getDouble("y")

        return RectF(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat())
    }
}
