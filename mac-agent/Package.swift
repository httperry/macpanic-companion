// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "MacPanicAgent",
    platforms: [
        .macOS(.v13)
    ],
    products: [
        .executable(name: "MacPanicAgent", targets: ["MacPanicAgent"])
    ],
    targets: [
        .executableTarget(
            name: "MacPanicAgent",
            path: "Sources/MacPanicAgent"
        )
    ]
)
