import Foundation
import MapKit
import UIKit

#if canImport(CapgoNativeSurfaceCore)
import CapgoNativeSurfaceCore
#elseif canImport(CapgoCapacitorNativeSurface)
import CapgoCapacitorNativeSurface
#endif

#if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)

private final class SurfaceAnnotation: MKPointAnnotation {
    var tint: UIColor?
}

private final class SurfaceMarkerView: MKMarkerAnnotationView {
    override func prepareForDisplay() {
        super.prepareForDisplay()
        markerTintColor = (annotation as? SurfaceAnnotation)?.tint
    }
}

/// Mode B NativeViewProvider (`native-map-view`) for same-layer / overlay / underlay
/// hosting of a genuine 3D vector `MKMapView` via `@capgo/capacitor-native-surface`.
public final class NativeMapViewProvider: NativeViewProvider {
    public static let shared = NativeMapViewProvider()

    public let viewType = "native-map-view"
    @MainActor private var activeViews: [String: MKMapView] = [:]

    private init() {}

    @MainActor
    public func createView(surfaceId: String, options: [String: String]) -> UIView {
        let mapView = MKMapView(frame: .zero)
        mapView.register(
            SurfaceMarkerView.self,
            forAnnotationViewWithReuseIdentifier: MKMapViewDefaultAnnotationViewReuseIdentifier
        )
        mapView.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        mapView.mapType = NativeMapSurfaceParser.parseMapType(options["mapType"])
        mapView.showsCompass = options["showsCompass"] != "false"
        mapView.showsScale = options["showsScale"] == "true"
        mapView.showsTraffic = options["showsTraffic"] == "true"
        mapView.showsBuildings = options["showsBuildings"] != "false"
        mapView.showsUserLocation = options["showsUserLocation"] == "true"
        if let scheme = options["colorScheme"] {
            mapView.overrideUserInterfaceStyle = Map.userInterfaceStyle(from: scheme)
        }

        let center = NativeMapSurfaceParser.parseCoordinate(
            options: options,
            fallback: NativeMapSurfaceParser.defaultCoordinate
        )
        let zoom = NativeMapSurfaceParser.parseZoom(
            options: options,
            fallback: NativeMapSurfaceParser.defaultZoom
        )
        let lngDelta = zoomToLongitudeDelta(zoom, widthPoints: 375.0)
        let region = MKCoordinateRegion(
            center: center,
            span: MKCoordinateSpan(latitudeDelta: min(180, lngDelta), longitudeDelta: lngDelta)
        )
        mapView.setRegion(region, animated: false)

        applyInitialPins(to: mapView, center: center, options: options)
        activeViews[surfaceId] = mapView
        return mapView
    }

    @MainActor
    public func destroyView(surfaceId: String, view: UIView) {
        activeViews.removeValue(forKey: surfaceId)
        if let mapView = view as? MKMapView {
            mapView.removeAnnotations(mapView.annotations)
            mapView.removeOverlays(mapView.overlays)
        }
    }

    @MainActor
    public func mapView(for surfaceId: String) -> MKMapView? {
        activeViews[surfaceId]
    }

    @MainActor
    private func applyInitialPins(to mapView: MKMapView, center: CLLocationCoordinate2D, options: [String: String]) {
        var pins: [NativeMapSurfacePin] = []
        if let markersJson = options["markers"], !markersJson.isEmpty {
            pins = NativeMapSurfaceParser.parseMarkers(from: markersJson)
        } else if let nearbyRaw = options["nearbyPins"] ?? options["generateNearbyPins"],
                  let count = Int(nearbyRaw), count > 0 {
            let radius = options["radiusMeters"].flatMap(Double.init) ?? 3000.0
            pins = NativeMapSurfaceParser.generateNearbyPins(around: center, count: count, radiusMeters: radius)
        }

        guard !pins.isEmpty else { return }
        let annotations: [MKPointAnnotation] = pins.map { pin in
            let annotation = SurfaceAnnotation()
            annotation.tint = pin.color
            annotation.coordinate = pin.coordinate
            annotation.title = pin.title ?? pin.id
            return annotation
        }
        mapView.addAnnotations(annotations)
    }
}

#endif
