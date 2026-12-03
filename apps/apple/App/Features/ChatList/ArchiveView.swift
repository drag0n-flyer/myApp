import AppCore
import SwiftUI

/// Chats archived on this device. A new message does not bring a chat back.
struct ArchiveView: View {
    @Bindable var model: AppModel
    let open: (ChatRoute) -> Void

    var body: some View {
        List {
            ForEach(model.archivedChats) { chat in
                Button { open(.chat(id: chat.id)) } label: {
                    ChatRowView(chat: chat, name: model.chatName(chat), previewSender: model.previewSenderName(chat))
                }
                .buttonStyle(.plain)
                .modifier(ChatRowActions(chat: chat, model: model, inArchive: true, pinLimit: {}))
                .accessibilityIdentifier("chatlist.row.\(chat.id)")
            }
        }
        .listStyle(.plain)
        .overlay {
            if model.archivedChats.isEmpty {
                ContentUnavailableView("No archived chats", systemImage: "archivebox")
            }
        }
        .navigationTitle("Archived")
        .accessibilityIdentifier("archive.list")
    }
}

/// The "Archived" row at the top of the chat list: the number of archived chats and their unread messages.
struct ArchivedRowView: View {
    let chats: [Chat]

    var body: some View {
        let unread = ChatListOrder.archivedUnread(chats)
        HStack {
            Label("Archived", systemImage: "archivebox")
                .font(.subheadline.weight(.semibold))
            Spacer(minLength: 6)
            if unread > 0 {
                Text("\(unread)")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 6)
                    .frame(minWidth: 20, minHeight: 20)
                    .background(Capsule().fill(.secondary))
                    .fixedSize()
            }
            Text("\(chats.count)")
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(label(unread: unread)))
    }
}

extension ArchivedRowView {
    /// "Archived, 3 chats, 2 unread" (the unread part only when there is something unread).
    fileprivate func label(unread: Int) -> String {
        var parts = [String(localized: "Archived"), String(localized: "\(chats.count) chats")]
        if unread > 0 { parts.append(String(localized: "\(unread) unread")) }
        return parts.joined(separator: ", ")
    }
}

/// Swipe actions and the long-press / right-click menu of a chat row, shared by the chat list and the archive:
/// pin, mute, mark as read, archive, and delete (only for a group I have left; the store deletes nothing else).
struct ChatRowActions: ViewModifier {
    let chat: Chat
    let model: AppModel
    let inArchive: Bool
    /// Called when a pin was refused because 5 chats are already pinned.
    let pinLimit: () -> Void
    @State private var confirmDelete = false
    @State private var confirmLeave = false
    @State private var leaveMessage: String?

    private var isGroup: Bool { ChatID.isGroup(chat.id) }
    /// A group I am still in cannot be deleted: leave it first.
    private var canLeave: Bool { isGroup && chat.myGroupState == .member }
    private var canDelete: Bool { !canLeave }

    func body(content: Content) -> some View {
        content
            .swipeActions(edge: .leading, allowsFullSwipe: true) {
                readToggleButton
                if !inArchive { pinButton }
            }
            .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                if canDelete { deleteButton } else { leaveButton }
                archiveButton
                if !inArchive { muteButton }
            }
            .contextMenu {
                if !inArchive { pinButton }
                muteButton
                readToggleButton
                archiveButton
                if canDelete { deleteButton } else { leaveButton }
            }
            .confirmationDialog("Delete this chat?", isPresented: $confirmDelete, titleVisibility: .visible) {
                Button("Delete chat", role: .destructive) {
                    model.deleteChat(chatID: chat.id)
                    model.closeChatRequests += 1
                }
                .accessibilityIdentifier("chatlist.action.delete.confirm")
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Its messages and files are removed from this device.")
            }
            .confirmationDialog("Leave this group?", isPresented: $confirmLeave, titleVisibility: .visible) {
                Button("Leave group", role: .destructive) {
                    Task {
                        if let text = await model.leaveGroup(chatID: chat.id).message { leaveMessage = text }
                    }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("You will stop getting its messages. Its history stays on this device until you delete the chat.")
            }
            .alert(leaveMessage.map { LocalizedStringKey($0) } ?? "", isPresented: Binding(get: { leaveMessage != nil }, set: { if !$0 { leaveMessage = nil } })) {
                Button("OK") {}
            }
    }

    @ViewBuilder private var pinButton: some View {
        if chat.pinnedAt == nil {
            Button {
                if !model.setPinned(chat.id, true) { pinLimit() }
            } label: { Label("Pin", systemImage: "pin") }
                .tint(AppColor.accent)
                .accessibilityIdentifier("chatlist.action.pin")
        } else {
            Button { model.setPinned(chat.id, false) } label: { Label("Unpin", systemImage: "pin.slash") }
                .tint(AppColor.accent)
                .accessibilityIdentifier("chatlist.action.pin")
        }
    }

    @ViewBuilder private var muteButton: some View {
        if chat.muted {
            Button { model.setMuted(chat.id, false) } label: { Label("Unmute", systemImage: "bell") }
                .tint(.gray)
                .accessibilityIdentifier("chatlist.action.mute")
        } else {
            Button { model.setMuted(chat.id, true) } label: { Label("Mute", systemImage: "bell.slash") }
                .tint(.gray)
                .accessibilityIdentifier("chatlist.action.mute")
        }
    }

    @ViewBuilder private var archiveButton: some View {
        if chat.archived {
            Button { model.setArchived(chat.id, false) } label: { Label("Unarchive", systemImage: "tray.and.arrow.up") }
                .tint(.blue)
                .accessibilityIdentifier("chatlist.action.archive")
        } else {
            Button { model.setArchived(chat.id, true) } label: { Label("Archive", systemImage: "archivebox") }
                .tint(.blue)
                .accessibilityIdentifier("chatlist.action.archive")
        }
    }

    @ViewBuilder private var readToggleButton: some View {
        if chat.unreadCount > 0 {
            Button { model.markRead(chatID: chat.id) } label: { Label("Mark as read", systemImage: "checkmark.message") }
                .tint(.teal)
                .accessibilityIdentifier("chatlist.action.markread")
        } else {
            Button { model.markUnread(chatID: chat.id) } label: { Label("Mark as unread", systemImage: "message.badge") }
                .tint(.teal)
                .accessibilityIdentifier("chatlist.action.markunread")
        }
    }

    private var leaveButton: some View {
        Button(role: .destructive) { confirmLeave = true } label: { Label("Leave group", systemImage: "rectangle.portrait.and.arrow.right") }
            .tint(AppColor.danger)
            .accessibilityIdentifier("chatlist.action.leave")
    }

    private var deleteButton: some View {
        Button(role: .destructive) { confirmDelete = true } label: { Label("Delete", systemImage: "trash") }
            .tint(AppColor.danger)
            .accessibilityIdentifier("chatlist.action.delete")
    }
}
