import AppCore
import SwiftUI

/// One smart field: an invite code, an invite link, or a server address (`InviteInput.parse` decides).
/// `addressMode` is "Other server": the same screen asking for a server address first.
struct InviteView: View {
    let model: AppModel
    @Bindable var draft: SignUpDraft
    var addressMode = false
    /// A typed server that wants an invite: shown as a chip above the field.
    @State private var serverChip: String?
    @State private var error: AccountError?
    @State private var badLink = false
    @State private var busy = false
    @State private var showingScanner = false
    @State private var showingNoInvite = false

    private var canContinue: Bool {
        !draft.inviteText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && !busy
    }

    private var placeholder: LocalizedStringKey {
        if serverChip != nil { return "Invite code" }
        return addressMode ? "Server address" : "Code or link"
    }

    var body: some View {
        OnboardingStepLayout(title: addressMode ? "Your server" : "Your invite") {
            fieldColumn
        } primary: {
            OnboardingPrimaryButton(title: "Continue", busy: busy, enabled: canContinue, identifier: "invite.submit") {
                submit()
            }
        }
        .sheet(isPresented: $showingScanner) { scanner }
        .alert("Invite only", isPresented: $showingNoInvite) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("Ask someone on \(AppBrand.name) to invite you.")
        }
    }

    private var fieldColumn: some View {
        VStack(alignment: .leading, spacing: 10) {
            if let serverChip { chip(serverChip) }
            inviteField
            if !addressMode { noInviteLink }
            if badLink {
                Label("That isn't an invite link.", systemImage: "exclamationmark.triangle.fill")
                    .font(.footnote)
                    .foregroundStyle(AppColor.danger)
                    .accessibilityIdentifier("onboarding.error")
            }
            AccountErrorText(error: error)
        }
    }

    private var noInviteLink: some View {
        Button { showingNoInvite = true } label: {
            Text("No invite?").font(.footnote.weight(.semibold)).foregroundStyle(AppColor.accent)
        }
        .buttonStyle(.plain)
        .padding(.horizontal, 4)
        .accessibilityIdentifier("invite.noinvite")
    }

    private var inviteField: some View {
        OnboardingTextField(placeholder, text: $draft.inviteText, kind: .invite, identifier: "invite.field",
                            onSubmit: { if canContinue { submit() } }, trailing: { scanButton })
    }

    private var scanButton: some View {
        Button { showingScanner = true } label: {
            Image(systemName: "qrcode.viewfinder")
                .font(.title3)
                .foregroundStyle(AppColor.textSecondary)
                .frame(width: 36, height: 36)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text("Scan QR code"))
        .accessibilityIdentifier("invite.scan")
    }

    private func chip(_ host: String) -> some View {
        HStack(spacing: 6) {
            Image(systemName: "server.rack").font(.footnote)
            Text(verbatim: host).font(.subheadline.weight(.semibold))
            Button { serverChip = nil } label: {
                Image(systemName: "xmark.circle.fill")
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text("Remove"))
            .accessibilityIdentifier("invite.chip.remove")
        }
        .foregroundStyle(AppColor.onAccentContainer)
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .background(AppColor.accentContainer, in: Capsule())
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("invite.chip")
    }

    private var scanner: some View {
        NavigationStack {
            QRScannerView { text in
                showingScanner = false
                draft.inviteText = text
                submit()
            }
            .navigationTitle("Scan QR code")
            #if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showingScanner = false } }
            }
        }
    }

    // MARK: Submit

    private func submit() {
        guard canContinue else { return }
        badLink = false
        error = nil
        busy = true
        let input = InviteInput.parse(draft.inviteText)
        Task {
            defer { busy = false }
            await handle(input)
        }
    }

    private func handle(_ input: InviteInput) async {
        switch input {
        case .empty:
            return
        case .invalidLink:
            badLink = true
        case .link(let link):
            await join(link)
        case .server(let host):
            await useServer(host)
        case .code(let code):
            // "Other server" with no server yet: a bare word is a host name.
            if addressMode && serverChip == nil { await useServer(code) } else { await redeem(code) }
        }
    }

    private func join(_ link: InviteLink) async {
        do throws(AccountError) {
            _ = try await model.account.connect(host: link.host)
            _ = try await model.account.redeemInvite(code: link.code)
            model.onboarding.acceptInvite(.invite(link))
        } catch { self.error = error }
    }

    /// Fetches the server's policy. Without an invite requirement the sign-up goes on; otherwise the screen stays
    /// with the server as a chip and asks for the code.
    private func useServer(_ host: String) async {
        do throws(AccountError) {
            let policy = try await model.account.connect(host: host)
            if policy.requiresInvite {
                serverChip = host
                draft.inviteText = ""
            } else {
                model.onboarding.acceptInvite(.address(host))
            }
        } catch { self.error = error }
    }

    private func redeem(_ code: String) async {
        do throws(AccountError) {
            let choice: ServerChoice
            if let serverChip {
                choice = .address(serverChip)
            } else {
                // The chip was removed (or never there): the code is for the default server.
                _ = try await model.account.connect(host: model.account.defaultServer.host)
                choice = .defaultServer
            }
            _ = try await model.account.redeemInvite(code: code)
            model.onboarding.acceptInvite(choice)
        } catch { self.error = error }
    }
}
