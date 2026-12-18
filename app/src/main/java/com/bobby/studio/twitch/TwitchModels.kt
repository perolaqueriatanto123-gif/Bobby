package com.bobby.studio.twitch

enum class TwitchConnectionStatus {
    DISCONNECTED,
    REQUESTING_CODE,
    WAITING_FOR_APPROVAL,
    CONNECTING_CHAT,
    CONNECTED,
    ERROR,
}

data class TwitchUiState(
    val clientId: String = "",
    val hasStreamKey: Boolean = false,
    val status: TwitchConnectionStatus = TwitchConnectionStatus.DISCONNECTED,
    val login: String = "",
    val deviceCode: String = "",
    val verificationUrl: String = "",
    val expiresAtMillis: Long = 0,
    val streamTitle: String = "",
    val viewerCount: Int? = null,
    val isLive: Boolean = false,
    val error: String = "",
)

enum class StreamStatus {
    IDLE,
    REQUESTING_PERMISSION,
    CONNECTING,
    LIVE,
    STOPPING,
    ERROR,
}

data class StreamUiState(
    val status: StreamStatus = StreamStatus.IDLE,
    val bitrate: Long = 0,
    val error: String = "",
)

data class TwitchChatMessage(
    val id: String,
    val login: String,
    val displayName: String,
    val text: String,
    val color: String?,
    val isHighlighted: Boolean,
    val receivedAtMillis: Long = System.currentTimeMillis(),
)

data class TwitchStreamInfo(
    val isLive: Boolean,
    val title: String = "",
    val viewerCount: Int? = null,
)

internal data class TwitchToken(
    val accessToken: String,
    val refreshToken: String,
    val clientId: String,
    val login: String,
    val userId: String,
    val scopes: Set<String>,
)
