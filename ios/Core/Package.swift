// swift-tools-version:6.0
import PackageDescription

// The iPhone app's rules, records, JSON, API and screen state, on Foundation only, so it builds
// and tests on Windows as well as on the Mac. The UIKit layer in ios/App draws its state.
let package = Package(
    name: "Core",
    platforms: [.iOS(.v16), .macOS(.v13)],
    products: [
        .library(name: "Core", targets: ["Core"]),
    ],
    targets: [
        .target(name: "Core", path: "Sources/Core"),
        .testTarget(name: "CoreTests", dependencies: ["Core"], path: "Tests/CoreTests"),
    ],
    swiftLanguageModes: [.v6]
)
