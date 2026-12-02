import AppCore
import SwiftUI

/// Add a contact by username.
struct AddContactView: View {
    let model: AppModel
    /// A pasted or scanned link, handed to the presenter (see `AddByLinkSection`).
    let onLink: (URL) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var username = ""
    @State private var notFound = false
    @State private var showingMyQR = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    VStack(spacing: 8) {
                        Image(systemName: "person.badge.plus")
                            .font(.system(size: 34, weight: .semibold))
                            .foregroundStyle(AppColor.onAccentContainer)
                            .frame(width: 76, height: 76)
                            .background(Circle().fill(AppColor.accentContainer))
                            .accessibilityHidden(true)
                        Text("Add someone by their username, a link or a QR code.")
                            .font(.subheadline)
                            .foregroundStyle(AppColor.textSecondary)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                    .listRowBackground(Color.clear)
                }
                Section {
                    TextField("Username", text: $username)
                        .textContentType(.username)
                        .autocorrectionDisabled()
                        #if os(iOS)
                        .textInputAutocapitalization(.never)
                        #endif
                        .accessibilityIdentifier("addcontact.field")
                        .onSubmit(add)
                } footer: {
                    if notFound {
                        Text("No one with that username on this server.").foregroundStyle(AppColor.danger)
                    }
                }
                Section {
                    Button(action: add) {
                        Text("Add").font(.headline).frame(maxWidth: .infinity, minHeight: 32)
                    }
                    .buttonStyle(.borderedProminent)
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
                        .disabled(username.trimmingCharacters(in: .whitespaces).isEmpty)
                        .accessibilityIdentifier("addcontact.submit")
                }
                Section {
                    Button { showingMyQR = true } label: { Label("My QR code", systemImage: "qrcode") }
                        .accessibilityIdentifier("addcontact.myqr")
                }
                AddByLinkSection(model: model, finish: { url in onLink(url); dismiss() })
            }
            .navigationTitle("Add contact")
            .sheet(isPresented: $showingMyQR) { MyQRCodeView(model: model) }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
        }
        #if os(macOS)
        .frame(minWidth: 400, minHeight: 520)
        #endif
    }

    private func add() {
        let name = username.trimmingCharacters(in: .whitespaces).trimmingCharacters(in: CharacterSet(charactersIn: "@"))
        Task {
            if await model.addContact(username: name) != nil {
                dismiss()
            } else {
                notFound = true
            }
        }
    }
}
