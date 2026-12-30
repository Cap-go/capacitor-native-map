import CoreVideo
import Foundation
import MapKit
import QuartzCore
import UIKit

#if canImport(CapgoNativeSurfaceCore)
import CapgoNativeSurfaceCore
#elseif canImport(CapgoCapacitorNativeSurface)
import CapgoCapacitorNativeSurface
#endif

#if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)

/// Mode A NativeSurface producer (`native-map`) that renders Apple MapKit snapshots
/// plus interactive clustered markers directly into a DOM `<canvas>` at 60 FPS.
public final class NativeMapSurfaceProducer: NSObject, NativeSurfaceProducer {
    public let producerType = "native-map"

    private weak var sink: NativeSurfaceSink?
    private let renderQueue = DispatchQueue(label: "capgo.nativemap.surface.render", qos: .userInteractive)
    private var snapshotter: MKMapSnapshotter?
    private var refreshWorkItem: DispatchWorkItem?
    private var heartbeatTimer: Timer?

    private var viewportSize = CGSize(width: 640, height: 480)
    private var centerPoint = MKMapPoint(NativeMapSurfaceParser.defaultCoordinate)
    private var unitsPerPixel: Double = 1.0
    private var mapType: MKMapType = .standard
    private var pins: [NativeMapSurfacePin] = []
    private var selectedPinId: String?

    private var cachedImage: UIImage?
    private var cachedImageRect = MKMapRect.null
    private var snapshotGeneration = 0
    private var hitTargets: [NativeMapHitTarget] = []
    private var latestFrame: CVPixelBuffer?

    private var activeFingers = Set<UInt8>()
    private var lastTouchPoint = CGPoint.zero
    private var downTouchPoint = CGPoint.zero
    private var didMoveGesture = false
    private var lastPinchScale = 1.0
    private var isDrawing = false
    private var needsRedraw = false

    public func start(config: NativeSurfaceConfig, sink: NativeSurfaceSink) throws {
        self.sink = sink
        DispatchQueue.main.async { [weak self] in
            guard let self, self.sink != nil else { return }
            self.configureInitialState(config: config)
            self.heartbeatTimer = Timer.scheduledTimer(withTimeInterval: 0.8, repeats: true) { [weak self] _ in
                guard let self, self.activeFingers.isEmpty, !self.isDrawing, let frame = self.latestFrame else {
                    return
                }
                self.sink?.requestKeyFrame()
                self.sink?.pushPixelBuffer(frame, presentationTimeMs: CACurrentMediaTime() * 1000.0)
            }
            self.draw()
            self.scheduleSnapshot()
        }
    }

    public func stop() {
        DispatchQueue.main.async { [weak self] in
            guard let self else { return }
            self.sink = nil
            self.heartbeatTimer?.invalidate()
            self.heartbeatTimer = nil
            self.refreshWorkItem?.cancel()
            self.refreshWorkItem = nil
            self.snapshotter?.cancel()
            self.snapshotter = nil
            self.latestFrame = nil
        }
    }

    public func resize(width: Int, height: Int) {
        DispatchQueue.main.async { [weak self] in
            guard let self, width > 0, height > 0 else { return }
            let previousMin = max(1.0, min(self.viewportSize.width, self.viewportSize.height))
            self.latestFrame = nil
            self.viewportSize = CGSize(width: width, height: height)
            let nextMin = max(1.0, min(self.viewportSize.width, self.viewportSize.height))
            self.unitsPerPixel *= previousMin / nextMin
            self.draw()
            self.scheduleSnapshot()
        }
    }

    public func handleInput(_ event: SurfaceInputEvent) {
        DispatchQueue.main.async { [weak self] in
            self?.processInput(event)
        }
    }

    public func handleCommand(_ command: String, payload: [String: String]) -> [String: Any]? {
        var response: [String: Any] = ["ok": true]
        let execute = {
            response = self.applyCommand(command, payload: payload)
        }
        if Thread.isMainThread {
            execute()
        } else {
            DispatchQueue.main.sync(execute: execute)
        }
        return response
    }

    private func configureInitialState(config: NativeSurfaceConfig) {
        viewportSize = CGSize(width: config.width, height: config.height)
        let coord = NativeMapSurfaceParser.parseCoordinate(
            options: config.options,
            fallback: NativeMapSurfaceParser.defaultCoordinate
        )
        let zoom = NativeMapSurfaceParser.parseZoom(
            options: config.options,
            fallback: NativeMapSurfaceParser.defaultZoom
        )
        centerPoint = MKMapPoint(coord)
        unitsPerPixel = NativeMapSurfaceParser.unitsForZoom(zoom, viewportSize: viewportSize)
        mapType = NativeMapSurfaceParser.parseMapType(config.options["mapType"])

        if let markersJson = config.options["markers"], !markersJson.isEmpty {
            pins = NativeMapSurfaceParser.parseMarkers(from: markersJson)
        } else if let nearbyRaw = config.options["nearbyPins"] ?? config.options["generateNearbyPins"],
                  let count = Int(nearbyRaw), count > 0 {
            let radius = config.options["radiusMeters"].flatMap(Double.init) ?? 3000.0
            pins = NativeMapSurfaceParser.generateNearbyPins(around: coord, count: count, radiusMeters: radius)
        }
    }

    private func currentZoom() -> Double {
        NativeMapSurfaceParser.zoomForUnits(unitsPerPixel, viewportSize: viewportSize)
    }

    private func processInput(_ event: SurfaceInputEvent) {
        guard sink != nil else { return }
        let point = CGPoint(x: CGFloat(event.x) * viewportSize.width, y: CGFloat(event.y) * viewportSize.height)
        let midpoint = CGPoint(x: viewportSize.width / 2.0, y: viewportSize.height / 2.0)

        switch event.type {
        case .pointerDown:
            activeFingers.insert(event.pointerId)
            downTouchPoint = point
            lastTouchPoint = point
            didMoveGesture = activeFingers.count > 1
            lastPinchScale = 1.0
            return
        case .pointerMove:
            guard activeFingers.count == 1, lastPinchScale == 1.0 else { return }
            if !didMoveGesture && hypot(point.x - downTouchPoint.x, point.y - downTouchPoint.y) < 10.0 {
                return
            }
            didMoveGesture = true
            centerPoint.x -= Double(point.x - lastTouchPoint.x) * unitsPerPixel
            centerPoint.y -= Double(point.y - lastTouchPoint.y) * unitsPerPixel
            lastTouchPoint = point
        case .pinch:
            let factor = max(0.01, Double(event.param1))
            let minUnits = NativeMapSurfaceParser.unitsForZoom(20.0, viewportSize: viewportSize)
            let maxUnits = NativeMapSurfaceParser.unitsForZoom(1.0, viewportSize: viewportSize)
            let nextUnits = min(maxUnits, max(minUnits, unitsPerPixel * lastPinchScale / factor))
            centerPoint.x += Double(point.x - midpoint.x) * (unitsPerPixel - nextUnits)
            centerPoint.y += Double(point.y - midpoint.y) * (unitsPerPixel - nextUnits)
            unitsPerPixel = nextUnits
            lastPinchScale = factor
            didMoveGesture = true
        case .pointerUp, .pointerCancel:
            activeFingers.remove(event.pointerId)
            guard activeFingers.isEmpty else { return }
            handlePointerRelease(event: event, point: point, midpoint: midpoint)
        default:
            return
        }
        draw()
    }

    private func handlePointerRelease(event: SurfaceInputEvent, point: CGPoint, midpoint: CGPoint) {
        if !didMoveGesture && event.type == .pointerUp,
           let hit = hitTargets.first(where: { hypot($0.point.x - point.x, $0.point.y - point.y) < 42.0 }) {
            if hit.count > 1 {
                let minUnits = NativeMapSurfaceParser.unitsForZoom(20.0, viewportSize: viewportSize)
                centerPoint.x += Double(hit.point.x - midpoint.x) * unitsPerPixel
                centerPoint.y += Double(hit.point.y - midpoint.y) * unitsPerPixel
                unitsPerPixel = max(minUnits, unitsPerPixel / 3.0)
                selectedPinId = nil
                scheduleSnapshot()
            } else {
                selectedPinId = hit.pinId
            }
        } else {
            selectedPinId = nil
            if didMoveGesture || cachedImage == nil {
                scheduleSnapshot()
            }
        }
    }

    private func scheduleSnapshot() {
        guard sink != nil else { return }
        snapshotGeneration += 1
        let version = snapshotGeneration
        refreshWorkItem?.cancel()
        snapshotter?.cancel()

        let work = DispatchWorkItem { [weak self] in
            guard let self, self.snapshotGeneration == version, self.sink != nil else { return }
            let options = MKMapSnapshotter.Options()
            let rectWidth = Double(self.viewportSize.width) * self.unitsPerPixel * 1.5
            let rectHeight = Double(self.viewportSize.height) * self.unitsPerPixel * 1.5
            let bounds = MKMapRect(
                x: self.centerPoint.x - rectWidth / 2.0,
                y: self.centerPoint.y - rectHeight / 2.0,
                width: rectWidth,
                height: rectHeight
            )
            options.mapRect = bounds
            options.mapType = self.mapType
            options.size = CGSize(
                width: max(32.0, self.viewportSize.width * 0.75),
                height: max(32.0, self.viewportSize.height * 0.75)
            )
            options.scale = 2.0
            options.pointOfInterestFilter = .excludingAll

            let job = MKMapSnapshotter(options: options)
            self.snapshotter = job
            job.start { [weak self] snapshot, _ in
                guard let self, self.snapshotGeneration == version, self.sink != nil else { return }
                self.snapshotter = nil
                guard let snapshot else {
                    self.refreshWorkItem = nil
                    self.draw()
                    return
                }
                self.cachedImage = snapshot.image
                self.cachedImageRect = bounds
                self.sink?.requestKeyFrame()
                self.draw()
            }
        }
        refreshWorkItem = work
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.12, execute: work)
    }

    private func draw() {
        guard sink != nil else { return }
        if isDrawing {
            needsRedraw = true
            return
        }
        isDrawing = true
        needsRedraw = false

        let snapshot = NativeMapRenderSnapshot(
            size: viewportSize,
            units: unitsPerPixel,
            center: centerPoint,
            image: cachedImage,
            imageRect: cachedImageRect,
            pins: pins,
            selectedPinId: selectedPinId,
            statusText: buildStatusText()
        )

        renderQueue.async { [weak self] in
            let (frame, renderedHits) = NativeMapSurfaceRenderer.renderFrame(snapshot)
            DispatchQueue.main.async { [weak self] in
                guard let self else { return }
                self.isDrawing = false
                if let frame, self.viewportSize == snapshot.size {
                    self.latestFrame = frame
                    self.hitTargets = renderedHits
                    self.sink?.pushPixelBuffer(frame, presentationTimeMs: CACurrentMediaTime() * 1000.0)
                }
                if self.needsRedraw {
                    self.draw()
                }
            }
        }
    }
}

private extension NativeMapSurfaceProducer {
    func applyCommand(_ command: String, payload: [String: String]) -> [String: Any] {
        switch command {
        case "setCamera":
            return handleSetCamera(payload)
        case "setMarkers":
            pins = NativeMapSurfaceParser.parseMarkers(from: payload["markers"] ?? "[]")
            selectedPinId = nil
            draw()
            return ["ok": true, "count": pins.count]
        case "setMapType":
            mapType = NativeMapSurfaceParser.parseMapType(payload["mapType"] ?? payload["type"] ?? "standard")
            cachedImage = nil
            draw()
            scheduleSnapshot()
            return ["ok": true, "mapType": Map.mapTypeString(from: mapType)]
        case "generateNearbyPins":
            return handleGenerateNearbyPins(payload)
        case "getState":
            let coord = centerPoint.coordinate
            return [
                "ok": true,
                "lat": coord.latitude,
                "lng": coord.longitude,
                "zoom": currentZoom(),
                "pinCount": pins.count,
                "selectedPinId": selectedPinId ?? ""
            ]
        case "redraw":
            draw()
            return ["ok": true]
        default:
            return ["ok": false, "error": "Unknown command '\(command)'"]
        }
    }

    func handleSetCamera(_ payload: [String: String]) -> [String: Any] {
        let coord = NativeMapSurfaceParser.parseCoordinate(options: payload, fallback: centerPoint.coordinate)
        centerPoint = MKMapPoint(coord)
        if payload["zoom"] != nil {
            let zoom = NativeMapSurfaceParser.parseZoom(options: payload, fallback: currentZoom())
            unitsPerPixel = NativeMapSurfaceParser.unitsForZoom(zoom, viewportSize: viewportSize)
        }
        if let typeRaw = payload["mapType"] {
            mapType = NativeMapSurfaceParser.parseMapType(typeRaw)
            cachedImage = nil
        }
        draw()
        scheduleSnapshot()
        return ["ok": true, "lat": coord.latitude, "lng": coord.longitude, "zoom": currentZoom()]
    }

    func handleGenerateNearbyPins(_ payload: [String: String]) -> [String: Any] {
        let count = payload["count"].flatMap(Int.init) ?? 500
        let radius = payload["radiusMeters"].flatMap(Double.init) ?? 3000.0
        let coord = NativeMapSurfaceParser.parseCoordinate(options: payload, fallback: centerPoint.coordinate)
        pins = NativeMapSurfaceParser.generateNearbyPins(around: coord, count: count, radiusMeters: radius)
        selectedPinId = nil
        draw()
        return ["ok": true, "count": pins.count]
    }

    func buildStatusText() -> String {
        if cachedImage == nil {
            return refreshWorkItem == nil ? "Map unavailable · tap to retry" : "Loading Apple Maps…"
        }
        if let selectedId = selectedPinId, let pin = pins.first(where: { $0.id == selectedId }) {
            return pin.title ?? "Pin \(pin.id)"
        }
        return pins.isEmpty ? "" : "\(pins.count) pins"
    }
}

#endif
