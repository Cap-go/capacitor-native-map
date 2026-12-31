package com.capgo.plugins.nativemap

import android.graphics.Color
import org.json.JSONArray
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

data class NativeMapSurfacePin(
    val id: String,
    val lat: Double,
    val lng: Double,
    val title: String?,
    val color: Int
)

object NativeMapSurfaceMath {
    const val DEFAULT_LAT = 37.7749
    const val DEFAULT_LNG = -122.4194
    const val DEFAULT_ZOOM = 12.0
    private const val MAX_LAT = 85.05112878
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun clampLat(lat: Double): Double = lat.coerceIn(-MAX_LAT, MAX_LAT)

    fun wrapLng(lng: Double): Double {
        var wrapped = (lng + 180.0) % 360.0
        if (wrapped < 0.0) wrapped += 360.0
        return wrapped - 180.0
    }

    fun clampZoom(zoom: Double): Double = zoom.coerceIn(1.0, 20.0)

    fun lngToWorldX(lng: Double): Double = (wrapLng(lng) + 180.0) / 360.0

    fun latToWorldY(lat: Double): Double {
        val clamped = clampLat(lat) * PI / 180.0
        return (1.0 - ln(tan(clamped) + 1.0 / cos(clamped)) / PI) / 2.0
    }

    fun worldXToLng(worldX: Double): Double = wrapLng(worldX * 360.0 - 180.0)

    fun worldYToLat(worldY: Double): Double {
        val clamped = worldY.coerceIn(0.0, 1.0)
        val n = PI - 2.0 * PI * clamped
        return clampLat(180.0 / PI * atan(0.5 * (exp(n) - exp(-n))))
    }

    fun worldPixels(zoom: Double, viewportWidth: Float): Double {
        val widthScale = max(1.0, viewportWidth.toDouble() / 375.0)
        return 256.0 * 2.0.pow(clampZoom(zoom)) * widthScale
    }

    fun parseMarkers(jsonString: String?): List<NativeMapSurfacePin> {
        if (jsonString.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(jsonString)
            val result = ArrayList<NativeMapSurfacePin>(array.length())
            for (index in 0 until array.length()) {
                val obj = array.optJSONObject(index) ?: continue
                val coordObj = obj.optJSONObject("coordinate")
                val lat = when {
                    obj.has("lat") -> obj.optDouble("lat", Double.NaN)
                    obj.has("latitude") -> obj.optDouble("latitude", Double.NaN)
                    coordObj != null -> coordObj.optDouble("lat", Double.NaN)
                    else -> Double.NaN
                }
                val lng = when {
                    obj.has("lng") -> obj.optDouble("lng", Double.NaN)
                    obj.has("longitude") -> obj.optDouble("longitude", Double.NaN)
                    coordObj != null -> coordObj.optDouble("lng", Double.NaN)
                    else -> Double.NaN
                }
                if (lat.isNaN() || lng.isNaN()) continue
                val id = obj.optString("id").ifBlank { "pin-${index + 1}" }
                val title = if (obj.isNull("title")) null else obj.optString("title").ifBlank { null }
                val color = parseColor(if (obj.isNull("color")) null else obj.optString("color"))
                result.add(NativeMapSurfacePin(id, clampLat(lat), wrapLng(lng), title, color))
            }
            result
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun generateNearbyPins(
        centerLat: Double,
        centerLng: Double,
        count: Int,
        radiusMeters: Double = 3000.0
    ): List<NativeMapSurfacePin> {
        val clampedCount = count.coerceIn(1, 10_000)
        val clampedRadius = radiusMeters.coerceIn(50.0, 500_000.0)
        val latRad = clampLat(centerLat) * PI / 180.0
        val lonRad = wrapLng(centerLng) * PI / 180.0
        val defaultColor = Color.rgb(20, 184, 166)

        return List(clampedCount) { index ->
            val distance = clampedRadius * sqrt(Random.nextDouble()) / EARTH_RADIUS_M
            val angle = Random.nextDouble() * 2.0 * PI
            val sinLat = sin(latRad) * cos(distance) + cos(latRad) * sin(distance) * cos(angle)
            val nextLat = asin(min(1.0, max(-1.0, sinLat)))
            val deltaLon = atan2(
                sin(angle) * sin(distance) * cos(latRad),
                cos(distance) - sin(latRad) * sin(nextLat)
            )
            val nextLon = lonRad + deltaLon
            val wrappedLon = atan2(sin(nextLon), cos(nextLon)) * 180.0 / PI
            NativeMapSurfacePin(
                id = "nearby-${index + 1}",
                lat = nextLat * 180.0 / PI,
                lng = wrappedLon,
                title = "Nearby pin #${index + 1}",
                color = defaultColor
            )
        }
    }

    fun parseColor(hex: String?): Int {
        if (hex.isNullOrBlank()) return Color.rgb(20, 184, 166)
        return try {
            val normalized = if (hex.startsWith("#")) hex else "#$hex"
            Color.parseColor(normalized)
        } catch (_: Throwable) {
            Color.rgb(20, 184, 166)
        }
    }

    fun normalizeMapType(raw: String?): String {
        return when (raw?.lowercase()) {
            "satellite" -> "satellite"
            "hybrid" -> "hybrid"
            "terrain" -> "terrain"
            "none" -> "none"
            "dark", "mutedstandard" -> "dark"
            else -> "normal"
        }
    }
}
