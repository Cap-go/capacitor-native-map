import MapKit

enum NativeMapSurfaceGeometry {
    static func normalized(_ point: MKMapPoint) -> MKMapPoint {
        let world = MKMapRect.world
        let remainder = point.x.truncatingRemainder(dividingBy: world.width)
        let wrapped = remainder < 0 ? remainder + world.width : remainder
        return MKMapPoint(
            x: wrapped == world.width ? 0 : wrapped,
            y: min(world.maxY, max(world.minY, point.y))
        )
    }

    private static func snapshotSize(_ viewport: CGSize) -> CGSize {
        CGSize(width: max(64, viewport.width * 1.5), height: max(64, viewport.height * 1.5))
    }

    // MapKit can zoom in on larger requests. Limit the camera scale too so pins
    // and imagery cover the same area, including the extra space for panning.
    static func maximumUnitsPerPixel(viewport: CGSize) -> Double {
        let size = snapshotSize(viewport)
        let world = MKMapRect.world
        return min(world.width / size.width, world.height / size.height) / 2
    }

    static func snapshotBounds(center: MKMapPoint, viewport: CGSize, units: Double) -> MKMapRect {
        let world = MKMapRect.world
        let size = snapshotSize(viewport)
        let width = size.width * units
        let height = size.height * units
        return MKMapRect(
            x: center.x - width / 2,
            y: min(world.maxY - height, max(world.minY, center.y - height / 2)),
            width: width,
            height: height
        )
    }

    // MapKit can change both scale and center near its zoom and latitude limits.
    // Sample one meridian so longitude wrapping cannot distort the measured scale.
    static func renderedBounds(
        request: MKMapRect, size: CGSize, project: (CLLocationCoordinate2D) -> CGPoint
    ) -> MKMapRect {
        let middle = MKMapPoint(x: request.midX, y: request.midY)
        let offset = request.height / 8
        let south = MKMapPoint(x: middle.x, y: middle.y + offset)
        let anchor = project(middle.coordinate)
        let distance = project(south.coordinate).y - anchor.y
        guard distance.isFinite, distance > 0, anchor.x.isFinite else { return request }
        let units = offset / distance
        return MKMapRect(
            x: middle.x - anchor.x * units,
            y: middle.y - anchor.y * units,
            width: size.width * units,
            height: size.height * units
        )
    }
}
