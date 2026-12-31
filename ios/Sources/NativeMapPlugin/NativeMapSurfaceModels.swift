import Foundation
import MapKit
import UIKit

#if canImport(CapgoNativeSurfaceCore)
import CapgoNativeSurfaceCore
#elseif canImport(CapgoCapacitorNativeSurface)
import CapgoCapacitorNativeSurface
#endif

#if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)

struct NativeMapSurfacePin {
    let id: String
    let coordinate: CLLocationCoordinate2D
    let title: String?
    let color: UIColor
}

enum NativeMapSurfaceParser {
    static let defaultCoordinate = CLLocationCoordinate2D(latitude: 37.7749, longitude: -122.4194)
    static let defaultZoom: Double = 12.0

    static func parseCoordinate(options: [String: String], fallback: CLLocationCoordinate2D) -> CLLocationCoordinate2D {
        let lat = options["lat"].flatMap(Double.init) ?? fallback.latitude
        let lng = options["lng"].flatMap(Double.init) ?? fallback.longitude
        let clampedLat = min(85.0511, max(-85.0511, lat))
        let clampedLng = min(180.0, max(-180.0, lng))
        return CLLocationCoordinate2D(latitude: clampedLat, longitude: clampedLng)
    }

    static func parseZoom(options: [String: String], fallback: Double) -> Double {
        let raw = options["zoom"].flatMap(Double.init) ?? fallback
        return min(20.0, max(1.0, raw))
    }

    static func unitsForZoom(_ zoom: Double, viewportSize: CGSize) -> Double {
        let safeZoom = min(20.0, max(1.0, zoom))
        let worldPixels = 256.0 * pow(2.0, safeZoom)
        let widthScale = max(1.0, Double(viewportSize.width) / 375.0)
        let units = MKMapRect.world.width / (worldPixels * widthScale)
        return min(units, NativeMapSurfaceGeometry.maximumUnitsPerPixel(viewport: viewportSize))
    }

    static func zoomForUnits(_ units: Double, viewportSize: CGSize) -> Double {
        let safeUnits = max(Double.leastNormalMagnitude, units)
        let widthScale = max(1.0, Double(viewportSize.width) / 375.0)
        let worldPixels = MKMapRect.world.width / (safeUnits * widthScale)
        let computed = log2(max(1.0, worldPixels / 256.0))
        return min(20.0, max(1.0, computed))
    }

    static func parseMarkers(from jsonString: String) -> [NativeMapSurfacePin] {
        guard let data = jsonString.data(using: .utf8),
              let rawArray = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return []
        }
        return rawArray.enumerated().compactMap { index, item in
            let coordObj = item["coordinate"] as? [String: Any]
            let lat = (item["lat"] as? Double)
                ?? (item["latitude"] as? Double)
                ?? (coordObj?["lat"] as? Double)
            let lng = (item["lng"] as? Double)
                ?? (item["longitude"] as? Double)
                ?? (coordObj?["lng"] as? Double)
            guard let latitude = lat, let longitude = lng else { return nil }
            let pinId = (item["id"] as? String) ?? "pin-\(index + 1)"
            let title = item["title"] as? String
            let color = parseColor(item["color"] as? String)
            return NativeMapSurfacePin(
                id: pinId,
                coordinate: CLLocationCoordinate2D(latitude: latitude, longitude: longitude),
                title: title,
                color: color
            )
        }
    }

    static func generateNearbyPins(
        around center: CLLocationCoordinate2D,
        count: Int,
        radiusMeters: Double = 3000.0
    ) -> [NativeMapSurfacePin] {
        let clampedCount = min(10_000, max(1, count))
        let clampedRadius = min(500_000.0, max(50.0, radiusMeters))
        let latRad = center.latitude * .pi / 180.0
        let lonRad = center.longitude * .pi / 180.0
        let earthRadius = 6_371_000.0

        return (0..<clampedCount).map { index in
            let distance = clampedRadius * sqrt(Double.random(in: 0...1)) / earthRadius
            let angle = Double.random(in: 0..<(2.0 * .pi))
            let sinLat = sin(latRad) * cos(distance) + cos(latRad) * sin(distance) * cos(angle)
            let nextLat = asin(min(1.0, max(-1.0, sinLat)))
            let deltaLon = atan2(
                sin(angle) * sin(distance) * cos(latRad),
                cos(distance) - sin(latRad) * sin(nextLat)
            )
            let nextLon = lonRad + deltaLon
            let wrappedLon = atan2(sin(nextLon), cos(nextLon)) * 180.0 / .pi
            let coord = CLLocationCoordinate2D(latitude: nextLat * 180.0 / .pi, longitude: wrappedLon)
            return NativeMapSurfacePin(
                id: "nearby-\(index + 1)",
                coordinate: coord,
                title: "Nearby pin #\(index + 1)",
                color: .systemTeal
            )
        }
    }

    static func parseColor(_ hex: String?) -> UIColor {
        guard let raw = hex?.trimmingCharacters(in: .whitespacesAndNewlines), !raw.isEmpty else {
            return .systemTeal
        }
        let cleaned = raw.hasPrefix("#") ? String(raw.dropFirst()) : raw
        guard cleaned.count == 6, let value = UInt32(cleaned, radix: 16) else {
            return .systemTeal
        }
        let red = CGFloat((value >> 16) & 0xFF) / 255.0
        let green = CGFloat((value >> 8) & 0xFF) / 255.0
        let blue = CGFloat(value & 0xFF) / 255.0
        return UIColor(red: red, green: green, blue: blue, alpha: 1.0)
    }

    static func parseMapType(_ raw: String?) -> MKMapType {
        guard let value = raw?.lowercased() else { return .standard }
        switch value {
        case "satellite": return .satellite
        case "hybrid": return .hybrid
        case "satelliteflyover": return .satelliteFlyover
        case "hybridflyover": return .hybridFlyover
        case "mutedstandard", "dark": return .mutedStandard
        default: return .standard
        }
    }
}

enum NativeMapSurfaceRegistration {
    private static let lock = NSLock()
    private static var registered = false

    static func register() {
        lock.lock()
        let alreadyRegistered = registered
        registered = true
        lock.unlock()
        guard !alreadyRegistered else { return }

        NativeSurfaceRegistry.shared.registerProducer(type: "native-map") {
            NativeMapSurfaceProducer()
        }
        NativeSurfaceRegistry.shared.registerViewProvider(NativeMapViewProvider.shared)
    }
}

#endif
