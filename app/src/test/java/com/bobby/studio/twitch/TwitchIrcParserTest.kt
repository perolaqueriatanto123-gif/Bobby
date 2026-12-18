package com.bobby.studio.twitch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TwitchIrcParserTest {
    @Test
    fun parsesTaggedMessageAndHighlightedStatus() {
        val message = TwitchIrcParser.parse(
            "@badge-info=;badges=;color=#9147FF;display-name=TestUser;id=msg-1;msg-id=highlighted-message :testuser!testuser@testuser.tmi.twitch.tv PRIVMSG #testuser :Hello chat",
        )

        assertEquals("msg-1", message?.id)
        assertEquals("testuser", message?.login)
        assertEquals("TestUser", message?.displayName)
        assertEquals("#9147FF", message?.color)
        assertEquals("Hello chat", message?.text)
        assertTrue(message?.isHighlighted == true)
    }

    @Test
    fun parsesUntaggedMessagesAndIgnoresServerCommands() {
        val message = TwitchIrcParser.parse(":viewer!viewer@viewer.tmi.twitch.tv PRIVMSG #streamer :Hi")

        assertEquals("viewer", message?.login)
        assertEquals("Hi", message?.text)
        assertFalse(message?.isHighlighted ?: true)
        assertNull(TwitchIrcParser.parse("PING :tmi.twitch.tv"))
    }
}
