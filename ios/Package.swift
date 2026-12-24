// swift-tools-version:5.10
import PackageDescription

// Builds the platform-neutral core on its own, so scores and parsing can be tested
// with `swift test` in seconds. The app target compiles the same sources.
let package = Package(
    name: "EquilibriumCore",
    platforms: [.macOS(.v14), .iOS(.v17)],
    products: [.library(name: "EquilibriumCore", targets: ["EquilibriumCore"])],
    targets: [
        .target(name: "EquilibriumCore", path: "Core"),
        .testTarget(name: "CoreTests", dependencies: ["EquilibriumCore"], path: "Tests/CoreTests"),
    ]
)
