package org.example.app.core.chats

import org.example.app.core.groups.GroupInfo
import org.example.app.core.groups.GroupRole
import org.example.app.core.groups.Member
import java.time.Instant

/**
 * The chats shown in the approved mockups (direct chats only; groups are Phase 2), plus long and
 * right-to-left names for layout checks. Mirrors the iPhone `SampleData` so both apps demo the same.
 */
data class SampleData(
    val me: Contact,
    val contacts: List<Contact>,
    val requestSenders: List<Contact>,
    val folders: List<ChatFolder>,
    val chats: List<Chat>,
    /** Usernames that "Add contact" can find. */
    val directory: Map<String, String>,
) {
    companion object {
        val default: SampleData get() = make(Instant.now())

        fun make(now: Instant): SampleData {
            val me = Contact("me", "Your Name", "yourname")
            val personal = ChatFolder("personal", "Personal", ChatFolder.Kind.Custom)
            val work = ChatFolder("work", "Work", ChatFolder.Kind.Custom)

            fun person(id: String, name: String) = Contact(id, name, id)
            val riya = person("riya", "Riya")
            val arjun = person("arjun", "Arjun")
            val sam = person("sam", "Sam")
            val meera = person("meera", "Meera")
            val kiran = person("kiran", "Kiran")
            val dev = person("dev", "Dev")
            val longName = person("ananth", "Dr. Anantharaman Venkatasubramanian")
            val maryam = person("maryam", "مريم")
            val priya = person("priya", "प्रिया")
            val nina = person("nina", "Nina")
            val stranger = person("stranger1", "Unknown Caller")

            var counter = 0
            fun m(
                sender: Contact, minutesAgo: Double, content: MessageContent,
                status: DeliveryStatus = DeliveryStatus.Read, reply: String? = null, reactions: List<String> = emptyList(),
                media: MediaState? = null,
            ): Message {
                counter += 1
                return Message("s$counter", sender.id, now.minusMillis((minutesAgo * 60_000).toLong()), content, status, reply, reactions, media = media)
            }
            /** A photo that draws itself in sample mode (see [MediaState.SAMPLE_PREFIX]). */
            fun samplePhoto(name: String) = MediaState("sample-$name", MediaState.Phase.Local(MediaState.SAMPLE_PREFIX + name))

            fun chat(
                c: Contact, folders: Set<String>, messages: List<Message>,
                unread: Int = 0, enc: ChatEncryption = ChatEncryption.EndToEnd, request: Boolean = false,
                pinned: Boolean = false, muted: Boolean = false, markedUnread: Boolean = false,
            ) = Chat(
                "chat-${c.id}", c.id, enc, folders, unread, messages, request,
                pinnedAt = if (pinned) now.minusSeconds(3600) else null, muted = muted, markedUnread = markedUnread,
            )

            /** A group chat the person owns: members are [Member]s with the given roles. */
            fun group(
                key: String, title: String, members: List<Pair<Contact, GroupRole>>, messages: List<Message>,
                unread: Int = 0, pinned: Boolean = false, muted: Boolean = false,
            ) = Chat(
                org.example.app.core.groups.ChatID.group(key), null, ChatEncryption.EndToEnd, emptySet(), unread, messages, false,
                pinnedAt = if (pinned) now.minusSeconds(1800) else null, muted = muted, title = title,
                group = GroupInfo(listOf(Member(me.id, GroupRole.Owner)) + members.map { Member(it.first.id, it.second) }),
            )

            val day = 24.0 * 60
            val riyaFirst = m(riya, 11.0, MessageContent.Text("Are you coming tonight?"))
            val chats = listOf(
                chat(riya, setOf(personal.id), unread = 2, messages = listOf(
                    riyaFirst,
                    m(me, 10.0, MessageContent.Text("Yes! Around 6 🙂")),
                    m(riya, 7.0, MessageContent.Voice(14.0), reactions = listOf("❤️")),
                    m(riya, 5.0, MessageContent.Photo(240_000), media = samplePhoto("hills")),
                    m(me, 4.0, MessageContent.Text("Call me when you leave"), reply = riyaFirst.id),
                    m(riya, 3.0, MessageContent.Text("See you at 6, call me when you leave")),
                )),
                chat(arjun, setOf(personal.id), listOf(m(arjun, day + 30, MessageContent.Call(CallSummary.MissedAudio)))),
                chat(sam, setOf(work.id), enc = ChatEncryption.ServerReadable, pinned = true, messages = listOf(
                    m(sam, day + 60, MessageContent.Text("Report is uploaded to the shared folder")),
                    m(me, day + 50, MessageContent.Text("I'll review it in the morning")),
                    m(sam, day + 45, MessageContent.File("Report.pdf", 1_200_000)),
                    m(sam, day + 40, MessageContent.Text("Report is uploaded")),
                )),
                chat(meera, setOf(personal.id), markedUnread = true, messages = listOf(m(meera, 3 * day, MessageContent.Photo(240_000), media = samplePhoto("sunset")))),
                chat(
                    kiran, emptySet(),
                    listOf(
                        // A canned preview, as a sender's app would have made it. Built directly so the numbering of the others is unchanged.
                        Message(
                            "s-link-preview", kiran.id, now.minusMillis(((4 * day + 30) * 60_000).toLong()),
                            MessageContent.Text(
                                "Found it: https://example.org/harbour-guide",
                                LinkPreviewCard("https://example.org/harbour-guide", "Harbour guide", "Where to park, eat and watch the boats.", null),
                            ),
                            DeliveryStatus.Read, null, emptyList(),
                        ),
                        m(kiran, 4 * day, MessageContent.Text("Thanks! 🙏")),
                        m(me, 4 * day - 10, MessageContent.Text("Anytime!"), DeliveryStatus.Read),
                    ),
                ),
                chat(dev, emptySet(), unread = 3, muted = true, messages = listOf(
                    m(dev, 5 * day, MessageContent.Call(CallSummary.Video(720.0))),
                    m(dev, 5 * day - 5, MessageContent.Text("Call me when you are free")),
                )),
                chat(longName, setOf(work.id), listOf(
                    m(longName, 2 * day, MessageContent.Text("Please send the signed copy before Friday.")),
                    m(me, 2 * day - 30, MessageContent.Text("Will do, sending it tonight"), DeliveryStatus.Delivered),
                )),
                chat(maryam, setOf(personal.id), listOf(
                    m(maryam, 2 * day + 10, MessageContent.Text("شكراً جزيلاً")),
                    m(me, 2 * day + 5, MessageContent.Text("العفو"), DeliveryStatus.Sending),
                )),
                chat(priya, setOf(personal.id), listOf(
                    m(priya, 2 * day + 20, MessageContent.Text("कल मिलते हैं")),
                    m(me, 2 * day + 15, MessageContent.Text("ठीक है"), DeliveryStatus.Failed),
                )),
                chat(nina, emptySet(), listOf(
                    m(nina, 6 * day, MessageContent.Text("Are we still on for Sunday?")),
                    m(me, 6 * day - 5, MessageContent.Text("Yes, see you there"), DeliveryStatus.Sent),
                )),
                group(
                    "sample-family", "Family", listOf(riya to GroupRole.Admin, arjun to GroupRole.Member, meera to GroupRole.Member, sam to GroupRole.Member),
                    pinned = true, muted = true, unread = 4,
                    messages = listOf(
                        Message("s-fam-sys", "system", now.minusMillis((2 * day * 60_000).toLong()), MessageContent.System(SystemEvent.AddedYou("Riya")), DeliveryStatus.Sent, null, emptyList()),
                        m(riya, 50.0, MessageContent.Text("Dinner at Mum's on Saturday?")),
                        m(arjun, 45.0, MessageContent.Text("I'm in. Can someone pick up the cake?")),
                        m(me, 40.0, MessageContent.Text("I'll get it 🎂"), DeliveryStatus.Read, reactions = listOf("👍")),
                        m(meera, 30.0, MessageContent.Photo(180_000, "Mum's new garden"), media = samplePhoto("hills")),
                        m(sam, 20.0, MessageContent.Poll(
                            "What time works?", listOf(PollOption("o1", "6 pm"), PollOption("o2", "7 pm"), PollOption("o3", "8 pm")), false,
                            PollTally(mapOf("o1" to 1, "o2" to 2, "o3" to 0), mapOf("o1" to listOf("riya"), "o2" to listOf("arjun", "meera"), "o3" to emptyList()), emptySet(), 3),
                        )),
                        m(arjun, 12.0, MessageContent.Text("7 pm for me, works with the traffic")),
                        m(riya, 8.0, MessageContent.Voice(9.0)),
                    ),
                ),
                group(
                    "sample-trip", "Trip planning", listOf(kiran to GroupRole.Member, dev to GroupRole.Member),
                    messages = listOf(
                        m(kiran, 3 * day, MessageContent.Text("Booked the hotel")),
                        m(me, 3 * day - 15, MessageContent.Text("Great, I'll book the train"), DeliveryStatus.Delivered),
                    ),
                ),
                chat(stranger, emptySet(), request = true, messages = listOf(m(stranger, 90.0, MessageContent.Text("Hi, is this the right number?")))),
            )

            return SampleData(
                me = me,
                contacts = listOf(riya, arjun, sam, meera, kiran, dev, longName, maryam, priya, nina),
                requestSenders = listOf(stranger),
                folders = listOf(ChatFolder.All, ChatFolder.Unread, personal, work),
                chats = chats,
                directory = mapOf("neha" to "Neha"),
            )
        }
    }
}
