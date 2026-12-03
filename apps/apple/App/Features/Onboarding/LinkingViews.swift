import AppCore
import CoreImage.CIFilterBuiltins
import SwiftUI

/// "Sign in" on a new device: the linking QR code in a card, then the path on the old device as three chips
/// (UI design §6.8). No linking logic changed from the 2026-11-19 screen.
struct LinkDeviceView: View {
    let model: AppModel
    @State private var qrText = ""
    @State private var error: AccountError?
    @State private var host = ""
    @State private var attempt = 0
    @State private var askingServer = false
    @State private var newHost = ""
    /// Signed in, but the contact list was not imported; the person is told before moving on.
    @State private var contactsNotCopied = false

    /// "Server: %@" appears only when the server is not the default.
    private var usesOtherServer: Bool { !host.isEmpty && host != model.account.defaultServer.host }

    var body: some View {
        OnboardingStepLayout(title: "Sign in", centered: true) {
            VStack(spacing: 16) {
                qrCard
                path
                statusLine
                if usesOtherServer { serverRow }
            }
            .frame(maxWidth: .infinity)
        } primary: {
            primaryButton
        } secondary: {
            if model.onboarding.canCreateAccount {
                OnboardingTextButton(title: "I don't have my other device", identifier: "link.nodevice") {
                    model.onboarding.noOldDevice()
                }
            }
        }
        .task(id: attempt) { await run() }
        .alert("Your contacts weren't copied", isPresented: $contactsNotCopied) {
            Button("OK", role: .cancel) { model.onboarding.linked() }
        } message: {
            Text("This device is linked, but it starts without your contacts.")
        }
        .alert("Server address", isPresented: $askingServer) {
            TextField("chat.example.org", text: $newHost)
            Button("Continue") { changeServer() }
            Button("Cancel", role: .cancel) {}
        }
    }

    // MARK: Pieces

    private var qrCard: some View {
        QRCodeView(text: qrText)
            .frame(width: 190, height: 190)
            .padding(16)
            .background(AppColor.surfaceRaised, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(AppColor.divider, lineWidth: 1)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text("Linking QR code"))
            .accessibilityIdentifier("link.qr")
    }

    /// "On your other device  Settings > Linked devices > Link a device".
    private var path: some View {
        ViewThatFits(in: .horizontal) {
            VStack(spacing: 8) {
                Text("On your other device").foregroundStyle(AppColor.textSecondary)
                chipRow
            }
            VStack(spacing: 8) {
                Text("On your other device").foregroundStyle(AppColor.textSecondary)
                chip("Settings")
                chip("Linked devices")
                chip("Link a device")
            }
        }
        .font(.footnote)
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("link.path")
    }

    private var chipRow: some View {
        HStack(spacing: 6) {
            chip("Settings")
            arrow
            chip("Linked devices")
            arrow
            chip("Link a device")
        }
    }

    private var arrow: some View {
        Image(systemName: "chevron.forward")
            .font(.caption2.weight(.semibold))
            .foregroundStyle(AppColor.textSecondary)
            .accessibilityHidden(true)
    }

    private func chip(_ title: LocalizedStringKey) -> some View {
        Text(title)
            .fontWeight(.semibold)
            .padding(.horizontal, 9)
            .padding(.vertical, 5)
            .background(AppColor.surfaceRaised, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            .fixedSize()
    }

    /// Only while waiting for the code or for the other device, or when something went wrong.
    @ViewBuilder private var statusLine: some View {
        if error != nil {
            AccountErrorText(error: error)
        } else if qrText.isEmpty || !model.isSampleData {
            ProgressView().controlSize(.small).accessibilityIdentifier("link.waiting")
        }
    }

    private var serverRow: some View {
        HStack {
            Label {
                Text("Server: \(host)")
            } icon: {
                Image(systemName: "server.rack")
            }
            .font(.footnote)
            .foregroundStyle(AppColor.textSecondary)
            // An approved sign-in waiting to be saved belongs to this server: it can't be moved.
            if !model.account.linkSavePending {
                Button("Change") {
                    newHost = ""
                    askingServer = true
                }
                .font(.footnote)
                .accessibilityIdentifier("link.change")
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("link.server")
    }

    @ViewBuilder private var primaryButton: some View {
        if model.isSampleData {
            // Sample build: stands in for the iPhone confirming the scan.
            OnboardingPrimaryButton(title: "I scanned it", identifier: "link.done") { model.onboarding.linked() }
        } else if error != nil, model.account.linkSavePending {
            // Approved, but this device's sign-in wasn't saved: retry the save, never a new code.
            OnboardingPrimaryButton(title: "Try again", identifier: "link.retry") { attempt += 1 }
        } else if error == .linkExpired {
            OnboardingPrimaryButton(title: "Show new code", identifier: "link.newcode") { attempt += 1 }
        }
    }

    // MARK: Logic

    /// Shows the code, then waits for the iPhone to approve it. When an approved sign-in is still waiting to
    /// be saved (a failed save, or the screen was left mid-retry) only the save is retried, with no new code.
    private func run() async {
        error = nil
        if host.isEmpty { host = model.account.currentServer?.host ?? model.account.defaultServer.host }
        do throws(AccountError) {
            if model.isSampleData {
                qrText = try await model.account.makeLinkCode().qrText
                return
            }
            if !model.account.linkSavePending { qrText = "" }
            let result = try await model.account.linkThisDevice { qrText = $0 }
            await model.didSignIn()
            if result.contactsCopied {
                model.onboarding.linked()
            } else {
                contactsNotCopied = true
            }
        } catch { self.error = error }
    }

    private func changeServer() {
        let target = newHost.trimmingCharacters(in: .whitespaces)
        guard !target.isEmpty else { return }
        Task {
            do throws(AccountError) {
                let policy = try await model.account.connect(host: target)
                host = policy.host
                attempt += 1
            } catch { self.error = error }
        }
    }
}

/// Sign in without the old device: a passkey, or an email and a code. History starts empty.
struct LostDeviceView: View {
    private enum Mode { case choose, email, code }

    let model: AppModel
    @State private var mode: Mode = .choose
    @State private var email = ""
    @State private var code = ""
    @State private var error: AccountError?
    @State private var busy = false
    @State private var shakes = 0

    init(model: AppModel) {
        self.model = model
        _mode = State(initialValue: model.account.supportsPasskeys ? .choose : .email)
    }

    private var passkeys: Bool { model.account.supportsPasskeys }

    private var canSend: Bool {
        let trimmed = email.trimmingCharacters(in: .whitespaces)
        return trimmed.contains("@") && trimmed.contains(".") && !busy
    }

    var body: some View {
        content
            .environment(\.onboardingBack, { goBack() })
    }

    @ViewBuilder private var content: some View {
        switch mode {
        case .choose: chooseScreen
        case .email: emailScreen
        case .code: codeScreen
        }
    }

    /// Back from the email or the code goes one screen back; from the first screen it leaves.
    private func goBack() {
        error = nil
        switch mode {
        case .choose:
            model.onboarding.back()
        case .email:
            if passkeys { mode = .choose } else { model.onboarding.back() }
        case .code:
            mode = .email
        }
    }

    // MARK: Screens

    private var chooseScreen: some View {
        OnboardingStepLayout(title: "Sign in", centered: true,
                             header: AnyView(OnboardingGlyph(symbol: BiometryGlyph.symbolName))) {
            VStack(spacing: 12) {
                Text("Old messages return only from a backup.")
                    .font(.title3)
                    .foregroundStyle(AppColor.textSecondary)
                    .multilineTextAlignment(.center)
                AccountErrorText(error: error)
            }
            .frame(maxWidth: .infinity)
        } primary: {
            OnboardingPrimaryButton(title: "Use passkey", busy: busy, identifier: "lost.passkey") { signInWithPasskey() }
        } secondary: {
            OnboardingTextButton(title: "Use email code", enabled: !busy, identifier: "lost.emailcode") {
                error = nil
                mode = .email
            }
        }
    }

    private var emailScreen: some View {
        OnboardingStepLayout(title: "Sign in", centered: true) {
            VStack(alignment: .leading, spacing: 10) {
                if !passkeys {
                    Text("Old messages return only from a backup.")
                        .font(.footnote)
                        .foregroundStyle(AppColor.textSecondary)
                        .padding(.horizontal, 4)
                }
                OnboardingTextField("Email", text: $email, kind: .email, identifier: "lost.email",
                                    onSubmit: { if canSend { sendCode() } })
                AccountErrorText(error: error)
            }
        } primary: {
            OnboardingPrimaryButton(title: "Send code", busy: busy, enabled: canSend, identifier: "lost.submit") {
                sendCode()
            }
        }
    }

    private var codeScreen: some View {
        OnboardingStepLayout(title: "Enter the code") {
            VStack(alignment: .leading, spacing: 12) {
                CodeEntryView(code: $code, shakes: shakes, identifier: "lost.code", onComplete: { recover() })
                codeStatus
            }
        } primary: {
            EmptyView()
        }
    }

    @ViewBuilder private var codeStatus: some View {
        if busy {
            ProgressView().controlSize(.small).padding(.horizontal, 4)
        } else if error == .codeInvalid {
            Label("Wrong code", systemImage: "exclamationmark.triangle.fill")
                .font(.footnote)
                .foregroundStyle(AppColor.danger)
                .padding(.horizontal, 4)
                .accessibilityIdentifier("onboarding.error")
        } else if error != nil {
            AccountErrorText(error: error).padding(.horizontal, 4)
        } else {
            OnboardingHelpLine(text: "Sent to \(email).", linkTitle: "Change", linkIdentifier: "lost.change") {
                code = ""
                mode = .email
            }
        }
    }

    // MARK: Logic

    private func signInWithPasskey() {
        guard !busy else { return }
        busy = true
        Task {
            defer { busy = false }
            do throws(AccountError) {
                try await model.account.signInWithPasskey()
                await model.didSignIn()
                model.onboarding.recovered()
            } catch { self.error = error }
        }
    }

    private func sendCode() {
        guard canSend else { return }
        busy = true
        let address = email.trimmingCharacters(in: .whitespaces)
        Task {
            defer { busy = false }
            do throws(AccountError) {
                try await model.account.sendRecoveryCode(to: address)
                email = address
                error = nil
                code = ""
                mode = .code
            } catch { self.error = error }
        }
    }

    private func recover() {
        guard !busy else { return }
        busy = true
        let entered = code
        Task {
            defer { busy = false }
            do throws(AccountError) {
                try await model.account.recover(email: email, code: entered)
                if model.account.supportsPasskeys {
                    // Adding a passkey is optional: cancelling (or failing) carries on signed in.
                    do throws(AccountError) { try await model.account.addPasskey() } catch {}
                }
                await model.didSignIn()
                model.onboarding.recovered()
            } catch {
                self.error = error
                code = ""
                if error == .codeInvalid { shakes += 1 }
            }
        }
    }
}

struct QRCodeView: View {
    let text: String

    var body: some View {
        if let image = Self.render(text) {
            Image(decorative: image, scale: 1)
                .interpolation(.none)
                .resizable()
                .scaledToFit()
                .padding(12)
                .background(.white, in: RoundedRectangle(cornerRadius: 16))
        } else {
            Image(systemName: "qrcode").resizable().scaledToFit()
        }
    }

    private static func render(_ text: String) -> CGImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage?.transformed(by: CGAffineTransform(scaleX: 8, y: 8)) else { return nil }
        return CIContext().createCGImage(output, from: output.extent)
    }
}
