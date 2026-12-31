// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "CapgoCapacitorNativeMap",
    platforms: [
        .iOS(.v16)
    ],
    products: [
        .library(
            name: "CapgoCapacitorNativeMap",
            targets: ["NativeMapPlugin"]
        )
    ],
    dependencies: [
        .package(url: "https://github.com/ionic-team/capacitor.git", from: "9.0.0"),
        .package(url: "https://github.com/Cap-go/capacitor-native-surface.git", from: "9.0.0"), // native-surface (configured by sync hook)
    ],
    targets: [
        .target(
            name: "NativeMapPlugin",
            dependencies: [
                .product(name: "Capacitor", package: "capacitor"),
                .product(name: "CapgoNativeSurfaceCore", package: "capacitor-native-surface"), // native-surface (configured by sync hook)
                .product(name: "CapgoCapacitorNativeSurface", package: "capacitor-native-surface"), // native-surface (configured by sync hook)
            ],
            path: "ios/Sources/NativeMapPlugin"),
        .testTarget(
            name: "NativeMapPluginTests",
            dependencies: ["NativeMapPlugin"],
            path: "ios/Tests/NativeMapPluginTests")
    ]
)
