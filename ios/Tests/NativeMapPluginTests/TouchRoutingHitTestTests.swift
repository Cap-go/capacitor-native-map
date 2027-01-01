import XCTest
import WebKit
@testable import NativeMapPlugin

final class TouchRoutingHitTestTests: XCTestCase {
    private var webView: WKWebView!

    override func setUp() {
        super.setUp()
        webView = WKWebView(frame: CGRect(x: 0, y: 0, width: 390, height: 844))
        TouchRoutingCache.updateRects(for: webView, rects: [])
    }

    override func tearDown() {
        TouchRoutingCache.clearRects(for: webView)
        webView = nil
        super.tearDown()
    }

    func testTouchRoutingCacheBlocksMapForPointInsideCaptureRect() {
        let buttonRect = CGRect(x: 250, y: 200, width: 120, height: 44)
        TouchRoutingCache.updateRects(for: webView, rects: [buttonRect])
        let inside = CGPoint(x: 280, y: 220)
        XCTAssertFalse(TouchRoutingCache.shouldRouteTouchToMap(at: inside, in: webView))
        let outside = CGPoint(x: 10, y: 10)
        XCTAssertTrue(TouchRoutingCache.shouldRouteTouchToMap(at: outside, in: webView))
    }

    func testPassThroughPlainViewRespectsCaptureRectsBeforeClearBackgroundHeuristic() {
        let buttonRect = CGRect(x: 250, y: 200, width: 120, height: 44)
        TouchRoutingCache.updateRects(for: webView, rects: [buttonRect])
        let overlay = UIView(frame: webView.bounds)
        overlay.backgroundColor = .clear
        let point = CGPoint(x: 280, y: 220)
        let passes = ToBackTouchPassThrough.shouldPassThrough(
            hitView: overlay,
            at: point,
            in: webView,
            routeTouchToMap: TouchRoutingCache.shouldRouteTouchToMap(at:in:)
        )
        XCTAssertFalse(passes, "Published HTML capture rect must keep the touch on the WebView")
    }

    func testPassThroughPlainClearViewOutsideCaptureRectReachesMap() {
        let buttonRect = CGRect(x: 250, y: 200, width: 120, height: 44)
        TouchRoutingCache.updateRects(for: webView, rects: [buttonRect])
        let overlay = UIView(frame: webView.bounds)
        overlay.backgroundColor = .clear
        let point = CGPoint(x: 50, y: 50)
        XCTAssertTrue(
            ToBackTouchPassThrough.shouldPassThrough(
                hitView: overlay,
                at: point,
                in: webView,
                routeTouchToMap: TouchRoutingCache.shouldRouteTouchToMap(at:in:)
            )
        )
    }

    func testPassThroughUIControlNeverReachesMap() {
        let button = UIButton(frame: CGRect(x: 250, y: 200, width: 120, height: 44))
        let point = CGPoint(x: 280, y: 220)
        XCTAssertFalse(
            ToBackTouchPassThrough.shouldPassThrough(
                hitView: button,
                at: point,
                in: webView,
                routeTouchToMap: { _, _ in true }
            )
        )
    }

    func testChildScrollViewRespectsCaptureRects() throws {
        let childScrollClass = try XCTUnwrap(
            NSClassFromString("WKChildScrollView") as? UIScrollView.Type,
            "WebKit must expose WKChildScrollView as a UIScrollView subclass"
        )
        let childScrollView = childScrollClass.init(frame: webView.bounds)
        XCTAssertTrue(childScrollView.isKind(of: childScrollClass))
        assertScrollViewRespectsCaptureRects(childScrollView)
    }

    func testScrollViewRespectsCaptureRects() {
        assertScrollViewRespectsCaptureRects(UIScrollView(frame: webView.bounds))
    }

    private func assertScrollViewRespectsCaptureRects(
        _ scrollView: UIScrollView,
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        // Opaque, so a pass-through comes from the scroll view rules and not the clear-background heuristic.
        scrollView.backgroundColor = .white
        TouchRoutingCache.updateRects(for: webView, rects: [CGRect(x: 250, y: 200, width: 120, height: 44)])
        XCTAssertFalse(
            ToBackTouchPassThrough.shouldPassThrough(
                hitView: scrollView,
                at: CGPoint(x: 280, y: 220),
                in: webView,
                routeTouchToMap: TouchRoutingCache.shouldRouteTouchToMap(at:in:)
            ),
            "Touch inside a capture rect must stay on the WebView",
            file: file,
            line: line
        )
        XCTAssertTrue(
            ToBackTouchPassThrough.shouldPassThrough(
                hitView: scrollView,
                at: CGPoint(x: 50, y: 50),
                in: webView,
                routeTouchToMap: TouchRoutingCache.shouldRouteTouchToMap(at:in:)
            ),
            "Touch outside capture rects must reach the map",
            file: file,
            line: line
        )
    }
}
