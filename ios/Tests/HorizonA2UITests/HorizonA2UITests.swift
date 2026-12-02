import A2UICore
import A2UISwiftUI
import BasicCatalog
@testable import HorizonA2UI
import JSONSchema
import SwiftUI
import XCTest
#if os(iOS)
import HorizonMobile
#elseif os(macOS)
import HorizonDesktop
#endif

/// The catalogs and the fixtures (`Fixtures/*.json`: A2UI 1.0 message arrays; the HorizonUI ones are synced from
/// the web library by tools/sync-a2ui-catalog.py). Every fixture is rendered at 2x, dark and light, into
/// `ios/build/a2ui-shots/<ios|macos>/<fixture>-<theme>.png`: iOS at the phone width, macOS in the web fixture page's
/// frame (a 760pt column, 24pt padding) so horizon-ui's `npm run a2ui:parity` scores it against the web at one width.
@MainActor
final class HorizonA2UITests: XCTestCase {
    #if os(iOS)
    static let platform = "ios"
    static let width: CGFloat = 390
    #else
    static let platform = "macos"
    static let width: CGFloat = 760
    #endif

    static let outputDirectory = URL(fileURLWithPath: #filePath)
        .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
        .appendingPathComponent("build/a2ui-shots/\(platform)", isDirectory: true)

    func testBasicCatalogIsTheV10BasicCatalogWithHorizonViews() {
        let catalog = HorizonA2UI.basicCatalog()
        XCTAssertEqual(catalog.id, "https://a2ui.org/specification/v1_0/catalogs/basic/catalog.json")
        XCTAssertEqual(Set(catalog.components.keys), Set(V10BasicCatalog.components.map(\.name)))
        XCTAssertEqual(catalog.components.count, 18)
        for name in catalog.components.keys {
            XCTAssertNotNil(HorizonA2UIViews.builders[name], "no Horizon view for basic \(name)")
        }
        XCTAssertNotNil(catalog.functions["formatString"])
    }

    func testEveryHorizonCatalogComponentHasAView() {
        let catalog = HorizonA2UI.catalog()
        XCTAssertEqual(catalog.id, HorizonA2UI.catalogID)
        let missing = catalog.components.keys.filter { HorizonA2UIViews.builders[$0] == nil }.sorted()
        XCTAssertEqual(missing, [], "HorizonUI catalog components without a \(Self.platform) view")
        for name in HorizonA2UIViews.substitutes.keys {
            XCTAssertNotNil(HorizonA2UIViews.builders[name], "substitute listed for unknown component \(name)")
        }
    }

    func testBasicIconsResolveToLucideOutlines() {
        for name in ["accountCircle", "add", "warning", "volumeUp"] {
            XCTAssertNotNil(A2UIIcons.basic[name], name)
        }
        XCTAssertEqual(A2UIIcons.basic.count, 59)
        XCTAssertNotNil(A2UIIcons.elements(named: "GitBranch"), "HorizonUI icon names resolve")
    }

    #if os(iOS)
    /// Strong text is Geist SemiBold and inline code Geist Mono 13, as on Compose and the web (SwiftUI's own bold is
    /// Geist Bold and its code the body size, which set the phone's text wider than Android's).
    func testInlineMarkdownSetsStrongAndCodeLikeComposeAndTheWeb() {
        let string = A2UIMarkdownBlock.inline("a **b** `c` *d*", style: HzTokens.Typography.body)
        var fonts: [String: Font?] = [:]
        var intents: [String: InlinePresentationIntent?] = [:]
        for run in string.runs {
            let text = String(string[run.range].characters)
            fonts[text] = string[run.range].swiftUI.font
            intents[text] = run.inlinePresentationIntent
        }
        XCTAssertEqual(fonts["b"], HzTokens.Typography.body.weighted(600).font)
        XCTAssertEqual(fonts["c"], HzTokens.Typography.code.font)
        XCTAssertNil(intents["b"] ?? nil)
        XCTAssertNil(intents["c"] ?? nil)
        XCTAssertEqual(intents["d"] ?? nil, .emphasized, "emphasis is left to SwiftUI (upright: no Geist italic)")
        XCTAssertEqual(fonts["d"] ?? nil, nil)
        let heading = A2UIMarkdownBlock.inline("**x**", style: HzTokens.Typography.title)
        XCTAssertEqual(heading.runs.first.flatMap { heading[$0.range].swiftUI.font }, HzTokens.Typography.title.font)
    }
    #endif

    func testRenderFixtures() async throws {
        let urls = try XCTUnwrap(Bundle.module.urls(forResourcesWithExtension: "json", subdirectory: "Fixtures"))
        XCTAssertFalse(urls.isEmpty)
        try FileManager.default.createDirectory(at: Self.outputDirectory, withIntermediateDirectories: true)
        for url in urls.sorted(by: { $0.lastPathComponent < $1.lastPathComponent }) {
            try await render(fixture: url)
        }
    }

    private func render(fixture url: URL) async throws {
        let name = url.deletingPathExtension().lastPathComponent
        let payload = try JSONDecoder().decode(JSONValue.self, from: Data(contentsOf: url))
        let catalogs = HorizonA2UI.catalogs()
        let processor = MessageProcessor(catalogs: catalogs)
        let errors = ErrorLog()
        processor.outboundListener = { message in
            if case .error = message { errors.append("\(message)") }
        }
        try processor.processMessages(payload)

        var surfaces: [SurfaceViewModel] = []
        for _ in 0..<200 {
            surfaces = processor.surfaceGroupModel.allSurfaces().values.sorted { $0.surfaceID < $1.surfaceID }
            if !surfaces.isEmpty, surfaces.allSatisfy({ $0.rootNode != nil }) { break }
            try await Task.sleep(nanoseconds: 10_000_000)
        }
        XCTAssertFalse(surfaces.isEmpty, "\(name): no surface")
        XCTAssertEqual(errors.messages, [], "\(name): renderer errors")

        for surface in surfaces {
            XCTAssertNotNil(surface.rootNode, "\(name)/\(surface.surfaceID): no root")
            for dark in [true, false] {
                let file = surfaces.count == 1 ? name : "\(name)-\(surface.surfaceID)"
                let image = try XCTUnwrap(snapshot(Surface(viewModel: surface, catalogs: catalogs), dark: dark),
                                          "\(file) did not render")
                try write(image, to: Self.outputDirectory.appendingPathComponent("\(file)-\(dark ? "dark" : "light").png"))
            }
        }
    }

    #if os(iOS)
    private func snapshot(_ surface: Surface, dark: Bool) -> CGImage? {
        let theme = dark ? HzTheme.dark : HzTheme.light
        // fixedSize: the surface is laid out at its ideal height in both of ImageRenderer's passes; proposed the
        // measured height, the phone's fit-or-stack rows can answer differently and leave uncovered (black) bands.
        // The fill bleeds past the frame so the last pixel row of a fractional height is covered too.
        let content = surface
            .padding(HzTokens.Space.screenMargin)
            .fixedSize(horizontal: false, vertical: true)
            .frame(width: Self.width, alignment: .top)
            .background(theme.colors.bg.padding(-2))
            .hzStaticRendering()
            .hzTheme(theme)
            .environment(\.colorScheme, dark ? .dark : .light)
        let renderer = ImageRenderer(content: content)
        renderer.scale = 2
        renderer.isOpaque = true
        renderer.proposedSize = ProposedViewSize(width: Self.width, height: nil)
        return renderer.cgImage
    }
    #else
    private func snapshot(_ surface: Surface, dark: Bool) -> CGImage? {
        let theme = dark ? HzDesktopTheme.dark : HzDesktopTheme.light
        let content = surface
            .padding(HzDesktopTokens.Space.s24)
            .frame(width: Self.width, alignment: .top)
            .background(theme.colors.canvas)
            .hzStaticRendering()
            .hzDesktopTheme(theme)
            .environment(\.colorScheme, dark ? .dark : .light)
        let renderer = ImageRenderer(content: content)
        renderer.scale = 2
        renderer.isOpaque = true
        renderer.proposedSize = ProposedViewSize(width: Self.width, height: nil)
        return renderer.cgImage
    }
    #endif

    private func write(_ image: CGImage, to url: URL) throws {
        let data = NSMutableData()
        let destination = try XCTUnwrap(CGImageDestinationCreateWithData(data, "public.png" as CFString, 1, nil))
        CGImageDestinationAddImage(destination, image, nil)
        XCTAssertTrue(CGImageDestinationFinalize(destination))
        try (data as Data).write(to: url)
    }
}

private final class ErrorLog: @unchecked Sendable {
    private let lock = NSLock()
    private var stored: [String] = []
    var messages: [String] { lock.withLock { stored } }
    func append(_ message: String) { lock.withLock { stored.append(message) } }
}
