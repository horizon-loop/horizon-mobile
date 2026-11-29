#if os(iOS)
import SwiftUI

extension View {
    /// Paints `depth` behind this view in `shape`: outer drops, a 1pt ring outside the shape, the fill (2 or 3 stop
    /// gradient, inset shadows applied), a 1pt ring inside and a 1pt lit top edge. CSS box-shadow semantics: a drop's
    /// `blur` is the CSS blur radius (2σ), so the SwiftUI shadow radius is `blur / 2`.
    public func hzDepth<S: InsettableShape>(_ depth: HzDepth, in shape: S) -> some View {
        background(HzDepthPaint(depth: depth, shape: shape))
    }
}

/// A view painting a depth recipe in a shape, sized by its container.
public struct HzDepthPaint<S: InsettableShape>: View {
    let depth: HzDepth
    let shape: S

    public init(depth: HzDepth, shape: S) {
        self.depth = depth
        self.shape = shape
    }

    public var body: some View {
        ZStack {
            // CSS paints the first listed shadow on top; the drops are listed last, so they go at the bottom.
            ForEach(Array(depth.drops.enumerated().reversed()), id: \.offset) { _, drop in
                shape.fill(fill).shadow(color: drop.color, radius: drop.blur / 2, x: drop.x, y: drop.y)
            }
            if let ring = depth.ring {
                shape.inset(by: -1).strokeBorder(ring, lineWidth: 1)
            }
            shape.fill(innerShadowed)
            if let innerRing = depth.innerRing {
                shape.strokeBorder(innerRing, lineWidth: 1)
            }
            if let lit = depth.litEdge {
                // inset 0 1px 0: the shape minus itself moved down 1pt, a sliver that thins out along the sides.
                ZStack {
                    shape.fill(lit)
                    shape.offset(y: 1).fill(Color.black).blendMode(.destinationOut)
                }
                .compositingGroup()
                .clipShape(shape)
            }
        }
        .allowsHitTesting(false)
    }

    private var fill: AnyShapeStyle {
        if depth.fill.count == 1 { return AnyShapeStyle(depth.fill[0]) }
        let stops = zip(depth.fill, depth.stops).map { Gradient.Stop(color: $0, location: $1) }
        return AnyShapeStyle(LinearGradient(stops: stops, startPoint: depth.horizontal ? .leading : .top,
                                            endPoint: depth.horizontal ? .trailing : .bottom))
    }

    private var innerShadowed: AnyShapeStyle {
        depth.inner.reduce(fill) { style, s in
            AnyShapeStyle(style.shadow(.inner(color: s.color, radius: s.blur / 2, x: s.x, y: s.y)))
        }
    }
}

/// A container painting an `HzDepth` behind its content in a shape.
public struct HzSurface<S: InsettableShape, Content: View>: View {
    let depth: HzDepth
    let shape: S
    let content: Content

    public init(_ depth: HzDepth, in shape: S, @ViewBuilder content: () -> Content) {
        self.depth = depth
        self.shape = shape
        self.content = content()
    }

    public var body: some View {
        content.hzDepth(depth, in: shape)
    }
}
#endif
