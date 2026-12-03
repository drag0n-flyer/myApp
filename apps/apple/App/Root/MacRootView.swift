import CallCore
import AppCore
import SwiftUI
import UserNotifications

#if os(macOS)
/// Icon rail (Chats, Calls, Contacts; Settings and the profile photo below) · list column · conversation.
struct MacRootView: View {
    @Bindable var model: AppModel
    @State private var section: MainSection = .chats
    @State private var selectedChatID: String?
    @State private var detailPath: [ChatRoute] = []
    @State private var missedOnly = false
    @State private var showingNewChat = false
    @State private var showingNewCall = false
    @State private var linkFromNewChat: URL?
    @FocusState private var searchFocused: Bool

    var body: some View {
        HStack(spacing: 0) {
            MacRail(model: model, section: $section)
            Divider()
            listColumn
                .frame(width: 340)
            Divider()
            NavigationStack(path: $detailPath) {
                detailRoot
                    .navigationDestination(for: ChatRoute.self) { route in
                        ChatDestination(route: route, model: model) { detailPath.append($0) }
                    }
            }
            .frame(minWidth: 480, maxWidth: .infinity, maxHeight: .infinity)
        }
        .navigationTitle("")
        .onChange(of: model.openChatID) { _, id in
            guard let id else { return }
            open(.chat(id: id))
            model.openChatID = nil
        }
        // Menu commands (MainCommands): the model counts up, this view acts. The lock cover removes this view, so
        // nothing here runs while locked, and the model checks the rule again before it counts.
        .onChange(of: selectedChatID) { _, id in model.onScreenChatID = id }
        .onChange(of: section) { _, now in if now != .chats { detailPath = [] } }
        .onChange(of: model.requestedSection) { _, requested in
            guard let requested else { return }
            section = requested
            model.requestedSection = nil
        }
        .onChange(of: model.newChatRequests) { _, _ in showingNewChat = true }
        .onChange(of: model.listSearchRequests) { _, _ in
            section = .chats
            searchFocused = true
        }
        .onChange(of: model.chatInfoRequests) { _, _ in
            guard let id = selectedChatID else { return }
            if case .info? = detailPath.last { return }
            detailPath.append(.info(chatID: id))
        }
        .onChange(of: model.closeChatRequests) { _, _ in
            selectedChatID = nil
            detailPath = []
        }
        .onDisappear { model.onScreenChatID = nil }
        .onAppear {
            model.onScreenChatID = selectedChatID
            // A chat held while the app was locked is opened once, after unlock (the view did not exist before).
            guard let id = model.openChatID else { return }
            open(.chat(id: id))
            model.openChatID = nil
        }
        .overlay(alignment: .top) {
            if let caller = model.incomingCaller {
                IncomingCallBanner(name: caller.displayName, colorKey: caller.id,
                                   accept: { model.macRinger?.answerFromBanner() },
                                   decline: { model.macRinger?.declineFromBanner() })
                    .padding(.top, 10)
                    .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .animation(.default, value: model.incomingCaller)
        .sheet(isPresented: $showingNewChat, onDismiss: {
            if let url = linkFromNewChat { linkFromNewChat = nil; model.handle(url: url) }
        }) {
            NewChatView(model: model, onLink: { url in linkFromNewChat = url; showingNewChat = false }) { contactID in
                showingNewChat = false
                section = .chats
                open(.chat(id: model.openChat(with: contactID)))
            }
        }
    }

    // MARK: List column

    private var listColumn: some View {
        VStack(spacing: 0) {
            HStack {
                Text(title)
                    .font(.title2.weight(.bold))
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Button { showingNewChat = true } label: {
                    Image(systemName: "square.and.pencil")
                        .font(.title3)
                        .frame(width: 32, height: 32)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .foregroundStyle(AppColor.accent)
                .help("New chat")
                .accessibilityLabel("New chat")
                .accessibilityIdentifier("mac.newchat")
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)
            .padding(.bottom, 6)
            if section == .chats { searchField }
            content
        }
        .frame(maxHeight: .infinity)
    }

    private var searchField: some View {
        HStack(spacing: 6) {
            Image(systemName: "magnifyingglass").foregroundStyle(AppColor.textSecondary).accessibilityHidden(true)
            TextField("Search", text: $model.chatListQuery)
                .textFieldStyle(.plain)
                .focused($searchFocused)
                .accessibilityIdentifier("mac.search")
            if !model.chatListQuery.isEmpty {
                Button { model.chatListQuery = "" } label: {
                    Image(systemName: "xmark.circle.fill").foregroundStyle(AppColor.textSecondary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Clear search")
            }
        }
        .padding(.horizontal, 10)
        .frame(height: 32)
        .background(Capsule().fill(AppColor.surfaceRaised))
        .padding(.horizontal, 16)
        .padding(.bottom, 6)
    }

    private var title: LocalizedStringKey {
        switch section {
        case .chats: "Chats"
        case .calls: "Calls"
        case .contacts: "Contacts"
        }
    }

    @ViewBuilder private var content: some View {
        switch section {
        case .calls:
            CallHistoryContent(model: model, missedOnly: $missedOnly, newCall: { showingNewCall = true })
                .sheet(isPresented: $showingNewCall) { NewCallView(model: model) }
        case .contacts:
            ContactsContent(model: model, openChat: { contactID in
                section = .chats
                open(.chat(id: model.openChat(with: contactID)))
            }, openChatByID: { chatID in
                section = .chats
                open(.chat(id: chatID))
            })
        case .chats:
            ChatListContent(model: model, selectedChatID: selectedChatID, newChat: { showingNewChat = true }, open: open)
        }
    }

    @ViewBuilder private var detailRoot: some View {
        if section == .chats, let id = selectedChatID {
            ChatView(chatID: id, model: model) { detailPath.append($0) }
                .id(id)
        } else {
            VStack(spacing: 12) {
                Image(systemName: "bubble.left.and.bubble.right")
                    .font(.system(size: 56))
                    .foregroundStyle(AppColor.textSecondary)
                    .accessibilityHidden(true)
                Text("Select a chat")
                    .font(.title2.weight(.semibold))
                Text("Choose a chat from the list, or start a new one with ⌘N.")
                    .font(.body)
                    .foregroundStyle(AppColor.textSecondary)
                    .multilineTextAlignment(.center)
                Button("Start a chat") { showingNewChat = true }
                    .buttonStyle(.borderedProminent)
                    .controlSize(.large)
                    .padding(.top, 4)
                    .accessibilityIdentifier("mac.detail.new")
            }
            .padding(32)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(AppColor.chatWallpaper)
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("mac.detail.empty")
        }
    }

    private func open(_ route: ChatRoute) {
        switch route {
        case .chat(let id):
            selectedChatID = id
            detailPath = []
        case .requests, .info, .archive:
            detailPath = [route]
        }
    }
}

/// The slim icon rail: Chats, Calls, Contacts at the top; Settings and the profile photo at the bottom.
private struct MacRail: View {
    let model: AppModel
    @Binding var section: MainSection

    var body: some View {
        VStack(spacing: 6) {
            railButton(.chats, symbol: "bubble.left.and.bubble.right", label: "Chats", id: "mac.sidebar.chats")
            railButton(.calls, symbol: "phone", label: "Calls", id: "mac.sidebar.calls")
            railButton(.contacts, symbol: "person.2", label: "Contacts", id: "mac.sidebar.contacts")
            Spacer(minLength: 0)
            #if DEBUG
            // Test hook: an invisible strip above Settings that rings the sample incoming call.
            Button { model.simulateIncomingCall() } label: { Color.clear.frame(width: 44, height: 10).contentShape(Rectangle()) }
                .buttonStyle(.plain)
                .accessibilityLabel("Simulate incoming call")
                .accessibilityIdentifier("mac.simulateIncoming")
            #endif
            SettingsLink {
                railIcon("gearshape", selected: false)
            }
            .buttonStyle(.plain)
            .help("Settings")
            .accessibilityLabel("Settings")
            .accessibilityIdentifier("mac.rail.settings")
            SettingsLink {
                Avatar(name: model.myStoredName.isEmpty ? AppBrand.name : model.myStoredName,
                       colorKey: model.chatStore.me.id, size: 32)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .help("Your profile")
            .accessibilityLabel("Your profile")
            .accessibilityIdentifier("mac.rail.profile")
        }
        .padding(.vertical, 12)
        .frame(width: 60)
        .frame(maxHeight: .infinity)
        .background(AppColor.surfaceRaised)
    }

    private func railButton(_ target: MainSection, symbol: String, label: LocalizedStringKey, id: String) -> some View {
        Button { section = target } label: {
            railIcon(symbol, selected: section == target)
        }
        .buttonStyle(.plain)
        .help(label)
        .accessibilityLabel(label)
        .accessibilityIdentifier(id)
        .accessibilityAddTraits(section == target ? .isSelected : [])
    }

    private func railIcon(_ symbol: String, selected: Bool) -> some View {
        Image(systemName: symbol)
            .font(.title3)
            .foregroundStyle(selected ? AppColor.onAccentContainer : AppColor.textSecondary)
            .frame(width: 44, height: 44)
            .background(RoundedRectangle(cornerRadius: 12).fill(selected ? AppColor.accentContainer : Color.clear))
            .contentShape(RoundedRectangle(cornerRadius: 12))
    }
}

/// Incoming call on the Mac (no CallKit on macOS): in-app banner plus a notification.
private struct IncomingCallBanner: View {
    let name: String
    let colorKey: String?
    let accept: () -> Void
    let decline: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Avatar(name: name, colorKey: colorKey, size: 36)
            VStack(alignment: .leading) {
                Text(name).font(.headline)
                Text("Incoming call").font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            Button("Decline", role: .destructive, action: decline)
                .accessibilityIdentifier("mac.incoming.decline")
            Button("Accept", action: accept)
                .buttonStyle(.borderedProminent)
                .tint(.green)
                .accessibilityIdentifier("mac.incoming.accept")
        }
        .padding(12)
        .frame(width: 380)
        .glassBackground(in: RoundedRectangle(cornerRadius: 18))
    }
}

extension AppModel {
    /// Sample build: a contact calls; strangers don't ring (they become a missed call in their request).
    func simulateIncomingCall() {
        guard let caller = contacts.first else { return }
        guard chatStore.incomingCall(from: caller, video: false) == .ring else { return }
        macRinger?.ring(callID: "sample-\(UUID().uuidString)", caller: caller, video: false)
    }
}

extension AppModel: MacRingHandling {
    func macRingSetCaller(_ caller: Contact?) { incomingCaller = caller }

    /// Signed in: the live engine owns the call. Sample data: the simulated engine plays it.
    func macRingAnswer(callID: String, caller: Contact?, video: Bool) {
        if let liveCalls { liveCalls.ringAnswer(callID: callID, video: video); return }
        guard let caller, let sampleCalls else { return }   // a live account never plays a simulated call
        sampleCalls.simulateIncoming(from: caller, video: video)
        sampleCalls.answer(video: video)
    }

    func macRingDecline(callID: String) {
        if let liveCalls { liveCalls.ringDecline(callID: callID) } else { sampleCalls?.decline() }
    }

    func macRingStatus(callID: String) async -> CallStatus? { await liveCalls?.ringStatus(callID: callID) }

    func macRingFinished(callID: String, kind: CallKitEndKind) { liveCalls?.ringFinished(callID: callID, kind: kind) }
}
#endif
