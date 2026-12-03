import AppCore
import SwiftUI

/// Hosts the sign-up steps. Phone: one column, the step fills the screen. Mac and iPad width (840 or more): two
/// panes, the live chat on the leading side for the whole sign-up and the step on the trailing side.
/// The flow keeps its own history; Back asks it to go one step.
struct OnboardingView: View {
    @Bindable var model: AppModel
    @State private var draft = SignUpDraft()
    /// Which way the step slides; set to `false` just before a Back so the outgoing step leaves the right way.
    @State private var forward = true
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// Width from which the two-pane layout is used (the Mac window is always at least 820 wide).
    private static let wideWidth: CGFloat = 840
    private static let chatPaneWidth: CGFloat = 380

    var body: some View {
        #if os(macOS)
        NavigationStack {
            layout
                .navigationTitle(windowTitle)
        }
        .frame(minWidth: 820, minHeight: 540)
        #else
        layout
        #endif
    }

    private var layout: some View {
        GeometryReader { proxy in
            let wide: Bool = isWide(width: proxy.size.width)
            stage(wide: wide)
        }
    }

    private func isWide(width: CGFloat) -> Bool {
        #if os(macOS)
        return true
        #else
        return width >= Self.wideWidth
        #endif
    }

    @ViewBuilder private func stage(wide: Bool) -> some View {
        if wide {
            HStack(spacing: 0) {
                WelcomeChatView(roundedBottom: false)
                    .frame(width: Self.chatPaneWidth)
                stepArea(wide: true)
            }
        } else {
            stepArea(wide: false)
        }
    }

    private func stepArea(wide: Bool) -> some View {
        ZStack {
            currentStep
                .id(model.onboarding.step)
                .transition(stepTransition)
        }
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.3), value: model.onboarding.step)
        .onChange(of: model.onboarding.step) { _, _ in forward = true }
        .environment(\.onboardingWide, wide)
        .environment(\.onboardingBack, { goBack() })
        .environment(\.onboardingProgress, progress)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(.background)
        .clipped()
        #if os(iOS)
        .simultaneousGesture(edgeSwipeBack(wide: wide))
        #endif
    }

    private var stepTransition: AnyTransition {
        reduceMotion ? .opacity : .onboardingSlide(forward: forward)
    }

    private var progress: Double? {
        model.onboarding.progress(passkeysSupported: model.account.supportsPasskeys)
    }

    @ViewBuilder private var currentStep: some View {
        switch model.onboarding.step {
        case .welcome: WelcomeView(model: model, draft: draft)
        case .invite: InviteView(model: model, draft: draft)
        case .otherServer: InviteView(model: model, draft: draft, addressMode: true)
        case .name: NameView(model: model, draft: draft)
        case .email: EmailView(model: model, draft: draft)
        case .verifyEmail: VerifyEmailView(model: model, draft: draft)
        case .createPasskey: PasskeyView(model: model)
        case .linkDevice: LinkDeviceView(model: model)
        case .lostDevice: LostDeviceView(model: model)
        case .done: EmptyView()
        }
    }

    // MARK: Back

    /// One step back. The slide direction is set first and the move follows on the next turn, so the step that
    /// leaves is already drawn with the reverse transition.
    private func goBack() {
        guard model.onboarding.step != .welcome else { return }
        forward = false
        Task { @MainActor in
            model.onboarding.back()
        }
    }

    #if os(iOS)
    /// A swipe from the leading edge goes back, as the system back gesture does.
    private func edgeSwipeBack(wide: Bool) -> some Gesture {
        DragGesture(minimumDistance: 20)
            .onEnded { value in
                guard !wide, value.startLocation.x < 24, value.translation.width > 80 else { return }
                goBack()
            }
    }
    #endif

    // MARK: Window title (Mac)

    #if os(macOS)
    private var windowTitle: String {
        switch model.onboarding.step {
        case .welcome: AppBrand.name
        case .invite: String(localized: "Your invite")
        case .otherServer: String(localized: "Your server")
        case .name: String(localized: "What's your name?")
        case .email: String(localized: "Your email")
        case .verifyEmail: String(localized: "Enter the code")
        case .createPasskey: String(localized: "No password")
        case .linkDevice, .lostDevice: String(localized: "Sign in")
        case .done: AppBrand.name
        }
    }
    #endif
}
