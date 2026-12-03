public enum DevicePlatform: Sendable {
    case iPhone, mac, android

    /// SF Symbol for this kind of device. SF Symbols has no Android symbol, so Android uses a generic phone.
    public var symbolName: String {
        switch self {
        case .iPhone: "iphone"
        case .mac: "laptopcomputer"
        case .android: "candybarphone"
        }
    }
}

public enum ServerChoice: Equatable, Sendable {
    case defaultServer
    case invite(InviteLink)
    case address(String)
}

public enum OnboardingStep: Equatable, Sendable {
    case welcome, invite, otherServer, name, email, verifyEmail, createPasskey, done
    case linkDevice, lostDevice
}

/// Welcome and sign-up steps: welcome, invite (only when needed), name, email, code, passkey (only when
/// supported). The iPhone and the Mac can both create an account or link to an existing one (UI design §6.8).
/// Android has its own app, so it never creates an account here.
public struct OnboardingFlow: Sendable {
    public let platform: DevicePlatform
    public private(set) var step: OnboardingStep = .welcome
    public private(set) var server: ServerChoice?
    private var history: [OnboardingStep] = []

    public init(platform: DevicePlatform) {
        self.platform = platform
    }

    public var canCreateAccount: Bool { platform == .iPhone || platform == .mac }

    /// `requiresInvite` is the default server's policy. A server already known from an invite link skips the
    /// invite step whatever the policy says.
    public mutating func getStarted(requiresInvite: Bool) {
        guard step == .welcome, canCreateAccount else { return }
        if case .invite = server { go(.name); return }
        go(requiresInvite ? .invite : .name)
    }

    /// "Other server" on the welcome screen: the invite screen in address mode.
    public mutating func chooseOtherServer() {
        guard step == .welcome, canCreateAccount else { return }
        go(.otherServer)
    }

    /// The server and its invite are known and checked (from the welcome screen when an invite link opened
    /// the app, or from the invite or other-server step), or the typed server needs no invite: on to the name.
    public mutating func acceptInvite(_ choice: ServerChoice) {
        guard canCreateAccount, step == .welcome || step == .invite || step == .otherServer else { return }
        server = choice
        go(.name)
    }

    public mutating func alreadyHaveAccount() {
        guard step == .welcome else { return }
        go(.linkDevice)
    }

    public mutating func noOldDevice() {
        guard step == .linkDevice, canCreateAccount else { return }
        go(.lostDevice)
    }

    public mutating func nameConfirmed() { advance(from: .name, to: .email) }
    public mutating func accountSubmitted() { advance(from: .email, to: .verifyEmail) }

    /// `passkeysSupported` is `AccountService.supportsPasskeys`. Without passkeys the sign-up was finished
    /// with the email code, so the passkey step is skipped.
    public mutating func emailVerified(passkeysSupported: Bool = true) {
        advance(from: .verifyEmail, to: passkeysSupported ? .createPasskey : .done)
    }

    public mutating func passkeyCreated() { advance(from: .createPasskey, to: .done) }

    public mutating func linked() {
        guard step == .linkDevice || step == .lostDevice else { return }
        go(.done)
    }

    /// Signed back in without the old device.
    public mutating func recovered() {
        guard step == .lostDevice else { return }
        go(.done)
    }

    /// "Username taken" came back from the sign-up call: return to the name step.
    public mutating func usernameTaken() {
        guard step == .email || step == .verifyEmail else { return }
        rewind(to: .name)
    }

    /// "Change" under the code field: back to the email step (the view keeps the address).
    public mutating func changeEmail() {
        guard step == .verifyEmail else { return }
        rewind(to: .email)
    }

    /// The sign-up expired on the server: back to the email step (the view keeps the fields).
    public mutating func startSignUpAgain() {
        guard step == .verifyEmail || step == .createPasskey else { return }
        rewind(to: .email)
    }

    /// One step back. The passkey step goes to the email, never to the code step: the code was used up.
    /// Back at the welcome screen forgets the chosen server and invite.
    public mutating func back() {
        guard step != .done else { return }
        if step == .createPasskey {
            rewind(to: .email)
        } else if let previous = history.popLast() {
            step = previous
        }
        if step == .welcome { server = nil }
    }

    /// How far along the sign-up is, 0...1: this step's place over the steps on this person's path.
    /// `nil` outside the sign-up steps (no bar on the welcome and sign-in screens).
    public func progress(passkeysSupported: Bool) -> Double? {
        var path: [OnboardingStep] = []
        if step == .otherServer || history.contains(.otherServer) {
            path.append(.otherServer)
        } else if step == .invite || history.contains(.invite) {
            path.append(.invite)
        }
        path += [.name, .email, .verifyEmail]
        if passkeysSupported { path.append(.createPasskey) }
        guard let i = path.firstIndex(of: step) else { return nil }
        return Double(i + 1) / Double(path.count)
    }

    private mutating func rewind(to target: OnboardingStep) {
        guard let i = history.lastIndex(of: target) else { return }
        history.removeSubrange(i...)
        step = target
    }

    private mutating func advance(from expected: OnboardingStep, to next: OnboardingStep) {
        guard step == expected else { return }
        go(next)
    }

    private mutating func go(_ next: OnboardingStep) {
        history.append(step)
        step = next
    }
}
