import AppCore
import SwiftUI

struct LinkedDevicesView: View {
    @Bindable var model: AppModel
    @State private var showingScanner = false
    @State private var deviceToRemove: DeviceInfo?
    @State private var removeError: AccountError?

    var body: some View {
        List {
            Section {
                ForEach(model.linkedDevices) { device in
                    HStack(spacing: 12) {
                        Image(systemName: device.platform.symbolName)
                            .font(.title2)
                            .foregroundStyle(AppColor.onAccentContainer)
                            .frame(width: 40, height: 40)
                            .background(Circle().fill(AppColor.accentContainer))
                            .accessibilityLabel(device.platform.displayName)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(device.name)
                            if device.isThisDevice {
                                Text("This device · Active now").font(.caption).foregroundStyle(AppColor.textSecondary)
                            } else {
                                Text(device.lastActive, style: .relative).font(.caption).foregroundStyle(AppColor.textSecondary)
                            }
                        }
                        Spacer(minLength: 8)
                        if !device.isThisDevice {
                            Button("Remove", systemImage: "trash", role: .destructive) { deviceToRemove = device }
                                .labelStyle(.iconOnly)
                                .buttonStyle(.borderless)
                                .foregroundStyle(AppColor.danger)
                                .accessibilityLabel(Text("Remove \(device.name)"))
                                .accessibilityIdentifier("devices.remove.\(device.id)")
                        }
                    }
                    .accessibilityElement(children: .contain)
                    #if os(iOS)
                    .swipeActions {
                        if !device.isThisDevice {
                            Button("Remove", role: .destructive) { deviceToRemove = device }
                        }
                    }
                    #endif
                }
            } header: {
                Text("Devices that can read your messages")
            } footer: {
                #if os(iOS)
                Text("Remove a device you no longer use. It stops receiving new messages straight away.")
                #else
                Text("Remove a device you no longer use. To add one, open \(AppBrand.name) on the new device, choose \"I already have an account\" and scan its code with your iPhone.")
                #endif
            }
            #if os(iOS)
            Section {
                Button("Link a device", systemImage: "qrcode.viewfinder") { showingScanner = true }
                    .formRowButton()
                    .accessibilityIdentifier("devices.link")
            } footer: {
                Text("On the new device, choose \"I already have an account\", then scan the code it shows.")
            }
            #endif
        }
        .navigationTitle("Linked devices")
        .task { await model.refreshDevices() }
        .refreshable { await model.refreshDevices() }
        .sheet(isPresented: $showingScanner) {
            ScanLinkCodeView(model: model)
        }
        .confirmationDialog(
            Text("Remove \(deviceToRemove?.name ?? "")?"),
            isPresented: Binding(get: { deviceToRemove != nil }, set: { if !$0 { deviceToRemove = nil } }),
            titleVisibility: .visible,
            presenting: deviceToRemove
        ) { device in
            Button("Remove", role: .destructive) { Task { removeError = await model.removeDevice(id: device.id) } }
            Button("Cancel", role: .cancel) {}
        } message: { _ in
            Text("This device will sign out and stop receiving your messages.")
        }
        .alert(removeError?.message ?? "", isPresented: Binding(get: { removeError == .suspended }, set: { if !$0 { removeError = nil } })) {
            Button("OK", role: .cancel) {}
        }
    }
}

/// Scan the new device's code, show who is asking, then approve.
private struct ScanLinkCodeView: View {
    let model: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var request: LinkRequest?
    @State private var error: AccountError?
    /// Approved, but the contact list was too large to send.
    @State private var snapshotNotSent = false

    var body: some View {
        NavigationStack {
            Group {
                if let request {
                    LinkApprovalView(request: request, approve: { await approve(request) }, cancel: { dismiss() })
                } else {
                    VStack(spacing: 12) {
                        QRScannerView { text in
                            Task { await read(text) }
                        }
                        Text("Point your camera at the QR code on your Mac.")
                            .multilineTextAlignment(.center)
                            .font(.callout)
                            .foregroundStyle(.secondary)
                        AccountErrorText(error: error)
                    }
                    .padding()
                }
            }
            .navigationTitle("Link a device")
            #if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
            .alert("Device linked", isPresented: $snapshotNotSent) {
                Button("OK", role: .cancel) { dismiss() }
            } message: {
                Text("The new device starts without its contacts.")
            }
        }
    }

    private func read(_ text: String) async {
        do throws(AccountError) {
            request = try await model.account.linkRequest(qrText: text)
            error = nil
        } catch { self.error = error }
    }

    /// Returns the error to show, or `nil` on success. On success it dismisses, or first says the new
    /// device starts without its contacts when they were too large to send.
    private func approve(_ request: LinkRequest) async -> AccountError? {
        let approval: LinkApproval
        do throws(AccountError) {
            approval = try await model.account.approveLink(request)
        } catch {
            return error == .cancelled ? nil : error
        }
        await model.refreshDevices()
        if approval.snapshotSent {
            dismiss()
        } else {
            snapshotNotSent = true
        }
        return nil
    }
}
