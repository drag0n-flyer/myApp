import AppCore
import SwiftUI

#if os(iOS)
/// The Contacts tab.
struct ContactsView: View {
    @Bindable var model: AppModel
    let showsSearchField: Bool
    @State private var query = ""

    var body: some View {
        NavigationStack {
            ContactsContent(model: model, query: query) { contactID in
                model.openChatID = model.openChat(with: contactID)
                model.selectedTab = .chats
            }
            .navigationTitle("Contacts")
            .modifier(ContactsSearch(isOn: showsSearchField, text: $query))
        }
    }
}

private struct ContactsSearch: ViewModifier {
    let isOn: Bool
    @Binding var text: String

    func body(content: Content) -> some View {
        if isOn { content.searchable(text: $text, prompt: "Search") } else { content }
    }
}
#endif

/// Invite and add rows, then contacts in alphabetical sections. Shared by iPhone and Mac.
struct ContactsContent: View {
    @Bindable var model: AppModel
    var query: String = ""
    let openChat: (String) -> Void
    /// Opens a chat by its own ID (a new group). Defaults to the Chats tab.
    var openChatByID: ((String) -> Void)?
    @State private var showingAdd = false
    @State private var showingNewGroup = false
    @State private var linkFromAdd: URL?

    private var inviteURL: URL {
        URL(string: "https://\(model.server.host)/invite/\(SampleAccountService.sampleInviteCode)")!
    }

    private var sections: [(letter: String, people: [Contact])] {
        let people = model.contacts
            .filter { query.isEmpty || $0.displayName.localizedCaseInsensitiveContains(query) || $0.username.contains(query.lowercased()) }
            .sorted { $0.displayName.localizedCompare($1.displayName) == .orderedAscending }
        let grouped = Dictionary(grouping: people) { String($0.displayName.prefix(1)).uppercased() }
        return grouped.keys.sorted { $0.localizedCompare($1) == .orderedAscending }.map { ($0, grouped[$0] ?? []) }
    }

    var body: some View {
        ScrollViewReader { proxy in
            listView
                #if os(iOS)
                .overlay(alignment: .trailing) {
                    if query.isEmpty, sections.count > 1 {
                        VStack(spacing: 2) {
                            ForEach(sections, id: \.letter) { section in
                                Button(section.letter) { withAnimation { proxy.scrollTo("section-\(section.letter)", anchor: .top) } }
                                    .font(.caption2.weight(.semibold))
                                    .foregroundStyle(AppColor.accent)
                                    .frame(width: 20, height: 16)
                                    .accessibilityLabel(Text("Jump to \(section.letter)"))
                            }
                        }
                        .padding(.trailing, 2)
                    }
                }
                #endif
        }
    }

    private var listView: some View {
        List {
            if query.isEmpty {
                Section {
                    topRow("New contact", "person.badge.plus", id: "contacts.add") { showingAdd = true }
                    topRow("New group", "person.3.fill", id: "contacts.newgroup") { showingNewGroup = true }
                    // Sample invite codes are not real: a live account shares its own contact link (the one behind My QR code).
                    if let shareURL = model.isSampleData ? inviteURL : model.myProfileLinkURL {
                        ShareLink(item: shareURL, message: Text("Join me on \(AppBrand.name)")) {
                            topLabel("Invite people", "square.and.arrow.up")
                        }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("contacts.invite")
                    }
                }
            }
            if model.contacts.isEmpty {
                ContentUnavailableView {
                    Label("No contacts yet", systemImage: "person.2")
                } actions: {
                    Button("Add contact") { showingAdd = true }
                        .buttonStyle(.borderedProminent)
                        .accessibilityIdentifier("contacts.empty.add")
                }
                .frame(maxWidth: .infinity)
                .listRowSeparator(.hidden)
                .accessibilityIdentifier("contacts.empty")
            }
            if !model.contacts.isEmpty, !query.isEmpty, sections.isEmpty {
                ContentUnavailableView.search(text: query)
                    .frame(maxWidth: .infinity)
                    .listRowSeparator(.hidden)
            }
            ForEach(sections, id: \.letter) { section in
                Section {
                    ForEach(section.people) { person in
                        Button { openChat(person.id) } label: {
                            HStack(spacing: 12) {
                                Avatar(name: person.displayName, colorKey: person.id, size: 46)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(person.displayName).font(.body.weight(.medium)).foregroundStyle(.primary).lineLimit(1)
                                    Text("@\(person.username)").font(.subheadline).foregroundStyle(AppColor.textSecondary).lineLimit(1)
                                }
                                Spacer(minLength: 0)
                            }
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel(Text(person.displayName))
                        .accessibilityValue(Text("@\(person.username)"))
                        .accessibilityAddTraits(.isButton)
                        .accessibilityIdentifier("contacts.row.\(person.id)")
                    }
                } header: {
                    Text(section.letter).id("section-\(section.letter)")
                }
            }
        }
        .listStyle(.plain)
        .sheet(isPresented: $showingNewGroup) {
            NewGroupView(model: model) { chatID in
                showingNewGroup = false
                if let openChatByID { openChatByID(chatID) } else {
                    model.openChatID = chatID
                    model.selectedTab = .chats
                }
            }
        }
        .sheet(isPresented: $showingAdd, onDismiss: {
            if let url = linkFromAdd { linkFromAdd = nil; model.handle(url: url) }
        }) {
            AddContactView(model: model, onLink: { linkFromAdd = $0 })
        }
    }

    private func topRow(_ title: LocalizedStringKey, _ symbol: String, id: String, action: @escaping () -> Void) -> some View {
        Button(action: action) { topLabel(title, symbol) }
            .buttonStyle(.plain)
            .accessibilityIdentifier(id)
    }

    /// Round accent icon plus title, the same height as a contact row.
    private func topLabel(_ title: LocalizedStringKey, _ symbol: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: symbol)
                .font(.body.weight(.semibold))
                .foregroundStyle(AppColor.onAccentContainer)
                .frame(width: 46, height: 46)
                .background(Circle().fill(AppColor.accentContainer))
                .accessibilityHidden(true)
            Text(title).font(.body.weight(.medium)).foregroundStyle(.primary)
            Spacer(minLength: 0)
        }
        .contentShape(Rectangle())
    }
}
