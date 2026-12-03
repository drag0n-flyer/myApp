import SwiftUI

/// Mac pointer hover. Nothing on iPhone.
private struct HoverHighlight: ViewModifier {
    let cornerRadius: CGFloat
    @State private var hovering = false

    func body(content: Content) -> some View {
        content
            .background(
                RoundedRectangle(cornerRadius: cornerRadius)
                    .fill(Color.primary.opacity(hovering ? 0.06 : 0))
                    .padding(.horizontal, -8)
            )
            .onHover { hovering = $0 }
            .motion(Motion.quick, value: hovering)
    }
}

extension View {
    /// A soft highlight while the Mac pointer is over the view (list rows). No effect on iPhone.
    func hoverHighlight(cornerRadius: CGFloat = 10) -> some View {
        #if os(macOS)
        modifier(HoverHighlight(cornerRadius: cornerRadius))
        #else
        self
        #endif
    }
}
