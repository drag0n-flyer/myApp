import Foundation

@MainActor
public final class SampleAccountService: AccountService {
    public static let sampleEmailCode = "123456"
    public static let sampleInviteCode = "BETA-2026"
    public static let sampleLinkText = "https://home.example.org/link/sample#7Q2K9"

    private let takenNames: Set<String> = ["riya", "admin"]
    public private(set) var lastEmailSentTo: String?
    /// The name given to `startSignUp`.
    public private(set) var displayName: String?
    /// True once `finishSignUp` registered a passkey; `finishSignUpWithEmailCode` leaves it false.
    public private(set) var passkeyRegistered = false
    private var deviceList: [DeviceInfo]

    public let defaultServer: ServerPolicy
    public private(set) var currentServer: ServerPolicy?
    public private(set) var isSignedIn = false
    public var supportsPasskeys: Bool { true }

    /// `requiresInvite` false: a default server with invites turned off (UI tests: `-openServer`).
    public init(platform: DevicePlatform = .iPhone, requiresInvite: Bool = true) {
        defaultServer = ServerPolicy(defaultPreference: .auto, maximum: .high, defaultIPHiding: .nonContacts,
                                     requiresInvite: requiresInvite, host: "home.example.org")
        let now = Date()
        switch platform {
        case .mac:
            deviceList = [
                DeviceInfo(id: "this", name: "This Mac", platform: .mac, lastActive: now, isThisDevice: true),
                DeviceInfo(id: "iphone", name: "iPhone", platform: .iPhone, lastActive: now.addingTimeInterval(-3600), isThisDevice: false),
            ]
        case .android:
            deviceList = [
                DeviceInfo(id: "this", name: "This phone", platform: .android, lastActive: now, isThisDevice: true),
                DeviceInfo(id: "iphone", name: "iPhone", platform: .iPhone, lastActive: now.addingTimeInterval(-3600), isThisDevice: false),
            ]
        case .iPhone:
            deviceList = [
                DeviceInfo(id: "this", name: "This iPhone", platform: .iPhone, lastActive: now, isThisDevice: true),
                DeviceInfo(id: "mac", name: "MacBook", platform: .mac, lastActive: now.addingTimeInterval(-3600), isThisDevice: false),
            ]
        }
    }

    public func connect(host: String) async throws(AccountError) -> ServerPolicy {
        // A host starting with "open." stands in for another server that has invites turned off.
        if host.hasPrefix("open.") {
            let open = ServerPolicy(defaultPreference: .auto, maximum: .high, defaultIPHiding: .nonContacts,
                                    requiresInvite: false, host: host)
            currentServer = open
            return open
        }
        currentServer = defaultServer
        return defaultServer
    }

    public func checkUsername(_ name: String) async -> UsernameCheck {
        guard UsernameCheck.isValid(name) else { return .invalid }
        return takenNames.contains(name) ? .taken : .available
    }

    public func redeemInvite(code: String) async throws(AccountError) -> Bool {
        guard code == Self.sampleInviteCode else { throw .inviteInvalid }
        return true
    }

    public func startSignUp(displayName: String, username: String, email: String) async throws(AccountError) {
        guard UsernameCheck.isValid(username) else { throw .invalidUsername }
        guard !takenNames.contains(username) else { throw .usernameTaken }
        guard email.contains("@"), email.contains(".") else { throw .invalidEmail }
        lastEmailSentTo = email
        self.displayName = displayName
    }

    public func verifyEmail(code: String) async throws(AccountError) {
        guard code == Self.sampleEmailCode else { throw .codeInvalid }
    }

    public func finishSignUp() async throws(AccountError) {
        passkeyRegistered = true
        isSignedIn = true
    }

    public func finishSignUpWithEmailCode() async throws(AccountError) { isSignedIn = true }

    public func signInWithPasskey() async throws(AccountError) { isSignedIn = true }

    public func sendRecoveryCode(to email: String) async throws(AccountError) {
        guard email.contains("@") else { throw .invalidEmail }
        lastEmailSentTo = email
    }

    public func recover(email: String, code: String) async throws(AccountError) {
        guard code == Self.sampleEmailCode else { throw .codeInvalid }
        isSignedIn = true
    }

    public func addPasskey() async throws(AccountError) {}

    public var linkSavePending: Bool { false }

    public func makeLinkCode() async throws(AccountError) -> LinkCode {
        LinkCode(qrText: Self.sampleLinkText, expiresAt: Date().addingTimeInterval(300))
    }

    public func waitForLinkApproval() async throws(AccountError) -> LinkedResult {
        isSignedIn = true
        return LinkedResult(contactsCopied: true)
    }

    public func linkRequest(qrText: String) async throws(AccountError) -> LinkRequest {
        guard let url = URL(string: qrText), url.path.hasPrefix("/link/") else { throw .linkExpired }
        guard url.host == defaultServer.host else { throw .wrongServer }
        return LinkRequest(qrText: qrText, deviceName: "New Mac", platform: .mac, requestedAt: Date())
    }

    public func approveLink(_ request: LinkRequest) async throws(AccountError) -> LinkApproval {
        deviceList.append(DeviceInfo(id: UUID().uuidString, name: request.deviceName, platform: request.platform,
                                     lastActive: Date(), isThisDevice: false))
        return LinkApproval(snapshotSent: true)
    }

    public func devices() async throws(AccountError) -> [DeviceInfo] { deviceList }

    public func removeDevice(id: String) async throws(AccountError) {
        deviceList.removeAll { $0.id == id && !$0.isThisDevice }
    }

    public func deleteAccount() async throws(AccountError) {
        signOutLocally()
    }

    public func signOutLocally() {
        isSignedIn = false
        currentServer = nil
    }
}
