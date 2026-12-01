// swift-tools-version: 5.9
import PackageDescription

// A SwiftUI Mac app on the HorizonDesktop product. It points at this checkout so CI builds it against the commit
// under test; an app adds the package by URL instead:
//     .package(url: "https://github.com/horizon-loop/horizon-native", from: "0.2.2")
// (Xcode: File > Add Package Dependencies…, the same URL, product HorizonDesktop.)
let package = Package(
    name: "HorizonSampleMac",
    platforms: [.macOS(.v14)],
    dependencies: [
        .package(name: "horizon-native", path: "../.."),
    ],
    targets: [
        .executableTarget(
            name: "HorizonSampleMac",
            dependencies: [.product(name: "HorizonDesktop", package: "horizon-native")]
        ),
    ]
)
