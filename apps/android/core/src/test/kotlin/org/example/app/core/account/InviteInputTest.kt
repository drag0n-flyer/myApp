package org.example.app.core.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class InviteInputTest {
    @Test fun emptyAndSpacesAreEmpty() {
        assertEquals(InviteInput.Empty, InviteInput.parse(""))
        assertEquals(InviteInput.Empty, InviteInput.parse("   "))
    }

    @Test fun anInviteLinkIsALink() {
        val r = InviteInput.parse("https://home.example.org/invite/abcde-fgh23")
        assertEquals(InviteInput.Link(InviteLink("home.example.org", "ABCDE-FGH23")), r)
    }

    @Test fun theSchemeIsReadInAnyCase() {
        val r = InviteInput.parse("HTTPS://home.example.org/invite/abcde-fgh23")
        assertEquals(InviteInput.Link(InviteLink("home.example.org", "ABCDE-FGH23")), r)
    }

    @Test fun aLinkWithAPortKeepsIt() {
        val r = InviteInput.parse(" https://chat.example.net:8443/invite/ABCDE-FGH23 ")
        assertEquals(InviteInput.Link(InviteLink("chat.example.net:8443", "ABCDE-FGH23")), r)
    }

    @Test fun aLinkWithoutSchemeButWithInvitePathIsALink() {
        val r = InviteInput.parse("home.example.org/invite/ABCDE-FGH23")
        assertEquals(InviteInput.Link(InviteLink("home.example.org", "ABCDE-FGH23")), r)
    }

    @Test fun somethingLinkLikeThatIsNotAnInviteIsNotAnInviteLink() {
        assertEquals(InviteInput.NotAnInviteLink, InviteInput.parse("https://example.org/other/ABCDE-FGH23"))
        assertEquals(InviteInput.NotAnInviteLink, InviteInput.parse("ftp://example.org/invite/ABCDE-FGH23"))
        assertEquals(InviteInput.NotAnInviteLink, InviteInput.parse("https://example.org/invite/short"))
        assertEquals(InviteInput.NotAnInviteLink, InviteInput.parse("example.org/invite/nope"))
    }

    @Test fun aHostnameIsAServerAddress() {
        val r = assertIs<InviteInput.Server>(InviteInput.parse("Chat.Example.Net"))
        assertEquals("chat.example.net", r.address.host)
    }

    @Test fun aHostWithAPortIsAServerAddress() {
        val r = assertIs<InviteInput.Server>(InviteInput.parse("chat.example.net:8443"))
        assertEquals(8443, r.address.port)
    }

    @Test fun localhostIsAServerAddress() {
        val r = assertIs<InviteInput.Server>(InviteInput.parse("localhost"))
        assertEquals("localhost", r.address.host)
        assertIs<InviteInput.Server>(InviteInput.parse("LOCALHOST"))
    }

    @Test fun anAddressThatBreaksTheRulesIsBad() {
        assertEquals(InviteInput.BadAddress, InviteInput.parse("exa mple.org"))
        assertEquals(InviteInput.BadAddress, InviteInput.parse("example.org:99999"))
        assertEquals(InviteInput.BadAddress, InviteInput.parse("-.."))
    }

    @Test fun anythingElseIsACodeForTheDefaultServer() {
        assertEquals(InviteInput.Code("ABCDE-FGH23"), InviteInput.parse("abcde-fgh23"))
        assertEquals(InviteInput.Code("HELLO"), InviteInput.parse(" hello "))
    }
}
