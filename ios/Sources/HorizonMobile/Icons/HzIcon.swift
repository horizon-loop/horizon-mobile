#if os(iOS)
import HorizonCore
import SwiftUI

/// The Lucide outline icons the Horizon screens use, drawn from the design's SVG sprites (24×24 viewBox,
/// stroke 1.75 in viewBox units, round caps and joins). One look on every platform: no SF Symbols.
public enum HzIcon: String, CaseIterable, Sendable {
    case activity, alert, back, bell, bot, branch, check, checkCircle, chevronDown, chevronRight, clip, clock
    case eye, file, filter, gear, inbox, info, logs, moon, more, pause, plus, retry, rocket, run, search, send
    case shield, shieldCheck, spark, terminal, x, xCircle

    /// SVG elements in the 24×24 viewBox, copied from the design HTML sprites.
    var elements: [String] {
        switch self {
        case .activity:
            return ["M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18a.25.25 0 0 0-.48 0l-2.35 8.36A2 2 0 0 1 4.49 12H2"]
        case .alert:
            return ["m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3", "M12 9v4", "M12 17h.01"]
        case .back:
            return ["m15 18-6-6 6-6"]
        case .bell:
            return ["M10.268 21a2 2 0 0 0 3.464 0",
                    "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326"]
        case .bot:
            return ["M12 8V4H8", Self.rect(4, 8, 16, 12, 2), "M2 14h2", "M20 14h2", "M15 13v2", "M9 13v2"]
        case .branch:
            return [Self.line(6, 3, 6, 15), Self.circle(18, 6, 3), Self.circle(6, 18, 3), "M18 9a9 9 0 0 1-9 9"]
        case .check:
            return ["M20 6 9 17l-5-5"]
        case .checkCircle:
            return [Self.circle(12, 12, 10), "m9 12 2 2 4-4"]
        case .chevronDown:
            return ["m6 9 6 6 6-6"]
        case .chevronRight:
            return ["m9 18 6-6-6-6"]
        case .clip:
            return ["m21.44 11.05-9.19 9.19a6 6 0 0 1-8.49-8.49l8.57-8.57A4 4 0 1 1 18 8.84l-8.59 8.57a2 2 0 0 1-2.83-2.83l8.49-8.48"]
        case .clock:
            return [Self.circle(12, 12, 10), Self.polyline([12, 6, 12, 12, 16, 14])]
        case .eye:
            return ["M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0",
                    Self.circle(12, 12, 3)]
        case .file:
            return ["M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z", "M14 2v4a2 2 0 0 0 2 2h4",
                    "m10 13-2 2 2 2", "m14 17 2-2-2-2"]
        case .filter:
            return ["M3 6h18", "M7 12h10", "M10 18h4"]
        case .gear:
            return ["M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
                    Self.circle(12, 12, 3)]
        case .inbox:
            return [Self.polyline([22, 12, 16, 12, 14, 15, 10, 15, 8, 12, 2, 12]),
                    "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z"]
        case .info:
            return [Self.circle(12, 12, 10), "M12 16v-4", "M12 8h.01"]
        case .logs:
            return ["M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z", "M14 2v4a2 2 0 0 0 2 2h4", "M10 9H8",
                    "M16 13H8", "M16 17H8"]
        case .moon:
            return ["M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"]
        case .more:
            return [Self.circle(12, 12, 1), Self.circle(19, 12, 1), Self.circle(5, 12, 1)]
        case .pause:
            return [Self.rect(6, 4, 4, 16, 1), Self.rect(14, 4, 4, 16, 1)]
        case .plus:
            return ["M5 12h14", "M12 5v14"]
        case .retry:
            return ["M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5"]
        case .rocket:
            return ["M4.5 16.5c-1.5 1.26-2 5-2 5s3.74-.5 5-2c.71-.84.7-2.13-.09-2.91a2.18 2.18 0 0 0-2.91-.09z",
                    "m12 15-3-3a22 22 0 0 1 2-3.95A12.88 12.88 0 0 1 22 2c0 2.72-.78 7.5-6 11a22.35 22.35 0 0 1-4 2z",
                    "M9 12H4s.55-3.03 2-4c1.62-1.08 5 0 5 0", "M12 15v5s3.03-.55 4-2c1.08-1.62 0-5 0-5"]
        case .run:
            return ["M21 12a9 9 0 1 1-6.219-8.56"]
        case .search:
            return [Self.circle(11, 11, 8), "m21 21-4.3-4.3"]
        case .send:
            return ["m5 12 7-7 7 7", "M12 19V5"]
        case .shield:
            return ["M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z",
                    "M12 8v4", "M12 16h.01"]
        case .shieldCheck:
            return ["M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z",
                    "m9 12 2 2 4-4"]
        case .spark:
            return ["M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063a2 2 0 0 0-1.437 1.437l-1.582 6.135a.5.5 0 0 1-.963 0z"]
        case .terminal:
            return [Self.polyline([4, 17, 10, 11, 4, 5]), Self.line(12, 19, 20, 19)]
        case .x:
            return ["M18 6 6 18", "m6 6 12 12"]
        case .xCircle:
            return [Self.circle(12, 12, 10), "m15 9-6 6", "m9 9 6 6"]
        }
    }

    /// The icon's outline in a 24×24 box.
    public var cgPath: CGPath { HzIconCache.shared.path(for: self) }

    private static func circle(_ cx: CGFloat, _ cy: CGFloat, _ r: CGFloat) -> String {
        "M\(cx - r) \(cy)A\(r) \(r) 0 1 0 \(cx + r) \(cy)A\(r) \(r) 0 1 0 \(cx - r) \(cy)Z"
    }

    private static func rect(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat) -> String {
        "M\(x + r) \(y)H\(x + w - r)A\(r) \(r) 0 0 1 \(x + w) \(y + r)V\(y + h - r)A\(r) \(r) 0 0 1 \(x + w - r) \(y + h)"
            + "H\(x + r)A\(r) \(r) 0 0 1 \(x) \(y + h - r)V\(y + r)A\(r) \(r) 0 0 1 \(x + r) \(y)Z"
    }

    private static func line(_ x1: CGFloat, _ y1: CGFloat, _ x2: CGFloat, _ y2: CGFloat) -> String {
        "M\(x1) \(y1)L\(x2) \(y2)"
    }

    private static func polyline(_ points: [CGFloat]) -> String {
        stride(from: 0, to: points.count, by: 2).map { i in "\(i == 0 ? "M" : "L")\(points[i]) \(points[i + 1])" }
            .joined()
    }
}

private final class HzIconCache: @unchecked Sendable {
    static let shared = HzIconCache()
    private let lock = NSLock()
    private var paths: [HzIcon: CGPath] = [:]

    func path(for icon: HzIcon) -> CGPath {
        lock.lock()
        defer { lock.unlock() }
        if let path = paths[icon] { return path }
        let path = CGMutablePath()
        for element in icon.elements { HzSVGPath.parse(element, into: path) }
        paths[icon] = path
        return path
    }
}

/// An icon outline in a 24×24 viewBox scaled to the shape's rect.
public struct HzIconShape: Shape {
    public let icon: HzIcon

    public init(_ icon: HzIcon) { self.icon = icon }

    public func path(in rect: CGRect) -> Path {
        let scale = min(rect.width, rect.height) / 24
        let transform = CGAffineTransform(translationX: rect.minX, y: rect.minY).scaledBy(x: scale, y: scale)
        return Path(icon.cgPath).applying(transform)
    }
}

/// A Lucide icon stroked in the current foreground style: 1.75 viewBox units (1.6pt at 22pt), round caps and joins.
public struct HzIconView: View {
    let icon: HzIcon
    let size: CGFloat

    /// `size`: `HzTokens.Size.icon` (22), `.iconSmall` (18) or `.iconXSmall` (16).
    public init(_ icon: HzIcon, size: CGFloat = HzTokens.Size.icon) {
        self.icon = icon
        self.size = size
    }

    public var body: some View {
        HzIconShape(icon)
            .stroke(style: StrokeStyle(lineWidth: HzTokens.Size.strokeWidth * size / 24, lineCap: .round,
                                       lineJoin: .round))
            .frame(width: size, height: size)
            .accessibilityHidden(true)
    }
}
#endif
