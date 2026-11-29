import SwiftUI

extension View {
    /// Paints a CSS surface behind this view in `shape`: `fill` (a colour or `linear-gradient`) with the `box-shadow`
    /// layers `shadows`, CSS order and semantics. Outer layers paint under the fill and only outside the box (a
    /// translucent fill never shows them through); inset layers paint over the fill, inside the box. Takes no layout.
    public func hzBoxShadow<S: InsettableShape>(_ shadows: [HzShadowLayer], fill: HzFill = .none,
                                                in shape: S) -> some View {
        background(HzBoxShadowPaint(shadows: shadows, fill: fill, shape: shape))
    }
}

/// A view painting a fill and CSS `box-shadow` layers in a shape that fills its frame. Its drawing overflows the
/// frame by the outer layers' reach (`HzShadowLayer.outset`).
public struct HzBoxShadowPaint<S: InsettableShape>: View {
    let shadows: [HzShadowLayer]
    let fill: HzFill
    let shape: S

    public init(shadows: [HzShadowLayer], fill: HzFill = .none, shape: S) {
        self.shadows = shadows
        self.fill = fill
        self.shape = shape
    }

    public var body: some View {
        let outset = ceil(shadows.map(\.outset).max() ?? 0)
        Canvas { context, size in
            let box = CGRect(x: outset, y: outset, width: max(0, size.width - 2 * outset),
                             height: max(0, size.height - 2 * outset))
            paint(in: &context, box: box)
        }
        .padding(-outset)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private func paint(in context: inout GraphicsContext, box: CGRect) {
        let boxPath = shape.path(in: box)
        // CSS paints the first listed shadow on top, so each group is drawn last to first.
        for layer in shadows.reversed() where !layer.inset {
            context.drawLayer { outside in
                outside.clip(to: boxPath, options: .inverse)
                outside.drawLayer { blurred in
                    if layer.blur > 0 { blurred.addFilter(.blur(radius: layer.blur / 2)) }
                    let caster = shape.inset(by: -layer.spread).path(in: box)
                        .offsetBy(dx: layer.x, dy: layer.y)
                    blurred.fill(caster, with: .color(layer.color))
                }
            }
        }
        paint(fill, in: &context, path: boxPath, box: box)
        for layer in shadows.reversed() where layer.inset {
            context.drawLayer { inside in
                inside.clip(to: boxPath)
                inside.drawLayer { blurred in
                    if layer.blur > 0 { blurred.addFilter(.blur(radius: layer.blur / 2)) }
                    // The shadow is everything around the box shrunk by the spread and moved by the offset.
                    let reach = layer.blur * 2 + abs(layer.x) + abs(layer.y) + abs(layer.spread) + 2
                    var caster = Path(box.insetBy(dx: -reach, dy: -reach))
                    caster.addPath(shape.inset(by: layer.spread).path(in: box).offsetBy(dx: layer.x, dy: layer.y))
                    blurred.fill(caster, with: .color(layer.color), style: FillStyle(eoFill: true))
                }
            }
        }
    }

    private func paint(_ fill: HzFill, in context: inout GraphicsContext, path: Path, box: CGRect) {
        switch fill {
        case .none:
            break
        case .color(let color):
            context.fill(path, with: .color(color))
        case .gradient(let gradient):
            let line = gradient.line(in: box)
            context.fill(path, with: .linearGradient(gradient.gradient, startPoint: line.start, endPoint: line.end))
        case .layers(let layers):
            for layer in layers.reversed() { paint(layer, in: &context, path: path, box: box) }
        }
    }
}
