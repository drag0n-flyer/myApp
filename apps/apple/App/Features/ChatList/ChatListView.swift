import AppCore
import SwiftUI

enum ChatRoute: Hashable {
    case chat(id: String)
    case requests
    case archive
    case info(chatID: String)
}

#if os(iOS)
/// The Chats tab. Compact width (iPhone, iPad in a narrow split): list, then chat, in one stack. Regular width (iPad,
/// a wide window): the list beside the chat (`NavigationSplitView`).
///
/// One `path` serves both layouts so a rotation or a split-view resize loses nothing: its first element is the screen
/// beside the list (a chat, the requests or the archive) and the rest are pushed on top of it; compact width shows the
/// same list as a stack. The composer's unsent text is kept by the store (drafts), not by this view.
struct ChatListView: View {
    @Bindable var model: AppModel
    let showsSearchField: Bool
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var path: [ChatRoute] = []
    @State private var showingNewChat = false
    @State private var linkFromNewChat: URL?

    var body: some View {
        // Switching layouts rebuilds the views below, so `path` is the only state carried over (the chat's scroll
        // position is not).
        Group {
            if sizeClass == .regular { splitLayout } else { stackLayout }
        }
        .sheet(isPresented: $showingNewChat, onDismiss: {
            if let url = linkFromNewChat { linkFromNewChat = nil; model.handle(url: url) }
        }) {
            NewChatView(model: model, onLink: { url in linkFromNewChat = url; showingNewChat = false }) { contactID in
                showingNewChat = false
                path = [.chat(id: model.openChat(with: contactID))]
            }
        }
        .onChange(of: model.openChatID) { _, id in
            guard let id else { return }
            path = [.chat(id: id)]
            model.openChatID = nil
        }
        // A deleted group chat closes the chat and its info.
        .onChange(of: model.closeChatRequests) { _, _ in path = [] }
        .onAppear {
            // A chat held while the app was locked is opened once, after unlock (the view did not exist before).
            guard let id = model.openChatID else { return }
            path = [.chat(id: id)]
            model.openChatID = nil
        }
    }

    // MARK: Compact

    private var stackLayout: some View {
        NavigationStack(path: $path) {
            listColumn(open: { path.append($0) })
                .navigationDestination(for: ChatRoute.self) { route in
                    ChatDestination(route: route, model: model) { path.append($0) }
                }
        }
    }

    // MARK: Regular

    private var splitLayout: some View {
        NavigationSplitView {
            listColumn(selectedChatID: selectedChatID) { route in
                switch route {
                case .chat, .requests, .archive: path = [route]
                case .info: path.append(route)
                }
            }
        } detail: {
            NavigationStack(path: pushedRoutes) {
                detailRoot
                    .navigationDestination(for: ChatRoute.self) { route in
                        ChatDestination(route: route, model: model) { path.append($0) }
                    }
            }
        }
    }

    /// The chat shown beside the list (highlighted in it).
    private var selectedChatID: String? {
        if case .chat(let id)? = path.first { return id }
        return nil
    }

    /// What sits on top of the detail's first screen.
    private var pushedRoutes: Binding<[ChatRoute]> {
        Binding(
            get: { Array(path.dropFirst()) },
            set: { path = Array(path.prefix(1)) + $0 }
        )
    }

    @ViewBuilder private var detailRoot: some View {
        if let first = path.first {
            ChatDestination(route: first, model: model) { path.append($0) }
                .id(first)
        } else {
            ContentUnavailableView("Select a chat", systemImage: "bubble.left.and.bubble.right")
                .accessibilityIdentifier("chatlist.detail.empty")
        }
    }

    // MARK: List

    private func listColumn(selectedChatID: String? = nil, open: @escaping (ChatRoute) -> Void) -> some View {
        ChatListContent(model: model, selectedChatID: selectedChatID, newChat: { showingNewChat = true }, open: open)
            .navigationTitle("Chats")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Menu {
                        Button("Chat folders", systemImage: "folder") {
                            model.settingsPageRequest = .folders
                            model.selectedTab = .settings
                        }
                        Button("Mark all as read", systemImage: "checkmark.message") {
                            model.chats(in: .unread).forEach { model.markRead(chatID: $0.id) }
                        }
                    } label: {
                        Image(systemName: "ellipsis")
                    }
                    .accessibilityLabel("More")
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showingNewChat = true } label: { Image(systemName: "square.and.pencil") }
                        .accessibilityLabel("New chat")
                        .accessibilityIdentifier("chatlist.compose")
                }
            }
            .modifier(OptionalSearch(isOn: showsSearchField, text: $model.chatListQuery))
    }
}

/// The iOS 26 search tab: chats, messages, and contacts.
struct SearchView: View {
    @Bindable var model: AppModel
    @State private var path: [ChatRoute] = []

    var body: some View {
        NavigationStack(path: $path) {
            List {
                let chats = model.searchText.isEmpty ? [] : model.chats(in: .all, matching: model.searchText)
                ForEach(chats) { chat in
                    Button { path.append(.chat(id: chat.id)) } label: {
                        ChatRowView(chat: chat, name: model.chatName(chat), isTyping: model.isTyping(chatID: chat.id),
                                    typingText: model.groupTypingText(chatID: chat.id), previewSender: model.previewSenderName(chat))
                    }
                    .buttonStyle(.plain)
                }
                let people = model.contacts.filter { !model.searchText.isEmpty && $0.displayName.localizedCaseInsensitiveContains(model.searchText) }
                if !people.isEmpty {
                    Section("Contacts") {
                        ForEach(people) { person in
                            Button { path.append(.chat(id: model.openChat(with: person.id))) } label: {
                                Label { Text(person.displayName) } icon: { Avatar(name: person.displayName, colorKey: person.id, size: 32) }
                            }
                        }
                    }
                }
            }
            .listStyle(.plain)
            .navigationTitle("Search")
            .searchable(text: $model.searchText, prompt: "Chats, messages, contacts")
            .navigationDestination(for: ChatRoute.self) { route in
                ChatDestination(route: route, model: model) { path.append($0) }
            }
        }
    }
}

private struct OptionalSearch: ViewModifier {
    let isOn: Bool
    @Binding var text: String

    func body(content: Content) -> some View {
        if isOn {
            content.searchable(text: $text, prompt: "Search")
        } else {
            content
        }
    }
}
#endif

/// Screens reachable from the chat list.
struct ChatDestination: View {
    let route: ChatRoute
    let model: AppModel
    let open: (ChatRoute) -> Void

    var body: some View {
        switch route {
        case .chat(let id): ChatView(chatID: id, model: model, open: open)
        case .requests: MessageRequestsView(model: model, open: open)
        case .archive: ArchiveView(model: model, open: open)
        case .info(let chatID): ChatInfoView(chatID: chatID, model: model)
        }
    }
}

/// Folder chips, connection banner, message requests row, and chats. Shared by iPhone and Mac.
struct ChatListContent: View {
    @Bindable var model: AppModel
    var selectedChatID: String?
    /// The "Start a chat" button of the empty list.
    var newChat: (() -> Void)?
    let open: (ChatRoute) -> Void
    @State private var showingPinLimit = false
    /// The Groups chip: All chats, only the groups. (Not a stored folder.)
    @State private var groupsOnly = false

    private var visibleChats: [Chat] {
        let chats = model.chats(in: model.selectedFolder, matching: model.chatListQuery)
        return groupsOnly ? chats.filter { ChatID.isGroup($0.id) } : chats
    }

    /// Folder chips and the connection banner, right under the title.
    private var chipsBar: some View {
        VStack(alignment: .leading, spacing: 8) {
            FolderChipsView(model: model, groupsOnly: $groupsOnly)
            if model.connectionStatus != .connected {
                StatusStripView(status: model.connectionStatus)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    var body: some View {
        List {
            #if os(iOS)
            // A list row, not a safe-area inset: an inset over the list hides the large "Chats" title.
            chipsBar
                .listRowInsets(EdgeInsets())
                .listRowSeparator(.hidden)
                .listRowBackground(Color.clear)
            #endif
            if let title = model.messageRequestsRowTitle {
                Button { open(.requests) } label: {
                    Label(title, systemImage: "tray")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppColor.accent)
                        .frame(minHeight: 36)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("chatlist.requests")
            }

            if !model.archivedChats.isEmpty {
                Button { open(.archive) } label: { ArchivedRowView(chats: model.archivedChats).frame(minHeight: 36) }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("chatlist.archived")
            }

            if model.chats(in: .all).isEmpty, model.archivedChats.isEmpty, model.chatListQuery.isEmpty {
                ContentUnavailableView {
                    Label("No chats yet", systemImage: "bubble.left.and.bubble.right")
                } description: {
                    Text("Start a conversation with someone from your contacts.")
                } actions: {
                    if let newChat {
                        Button("Start a chat", action: newChat)
                            .buttonStyle(.borderedProminent)
                            .accessibilityIdentifier("chatlist.empty.new")
                    }
                }
                .frame(maxWidth: .infinity)
                .listRowSeparator(.hidden)
                .accessibilityIdentifier("chatlist.empty")
            }

            let visible = visibleChats
            if visible.isEmpty, !model.chats(in: .all).isEmpty {
                Group {
                    if !model.chatListQuery.isEmpty {
                        ContentUnavailableView.search(text: model.chatListQuery)
                    } else if groupsOnly {
                        ContentUnavailableView("No groups yet", systemImage: "person.3")
                    } else if model.selectedFolder.id == ChatFolder.unread.id {
                        ContentUnavailableView("Nothing unread", systemImage: "checkmark.message")
                    } else {
                        ContentUnavailableView("No results", systemImage: "tray")
                    }
                }
                .frame(maxWidth: .infinity)
                .listRowSeparator(.hidden)
                .accessibilityIdentifier("chatlist.filter.empty")
            }

            ForEach(visible) { chat in
                Button { open(.chat(id: chat.id)) } label: {
                    ChatRowView(chat: chat, name: model.chatName(chat), isTyping: model.isTyping(chatID: chat.id),
                                typingText: model.groupTypingText(chatID: chat.id), previewSender: model.previewSenderName(chat),
                                myID: model.chatStore.me.id)
                }
                .buttonStyle(.plain)
                // The separator starts at the text, not under the photo.
                .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] + 64 }
                .listRowSeparatorTint(AppColor.divider)
                .listRowInsets(EdgeInsets(top: 2, leading: 16, bottom: 2, trailing: 16))
                .modifier(ChatRowActions(chat: chat, model: model, inArchive: chat.archived, pinLimit: { showingPinLimit = true }))
                .listRowBackground(selectedChatID == chat.id ? AppColor.accentContainer : nil)
                .accessibilityIdentifier("chatlist.row.\(chat.id)")
            }
        }
        .listStyle(.plain)
        #if os(macOS)
        .safeAreaInset(edge: .top, spacing: 0) { chipsBar.background(.bar) }
        #endif
        .alert("You can pin up to 5 chats.", isPresented: $showingPinLimit) {
            Button("OK", role: .cancel) {}
        }
    }
}
