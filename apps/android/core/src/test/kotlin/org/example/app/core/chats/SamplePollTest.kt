package org.example.app.core.chats

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SamplePollTest {
    private val store = SampleChatStore()
    private val chatId = store.chats.value.first().id

    private fun poll(): MessageContent.Poll =
        store.chat(chatId)!!.messages.last().content as MessageContent.Poll

    @Test
    fun aSentPollIsInTheChatAndAVoteIsCountedAndTakenBack() {
        val options = listOf(PollOption("a", "Pizza"), PollOption("b", "Sushi"))
        store.sendPoll("Lunch?", options, multi = false, chatId = chatId)
        val sent = store.chat(chatId)!!.messages.last()
        assertEquals("Lunch?", poll().question)
        assertEquals(0, poll().tally.voterCount)

        store.vote(sent.id, chatId, listOf("a"))
        assertEquals(1, poll().tally.voterCount)
        assertEquals(1, poll().tally.counts["a"])
        assertEquals(setOf("a"), poll().tally.mine)

        // A new answer replaces the earlier one.
        store.vote(sent.id, chatId, listOf("b"))
        assertEquals(null, poll().tally.counts["a"])
        assertEquals(1, poll().tally.counts["b"])

        store.vote(sent.id, chatId, emptyList())
        assertEquals(0, poll().tally.voterCount)
        assertTrue(poll().tally.mine.isEmpty())
    }
}
