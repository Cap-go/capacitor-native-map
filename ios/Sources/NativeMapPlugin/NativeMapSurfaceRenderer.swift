import CoreVideo
import Foundation
import MapKit
import UIKit

#if canImport(CapgoNativeSurfaceCore)
import CapgoNativeSurfaceCore
#elseif canImport(CapgoCapacitorNativeSurface)
import CapgoCapacitorNativeSurface
#endif

#if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)

struct NativeMapHitTarget {
    let point: CGPoint
    let count: Int
    let pinId: String
    let title: String?
}

struct NativeMapRenderSnapshot {
    let size: CGSize
    let units: Double
    let center: MKMapPoint
    let image: UIImage?
    let imageRect: MKMapRect
    let pins: [NativeMapSurfacePin]
    let selectedPinId: String?
    let statusText: String
}

enum NativeMapSurfaceRenderer {
    private struct CellGroup {
        var sumX: CGFloat
        var sumY: CGFloat
        var count: Int
        var sample: NativeMapSurfacePin
    }

    static func renderFrame(_ state: NativeMapRenderSnapshot) -> (CVPixelBuffer?, [NativeMapHitTarget]) {
        let width = max(2, Int(state.size.width))
        let height = max(2, Int(state.size.height))
        var pixelBuffer: CVPixelBuffer?
        let attrs = [kCVPixelBufferIOSurfacePropertiesKey: [:] as CFDictionary] as CFDictionary
        CVPixelBufferCreate(nil, width, height, kCVPixelFormatType_32BGRA, attrs, &pixelBuffer)

        var targets: [NativeMapHitTarget] = []
        guard let buffer = pixelBuffer else { return (nil, targets) }

        CVPixelBufferLockBaseAddress(buffer, [])
        defer { CVPixelBufferUnlockBaseAddress(buffer, []) }

        let bitmapInfo = CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.premultipliedFirst.rawValue
        guard let context = CGContext(
            data: CVPixelBufferGetBaseAddress(buffer),
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: CVPixelBufferGetBytesPerRow(buffer),
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: bitmapInfo
        ) else {
            return (nil, targets)
        }

        context.translateBy(x: 0, y: state.size.height)
        context.scaleBy(x: 1, y: -1)
        UIGraphicsPushContext(context)
        defer { UIGraphicsPopContext() }

        let bounds = CGRect(origin: .zero, size: state.size)
        UIColor(white: 0.13, alpha: 1.0).setFill()
        context.fill(bounds)

        if let mapImage = state.image {
            let midpoint = MKMapPoint(x: state.imageRect.midX, y: state.imageRect.midY)
            let center = project(midpoint, state: state)
            let width = state.imageRect.width / state.units
            let height = state.imageRect.height / state.units
            let drawRect = CGRect(x: center.x - width / 2, y: center.y - height / 2, width: width, height: height)
            mapImage.draw(in: drawRect)
        }

        targets = drawClusteredPins(state: state, bounds: bounds, in: context)
        drawBadges(state: state)

        return (buffer, targets)
    }

    private static func project(_ mapPoint: MKMapPoint, state: NativeMapRenderSnapshot) -> CGPoint {
        var deltaX = mapPoint.x - state.center.x
        deltaX -= (deltaX / MKMapRect.world.width).rounded() * MKMapRect.world.width
        return CGPoint(
            x: state.size.width / 2.0 + deltaX / state.units,
            y: state.size.height / 2.0 + (mapPoint.y - state.center.y) / state.units
        )
    }

    private static func drawClusteredPins(
        state: NativeMapRenderSnapshot,
        bounds: CGRect,
        in context: CGContext
    ) -> [NativeMapHitTarget] {
        var groups: [Int: CellGroup] = [:]
        for pin in state.pins {
            let projected = project(MKMapPoint(pin.coordinate), state: state)
            guard bounds.contains(projected) else { continue }
            let cellKey = Int(projected.y / 74.0) * 10_000 + Int(projected.x / 74.0)
            if var existing = groups[cellKey] {
                existing.sumX += projected.x
                existing.sumY += projected.y
                existing.count += 1
                groups[cellKey] = existing
            } else {
                groups[cellKey] = CellGroup(sumX: projected.x, sumY: projected.y, count: 1, sample: pin)
            }
        }

        var targets: [NativeMapHitTarget] = []
        for group in groups.values {
            let centerPoint = CGPoint(
                x: group.sumX / CGFloat(group.count),
                y: group.sumY / CGFloat(group.count)
            )
            targets.append(NativeMapHitTarget(
                point: centerPoint,
                count: group.count,
                pinId: group.sample.id,
                title: group.sample.title
            ))
            if group.count == 1 {
                let isSelected = state.selectedPinId == group.sample.id
                drawSinglePin(at: centerPoint, color: group.sample.color, selected: isSelected, in: context)
            } else {
                drawPill(String(group.count), at: centerPoint, color: .systemBlue, fontSize: 21.0)
            }
        }
        return targets
    }

    private static func drawSinglePin(
        at centerPoint: CGPoint,
        color: UIColor,
        selected: Bool,
        in context: CGContext
    ) {
        let outerRadius: CGFloat = selected ? 17.0 : 13.0
        let innerRadius: CGFloat = selected ? 12.0 : 9.0
        UIColor.white.setFill()
        context.fillEllipse(in: CGRect(
            x: centerPoint.x - outerRadius,
            y: centerPoint.y - outerRadius,
            width: outerRadius * 2.0,
            height: outerRadius * 2.0
        ))
        (selected ? UIColor.systemPink : color).setFill()
        context.fillEllipse(in: CGRect(
            x: centerPoint.x - innerRadius,
            y: centerPoint.y - innerRadius,
            width: innerRadius * 2.0,
            height: innerRadius * 2.0
        ))
    }

    private static func drawBadges(state: NativeMapRenderSnapshot) {
        if state.image != nil {
            drawPill(
                "Apple Maps",
                at: CGPoint(x: 84.0, y: state.size.height - 30.0),
                color: UIColor.black.withAlphaComponent(0.68),
                fontSize: 17.0
            )
        }
        if !state.statusText.isEmpty {
            drawPill(
                state.statusText,
                at: CGPoint(x: state.size.width / 2.0, y: 36.0),
                color: UIColor.black.withAlphaComponent(0.75),
                fontSize: 20.0
            )
        }
    }

    private static func drawPill(_ text: String, at point: CGPoint, color: UIColor, fontSize: CGFloat) {
        let attributes: [NSAttributedString.Key: Any] = [
            .font: UIFont.boldSystemFont(ofSize: fontSize),
            .foregroundColor: UIColor.white
        ]
        let textSize = (text as NSString).size(withAttributes: attributes)
        let box = CGRect(
            x: point.x - textSize.width / 2.0,
            y: point.y - textSize.height / 2.0,
            width: textSize.width,
            height: textSize.height
        )
        color.setFill()
        UIBezierPath(roundedRect: box.insetBy(dx: -12.0, dy: -6.0), cornerRadius: 20.0).fill()
        (text as NSString).draw(in: box, withAttributes: attributes)
    }
}

#endif
