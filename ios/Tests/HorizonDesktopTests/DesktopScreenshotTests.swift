import AppKit
import HorizonDesktop
import HorizonDesktopGallery
import SwiftUI
import XCTest

/// Renders every desktop gallery page at @2x, light and dark, 1280 wide at its natural height, into
/// `ios/build/hz-desktop-shots/` (`<page>-<theme>.png`). Run: `cd ios && xcodebuild test -scheme HorizonDesktop
/// -destination 'platform=macOS'`.
@MainActor
final class DesktopScreenshotTests: XCTestCase {
    static let outputDirectory = URL(fileURLWithPath: #filePath)
        .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
        .appendingPathComponent("build/hz-desktop-shots", isDirectory: true)

    func testRenderGalleryPages() throws {
        try FileManager.default.createDirectory(at: Self.outputDirectory, withIntermediateDirectories: true)
        for page in DesktopGalleryPage.allCases {
            for theme in [HzDesktopTheme.light, .dark] {
                let name = "\(page.rawValue)-\(theme.name)"
                let image = try render(page, theme: theme)
                XCTAssertEqual(image.width, Int(DesktopGalleryPage.shotWidth * 2), name)
                XCTAssertGreaterThan(image.height, 200, name)
                let bitmap = NSBitmapImageRep(cgImage: image)
                let png = try XCTUnwrap(bitmap.representation(using: .png, properties: [:]), name)
                try png.write(to: Self.outputDirectory.appendingPathComponent("\(name).png"))
            }
        }
    }

    /// The canvas colour lands in the PNG bytes exactly as the token's sRGB value (no colour management on the way:
    /// the files carry no ICC profile, so the bytes are what tools/compare.py reads).
    func testCanvasPixelMatchesToken() throws {
        for theme in [HzDesktopTheme.light, .dark] {
            let bitmap = NSBitmapImageRep(cgImage: try render(.colors, theme: theme))
            XCTAssertEqual(bitmap.bitsPerSample, 8)
            var pixel = [Int](repeating: 0, count: bitmap.samplesPerPixel)
            bitmap.getPixel(&pixel, atX: 4, y: 4)
            let expected = theme.colors.canvas.resolve(in: EnvironmentValues())
            for (channel, value) in zip(pixel, [expected.red, expected.green, expected.blue]) {
                XCTAssertEqual(Double(channel), Double(value) * 255, accuracy: 1.5, theme.name)
            }
        }
    }

    private func render(_ page: DesktopGalleryPage, theme: HzDesktopTheme) throws -> CGImage {
        let content = page.view
            .frame(width: DesktopGalleryPage.shotWidth)
            .background(theme.colors.canvas)
            .hzDesktopTheme(theme)
        let renderer = ImageRenderer(content: content)
        renderer.scale = 2
        renderer.isOpaque = true
        renderer.proposedSize = ProposedViewSize(width: DesktopGalleryPage.shotWidth, height: nil)
        return try XCTUnwrap(renderer.cgImage, "\(page.rawValue) did not render")
    }
}
