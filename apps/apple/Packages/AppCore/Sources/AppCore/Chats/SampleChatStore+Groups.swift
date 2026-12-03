import Foundation

/// Group info and changes in sample mode (`-sampleData`): in memory, with the rules the server enforces.
extension SampleChatStore {
    /// `-sampleMemberGroup`: a group where the person is a plain member (the owner is Riya, Arjun is an admin).
    public static let memberGroupChatID = "g:sample-members"

    func seedMemberGroup() {
        let id = Self.memberGroupChatID
        allChats.append(Chat(id: id, contactID: nil, encryption: .endToEnd, folderIDs: [], unreadCount: 0,
                             messages: richGroupMessages(prefix: "bc", minutesAgo: 400, first: "riya", second: "arjun", third: "sam",
                                                         question: "Which book is next?", options: ["Dune", "Piranesi", "The Overstory"]),
                             isRequest: false, title: "Book club"))
        sampleGroups[id] = SampleGroup(members: [
            GroupMember(accountID: "riya", role: .owner), GroupMember(accountID: "arjun", role: .admin),
            GroupMember(accountID: me.id, role: .member), GroupMember(accountID: "sam", role: .member),
        ])
    }

    /// Two groups every sample start has: Family (pinned, muted, with unread messages) and Trip planning.
    func seedDefaultGroups() {
        let now = Date()
        let family = ChatID.group("sample-family")
        allChats.append(Chat(id: family, contactID: nil, encryption: .endToEnd, folderIDs: [], unreadCount: 4,
                             messages: richGroupMessages(prefix: "fam", minutesAgo: 60, first: "riya", second: "arjun", third: "meera",
                                                         question: "Where should we have lunch?", options: ["At home", "Garden café", "Beach restaurant"]),
                             isRequest: false, pinnedAt: now.addingTimeInterval(-1800), muted: true, title: "Family"))
        sampleGroups[family] = SampleGroup(members: [
            GroupMember(accountID: me.id, role: .owner), GroupMember(accountID: "riya", role: .admin),
            GroupMember(accountID: "arjun", role: .member), GroupMember(accountID: "meera", role: .member), GroupMember(accountID: "sam", role: .member),
        ])
        let trip = ChatID.group("sample-trip")
        func text(_ n: Int, _ sender: String, _ minutes: Double, _ line: String, _ status: DeliveryStatus = .read) -> Message {
            Message(id: "trip-\(n)", senderID: sender, sentAt: now.addingTimeInterval(-minutes * 60), content: .text(line), status: status, replyToID: nil, reactions: [])
        }
        allChats.append(Chat(id: trip, contactID: nil, encryption: .endToEnd, folderIDs: [], unreadCount: 0, messages: [
            text(1, "kiran", 1500, "Flights are cheaper on Thursday"),
            text(2, "dev", 1490, "Booking now"),
            text(3, me.id, 1480, "Count me in 🙌"),
        ], isRequest: false, title: "Trip planning"))
        sampleGroups[trip] = SampleGroup(members: [
            GroupMember(accountID: me.id, role: .owner), GroupMember(accountID: "kiran", role: .member), GroupMember(accountID: "dev", role: .member),
        ])
    }

    /// A group conversation with three senders, a poll, a file, a picture, an edited message, a deleted message and a system line.
    private func richGroupMessages(prefix: String, minutesAgo: Double, first: String, second: String, third: String,
                                   question: String, options: [String]) -> [Message] {
        let now = Date()
        var n = 0
        func make(_ sender: String, _ minutes: Double, _ content: MessageContent, _ status: DeliveryStatus = .read,
                  reactions: [String] = [], edited: Bool = false, reply: String? = nil) -> Message {
            n += 1
            return Message(id: "\(prefix)-\(n)", senderID: sender, sentAt: now.addingTimeInterval(-(minutesAgo - minutes) * 60), content: content,
                           status: status, replyToID: reply, reactions: reactions, editedAt: edited ? now.addingTimeInterval(-(minutesAgo - minutes - 1) * 60) : nil)
        }
        let poll = Poll(question: question, options: options.enumerated().map { PollOption(id: String($0.offset + 1), text: $0.element) }, multi: false)
        let opener = make(first, 0, .text("Who is bringing something on Sunday?"))
        return [
            make("system", 0, .system(.group(.added(by: "Riya", who: "Sam")))),
            opener,
            make(second, 2, .text("I can do the cake 🎂")),
            make(second, 3, .text("Chocolate, no nuts"), reactions: ["👍"]),
            make(me.id, 5, .text("Perfect, thank you!"), .read, reply: opener.id),
            make(third, 8, .poll(PollContent(poll: poll, votes: [
                PollVote(accountID: first, optionIDs: ["1"]), PollVote(accountID: second, optionIDs: ["2"]), PollVote(accountID: third, optionIDs: ["2"]),
            ]))),
            make(third, 10, .file(name: "Menu ideas.pdf", bytes: 860_000)),
            make(first, 14, .photo(bytes: 310_000), reactions: ["❤️"]),
            make(me.id, 16, .text("Looks great"), .delivered),
            make(second, 20, .text("I will be there at 1, not 12"), edited: true),
            make(first, 22, .deleted),
            make(third, 25, .text("Running late, save me a seat")),
            make(first, 26, .text("Will do")),
            make(first, 27, .text("See you all soon")),
        ]
    }

    public func groupInfo(chatID: String) -> GroupInfo? {
        guard ChatID.isGroup(chatID), let chat = chat(id: chatID), let group = sampleGroups[chatID] else { return nil }
        let members = group.members.map { member in
            GroupMemberRow(accountID: member.accountID, name: contact(id: member.accountID)?.displayName ?? "", role: member.role,
                            isMe: member.accountID == me.id, isContact: contacts.contains { $0.id == member.accountID },
                            hasDirectChat: allChats.contains { $0.contactID == member.accountID })
        }
        return GroupInfo(chatID: chatID, name: chat.title, photo: group.photo, members: members,
                         myRole: group.members.first { $0.accountID == me.id }?.role, myState: group.myState)
    }

    private func myRole(_ group: SampleGroup) -> GroupRole? { group.members.first { $0.accountID == me.id }?.role }

    public func addMembers(chatID: String, accounts: [String]) async -> GroupChangeOutcome {
        guard let group = sampleGroups[chatID] else { return .failed(.notFound) }
        guard GroupScreenRules.canAdd(myRole: myRole(group), myState: group.myState) else { return .failed(.forbidden) }
        let known = Set(group.members.map(\.accountID))
        let fresh = Array(Set(accounts).subtracting(known)).sorted()
        guard fresh.count <= GroupScreenRules.room(memberCount: group.members.count) else { return .failed(.full) }
        sampleGroups[chatID]?.members += fresh.map { GroupMember(accountID: $0, role: .member) }
        onChange?()
        return .done
    }

    public func removeMember(chatID: String, account: String) async -> GroupChangeOutcome {
        guard let group = sampleGroups[chatID] else { return .failed(.notFound) }
        guard group.myState == .member, account != me.id, let role = myRole(group),
              let target = group.members.first(where: { $0.accountID == account }) else { return .failed(.forbidden) }
        guard role.canRemove(target: target.role) else { return .failed(.forbidden) }
        sampleGroups[chatID]?.members.removeAll { $0.accountID == account }
        onChange?()
        return .done
    }

    public func leaveGroup(chatID: String) async -> GroupChangeOutcome {
        guard let group = sampleGroups[chatID] else { return .failed(.notFound) }
        guard group.myState == .member else { return .failed(.forbidden) }
        if myRole(group) == .owner, group.members.count > 1 { return .failed(.ownerMustTransfer) }
        sampleGroups[chatID]?.members.removeAll { $0.accountID == me.id }
        sampleGroups[chatID]?.myState = .left
        onChange?()
        return .done
    }

    public func setRole(chatID: String, account: String, role: GroupRole) async -> GroupChangeOutcome {
        guard let group = sampleGroups[chatID] else { return .failed(.notFound) }
        guard group.myState == .member, myRole(group)?.canSetRoles == true, account != me.id,
              let index = group.members.firstIndex(where: { $0.accountID == account }) else { return .failed(.forbidden) }
        guard group.members[index].role != .owner else { return .failed(.forbidden) }
        if role == .owner, let mine = group.members.firstIndex(where: { $0.accountID == me.id }) {
            sampleGroups[chatID]?.members[mine].role = .admin   // the old owner stays as an admin
        }
        sampleGroups[chatID]?.members[index].role = role
        onChange?()
        return .done
    }

    public func renameGroup(chatID: String, name: String) async -> GroupChangeOutcome {
        guard let group = sampleGroups[chatID] else { return .failed(.notFound) }
        guard GroupScreenRules.canEditInfo(myRole: myRole(group), myState: group.myState) else { return .failed(.forbidden) }
        guard let clean = GroupNameRule.clean(name), let i = allChats.firstIndex(where: { $0.id == chatID }) else { return .failed(.invalidName) }
        allChats[i].title = clean
        onChange?()
        return .done
    }

    public func setGroupPhoto(chatID: String, photo: Data?) async -> GroupChangeOutcome {
        guard let group = sampleGroups[chatID] else { return .failed(.notFound) }
        guard GroupScreenRules.canEditInfo(myRole: myRole(group), myState: group.myState) else { return .failed(.forbidden) }
        if let photo, GroupScreenRules.displayablePhoto(photo) == nil { return .failed(.invalidPhoto) }
        sampleGroups[chatID]?.photo = photo
        onChange?()
        return .done
    }

    public func deleteChat(chatID: String) {
        if ChatID.isGroup(chatID) {
            guard let group = sampleGroups[chatID], group.myState != .member else { return }
            sampleGroups[chatID] = nil
        }
        guard index(of: chatID) != nil else { return }
        allChats.removeAll { $0.id == chatID }
        onChange?()
    }
}
