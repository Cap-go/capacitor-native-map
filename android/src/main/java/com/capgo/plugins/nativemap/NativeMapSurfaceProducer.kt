package com.capgo.plugins.nativemap

import android.app.Activity
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import android.view.ViewGroup
import app.capgo.nativesurface.core.NativeSurfaceConfig
import app.capgo.nativesurface.core.NativeSurfaceProducer
import app.capgo.nativesurface.core.SurfaceInputEvent
import app.capgo.nativesurface.core.SurfaceWire
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

/**
 * Mode A NativeSurface producer (`native-map`) that renders an interactive
 * hardware-accelerated map + clustered markers canvas directly into the MediaCodec
 * input Surface (compositing snapshots from a linked or private GoogleMap).
 */
class NativeMapSurfaceProducer(activity: Activity? = null) : NativeSurfaceProducer {
    override val producerType: String = "native-map"

    companion object {
        private val attachedMaps = ConcurrentHashMap<String, WeakReference<GoogleMap>>()
        private val activeProducers = ConcurrentHashMap<String, NativeMapSurfaceProducer>()

        @JvmStatic
        fun attachGoogleMap(surfaceId: String, googleMap: GoogleMap) {
            attachedMaps[surfaceId] = WeakReference(googleMap)
            activeProducers[surfaceId]?.scheduleGoogleMapSnapshot()
            for (producer in activeProducers.values) {
                if (producer.linkedMapId == surfaceId) {
                    producer.scheduleGoogleMapSnapshot()
                }
            }
        }

        @JvmStatic
        fun detachGoogleMap(surfaceId: String) {
            attachedMaps.remove(surfaceId)
        }

        internal fun findGoogleMap(surfaceId: String, linkedMapId: String?): GoogleMap? {
            attachedMaps[surfaceId]?.get()?.let { return it }
            if (!linkedMapId.isNullOrBlank()) {
                attachedMaps[linkedMapId]?.get()?.let { return it }
            }
            return null
        }
    }

    internal data class HitTarget(
        val x: Float,
        val y: Float,
        val count: Int,
        val pinId: String,
        val title: String?
    ) {
        companion object {
            fun nearest(targets: List<HitTarget>, x: Float, y: Float): HitTarget? {
                var nearest: HitTarget? = null
                var radius = 44f
                for (target in targets) {
                    val distance = hypot(target.x - x, target.y - y)
                    if (distance < radius) {
                        nearest = target
                        radius = distance
                    }
                }
                return nearest
            }
        }
    }

    private data class SnapshotLayer(
        val bitmap: Bitmap,
        val centerWorldX: Double,
        val centerWorldY: Double,
        val worldWidthPx: Double
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)
    private val dirty = AtomicBoolean(true)
    private val stateLock = Any()

    private var renderThread: Thread? = null
    private var surfaceId: String = ""
    @Volatile
    private var linkedMapId: String? = null
    private var viewportWidth: Float = 640f
    private var viewportHeight: Float = 480f
    private var centerWorldX: Double = NativeMapSurfaceMath.lngToWorldX(NativeMapSurfaceMath.DEFAULT_LNG)
    private var centerWorldY: Double = NativeMapSurfaceMath.latToWorldY(NativeMapSurfaceMath.DEFAULT_LAT)
    private var zoom: Double = NativeMapSurfaceMath.DEFAULT_ZOOM
    private var mapType: String = "normal"
    private var pins: List<NativeMapSurfacePin> = emptyList()
    private var selectedPinId: String? = null
    private var hitTargets: List<HitTarget> = emptyList()
    private var snapshotLayer: SnapshotLayer? = null

    private val activeFingers = HashSet<Int>()
    private var downX = 0f
    private var downY = 0f
    private var needsPanAnchor = false
    private var lastX = 0f
    private var lastY = 0f
    private var didMoveGesture = false
    private var lastPinchScale = 1.0f
    private val host = WeakReference(activity)
    // Only the main looper touches the map and snapshot request state.
    private var backingView: MapView? = null
    private var backingMap: GoogleMap? = null
    private var requestId = 0L
    private var pending = false
    private var loading = false
    private var queued = false
    private val requestSnapshot = Runnable {
        queued = false
        takeSnapshot()
    }
    private val retrySnapshot = Runnable {
        requestId++
        loading = false
        scheduleGoogleMapSnapshot()
    }

    override fun start(config: NativeSurfaceConfig, inputSurface: Surface, onFrameSubmitted: () -> Unit) {
        stop()
        synchronized(stateLock) {
            surfaceId = config.surfaceId
            linkedMapId = config.options["mapId"]
            viewportWidth = config.alignedWidth.toFloat()
            viewportHeight = config.alignedHeight.toFloat()
            val lat = config.options["lat"]?.toDoubleOrNull() ?: NativeMapSurfaceMath.DEFAULT_LAT
            val lng = config.options["lng"]?.toDoubleOrNull() ?: NativeMapSurfaceMath.DEFAULT_LNG
            zoom = NativeMapSurfaceMath.clampZoom(
                config.options["zoom"]?.toDoubleOrNull() ?: NativeMapSurfaceMath.DEFAULT_ZOOM
            )
            centerWorldX = NativeMapSurfaceMath.lngToWorldX(lng)
            centerWorldY = NativeMapSurfaceMath.latToWorldY(lat)
            mapType = NativeMapSurfaceMath.normalizeMapType(config.options["mapType"])

            val markersJson = config.options["markers"]
            val nearbyRaw = config.options["nearbyPins"] ?: config.options["generateNearbyPins"]
            pins = when {
                !markersJson.isNullOrBlank() -> NativeMapSurfaceMath.parseMarkers(markersJson)
                nearbyRaw != null -> {
                    val count = nearbyRaw.toIntOrNull() ?: 500
                    val radius = config.options["radiusMeters"]?.toDoubleOrNull() ?: 3000.0
                    NativeMapSurfaceMath.generateNearbyPins(lat, lng, count, radius)
                }
                else -> emptyList()
            }
            selectedPinId = null
        }

        activeProducers[config.surfaceId] = this
        running.set(true)
        dirty.set(true)
        scheduleGoogleMapSnapshot()

        val frameIntervalMs = (1000L / config.fps.coerceIn(1, 60)).coerceAtLeast(16L)
        renderThread = Thread({
            var lastPushMs = 0L
            while (running.get() && inputSurface.isValid) {
                val now = SystemClock.elapsedRealtime()
                val heartbeat = now - lastPushMs >= 800L
                if (dirty.getAndSet(false) || heartbeat) {
                    if (drawToSurface(inputSurface)) {
                        lastPushMs = now
                        onFrameSubmitted()
                    }
                }
                try {
                    Thread.sleep(frameIntervalMs)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }, "CapgoNativeMap-SurfaceRender").apply {
            isDaemon = true
            start()
        }
    }

    override fun stop() {
        running.set(false)
        activeProducers.remove(surfaceId, this)
        mainHandler.post {
            requestId++
            mainHandler.removeCallbacks(requestSnapshot)
            mainHandler.removeCallbacks(retrySnapshot)
            loading = false
            queued = false
            pending = false
            backingView?.let { NativeMapViewProvider.shared.removeSnapshotView(it) }
            backingView = null
            backingMap = null
        }
        try {
            renderThread?.interrupt()
            renderThread?.join(400)
        } catch (_: Throwable) {
        }
        renderThread = null
        synchronized(stateLock) {
            snapshotLayer = null
            hitTargets = emptyList()
            activeFingers.clear()
        }
    }

    override fun handleInput(event: SurfaceInputEvent) {
        synchronized(stateLock) {
            val px = event.x * viewportWidth
            val py = event.y * viewportHeight
            val midX = viewportWidth * 0.5f
            val midY = viewportHeight * 0.5f

            when (event.type) {
                SurfaceWire.INPUT_POINTER_DOWN -> {
                    activeFingers.add(event.pointerId)
                    needsPanAnchor = false
                    downX = px
                    downY = py
                    lastX = px
                    lastY = py
                    didMoveGesture = activeFingers.size > 1
                    lastPinchScale = 1.0f
                }
                SurfaceWire.INPUT_POINTER_MOVE -> {
                    if (activeFingers.size != 1 || lastPinchScale != 1.0f) return
                    if (needsPanAnchor) {
                        lastX = px
                        lastY = py
                        needsPanAnchor = false
                        return
                    }
                    if (!didMoveGesture && hypot((px - downX).toDouble(), (py - downY).toDouble()) < 10.0) {
                        return
                    }
                    didMoveGesture = true
                    val worldPx = NativeMapSurfaceMath.worldPixels(zoom, viewportWidth)
                    centerWorldX = wrapWorldX(centerWorldX - (px - lastX) / worldPx)
                    centerWorldY = (centerWorldY - (py - lastY) / worldPx).coerceIn(0.0, 1.0)
                    lastX = px
                    lastY = py
                    dirty.set(true)
                }
                SurfaceWire.INPUT_PINCH -> {
                    val factor = max(0.01f, event.param1)
                    val ratio = factor / lastPinchScale
                    val oldWorldPx = NativeMapSurfaceMath.worldPixels(zoom, viewportWidth)
                    val nextZoom = NativeMapSurfaceMath.clampZoom(zoom + ln(ratio.toDouble()) / ln(2.0))
                    val newWorldPx = NativeMapSurfaceMath.worldPixels(nextZoom, viewportWidth)
                    val focusWorldX = centerWorldX + (px - midX) / oldWorldPx
                    val focusWorldY = centerWorldY + (py - midY) / oldWorldPx
                    zoom = nextZoom
                    centerWorldX = wrapWorldX(focusWorldX - (px - midX) / newWorldPx)
                    centerWorldY = (focusWorldY - (py - midY) / newWorldPx).coerceIn(0.0, 1.0)
                    lastPinchScale = factor
                    didMoveGesture = true
                    dirty.set(true)
                }
                SurfaceWire.INPUT_POINTER_UP, SurfaceWire.INPUT_POINTER_CANCEL -> {
                    if (!activeFingers.remove(event.pointerId)) return
                    if (activeFingers.size == 1) {
                        lastPinchScale = 1.0f
                        needsPanAnchor = true
                        didMoveGesture = true
                    }
                    if (activeFingers.isNotEmpty()) return
                    if (!didMoveGesture && event.type == SurfaceWire.INPUT_POINTER_UP) {
                        val hit = HitTarget.nearest(hitTargets, px, py)
                        if (hit != null) {
                            if (hit.count > 1) {
                                val worldPx = NativeMapSurfaceMath.worldPixels(zoom, viewportWidth)
                                centerWorldX = wrapWorldX(centerWorldX + (hit.x - midX) / worldPx)
                                centerWorldY = (centerWorldY + (hit.y - midY) / worldPx).coerceIn(0.0, 1.0)
                                zoom = NativeMapSurfaceMath.clampZoom(zoom + 1.6)
                                selectedPinId = null
                                scheduleGoogleMapSnapshot()
                            } else {
                                selectedPinId = hit.pinId
                            }
                        } else {
                            selectedPinId = null
                        }
                    } else if (didMoveGesture) {
                        scheduleGoogleMapSnapshot()
                    }
                    dirty.set(true)
                }
                SurfaceWire.INPUT_RESIZE -> {
                    val nw = event.param1
                    val nh = event.param2
                    if (nw >= 64f && nh >= 64f) {
                        viewportWidth = nw
                        viewportHeight = nh
                        dirty.set(true)
                        scheduleGoogleMapSnapshot()
                    }
                }
            }
        }
    }

    override fun handleCommand(command: String, payload: Map<String, String>): Map<String, Any>? {
        return synchronized(stateLock) {
            when (command) {
                "setCamera" -> {
                    val curLat = NativeMapSurfaceMath.worldYToLat(centerWorldY)
                    val curLng = NativeMapSurfaceMath.worldXToLng(centerWorldX)
                    val lat = payload["lat"]?.toFiniteDoubleOrNull()?.let(NativeMapSurfaceMath::clampLat) ?: curLat
                    val lng = payload["lng"]?.toFiniteDoubleOrNull()?.let(NativeMapSurfaceMath::wrapLng) ?: curLng
                    payload["zoom"]?.toFiniteDoubleOrNull()?.let { zoom = NativeMapSurfaceMath.clampZoom(it) }
                    payload["mapType"]?.let {
                        mapType = NativeMapSurfaceMath.normalizeMapType(it)
                        snapshotLayer = null
                    }
                    centerWorldX = NativeMapSurfaceMath.lngToWorldX(lng)
                    centerWorldY = NativeMapSurfaceMath.latToWorldY(lat)
                    dirty.set(true)
                    scheduleGoogleMapSnapshot()
                    mapOf("ok" to true, "lat" to lat, "lng" to lng, "zoom" to zoom)
                }
                "setMarkers" -> {
                    pins = NativeMapSurfaceMath.parseMarkers(payload["markers"])
                    selectedPinId = null
                    dirty.set(true)
                    mapOf("ok" to true, "count" to pins.size)
                }
                "setMapType" -> {
                    val raw = payload["mapType"] ?: payload["type"] ?: "normal"
                    mapType = NativeMapSurfaceMath.normalizeMapType(raw)
                    snapshotLayer = null
                    dirty.set(true)
                    scheduleGoogleMapSnapshot()
                    mapOf("ok" to true, "mapType" to mapType)
                }
                "generateNearbyPins" -> {
                    val count = payload["count"]?.toIntOrNull() ?: 500
                    val radius = payload["radiusMeters"]?.toDoubleOrNull() ?: 3000.0
                    val lat = payload["lat"]?.toDoubleOrNull() ?: NativeMapSurfaceMath.worldYToLat(centerWorldY)
                    val lng = payload["lng"]?.toDoubleOrNull() ?: NativeMapSurfaceMath.worldXToLng(centerWorldX)
                    pins = NativeMapSurfaceMath.generateNearbyPins(lat, lng, count, radius)
                    selectedPinId = null
                    dirty.set(true)
                    mapOf("ok" to true, "count" to pins.size)
                }
                "getState" -> {
                    mapOf(
                        "ok" to true,
                        "lat" to NativeMapSurfaceMath.worldYToLat(centerWorldY),
                        "lng" to NativeMapSurfaceMath.worldXToLng(centerWorldX),
                        "zoom" to zoom,
                        "pinCount" to pins.size,
                        "selectedPinId" to (selectedPinId ?: "")
                    )
                }
                "redraw" -> {
                    dirty.set(true)
                    mapOf("ok" to true)
                }
                else -> mapOf("ok" to false, "error" to "Unknown command '$command'")
            }
        }
    }

    internal fun scheduleGoogleMapSnapshot() {
        mainHandler.post {
            if (!running.get()) return@post
            pending = true
            if (!loading && !queued) {
                queued = true
                mainHandler.postDelayed(requestSnapshot, 140L)
            }
        }
    }

    private fun createBackingMap() {
        val activity = host.get() ?: return
        if (backingView != null || activity.isDestroyed || activity.isFinishing) return
        val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val view = MapView(activity, GoogleMapOptions().liteMode(false).compassEnabled(false))
        backingView = view
        view.importantForAccessibility = ViewGroup.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        // Keep a laid-out map behind the app, with no visible or interactive overlay.
        view.alpha = 0f
        root.addView(view, 0, ViewGroup.LayoutParams(1, 1))
        NativeMapViewProvider.shared.addSnapshotView(view)
        view.getMapAsync { map ->
            if (backingView !== view || !running.get()) return@getMapAsync
            backingMap = map
            scheduleGoogleMapSnapshot()
        }
    }

    private fun takeSnapshot() {
        if (!running.get() || loading) return
        val gMap = findGoogleMap(surfaceId, linkedMapId) ?: backingMap
        if (gMap == null) {
            createBackingMap()
            return
        }
        val density = host.get()?.resources?.displayMetrics?.density ?: Resources.getSystem().displayMetrics.density
        if (gMap === backingMap) {
            val view = backingView ?: return
            val (w, h) = synchronized(stateLock) {
                val width = min(viewportWidth, 375f) * density
                width.toInt() to (width * viewportHeight / viewportWidth).toInt().coerceIn(1, 4096)
            }
            if (view.width != w || view.height != h) {
                view.layoutParams = view.layoutParams.apply {
                    width = w
                    height = h
                }
                view.postOnAnimation { scheduleGoogleMapSnapshot() }
                return
            }
        }
        pending = false
        loading = true
        val id = ++requestId
        // Finish one camera position before applying the latest pan or zoom.
        mainHandler.postDelayed(retrySnapshot, 5000L)
        val targetLat: Double
        val targetLng: Double
        val targetZoom: Double
        val targetMapType: String
        synchronized(stateLock) {
            targetLat = NativeMapSurfaceMath.worldYToLat(centerWorldY)
            targetLng = NativeMapSurfaceMath.worldXToLng(centerWorldX)
            targetZoom = zoom
            targetMapType = mapType
        }
        try {
            gMap.mapType = when (targetMapType) {
                "satellite" -> GoogleMap.MAP_TYPE_SATELLITE
                "hybrid" -> GoogleMap.MAP_TYPE_HYBRID
                "terrain" -> GoogleMap.MAP_TYPE_TERRAIN
                "none" -> GoogleMap.MAP_TYPE_NONE
                else -> GoogleMap.MAP_TYPE_NORMAL
            }
            val snapshotCamera = CameraPosition.Builder()
                .target(LatLng(targetLat, targetLng))
                .zoom(targetZoom.toFloat())
                .bearing(0f)
                .tilt(0f)
                .build()
            gMap.moveCamera(CameraUpdateFactory.newCameraPosition(snapshotCamera))
            gMap.setOnMapLoadedCallback {
                if (!running.get() || id != requestId) return@setOnMapLoadedCallback
                val camera = gMap.cameraPosition
                val projection = gMap.projection
                gMap.snapshot { bitmap ->
                    if (!running.get() || id != requestId) return@snapshot
                    mainHandler.removeCallbacks(retrySnapshot)
                    loading = false
                    if (bitmap != null) {
                        // Padding moves the camera target away from the full bitmap's center.
                        val center = if (bitmap.width > 0 && bitmap.height > 0) {
                            projection.fromScreenLocation(Point(bitmap.width / 2, bitmap.height / 2))
                                ?: camera.target
                        } else {
                            camera.target
                        }
                        synchronized(stateLock) {
                            snapshotLayer = SnapshotLayer(
                                bitmap,
                                NativeMapSurfaceMath.lngToWorldX(center.longitude),
                                NativeMapSurfaceMath.latToWorldY(center.latitude),
                                256.0 * 2.0.pow(camera.zoom.toDouble()) * density
                            )
                        }
                        dirty.set(true)
                    }
                    if (pending || bitmap == null) scheduleGoogleMapSnapshot()
                }
            }
        } catch (_: IllegalStateException) {
            // The timeout retries if a linked map was detached during setup.
        }
    }

    private fun drawToSurface(surface: Surface): Boolean {
        val canvas = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                surface.lockHardwareCanvas()
            } else {
                surface.lockCanvas(null)
            }
        } catch (_: Throwable) {
            try {
                surface.lockCanvas(null)
            } catch (_: Throwable) {
                null
            }
        } ?: return false

        val width: Float
        val height: Float
        val curWorldX: Double
        val curWorldY: Double
        val curZoom: Double
        val curMapType: String
        val curPins: List<NativeMapSurfacePin>
        val curSelectedId: String?
        val curSnapshot: SnapshotLayer?

        synchronized(stateLock) {
            width = viewportWidth
            height = viewportHeight
            curWorldX = centerWorldX
            curWorldY = centerWorldY
            curZoom = zoom
            curMapType = mapType
            curPins = pins
            curSelectedId = selectedPinId
            curSnapshot = snapshotLayer
        }

        val newTargets = ArrayList<HitTarget>()
        try {
            canvas.scale(canvas.width / width, canvas.height / height)
            drawMapBackground(canvas, width, height, curWorldX, curWorldY, curZoom, curMapType, curSnapshot)
            drawClusteredPins(canvas, width, height, curWorldX, curWorldY, curZoom, curPins, curSelectedId, newTargets)
            drawOverlayHud(canvas, width, height, curWorldX, curWorldY, curZoom, curPins, curSelectedId, curSnapshot != null)
        } finally {
            try {
                surface.unlockCanvasAndPost(canvas)
            } catch (_: Throwable) {
                return false
            }
        }

        synchronized(stateLock) {
            hitTargets = newTargets
        }
        return true
    }

    private fun drawMapBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        curWorldX: Double,
        curWorldY: Double,
        curZoom: Double,
        curMapType: String,
        snapshot: SnapshotLayer?
    ) {
        val (bgColor, gridColor, majorGridColor, blockColor) = when (curMapType) {
            "satellite", "hybrid" -> intArrayOf(
                Color.rgb(16, 30, 42),
                Color.argb(46, 120, 190, 210),
                Color.argb(90, 150, 220, 235),
                Color.argb(38, 42, 82, 68)
            )
            "terrain" -> intArrayOf(
                Color.rgb(228, 235, 220),
                Color.argb(55, 110, 130, 95),
                Color.argb(95, 95, 115, 80),
                Color.argb(42, 165, 195, 150)
            )
            "dark" -> intArrayOf(
                Color.rgb(22, 27, 38),
                Color.argb(48, 90, 115, 150),
                Color.argb(88, 120, 150, 190),
                Color.argb(40, 38, 49, 70)
            )
            else -> intArrayOf(
                Color.rgb(233, 238, 244),
                Color.argb(55, 148, 163, 184),
                Color.argb(95, 100, 116, 139),
                Color.argb(50, 203, 213, 225)
            )
        }

        canvas.drawColor(bgColor)

        if (snapshot != null && !snapshot.bitmap.isRecycled) {
            val worldPx = NativeMapSurfaceMath.worldPixels(curZoom, width)
            val scale = (worldPx / snapshot.worldWidthPx).toFloat()
            val drawW = snapshot.bitmap.width * scale
            val drawH = snapshot.bitmap.height * scale
            val cx = (width * 0.5 + deltaWorldX(snapshot.centerWorldX, curWorldX) * worldPx).toFloat()
            val cy = (height * 0.5 + (snapshot.centerWorldY - curWorldY) * worldPx).toFloat()
            val dst = RectF(cx - drawW * 0.5f, cy - drawH * 0.5f, cx + drawW * 0.5f, cy + drawH * 0.5f)
            canvas.drawBitmap(snapshot.bitmap, null, dst, null)
            return
        }

        // Procedural tile grid & city-block geometry for instant 60 FPS pan/zoom
        val worldPx = NativeMapSurfaceMath.worldPixels(curZoom, width)
        val tilePower = 2.0.pow(floor(curZoom))
        val tileSpanPx = (worldPx / tilePower).toFloat().coerceIn(48f, 320f)
        val offsetX = ((-(curWorldX * worldPx) % tileSpanPx) + tileSpanPx) % tileSpanPx
        val offsetY = ((-(curWorldY * worldPx) % tileSpanPx) + tileSpanPx) % tileSpanPx

        val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = blockColor }
        val minorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridColor
            strokeWidth = 2f
        }
        val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = majorGridColor
            strokeWidth = 3.5f
        }

        var gx = offsetX.toFloat() - tileSpanPx
        var col = 0
        while (gx < width + tileSpanPx) {
            var gy = offsetY.toFloat() - tileSpanPx
            var row = 0
            while (gy < height + tileSpanPx) {
                if ((col + row) % 2 == 0) {
                    canvas.drawRoundRect(
                        gx + 10f,
                        gy + 10f,
                        gx + tileSpanPx - 10f,
                        gy + tileSpanPx - 10f,
                        12f,
                        12f,
                        blockPaint
                    )
                }
                gy += tileSpanPx
                row++
            }
            canvas.drawLine(gx, 0f, gx, height, if (col % 2 == 0) majorPaint else minorPaint)
            gx += tileSpanPx
            col++
        }

        var gyLine = offsetY.toFloat() - tileSpanPx
        var rowLine = 0
        while (gyLine < height + tileSpanPx) {
            canvas.drawLine(0f, gyLine, width, gyLine, if (rowLine % 2 == 0) majorPaint else minorPaint)
            gyLine += tileSpanPx
            rowLine++
        }
    }

    private fun drawClusteredPins(
        canvas: Canvas,
        width: Float,
        height: Float,
        curWorldX: Double,
        curWorldY: Double,
        curZoom: Double,
        curPins: List<NativeMapSurfacePin>,
        curSelectedId: String?,
        outTargets: MutableList<HitTarget>
    ) {
        if (curPins.isEmpty()) return
        val worldPx = NativeMapSurfaceMath.worldPixels(curZoom, width)

        class CellGroup(
            var sumX: Float,
            var sumY: Float,
            var count: Int,
            val sample: NativeMapSurfacePin
        )

        val groups = HashMap<Int, CellGroup>()
        for (pin in curPins) {
            val px = (width * 0.5 + deltaWorldX(NativeMapSurfaceMath.lngToWorldX(pin.lng), curWorldX) * worldPx).toFloat()
            val py = (height * 0.5 + (NativeMapSurfaceMath.latToWorldY(pin.lat) - curWorldY) * worldPx).toFloat()
            if (px < -24f || px > width + 24f || py < -24f || py > height + 24f) continue
            val cellKey = (py / 74f).toInt() * 10_000 + (px / 74f).toInt()
            val existing = groups[cellKey]
            if (existing != null) {
                existing.sumX += px
                existing.sumY += py
                existing.count += 1
            } else {
                groups[cellKey] = CellGroup(px, py, 1, pin)
            }
        }

        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val selectedColor = Color.rgb(236, 72, 153)
        val clusterColor = Color.rgb(37, 99, 235)

        for (group in groups.values) {
            val cx = group.sumX / group.count
            val cy = group.sumY / group.count
            outTargets.add(HitTarget(cx, cy, group.count, group.sample.id, group.sample.title))

            if (group.count == 1) {
                val isSelected = curSelectedId == group.sample.id
                val outerR = if (isSelected) 18f else 14f
                val innerR = if (isSelected) 13f else 10f
                canvas.drawCircle(cx, cy, outerR, whitePaint)
                pinPaint.color = if (isSelected) selectedColor else group.sample.color
                canvas.drawCircle(cx, cy, innerR, pinPaint)
            } else {
                drawPill(canvas, group.count.toString(), cx, cy, clusterColor, 24f)
            }
        }
    }

    private fun drawOverlayHud(
        canvas: Canvas,
        width: Float,
        height: Float,
        curWorldX: Double,
        curWorldY: Double,
        curZoom: Double,
        curPins: List<NativeMapSurfacePin>,
        curSelectedId: String?,
        hasGoogleSnapshot: Boolean
    ) {
        val selectedPin = curSelectedId?.let { id -> curPins.firstOrNull { it.id == id } }
        val statusText = when {
            selectedPin != null -> selectedPin.title ?: "Pin ${selectedPin.id}"
            curPins.isNotEmpty() -> "${curPins.size} pins · z${String.format(Locale.US, "%.1f", curZoom)}"
            else -> {
                val lat = NativeMapSurfaceMath.worldYToLat(curWorldY)
                val lng = NativeMapSurfaceMath.worldXToLng(curWorldX)
                String.format(Locale.US, "%.4f, %.4f · z%.1f", lat, lng, curZoom)
            }
        }

        drawPill(canvas, statusText, width * 0.5f, 38f, Color.argb(195, 15, 23, 42), 21f)
        val badge = if (hasGoogleSnapshot) "Google Maps" else "Native Map Canvas"
        drawPill(canvas, badge, 118f, height - 32f, Color.argb(180, 15, 23, 42), 18f)
    }

    private fun drawPill(canvas: Canvas, text: String, cx: Float, cy: Float, bgColor: Int, textSizePx: Float) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = textSizePx
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bounds = Rect()
        textPaint.getTextBounds(text, 0, text.length, bounds)
        val padX = 18f
        val padY = 10f
        val pillW = max(bounds.width().toFloat(), textPaint.measureText(text)) + padX * 2f
        val pillH = bounds.height().toFloat() + padY * 2f
        val rect = RectF(cx - pillW * 0.5f, cy - pillH * 0.5f, cx + pillW * 0.5f, cy + pillH * 0.5f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, bgPaint)
        val fm = textPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(text, cx, baseline, textPaint)
    }

    private fun wrapWorldX(value: Double): Double {
        var wrapped = value % 1.0
        if (wrapped < 0.0) wrapped += 1.0
        return wrapped
    }

    private fun deltaWorldX(targetX: Double, centerX: Double): Double {
        var delta = targetX - centerX
        delta -= round(delta)
        return delta
    }
}

internal fun String.toFiniteDoubleOrNull(): Double? = toDoubleOrNull()?.takeIf { it.isFinite() }
