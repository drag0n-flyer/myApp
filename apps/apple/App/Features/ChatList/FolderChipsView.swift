import AppCore
import SwiftUI

/// All / Unread / Groups / custom folder chips under the title. The Groups chip is a view filter, not a stored folder.
struct FolderChipsView: View {
    @Bindable var model: AppModel
    @Binding var groupsOnly: Bool

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(model.folders) { folder in
                    chip(model.folderChipTitle(folder), selected: !groupsOnly && model.selectedFolder.id == folder.id,
                         id: "chatlist.chip.\(folder.id)") {
                        groupsOnly = false
                        model.selectedFolder = folder
                    }
                    if folder.kind == .unread {
                        chip(String(localized: "Groups"), selected: groupsOnly, id: "chatlist.chip.groups") {
                            groupsOnly = true
                            model.selectedFolder = .all
                        }
                    }
                }
            }
        }
    }

    private func chip(_ title: String, selected: Bool, id: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .padding(.horizontal, 14)
                .frame(minHeight: 36)
                .foregroundStyle(selected ? AppColor.onAccentContainer : Color.primary)
                .background(Capsule().fill(selected ? AppColor.accentContainer : AppColor.surfaceRaised))
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier(id)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
