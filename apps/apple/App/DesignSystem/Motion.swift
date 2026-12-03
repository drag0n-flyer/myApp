import SwiftUI

/// The app's three timings and the one place that switches motion off. Nothing else in the app sets a duration.
enum Motion {
    /// Icon and colour changes.
    static let quick = Animation.easeOut(duration: 0.12)
    /// Things entering or moving.
    static let standard = Animation.easeOut(duration: 0.2)
    /// Things that pop: reactions, badges, the send button.
    static let spring = Animation.spring(response: 0.3, dampingFraction: 0.7)
    /// Exits are faster than entrances.
    static let exit = Animation.easeOut(duration: 0.12)

    /// UI tests and screenshots stay still.
    static let isUITesting: Bool = ProcessInfo.processInfo.arguments.contains("-uiTesting")

    /// A pop in and out: scale and fade.
    static var pop: AnyTransition { AnyTransition.scale(scale: 0.6).combined(with: .opacity) }
    /// Slides up from the bottom edge and fades.
    static var rise: AnyTransition { AnyTransition.move(edge: .bottom).combined(with: .opacity) }
}

/// Applies an animation for one value, unless Reduce Motion is on or the app runs under UI tests.
private struct MotionModifier<V: Equatable>: ViewModifier {
    let animation: Animation
    let value: V
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var effective: Animation? {
        if reduceMotion || Motion.isUITesting { return nil }
        return animation
    }

    func body(content: Content) -> some View {
        content.animation(effective, value: value)
    }
}

extension View {
    /// `.animation(_, value:)` that is off with Reduce Motion and under UI tests.
    func motion<V: Equatable>(_ animation: Animation, value: V) -> some View {
        modifier(MotionModifier(animation: animation, value: value))
    }
}

/// Pressed state for round and icon buttons: a small shrink while the finger or pointer is down.
struct PressScaleStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.94 : 1)
            .motion(Motion.quick, value: configuration.isPressed)
    }
}

/// A light touch from the phone when `trigger` becomes true. iPhone only: the Mac has no haptics.
private struct TickOnTrue: ViewModifier {
    let feedback: SensoryFeedback
    let trigger: Bool

    func body(content: Content) -> some View {
        #if os(iOS)
        content.sensoryFeedback(feedback, trigger: trigger) { _, now in now }
        #else
        content
        #endif
    }
}

/// A light touch from the phone whenever `trigger` changes. iPhone only.
private struct TickOnChange<V: Equatable>: ViewModifier {
    let feedback: SensoryFeedback
    let trigger: V

    func body(content: Content) -> some View {
        #if os(iOS)
        content.sensoryFeedback(feedback, trigger: trigger)
        #else
        content
        #endif
    }
}

extension View {
    /// Haptic when `condition` turns true (iPhone only).
    func tickWhen(_ condition: Bool, _ feedback: SensoryFeedback = .impact(weight: .light)) -> some View {
        modifier(TickOnTrue(feedback: feedback, trigger: condition))
    }

    /// Haptic whenever `value` changes (iPhone only).
    func tickOnChange<V: Equatable>(of value: V, _ feedback: SensoryFeedback = .impact(weight: .light)) -> some View {
        modifier(TickOnChange(feedback: feedback, trigger: value))
    }
}
