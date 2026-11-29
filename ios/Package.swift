// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "HorizonMobile",
    platforms: [.iOS(.v17)],
    products: [
        .library(name: "HorizonMobile", targets: ["HorizonMobile"]),
        .library(name: "HorizonMobileGallery", targets: ["HorizonMobileGallery"]),
    ],
    targets: [
        // Fonts is a symlink to ../fonts/geist (the Geist TTFs shared with Android).
        .target(name: "HorizonMobile", resources: [.copy("Fonts")]),
        // The gallery screens: shared by the Gallery app and the screenshot tests.
        .target(name: "HorizonMobileGallery", dependencies: ["HorizonMobile"]),
        .testTarget(name: "HorizonMobileTests", dependencies: ["HorizonMobile", "HorizonMobileGallery"]),
    ]
)
