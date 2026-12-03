import SwiftUI

/// Six cells drawn over one hidden text field: number pad, one-time-code autofill, and a pasted six-digit code
/// fills them all. The sixth digit calls `onComplete`; there is no button.
struct CodeEntryView: View {
    @Binding var code: String
    /// Counts up for every wrong code: the row shakes once (not with Reduce Motion) and, on the phone, taps.
    let shakes: Int
    let identifier: String
    let onComplete: () -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.onboardingWide) private var wide
    @FocusState private var focused: Bool

    private static let length = 6

    private var cellHeight: CGFloat { wide ? 44 : 60 }
    private var cellWidth: CGFloat? { wide ? 40 : nil }

    var body: some View {
        ZStack {
            cells
            hiddenField
        }
        .modifier(ShakeEffect(shakes: reduceMotion ? 0 : shakes))
        .animation(reduceMotion ? nil : .linear(duration: 0.4), value: shakes)
        #if os(iOS)
        .sensoryFeedback(.error, trigger: shakes)
        #endif
        .task {
            try? await Task.sleep(for: .milliseconds(250))
            focused = true
        }
    }

    private var cells: some View {
        HStack(spacing: 8) {
            ForEach(0..<Self.length, id: \.self) { index in
                cell(index)
            }
        }
        .frame(maxWidth: wide ? 320 : .infinity)
        .accessibilityHidden(true)
    }

    private func cell(_ index: Int) -> some View {
        let digits: [Character] = Array(code)
        let text: String = index < digits.count ? String(digits[index]) : ""
        let active: Bool = focused && index == min(digits.count, Self.length - 1)
        return Text(verbatim: text)
            .font(.title.weight(.semibold).monospacedDigit())
            .frame(width: cellWidth, height: cellHeight)
            .frame(maxWidth: .infinity)
            .background(AppColor.surfaceRaised, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(AppColor.accent, lineWidth: active ? 2 : 0)
            }
    }

    private var hiddenField: some View {
        TextField("Code", text: $code)
            .modifier(CodeFieldTraits())
            .focused($focused)
            .opacity(0.011)
            .frame(maxWidth: wide ? 320 : .infinity)
            .frame(height: cellHeight)
            .accessibilityLabel(Text("Code"))
            .accessibilityIdentifier(identifier)
            .onChange(of: code) { _, new in
                let digits = String(new.filter { $0.isASCII && $0.isNumber }.prefix(Self.length))
                if digits != new {
                    code = digits   // runs this again with the cleaned text
                } else if digits.count == Self.length {
                    onComplete()
                }
            }
    }
}

private struct CodeFieldTraits: ViewModifier {
    func body(content: Content) -> some View {
        content
            .textContentType(.oneTimeCode)
            .autocorrectionDisabled()
            #if os(iOS)
            .keyboardType(.numberPad)
            #endif
    }
}

/// A short side-to-side shake each time `shakes` goes up.
struct ShakeEffect: GeometryEffect {
    var value: CGFloat
    var animatableData: CGFloat {
        get { value }
        set { value = newValue }
    }

    init(shakes: Int) { value = CGFloat(shakes) }

    func effectValue(size: CGSize) -> ProjectionTransform {
        // `animatableData` runs from n to n+1 during one shake; the sine makes three swings that end at rest.
        let progress = value - value.rounded(.down)
        let offset = 9 * sin(progress * .pi * 6)
        return ProjectionTransform(CGAffineTransform(translationX: offset, y: 0))
    }
}
