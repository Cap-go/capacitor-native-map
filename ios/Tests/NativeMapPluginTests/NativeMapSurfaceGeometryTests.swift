import MapKit
import XCTest
@testable import NativeMapPlugin

final class NativeMapSurfaceGeometryTests: XCTestCase {
    func testWrapsAcrossEitherAntimeridianAndClampsLatitude() {
        let width = MKMapRect.world.width
        let west = NativeMapSurfaceGeometry.normalized(MKMapPoint(x: -2 * width - 5, y: -1))
        let east = NativeMapSurfaceGeometry.normalized(MKMapPoint(x: 3 * width + 5, y: MKMapRect.world.maxY + 1))
        XCTAssertEqual(west.x, width - 5)
        XCTAssertEqual(west.y, 0)
        XCTAssertEqual(east.x, 5)
        XCTAssertEqual(east.y, MKMapRect.world.maxY)
        XCTAssertEqual(NativeMapSurfaceGeometry.normalized(MKMapPoint(x: width, y: 0)).x, 0)
    }

    // NativeMapSurfaceParser only exists when the sync hook links Native Surface (plugins.NativeMap.nativeSurface).
    #if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)
    func testSnapshotFitsWorldAtLowZoomAndNearBothPoles() {
        let world = MKMapRect.world
        let viewport = CGSize(width: 780, height: 1200)
        for latitude in [84.0, -84.0, 37.7749] {
            let center = MKMapPoint(CLLocationCoordinate2D(latitude: latitude, longitude: -122.4194))
            for zoom in [1.0, 2.0, 3.0, 12.0] {
                let units = NativeMapSurfaceParser.unitsForZoom(zoom, viewportSize: viewport)
                let rect = NativeMapSurfaceGeometry.snapshotBounds(center: center, viewport: viewport, units: units)
                XCTAssertGreaterThanOrEqual(rect.minY, world.minY)
                XCTAssertLessThanOrEqual(rect.maxY, world.maxY)
                XCTAssertLessThanOrEqual(rect.width, world.width)
                XCTAssertEqual(rect.midX, center.x, accuracy: 0.000001)
                XCTAssertTrue(rect.contains(center))
                XCTAssertEqual(rect.height, min(world.height, viewport.height * 1.5 * units))
            }
        }
    }

    func testLowZoomFitsHalfWorldIncludingPanBuffer() {
        let world = MKMapRect.world
        let center = MKMapPoint(x: world.midX, y: world.midY)
        for size in [CGSize(width: 780, height: 1200), CGSize(width: 1200, height: 780)] {
            for zoom in [1.0, 2.0] {
                let units = NativeMapSurfaceParser.unitsForZoom(zoom, viewportSize: size)
                let rect = NativeMapSurfaceGeometry.snapshotBounds(center: center, viewport: size, units: units)
                XCTAssertEqual(max(rect.width, rect.height), world.width / 2, accuracy: 0.000001)
                XCTAssertEqual(rect.width / units, size.width * 1.5, accuracy: 0.000001)
                XCTAssertEqual(rect.height / units, size.height * 1.5, accuracy: 0.000001)
                XCTAssertGreaterThan(NativeMapSurfaceParser.zoomForUnits(units, viewportSize: size), zoom)
            }
        }
        let small = CGSize(width: 150, height: 100)
        XCTAssertEqual(NativeMapSurfaceParser.unitsForZoom(1, viewportSize: small), world.width / 512)
    }
    #endif

    func testRenderedBoundsUseSnapshotScaleAndOffset() {
        let request = MKMapRect(x: 100000000, y: 120000000, width: 800000, height: 600000)
        let size = CGSize(width: 400, height: 300)
        let rect = NativeMapSurfaceGeometry.renderedBounds(request: request, size: size) { coordinate in
            let point = MKMapPoint(coordinate)
            return CGPoint(x: (point.x - request.midX) / 1500 + 196, y: (point.y - request.midY) / 1500 + 175)
        }
        XCTAssertEqual(rect.minX, request.midX - 196 * 1500, accuracy: 0.001)
        XCTAssertEqual(rect.minY, request.midY - 175 * 1500, accuracy: 0.001)
        XCTAssertEqual(rect.width, 600000, accuracy: 0.001)
        XCTAssertEqual(rect.height, 450000, accuracy: 0.001)
    }
}
