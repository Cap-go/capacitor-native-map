package com.capgo.plugins.nativemap

import android.content.Context
import android.view.View
import app.capgo.nativesurface.core.NativeViewProvider
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import java.util.concurrent.ConcurrentHashMap

/**
 * Mode B NativeViewProvider (`native-map-view`) hosting a real Android Google `MapView`
 * via `@capgo/capacitor-native-surface`.
 */
class NativeMapViewProvider private constructor() : NativeViewProvider {
    companion object {
        @JvmStatic
        val shared = NativeMapViewProvider()
    }

    override val viewType: String = "native-map-view"

    private val activeMapViews = ConcurrentHashMap<String, MapView>()
    private val activeGoogleMaps = ConcurrentHashMap<String, GoogleMap>()

    override fun createView(context: Context, surfaceId: String, options: Map<String, String>): View {
        val lat = options["lat"]?.toDoubleOrNull()?.let(NativeMapSurfaceMath::clampLat)
            ?: NativeMapSurfaceMath.DEFAULT_LAT
        val lng = options["lng"]?.toDoubleOrNull()?.let(NativeMapSurfaceMath::wrapLng)
            ?: NativeMapSurfaceMath.DEFAULT_LNG
        val zoom = NativeMapSurfaceMath.clampZoom(
            options["zoom"]?.toDoubleOrNull() ?: NativeMapSurfaceMath.DEFAULT_ZOOM
        ).toFloat()

        val mapOptions = GoogleMapOptions()
            .camera(CameraPosition.fromLatLngZoom(LatLng(lat, lng), zoom))
            .compassEnabled(options["showsCompass"] != "false")
            .zoomControlsEnabled(options["zoomControls"] == "true")

        val mapView = MapView(context, mapOptions)
        mapView.onCreate(null)
        mapView.onStart()
        mapView.onResume()
        activeMapViews[surfaceId] = mapView

        mapView.getMapAsync { googleMap ->
            activeGoogleMaps[surfaceId] = googleMap
            NativeMapSurfaceProducer.attachGoogleMap(surfaceId, googleMap)

            googleMap.mapType = when (NativeMapSurfaceMath.normalizeMapType(options["mapType"])) {
                "satellite" -> GoogleMap.MAP_TYPE_SATELLITE
                "hybrid" -> GoogleMap.MAP_TYPE_HYBRID
                "terrain" -> GoogleMap.MAP_TYPE_TERRAIN
                "none" -> GoogleMap.MAP_TYPE_NONE
                else -> GoogleMap.MAP_TYPE_NORMAL
            }
            googleMap.isTrafficEnabled = options["showsTraffic"] == "true"
            googleMap.isBuildingsEnabled = options["showsBuildings"] != "false"
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), zoom))

            val markersJson = options["markers"]
            val nearbyRaw = options["nearbyPins"] ?: options["generateNearbyPins"]
            val pins = when {
                !markersJson.isNullOrBlank() -> NativeMapSurfaceMath.parseMarkers(markersJson)
                nearbyRaw != null -> {
                    val count = (nearbyRaw.toIntOrNull() ?: 200).coerceAtMost(500)
                    val radius = options["radiusMeters"]?.toDoubleOrNull() ?: 3000.0
                    NativeMapSurfaceMath.generateNearbyPins(lat, lng, count, radius)
                }
                else -> emptyList()
            }
            for (pin in pins) {
                googleMap.addMarker(
                    MarkerOptions()
                        .position(LatLng(pin.lat, pin.lng))
                        .title(pin.title ?: pin.id)
                )
            }
        }

        return mapView
    }

    override fun destroyView(surfaceId: String, view: View) {
        NativeMapSurfaceProducer.detachGoogleMap(surfaceId)
        activeGoogleMaps.remove(surfaceId)
        val mapView = activeMapViews.remove(surfaceId) ?: (view as? MapView)
        if (mapView != null) {
            try {
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            } catch (_: Throwable) {
            }
        }
    }

    fun onStart() {
        for (mapView in activeMapViews.values) {
            try {
                mapView.onStart()
            } catch (_: Throwable) {
            }
        }
    }

    fun onResume() {
        for (mapView in activeMapViews.values) {
            try {
                mapView.onResume()
            } catch (_: Throwable) {
            }
        }
    }

    fun onPause() {
        for (mapView in activeMapViews.values) {
            try {
                mapView.onPause()
            } catch (_: Throwable) {
            }
        }
    }

    fun onStop() {
        for (mapView in activeMapViews.values) {
            try {
                mapView.onStop()
            } catch (_: Throwable) {
            }
        }
    }

    fun onDestroy() {
        for ((surfaceId, mapView) in activeMapViews.entries.toList()) {
            destroyView(surfaceId, mapView)
        }
    }
}
