package com.bobby.studio.twitch

internal object TwitchIrcParser {
    fun parse(line: String): TwitchChatMessage? {
        val commandStart = line.indexOf(" PRIVMSG ")
        if (commandStart < 0) return null
        val bodyStart = line.indexOf(" :", commandStart)
        if (bodyStart < 0 || bodyStart + 2 >= line.length) return null

        val tags = if (line.startsWith("@")) {
            line.substring(1, line.indexOf(' ').takeIf { it >= 0 } ?: return null)
                .split(';')
                .mapNotNull { tag ->
                    val equals = tag.indexOf('=')
                    if (equals < 0) null else tag.substring(0, equals) to tag.substring(equals + 1)
                }
                .toMap()
        } else {
            emptyMap()
        }
        val prefixStart = if (line.startsWith("@")) {
            line.indexOf(" :") + 2
        } else {
            if (line.startsWith(":")) 1 else 0
        }
        val prefix = line.substring(prefixStart, commandStart).substringBefore('!')
        if (prefix.isBlank()) return null
        val body = line.substring(bodyStart + 2)
        if (body.isBlank()) return null

        return TwitchChatMessage(
            id = tags["id"].orEmpty().ifBlank { "${System.nanoTime()}-$prefix" },
            login = prefix,
            displayName = tags["display-name"]
                ?.takeIf(String::isNotBlank)
                ?.replace("\\s", " ")
                ?: prefix,
            text = body,
            color = tags["color"]?.takeIf(String::isNotBlank),
            isHighlighted = tags["msg-id"] == "highlighted-message" ||
                tags["msg-id"] == "announcement",
        )
    }
}
