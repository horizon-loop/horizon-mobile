#if os(macOS)
import HorizonCore
import SwiftUI

extension View {
    /// The web's `hz-ai-ring`: a 1px AI-gradient ring (`110deg, ai-1, ai-2 55%, ai-3`) at 80 % just inside `shape`,
    /// over the view, marking an AI-active tray without flattening its own background. Takes no clicks.
    public func hzAIRing<S: InsettableShape>(_ visible: Bool = true, in shape: S) -> some View {
        modifier(HzThemed { theme, content in
            content.overlay {
                if visible {
                    GeometryReader { proxy in
                        let line = theme.aiGradient.line(in: CGRect(origin: .zero, size: proxy.size))
                        shape.strokeBorder(LinearGradient(gradient: theme.aiGradient.gradient,
                                                          startPoint: UnitPoint(x: line.start.x / max(proxy.size.width, 1),
                                                                                y: line.start.y / max(proxy.size.height, 1)),
                                                          endPoint: UnitPoint(x: line.end.x / max(proxy.size.width, 1),
                                                                              y: line.end.y / max(proxy.size.height, 1))),
                                           lineWidth: 1)
                    }
                    .opacity(0.8)
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
                }
            }
        })
    }
}
#endif
