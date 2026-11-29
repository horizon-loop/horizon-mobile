// swift-tools-version: 5.9
import PackageDescription

// One package, two Horizon scales (see HANDOFF.md). It lives at the repository root so apps can add it by URL
// (`https://github.com/horizon-loop/horizon-native`, tags vX.Y.Z); the sources stay in `ios/`.
//   HorizonMobile   the phone kit (touch scale, Geist), iOS 17. Its sources are `#if os(iOS)`: on macOS the
//                   target builds empty.
//   HorizonDesktop  the desktop kit (web density, Inter + JetBrains Mono), macOS 14. Its sources are
//                   `#if os(macOS)`: on iOS the target builds empty. So the whole package builds on either platform
//                   and a multiplatform app adds both products without platform conditions.
//   HorizonCore     what both share: OKLCH colour, CSS box-shadow / gradient painting, font registration and CSS
//                   line heights, the SVG path parser for the Lucide icons.
// The fonts are real files in each target's `Fonts` directory: the single copy, which the Gradle build also reads.
let package = Package(
    name: "horizon-native",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [
        .library(name: "HorizonMobile", targets: ["HorizonMobile"]),
        .library(name: "HorizonDesktop", targets: ["HorizonDesktop"]),
        // The gallery screens, for the Gallery apps (ios/Gallery, ios/GalleryMac); apps don't need them.
        .library(name: "HorizonMobileGallery", targets: ["HorizonMobileGallery"]),
        .library(name: "HorizonDesktopGallery", targets: ["HorizonDesktopGallery"]),
    ],
    targets: [
        .target(name: "HorizonCore", path: "ios/Sources/HorizonCore"),
        .target(name: "HorizonMobile", dependencies: ["HorizonCore"], path: "ios/Sources/HorizonMobile",
                resources: [.copy("Fonts")]),
        // The gallery screens: shared by the Gallery app and the screenshot tests.
        .target(name: "HorizonMobileGallery", dependencies: ["HorizonMobile"],
                path: "ios/Sources/HorizonMobileGallery"),
        .testTarget(name: "HorizonMobileTests", dependencies: ["HorizonMobile", "HorizonMobileGallery"],
                    path: "ios/Tests/HorizonMobileTests"),
        .target(name: "HorizonDesktop", dependencies: ["HorizonCore"], path: "ios/Sources/HorizonDesktop",
                resources: [.copy("Fonts")]),
        // The desktop gallery pages: shared by the GalleryMac app and the macOS screenshot tests.
        .target(name: "HorizonDesktopGallery", dependencies: ["HorizonDesktop"],
                path: "ios/Sources/HorizonDesktopGallery"),
        .testTarget(name: "HorizonDesktopTests", dependencies: ["HorizonDesktop", "HorizonDesktopGallery"],
                    path: "ios/Tests/HorizonDesktopTests"),
    ]
)
