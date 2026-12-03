import Observation
import SwiftUI

// Small live pieces of the chat screen: the typing bubble and the floating date. None of them is read by
// `ChatView.body`, so what they change redraws only themselves, never the message list.

// MARK: - Typing bubble

/// An incoming bubble with three dots, in the list after the newest message while the other person types.
/// It grows in from the tail and shrinks out. With Reduce Motion or UI tests the dots stay still.
struct TypingBubbleRow: View {
    let isTyping: Bool

    var body: some View {
        HStack(spacing: 0) {
            if isTyping {
                TypingBubble()
                    .transition(.scale(scale: 0.4, anchor: .bottomLeading).combined(with: .opacity))
                    .padding(.top, 6)
            }
            Spacer(minLength: 0)
        }
        .padding(.leading, 0)
        .motion(Motion.spring, value: isTyping)
    }
}

private struct TypingBubble: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.layoutDirection) private var layoutDirection
    @State private var up = false

    private var animates: Bool { !reduceMotion && !Motion.isUITesting }

    var body: some View {
        HStack(spacing: 5) {
            ForEach(0..<3, id: \.self) { index in
                Circle()
                    .fill(AppColor.textSecondary)
                    .frame(width: 7, height: 7)
                    .scaleEffect(animates && up ? 1 : 0.65)
                    .opacity(animates && up ? 1 : 0.55)
                    .animation(animates ? Animation.easeInOut(duration: 0.5).repeatForever(autoreverses: true).delay(Double(index) * 0.16) : nil,
                               value: up)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 13)
        .background(AppColor.bubbleIn, in: BubbleShape(tail: true, tailOnRight: layoutDirection == .rightToLeft))
        .onAppear { if animates { up = true } }
        .onDisappear { up = false }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("typing…"))
        .accessibilityIdentifier("chat.typingBubble")
    }
}

// MARK: - Floating date

/// Which day the top of the chat is on, and whether the floating date shows. The rows report their edges
/// (they appear and disappear a few times a second at most, never per frame); state changes only when a value
/// does, and only this object's own overlay reads it.
@MainActor @Observable
final class DatePillState {
    private(set) var day: Date?
    private(set) var visible = false
    @ObservationIgnored private var shown: [String: Date] = [:]
    @ObservationIgnored private var headers: Set<Date> = []
    @ObservationIgnored private var quietUntil = Date.distantPast
    @ObservationIgnored private var hideTask: Task<Void, Never>?

    /// The first moments after the list is built are layout, not scrolling: the pill stays away.
    func quiet(for seconds: Double = 1.2) {
        quietUntil = Date().addingTimeInterval(seconds)
        hideNow()
    }

    func messageAppeared(_ id: String, at date: Date) { shown[id] = date; update() }
    func messageDisappeared(_ id: String) { shown[id] = nil; update() }
    func headerAppeared(_ day: Date) { headers.insert(day); update() }
    func headerDisappeared(_ day: Date) { headers.remove(day); update() }

    private func update() {
        guard !Motion.isUITesting, Date() >= quietUntil, let top = shown.values.min() else { return }
        let topDay = Calendar.current.startOfDay(for: top)
        if day != topDay { day = topDay }
        // The day's own header is on screen: the floating one would say the same thing twice.
        if headers.contains(topDay) { hideNow(); return }
        if !visible { visible = true }
        hideTask?.cancel()
        hideTask = Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(1400))
            guard !Task.isCancelled else { return }
            self?.hideNow()
        }
    }

    private func hideNow() {
        hideTask?.cancel()
        hideTask = nil
        if visible { visible = false }
    }
}

/// The floating date at the top of the list. It never takes touches.
struct DatePillOverlay: View {
    let state: DatePillState
    let title: (Date) -> String

    var body: some View {
        ZStack {
            if state.visible, let day = state.day {
                Text(title(day))
                    .font(.caption.weight(.medium))
                    .foregroundStyle(AppColor.textSecondary)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 4)
                    .background(.regularMaterial, in: Capsule())
                    .shadow(color: .black.opacity(0.12), radius: 2, y: 1)
                    .transition(.opacity.combined(with: .scale(scale: 0.9)))
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .padding(.top, 8)
        .motion(Motion.standard, value: state.visible)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

// MARK: - Photo zoom

private struct MediaZoomNamespaceKey: EnvironmentKey {
    static let defaultValue: Namespace.ID? = nil
}

extension EnvironmentValues {
    /// The namespace a photo thumbnail and the viewer share, so the viewer opens out of the thumbnail (iOS 18+).
    var mediaZoomNamespace: Namespace.ID? {
        get { self[MediaZoomNamespaceKey.self] }
        set { self[MediaZoomNamespaceKey.self] = newValue }
    }
}

#if os(iOS)
private struct ZoomSource: ViewModifier {
    let id: String
    @Environment(\.mediaZoomNamespace) private var namespace

    @ViewBuilder func body(content: Content) -> some View {
        if #available(iOS 18.0, *), let namespace {
            content.matchedTransitionSource(id: id, in: namespace)
        } else {
            content
        }
    }
}

private struct ZoomDestination: ViewModifier {
    let id: String
    let namespace: Namespace.ID?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @ViewBuilder func body(content: Content) -> some View {
        if #available(iOS 18.0, *), let namespace, !reduceMotion, !Motion.isUITesting {
            content.navigationTransition(.zoom(sourceID: id, in: namespace))
        } else {
            content
        }
    }
}
#endif

extension View {
    /// Marks a photo thumbnail as where the viewer opens from. iOS 18 and later; plain before, and on the Mac.
    func mediaZoomSource(id: String) -> some View {
        #if os(iOS)
        modifier(ZoomSource(id: id))
        #else
        self
        #endif
    }

    /// The viewer opens out of the thumbnail with this ID.
    func mediaZoomDestination(id: String?, in namespace: Namespace.ID?) -> some View {
        #if os(iOS)
        modifier(ZoomDestination(id: id ?? "", namespace: id == nil ? nil : namespace))
        #else
        self
        #endif
    }
}
