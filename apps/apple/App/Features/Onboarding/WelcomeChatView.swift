import AppCore
import SwiftUI

/// The welcome picture: a short conversation drawn by the app's own message bubble (`MessageBubbleView`) with
/// sample messages. It plays once, holds, and repeats about every 10 seconds. With Reduce Motion on it shows the
/// final state and never moves. Hidden from VoiceOver: it is decoration.
struct WelcomeChatView: View {
    /// Rounded bottom corners (the phone's welcome screen); the Mac pane is a plain rectangle.
    var roundedBottom = true
    /// The phone repeats about every 10 seconds; the Mac pane plays once and holds (no loop beside a form).
    var loops = true

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase
    @State private var shown = 0
    @State private var read = false
    @State private var hearted = false
    @State private var calling = false

    private enum Beat {
        case pop(Int), read, heart, callIn, callOut, clear
    }

    /// Seconds from the start of a round, and what happens then (mockup 12).
    private static let schedule: [(Double, Beat)] = [
        (0.3, .pop(1)), (1.6, .pop(2)), (3.4, .pop(3)), (3.8, .read), (5.2, .pop(4)),
        (6.4, .heart), (7.2, .callIn), (9.2, .callOut), (9.5, .clear),
    ]
    private static let roundLength = 10.0

    private static let sentAt: Date = Calendar.current.date(bySettingHour: 18, minute: 2, second: 0, of: Date()) ?? Date()

    var body: some View {
        ZStack(alignment: .top) {
            placedConversation
            callPill
        }
        .padding(.horizontal, roundedBottom ? 0 : 16)
        .padding(.bottom, 18)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { wallpaper }
        .clipped()
        .accessibilityHidden(true)
        .allowsHitTesting(false)
        .task(id: scenePhase == .active) { await play() }
    }

    private var wallpaper: some View {
        UnevenRoundedRectangle(bottomLeadingRadius: roundedBottom ? 32 : 0,
                               bottomTrailingRadius: roundedBottom ? 32 : 0, style: .continuous)
            .fill(AppColor.chatWallpaper)
            .ignoresSafeArea(edges: .top)
    }

    // MARK: Messages

    /// Phone: drawn a little larger, with 16 pt side margins after scaling, and sitting about 65% down the free
    /// space instead of glued to the bottom. The Mac pane keeps the conversation at the bottom, unscaled.
    private static let phoneScale: CGFloat = 1.06

    @ViewBuilder private var placedConversation: some View {
        if roundedBottom {
            WeightedBottomLayout(topShare: 0.65) {
                conversationRows
                    .containerRelativeFrame(.horizontal) { width, _ in (width - 32) / Self.phoneScale }
                    .scaleEffect(Self.phoneScale, anchor: .bottom)
            }
        } else {
            VStack(spacing: 0) {
                Spacer(minLength: 0)
                conversationRows
            }
        }
    }

    private var conversationRows: some View {
        VStack(spacing: 7) {
            row(incoming, number: 1, mine: false)
            row(outgoing, number: 2, mine: true)
            row(voice, number: 3, mine: false, playable: true)
            row(reply, number: 4, mine: true)
        }
    }

    private var incoming: Message {
        Message(id: "welcome-1", senderID: "maya", sentAt: Self.sentAt, content: .text("Landed! ✈️"),
                status: .read, replyToID: nil, reactions: [])
    }

    private var outgoing: Message {
        Message(id: "welcome-2", senderID: "me", sentAt: Self.sentAt, content: .text("Finally 🎉 Call you in 5?"),
                status: read ? .read : .delivered, replyToID: nil, reactions: [])
    }

    private var voice: Message {
        Message(id: "welcome-3", senderID: "maya", sentAt: Self.sentAt, content: .voice(duration: 7),
                status: .read, replyToID: nil, reactions: hearted ? ["❤️"] : [])
    }

    private var reply: Message {
        Message(id: "welcome-4", senderID: "me", sentAt: Self.sentAt.addingTimeInterval(60),
                content: .text("😂 on my way"), status: read ? .read : .delivered, replyToID: nil, reactions: [])
    }

    private func row(_ message: Message, number: Int, mine: Bool, playable: Bool = false) -> some View {
        let state: MediaBubbleState = playable ? .ready(URL(fileURLWithPath: "/dev/null")) : .notDownloaded
        let visible: Bool = shown >= number
        let anchor: UnitPoint = mine ? .bottomTrailing : .bottomLeading
        return MessageBubbleView(message: message, isMine: mine, reply: nil, replySenderName: { _ in "" },
                                 mediaState: state, download: {}, canDownload: false)
            .frame(maxWidth: .infinity)
            .opacity(visible ? 1 : 0)
            .offset(y: visible ? 0 : 14)
            .scaleEffect(visible ? 1 : 0.96, anchor: anchor)
    }

    // MARK: Call pill

    private var callPill: some View {
        HStack(spacing: 12) {
            Text(verbatim: "Maya is calling")
                .font(.subheadline.weight(.semibold))
            Image(systemName: "phone.fill")
                .font(.footnote.weight(.bold))
                .foregroundStyle(.white)
                .frame(width: 30, height: 30)
                .background(AppColor.accent, in: Circle())
        }
        .padding(.leading, 14)
        .padding(.trailing, 7)
        .padding(.vertical, 7)
        .background(.background, in: Capsule())
        .shadow(color: Color.black.opacity(0.14), radius: 7, y: 3)
        .padding(.top, 12)
        .offset(y: calling ? 0 : -140)
    }

    // MARK: Animation

    private func play() async {
        // Under UI tests the picture is final and still: an endless animation would keep the app from settling.
        let underTest = ProcessInfo.processInfo.arguments.contains("-uiTesting")
        if reduceMotion || underTest {
            shown = 4
            read = true
            hearted = true
            return
        }
        guard scenePhase == .active else { return }
        repeat {
            await playRound()
        } while loops && !Task.isCancelled
    }

    private func playRound() async {
        var elapsed = 0.0
        for (time, beat) in Self.schedule {
            if !loops, case .callOut = beat { return }   // hold the finished conversation
            try? await Task.sleep(for: .seconds(time - elapsed))
            if Task.isCancelled { return }
            elapsed = time
            apply(beat)
        }
        try? await Task.sleep(for: .seconds(Self.roundLength - elapsed))
    }

    private func apply(_ beat: Beat) {
        let spring: Animation = .spring(response: 0.5, dampingFraction: 0.78)
        switch beat {
        case .pop(let n): withAnimation(spring) { shown = n }
        case .read: withAnimation(.easeInOut(duration: 0.3)) { read = true }
        case .heart: withAnimation(spring) { hearted = true }
        case .callIn: withAnimation(spring) { calling = true }
        case .callOut: withAnimation(.easeIn(duration: 0.35)) { calling = false }
        case .clear:
            withAnimation(.easeOut(duration: 0.4)) {
                shown = 0
                read = false
                hearted = false
            }
        }
    }
}

/// Puts its one child `topShare` of the way down the free vertical space (the rest is below it). When the
/// child does not fit it is bottom-aligned and clipped from the top, so its last line is never cut.
private struct WeightedBottomLayout: Layout {
    let topShare: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        CGSize(width: proposal.width ?? 0, height: proposal.height ?? 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard let child = subviews.first else { return }
        let size: CGSize = child.sizeThatFits(ProposedViewSize(width: bounds.width, height: nil))
        let free: CGFloat = bounds.height - size.height
        let y: CGFloat = bounds.minY + (free > 0 ? free * topShare : free)
        let x: CGFloat = bounds.midX - size.width / 2
        child.place(at: CGPoint(x: x, y: y), anchor: .topLeading, proposal: ProposedViewSize(size))
    }
}
