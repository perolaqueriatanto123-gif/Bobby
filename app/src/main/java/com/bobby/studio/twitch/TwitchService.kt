package com.bobby.studio.twitch

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class TwitchService(context: Context) {
    private val store = TwitchTokenStore(context.applicationContext)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableState = MutableStateFlow(
        TwitchUiState(
            clientId = store.loadClientId(),
            hasStreamKey = store.hasStreamKey(),
        ),
    )
    val state: StateFlow<TwitchUiState> = mutableState.asStateFlow()
    private val mutableMessages = MutableStateFlow<List<TwitchChatMessage>>(emptyList())
    val messages: StateFlow<List<TwitchChatMessage>> = mutableMessages.asStateFlow()

    private var token: TwitchToken? = null
    private var chatSocket: WebSocket? = null
    private var loginJob: Job? = null
    private var reconnectJob: Job? = null
    private var statusJob: Job? = null
    private var manuallyDisconnected = false

    init {
        scope.launch {
            val saved = try {
                store.load()
            } catch (error: Exception) {
                store.clear()
                setError("No se pudo descifrar la sesión guardada. Conecta Twitch otra vez.")
                null
            }
            if (saved != null && saved.clientId == store.loadClientId()) {
                token = saved
                validateAndConnect(saved, refreshIfExpired = true)
            }
        }
    }

    fun saveClientId(value: String) {
        val normalized = value.trim()
        val activeToken = token
        if (activeToken != null && activeToken.clientId != normalized) {
            disconnect()
        }
        store.saveClientId(normalized)
        mutableState.value = mutableState.value.copy(clientId = normalized, error = "")
    }

    fun saveStreamKey(value: String) {
        val trimmed = value.trim()
        if (trimmed.isNotEmpty() &&
            (trimmed.length !in MIN_STREAM_KEY_LENGTH..MAX_STREAM_KEY_LENGTH ||
                !STREAM_KEY_PATTERN.matches(trimmed))
        ) {
            mutableState.value = mutableState.value.copy(
                error = "La clave no tiene el formato esperado. Cópiala desde el panel de Twitch.",
            )
            return
        }
        store.saveStreamKey(trimmed)
        mutableState.value = mutableState.value.copy(
            hasStreamKey = trimmed.isNotEmpty(),
            error = "",
        )
    }

    fun startDeviceLogin() {
        val clientId = mutableState.value.clientId.trim()
        if (clientId.isBlank()) {
            mutableState.value = mutableState.value.copy(
                status = TwitchConnectionStatus.ERROR,
                error = "Introduce el Client ID público de tu aplicación Twitch.",
            )
            return
        }
        if (loginJob?.isActive == true) return

        manuallyDisconnected = false
        loginJob = scope.launch {
            mutableState.value = mutableState.value.copy(
                status = TwitchConnectionStatus.REQUESTING_CODE,
                error = "",
                deviceCode = "",
            )
            try {
                val response = postForm(
                    "$OAUTH_BASE/device",
                    mapOf(
                        "client_id" to clientId,
                        "scopes" to REQUIRED_SCOPES.joinToString(" "),
                    ),
                )
                val deviceCode = response.getString("device_code")
                val userCode = response.getString("user_code")
                val verificationUri = response.getString("verification_uri")
                require(verificationUri.startsWith("https://www.twitch.tv/") ||
                    verificationUri.startsWith("https://twitch.tv/")
                ) { "Twitch devolvió una URL de autorización inesperada." }
                val interval = response.optLong("interval", 5L).coerceIn(5L, 60L)
                val expiresIn = response.optLong("expires_in", 600L).coerceIn(60L, 1800L)
                val expiresAt = System.currentTimeMillis() + expiresIn * 1000
                mutableState.value = mutableState.value.copy(
                    status = TwitchConnectionStatus.WAITING_FOR_APPROVAL,
                    deviceCode = userCode,
                    verificationUrl = verificationUri,
                    expiresAtMillis = expiresAt,
                )
                pollForApproval(clientId, deviceCode, interval, expiresAt)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                setError(error.message ?: "No se pudo iniciar el acceso a Twitch.")
            }
        }
    }

    private suspend fun pollForApproval(
        clientId: String,
        deviceCode: String,
        initialIntervalSeconds: Long,
        expiresAtMillis: Long,
    ) {
        var intervalSeconds = initialIntervalSeconds
        while (System.currentTimeMillis() < expiresAtMillis) {
            delay(intervalSeconds * 1000)
            val response = postFormResult(
                "$OAUTH_BASE/token",
                mapOf(
                    "client_id" to clientId,
                    "device_code" to deviceCode,
                    "grant_type" to DEVICE_GRANT,
                ),
            )
            if (response.first == 200) {
                val accessToken = response.second.getString("access_token")
                val refreshToken = response.second.optString("refresh_token")
                val validated = validateToken(clientId, accessToken, refreshToken)
                token = validated
                store.save(validated)
                connectChat(validated)
                return
            }
            val errorCode = response.second.optString("message")
                .ifBlank { response.second.optString("error") }
            when (errorCode) {
                "authorization_pending" -> Unit
                "slow_down" -> intervalSeconds = (intervalSeconds + 5).coerceAtMost(60)
                else -> throw IOException(
                    if (errorCode.isBlank()) "Twitch rechazó la autorización (HTTP ${response.first})."
                    else "Twitch no completó la autorización: $errorCode",
                )
            }
        }
        throw IOException("El código de Twitch venció. Intenta conectarte otra vez.")
    }

    private suspend fun validateAndConnect(saved: TwitchToken, refreshIfExpired: Boolean) {
        try {
            val validated = validateToken(saved.clientId, saved.accessToken, saved.refreshToken)
            token = validated
            store.save(validated)
            connectChat(validated)
        } catch (error: Exception) {
            if (refreshIfExpired && saved.refreshToken.isNotBlank()) {
                try {
                    val refreshed = refreshToken(saved)
                    val validated = validateToken(
                        refreshed.clientId,
                        refreshed.accessToken,
                        refreshed.refreshToken,
                    )
                    token = validated
                    store.save(validated)
                    connectChat(validated)
                    return
                } catch (_: Exception) {
                    store.clear()
                    token = null
                }
            }
            setError(error.message ?: "La sesión de Twitch expiró. Vuelve a conectarte.")
        }
    }

    private suspend fun validateToken(
        clientId: String,
        accessToken: String,
        refreshToken: String,
    ): TwitchToken = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$OAUTH_BASE/validate")
            .header("Authorization", "OAuth $accessToken")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("No se pudo validar la sesión de Twitch (HTTP ${response.code}).")
            val json = JSONObject(body)
            val validatedClientId = json.optString("client_id")
            require(validatedClientId == clientId) {
                "La sesión de Twitch pertenece a otra aplicación. Conéctate de nuevo."
            }
            val scopesJson = json.optJSONArray("scopes")
            val scopes = buildSet {
                if (scopesJson != null) {
                    for (index in 0 until scopesJson.length()) add(scopesJson.getString(index))
                }
            }
            val missing = REQUIRED_SCOPES - scopes
            require(missing.isEmpty()) {
                "Twitch no concedió los permisos de chat requeridos: ${missing.joinToString()}."
            }
            TwitchToken(
                accessToken = accessToken,
                refreshToken = refreshToken,
                clientId = validatedClientId,
                login = json.getString("login"),
                userId = json.getString("user_id"),
                scopes = scopes,
            )
        }
    }

    private suspend fun refreshToken(previous: TwitchToken): TwitchToken {
        val response = postForm(
            "$OAUTH_BASE/token",
            mapOf(
                "client_id" to previous.clientId,
                "grant_type" to "refresh_token",
                "refresh_token" to previous.refreshToken,
            ),
        )
        return previous.copy(
            accessToken = response.getString("access_token"),
            refreshToken = response.optString("refresh_token", previous.refreshToken),
        )
    }

    private fun connectChat(auth: TwitchToken) {
        chatSocket?.cancel()
        mutableMessages.value = emptyList()
        mutableState.value = mutableState.value.copy(
            status = TwitchConnectionStatus.CONNECTING_CHAT,
            login = auth.login,
            deviceCode = "",
            verificationUrl = "",
            expiresAtMillis = 0,
            error = "",
        )
        chatSocket = client.newWebSocket(
            Request.Builder().url(TWITCH_CHAT_WEBSOCKET).build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send("PASS oauth:${auth.accessToken}")
                    webSocket.send("NICK ${auth.login}")
                    webSocket.send("CAP REQ :twitch.tv/tags twitch.tv/commands")
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    text.lineSequence().forEach { line ->
                        when {
                            line.startsWith("PING ") -> webSocket.send(line.replaceFirst("PING", "PONG"))
                            line.contains(" 001 ${auth.login} ") -> {
                                webSocket.send("JOIN #${auth.login}")
                                mutableState.value = mutableState.value.copy(
                                    status = TwitchConnectionStatus.CONNECTED,
                                    error = "",
                                )
                                startStatusPolling(auth)
                            }
                            else -> TwitchIrcParser.parse(line)?.let(::appendMessage)
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, error: Throwable, response: Response?) {
                    if (manuallyDisconnected || token !== auth) return
                    mutableState.value = mutableState.value.copy(
                        status = TwitchConnectionStatus.ERROR,
                        error = "Chat de Twitch desconectado: ${error.message ?: "error de red"}. Reintentando.",
                    )
                    scheduleReconnect(auth)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (!manuallyDisconnected && token === auth) scheduleReconnect(auth)
                }
            },
        )
    }

    private fun appendMessage(message: TwitchChatMessage) {
        mutableMessages.value = (mutableMessages.value + message).takeLast(MAX_CHAT_MESSAGES)
    }

    private fun scheduleReconnect(auth: TwitchToken) {
        if (reconnectJob?.isActive == true || manuallyDisconnected) return
        reconnectJob = scope.launch {
            delay(RECONNECT_DELAY_MILLIS)
            if (!manuallyDisconnected && token === auth) connectChat(auth)
        }
    }

    private fun startStatusPolling(auth: TwitchToken) {
        statusJob?.cancel()
        statusJob = scope.launch {
            while (isActive && token === auth && !manuallyDisconnected) {
                runCatching { fetchStreamInfo(auth) }
                    .onSuccess { info ->
                        mutableState.value = mutableState.value.copy(
                            isLive = info.isLive,
                            streamTitle = info.title,
                            viewerCount = info.viewerCount,
                        )
                    }
                    .onFailure { error ->
                        if (error !is CancellationException) {
                            mutableState.value = mutableState.value.copy(
                                error = "No se pudo actualizar el estado del canal: ${error.message.orEmpty()}",
                            )
                        }
                    }
                delay(STATUS_REFRESH_MILLIS)
            }
        }
    }

    private suspend fun fetchStreamInfo(auth: TwitchToken): TwitchStreamInfo = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.twitch.tv/helix/streams?user_id=${auth.userId}")
            .header("Client-Id", auth.clientId)
            .header("Authorization", "Bearer ${auth.accessToken}")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("Twitch Helix respondió HTTP ${response.code}.")
            val data = JSONObject(body).optJSONArray("data")
            val stream = data?.takeIf { it.length() > 0 }?.optJSONObject(0)
                ?: return@withContext TwitchStreamInfo(isLive = false)
            TwitchStreamInfo(
                isLive = true,
                title = stream.optString("title"),
                viewerCount = stream.optInt("viewer_count"),
            )
        }
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        val auth = token
        if (auth == null || mutableState.value.status != TwitchConnectionStatus.CONNECTED) {
            setError("Conecta Twitch antes de enviar mensajes.")
            return
        }
        if (text.isEmpty()) return
        if (text.length > MAX_CHAT_LENGTH) {
            setError("El mensaje supera el límite de $MAX_CHAT_LENGTH caracteres.")
            return
        }
        if ('\r' in text || '\n' in text) {
            setError("El mensaje no puede contener saltos de línea.")
            return
        }
        if (chatSocket?.send("PRIVMSG #${auth.login} :$text") != true) {
            setError("No se pudo enviar el mensaje. Comprueba tu conexión con Twitch.")
        }
    }

    fun disconnect() {
        manuallyDisconnected = true
        loginJob?.cancel()
        loginJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        statusJob?.cancel()
        statusJob = null
        chatSocket?.close(1000, "User disconnected")
        chatSocket = null
        token = null
        store.clear()
        mutableMessages.value = emptyList()
        mutableState.value = mutableState.value.copy(
            status = TwitchConnectionStatus.DISCONNECTED,
            login = "",
            deviceCode = "",
            verificationUrl = "",
            expiresAtMillis = 0,
            streamTitle = "",
            viewerCount = null,
            isLive = false,
            error = "",
        )
    }

    private suspend fun postFormResult(
        url: String,
        fields: Map<String, String>,
    ): Pair<Int, JSONObject> = withContext(Dispatchers.IO) {
        val form = FormBody.Builder().apply {
            fields.forEach { (key, value) -> add(key, value) }
        }.build()
        val request = Request.Builder().url(url).post(form).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            response.code to (if (body.isBlank()) JSONObject() else JSONObject(body))
        }
    }

    private suspend fun postForm(url: String, fields: Map<String, String>): JSONObject {
        val (status, json) = postFormResult(url, fields)
        if (status !in 200..299) {
            val reason = json.optString("message").ifBlank { json.optString("error") }
            throw IOException(
                if (reason.isBlank()) "Twitch respondió HTTP $status."
                else "Twitch rechazó la solicitud: $reason.",
            )
        }
        return json
    }

    private fun setError(error: String) {
        mutableState.value = mutableState.value.copy(
            status = TwitchConnectionStatus.ERROR,
            error = error,
        )
    }

    private companion object {
        const val OAUTH_BASE = "https://id.twitch.tv/oauth2"
        const val TWITCH_CHAT_WEBSOCKET = "wss://irc-ws.chat.twitch.tv:443"
        const val DEVICE_GRANT = "urn:ietf:params:oauth:grant-type:device_code"
        const val RECONNECT_DELAY_MILLIS = 5_000L
        const val STATUS_REFRESH_MILLIS = 60_000L
        const val MAX_CHAT_MESSAGES = 200
        const val MAX_CHAT_LENGTH = 500
        val REQUIRED_SCOPES = setOf("chat:read", "chat:edit")
        val STREAM_KEY_PATTERN = Regex("[A-Za-z0-9_-]+")
        const val MIN_STREAM_KEY_LENGTH = 10
        const val MAX_STREAM_KEY_LENGTH = 256
    }
}
