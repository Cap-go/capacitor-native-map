import XCTest
import MapKit
import Capacitor
@testable import NativeMapPlugin

/// Headless `Map` bookkeeping: the marker/overlay/clustering state a live map
/// tracks, verified without rendering. `MKMapView` works fine off-screen in a unit
/// test, so these assert the data structures and flags Map maintains (not pixels).
/// Tests run on the main thread (XCTest's default), where `runOnMainSync` executes
/// inline; the few `DispatchQueue.main.async` setters are flushed explicitly.
final class MapStateTests: XCTestCase {

    /// The Map holds its delegate weakly, so the plugin must outlive it. A `lazy`
    /// stored property does that and is created fresh for each test instance.
    private lazy var plugin = NativeMapPlugin()

    private func makeMap(clustering: Bool = false) throws -> Map {
        let config = try NativeMapConfig(fromJSObject: [
            "center": ["lat": 42.0, "lng": -71.0] as JSObject,
            "zoom": 10.0,
            "clustering": clustering
        ])
        return Map(id: "test", config: config, delegate: plugin)
    }

    /// Let queued `DispatchQueue.main.async` work (e.g. render(), setMapType) run.
    /// Enqueued after those blocks on the serial main queue, so it drains them.
    private func flushMainQueue() {
        let drained = expectation(description: "main queue drained")
        DispatchQueue.main.async { drained.fulfill() }
        wait(for: [drained], timeout: 1)
    }

    /// Regression for #17. Check ground scale independently of the zoom inverse.
    func testZoomGroundScaleAtLatitudes() {
        for latitude in [0.0, 40.0, 45.0, 60.0, -60.0] {
            let center = CLLocationCoordinate2D(latitude: latitude, longitude: -75)
            for (width, height) in [(390.0, 844.0), (844.0, 390.0)] {
                let rect = zoomMapRect(center: center, zoom: 17, width: width, height: height)
                // Measure one screen point on each axis using the Web Mercator
                // sphere. MapKit's native metres-per-map-point uses a different scale.
                let origin = MKMapPoint(center)
                let east = MKMapPoint(x: origin.x + rect.size.width / width, y: origin.y).coordinate
                let north = MKMapPoint(x: origin.x, y: origin.y - rect.size.height / height).coordinate
                let metresPerDegree = 6_378_137.0 * Double.pi / 180
                let factor = cos(latitude * .pi / 180)
                let expected = 156543.03392 * factor / pow(2.0, 17.0)
                XCTAssertEqual((east.longitude - center.longitude) * metresPerDegree * factor, expected, accuracy: 0.0001)
                XCTAssertEqual((north.latitude - latitude) * metresPerDegree, expected, accuracy: 0.0001)
                let delta = MKCoordinateRegion(rect).span.longitudeDelta
                XCTAssertEqual(longitudeDeltaToZoom(delta, widthPoints: width), 17, accuracy: 0.0001)
            }
        }
    }

    func testMapKitZoomAfterFittingViewport() throws {
        let map = try makeMap()
        flushMainQueue()
        map.mapView.frame = CGRect(x: 0, y: 0, width: 390, height: 844)
        for latitude in [0.0, 40.0, 60.0] {
            let center = CLLocationCoordinate2D(latitude: latitude, longitude: -75)
            map.setCameraInternal(coordinate: center, zoom: 17, animate: false)
            XCTAssertEqual(map.currentZoom(), 17, accuracy: 0.05, "latitude \(latitude)")
            let span = map.mapView.region.span.longitudeDelta
            XCTAssertEqual(span, 360 * 390 / (256 * 131072.0), accuracy: 0.0001)
        }
    }

    // MARK: - Markers

    func testAddAndRemoveMarkersTrackIds() throws {
        let map = try makeMap()
        let ids = map.addMarkers([
            ["coordinate": ["lat": 1.0, "lng": 2.0] as JSObject],
            ["coordinate": ["lat": 3.0, "lng": 4.0] as JSObject, "markerId": "custom"]
        ])
        XCTAssertEqual(ids.count, 2)
        XCTAssertEqual(map.markers.count, 2)
        XCTAssertTrue(ids.contains("custom"))
        XCTAssertNotNil(map.markers["custom"])

        map.removeMarkers(["custom"])
        XCTAssertNil(map.markers["custom"])
        XCTAssertEqual(map.markers.count, 1)
    }

    func testMalformedMarkerIsSkipped() throws {
        let map = try makeMap()
        let ids = map.addMarkers([
            ["coordinate": ["lat": 1.0, "lng": 2.0] as JSObject],
            ["title": "no coordinate"]   // dropped: no coordinate
        ])
        XCTAssertEqual(ids.count, 1)
        XCTAssertEqual(map.markers.count, 1)
    }

    func testUpdateMarkersAppliesFields() throws {
        let map = try makeMap()
        let id = try XCTUnwrap(map.addMarkers([["coordinate": ["lat": 1.0, "lng": 2.0] as JSObject]]).first)
        map.updateMarkers([[
            "markerId": id,
            "title": "Updated",
            "opacity": 0.4,
            "zIndex": 5.0
        ]])
        let marker = map.markers[id]
        XCTAssertEqual(marker?.title, "Updated")
        XCTAssertEqual(marker?.opacity, 0.4)
        XCTAssertEqual(marker?.zIndex, 5.0)
    }

    // MARK: - Overlays

    func testOverlayRegisterAndRemove() throws {
        let map = try makeMap()
        let polylineIds = map.addPolylines([[
            "path": [["lat": 0.0, "lng": 0.0] as JSObject, ["lat": 1.0, "lng": 1.0] as JSObject]
        ]])
        let circleIds = map.addCircles([[
            "center": ["lat": 0.0, "lng": 0.0] as JSObject, "radius": 100.0
        ]])
        XCTAssertEqual(polylineIds.count, 1)
        XCTAssertEqual(circleIds.count, 1)
        XCTAssertEqual(map.overlays.count, 2)
        XCTAssertEqual(map.overlayStyles.count, 2)

        map.removeOverlays(polylineIds + circleIds)
        XCTAssertTrue(map.overlays.isEmpty)
        XCTAssertTrue(map.overlayStyles.isEmpty)
    }

    func testMalformedOverlayIsSkipped() throws {
        let map = try makeMap()
        // A polyline needs at least two points; one point is dropped.
        let ids = map.addPolylines([["path": [["lat": 0.0, "lng": 0.0] as JSObject]]])
        XCTAssertTrue(ids.isEmpty)
        XCTAssertTrue(map.overlays.isEmpty)
    }

    // MARK: - Clustering

    func testClusteringToggleAndThreshold() throws {
        let map = try makeMap()
        XCTAssertFalse(map.clusteringEnabled)
        XCTAssertFalse(map.shouldCluster)

        map.enableClustering(minClusterSize: 3)
        XCTAssertTrue(map.clusteringEnabled)
        XCTAssertEqual(map.clusterMinSize, 3)
        XCTAssertFalse(map.shouldCluster)   // no markers yet

        _ = map.addMarkers([
            ["coordinate": ["lat": 1.0, "lng": 1.0] as JSObject],
            ["coordinate": ["lat": 2.0, "lng": 2.0] as JSObject]
        ])
        XCTAssertFalse(map.shouldCluster)   // 2 < 3
        _ = map.addMarkers([["coordinate": ["lat": 3.0, "lng": 3.0] as JSObject]])
        XCTAssertTrue(map.shouldCluster)    // 3 >= 3

        map.disableClustering()
        XCTAssertFalse(map.clusteringEnabled)
        XCTAssertFalse(map.shouldCluster)
    }

    func testConfigClusteringStartsEnabledWithDefaultMinSize() throws {
        let map = try makeMap(clustering: true)
        XCTAssertTrue(map.clusteringEnabled)
        XCTAssertEqual(map.clusterMinSize, 2)
    }

    func testClusteringDrivesAnnotationViewPriority() throws {
        let map = try makeMap()
        _ = map.addMarkers([
            ["coordinate": ["lat": 1.0, "lng": 1.0] as JSObject],
            ["coordinate": ["lat": 1.0, "lng": 1.0] as JSObject]
        ])
        let marker = try XCTUnwrap(map.markers.values.first)

        // Clustering off: no clustering id, and `.required` so the pin is never
        // hidden by decluttering.
        let unclustered = try XCTUnwrap(map.annotationView(for: marker, in: map.mapView))
        XCTAssertNil(unclustered.clusteringIdentifier)
        XCTAssertEqual(unclustered.displayPriority, .required)

        // Clustering on: a clustering id, and a below-required priority so MapKit is
        // actually allowed to collapse overlapping markers into a bubble.
        map.enableClustering()
        let clustered = try XCTUnwrap(map.annotationView(for: marker, in: map.mapView))
        XCTAssertEqual(clustered.clusteringIdentifier, Map.clusterReuseId)
        XCTAssertEqual(clustered.displayPriority, .defaultHigh)
    }

    func testGeodesicPolylineUsesGeodesicClass() throws {
        let map = try makeMap()
        let ids = map.addPolylines([[
            "path": [["lat": 0.0, "lng": 0.0] as JSObject, ["lat": 10.0, "lng": 80.0] as JSObject],
            "geodesic": true
        ]])
        let overlay = try XCTUnwrap(map.overlays[try XCTUnwrap(ids.first)])
        XCTAssertTrue(overlay is MKGeodesicPolyline)

        // A plain polyline is not geodesic.
        let plainId = try XCTUnwrap(map.addPolylines([[
            "path": [["lat": 0.0, "lng": 0.0] as JSObject, ["lat": 1.0, "lng": 1.0] as JSObject]
        ]]).first)
        XCTAssertFalse(try XCTUnwrap(map.overlays[plainId]) is MKGeodesicPolyline)
    }

    // MARK: - Selection

    func testSelectMarkerReportsFoundState() throws {
        let map = try makeMap()
        let id = try XCTUnwrap(map.addMarkers([["coordinate": ["lat": 1.0, "lng": 2.0] as JSObject]]).first)
        XCTAssertTrue(map.selectMarker(id))
        XCTAssertFalse(map.selectMarker("does-not-exist"))
        map.deselectMarker()   // no-op with nothing open; must not crash
    }

    // MARK: - Camera boundary

    func testCameraBoundarySetAndClear() throws {
        let map = try makeMap()
        map.setCameraBoundary(
            southwest: CLLocationCoordinate2D(latitude: 40, longitude: -75),
            northeast: CLLocationCoordinate2D(latitude: 43, longitude: -70)
        )
        XCTAssertNotNil(map.mapView.cameraBoundary)

        map.setCameraBoundary(southwest: nil, northeast: nil)
        XCTAssertNil(map.mapView.cameraBoundary)
    }

    // MARK: - Map type

    func testSetMapTypeRoundTripsThroughMap() throws {
        let map = try makeMap()
        map.setMapType("hybrid")
        flushMainQueue()
        XCTAssertEqual(map.currentMapType(), "hybrid")

        map.setMapType("satellite")
        flushMainQueue()
        XCTAssertEqual(map.currentMapType(), "satellite")
    }
}
