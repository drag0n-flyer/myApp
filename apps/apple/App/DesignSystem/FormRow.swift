import SwiftUI

/// A button that looks like a row of a grouped form: full width, leading, destructive rows in danger.
/// On the Mac a plain button inside a grouped form draws as a grey push button; this keeps it a row.
struct FormRowButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
            .foregroundStyle(configuration.role == .destructive ? AppColor.danger : AppColor.accent)
            .opacity(configuration.isPressed ? 0.55 : 1)
    }
}

extension View {
    /// Mac only: shows a form button as a full-width row. iPhone lists already do this.
    @ViewBuilder func formRowButton() -> some View {
        #if os(macOS)
        self.buttonStyle(FormRowButtonStyle())
        #else
        self
        #endif
    }

    /// Mac: a grouped form in a centred column of about 520pt. iPhone: the plain grouped form.
    @ViewBuilder func groupedColumn() -> some View {
        #if os(macOS)
        self.formStyle(.grouped).frame(maxWidth: 520).frame(maxWidth: .infinity)
        #else
        self.formStyle(.grouped)
        #endif
    }
}
