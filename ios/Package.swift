// swift-tools-version: 5.9
import PackageDescription

// One package, two Horizon scales (see ../HANDOFF.md):
//   HorizonMobile   the phone kit (touch scale, Geist), iOS 17. Its sources are `#if os(iOS)`: on macOS the
//                   target builds empty, so `swift build` works for the whole package on a Mac.
//   HorizonDesktop  the desktop kit (web density, Inter + JetBrains Mono), macOS 14.
//   HorizonCore     what both share: OKLCH colour, CSS box-shadow / gradient painting, font registration and CSS
//                   line heights, the SVG path parser for the Lucide icons.
let package = Package(
    name: "horizon-native",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [
        .library(name: "HorizonMobile", targets: ["HorizonMobile"]),
        .library(name: "HorizonMobileGallery", targets: ["HorizonMobileGallery"]),
        .library(name: "HorizonDesktop", targets: ["HorizonDesktop"]),
        .library(name: "HorizonDesktopGallery", targets: ["HorizonDesktopGallery"]),
    ],
    targets: [
        .target(name: "HorizonCore"),
        // Fonts is a symlink to ../fonts/geist (the Geist TTFs shared with Android). Xcode copies the files behind
        // the link; the `swift` CLI copies the link itself (dangling in the bundle), so test with xcodebuild.
        .target(name: "HorizonMobile", dependencies: ["HorizonCore"], resources: [.copy("Fonts")]),
        // The gallery screens: shared by the Gallery app and the screenshot tests.
        .target(name: "HorizonMobileGallery", dependencies: ["HorizonMobile"]),
        .testTarget(name: "HorizonMobileTests", dependencies: ["HorizonMobile", "HorizonMobileGallery"]),
        // Fonts is a symlink to ../fonts/desktop (Inter + JetBrains Mono, shared with Compose Desktop).
        .target(name: "HorizonDesktop", dependencies: ["HorizonCore"], resources: [.copy("Fonts")]),
        // The desktop gallery pages: shared by the GalleryMac app and the macOS screenshot tests.
        .target(name: "HorizonDesktopGallery", dependencies: ["HorizonDesktop"]),
        .testTarget(name: "HorizonDesktopTests", dependencies: ["HorizonDesktop", "HorizonDesktopGallery"]),
    ]
)
