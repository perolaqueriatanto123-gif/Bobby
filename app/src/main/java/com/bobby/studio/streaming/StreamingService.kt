package com.bobby.studio.streaming

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bobby.studio.data.LayerEntity
import com.bobby.studio.twitch.StreamStatus
import com.bobby.studio.twitch.StreamUiState
import com.bobby.studio.twitch.TwitchTokenStore
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.gl.render.filters.`object`.ImageFilterRender
import com.pedro.encoder.input.gl.render.filters.`object`.SurfaceFilterRender
import com.pedro.encoder.input.gl.render.filters.`object`.TextFilterRender
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.MixAudioSource
import com.pedro.encoder.input.sources.video.NoVideoSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.library.generic.GenericStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class StreamingService : Service(), ConnectChecker {
    private val tokenStore by lazy { TwitchTokenStore(applicationContext) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private var stream: GenericStream? = null
    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private val cameraSources = mutableListOf<CameraOverlaySource>()
    private val chatFilters = mutableListOf<TextFilterRender>()
    private var stopping = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopStreaming()
            return START_NOT_STICKY
        }
        if (stream != null) return START_NOT_STICKY

        try {
            val launchIntent = intent ?: error("No se recibió la solicitud de transmisión.")
            val hasCamera = launchIntent.getBooleanExtra(EXTRA_HAS_CAMERA, false)
            startForegroundCompat(hasCamera)
            stateMutable.value = StreamUiState(status = StreamStatus.CONNECTING)
            val resultCode = launchIntent.getIntExtra(EXTRA_RESULT_CODE, 0)
            val permissionData = launchIntent.parcelableExtra<Intent>(EXTRA_PERMISSION_DATA)
                ?: error("El consentimiento de captura no está disponible.")
            val key = tokenStore.loadStreamKey()
                ?: error("Guarda tu clave de transmisión de Twitch en Ajustes.")
            require(STREAM_KEY_PATTERN.matches(key)) {
                "La clave de transmisión tiene un formato no válido."
            }
            val sceneJson = launchIntent.getStringExtra(EXTRA_SCENE_JSON).orEmpty()
            createStream(resultCode, permissionData, key, sceneJson)
        } catch (error: Exception) {
            stateMutable.value = StreamUiState(
                status = StreamStatus.ERROR,
                error = error.message ?: "No se pudo iniciar la transmisión.",
            )
            stopStreaming()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(hasCamera: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Transmisión de BOBBY",
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
        val stopIntent = Intent(this, StreamingService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("BOBBY está transmitiendo")
            .setContentText("La captura sigue activa. Toca Detener para finalizar.")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause, "Detener", stopPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            val cameraType = if (hasCamera) ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else 0
            startForeground(NOTIFICATION_ID, notification, type or cameraType)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createStream(
        resultCode: Int,
        permissionData: Intent,
        streamKey: String,
        sceneJson: String,
    ) {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = manager.getMediaProjection(resultCode, permissionData)
            ?: error("Android no concedió permiso para capturar la pantalla.")
        mediaProjection = projection
        projectionCallback = object : MediaProjection.Callback() {
            override fun onStop() {
                stateMutable.value = StreamUiState(
                    status = StreamStatus.ERROR,
                    error = "Android detuvo el permiso de captura. Vuelve a iniciar la transmisión.",
                )
                stopStreaming()
            }
        }.also { callback ->
            projection.registerCallback(callback, mainHandler)
        }

        val layers = parseLayers(sceneJson)
        val audioSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MixAudioSource(projection)
        } else {
            MicrophoneSource()
        }
        val stream = GenericStream(
            applicationContext,
            this,
            NoVideoSource(),
            audioSource,
        )
        this.stream = stream

        check(stream.prepareVideo(STREAM_WIDTH, STREAM_HEIGHT, VIDEO_BITRATE, STREAM_FPS)) {
            "Este teléfono no dispone de un codificador de vídeo compatible."
        }
        check(stream.prepareAudio(AUDIO_SAMPLE_RATE, true, AUDIO_BITRATE, true, true)) {
            "Este teléfono no pudo preparar el audio."
        }
        stream.changeVideoSource(ScreenSource(applicationContext, projection))
        prepareSceneFilters(stream, layers)
        stream.startStream("$TWITCH_INGEST/$streamKey")
    }

    private fun prepareSceneFilters(stream: GenericStream, layers: List<LayerEntity>) {
        val cameraLayers = layers.filter {
            it.visible && it.kind in setOf(LayerKind.CAMERA_FRONT, LayerKind.CAMERA_BACK)
        }
        require(cameraLayers.size <= 1) {
            "Solo se puede transmitir una fuente de cámara a la vez."
        }
        require(cameraLayers.isEmpty() || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "La cámara durante la transmisión requiere Android 10 o posterior."
        }

        layers.filter(LayerEntity::visible).sortedBy(LayerEntity::zOrder).forEach { layer ->
            when (layer.kind) {
                LayerKind.TEXT -> {
                    val filter = TextFilterRender().apply {
                        setText(
                            layer.content,
                            layer.textSizeSp * density,
                            parseColor(layer.textColorHex),
                            parseColor(layer.textBackgroundHex),
                        )
                        setScale(layer.width * 100f, layer.height * 100f)
                        setPosition(layer.x * 100f, layer.y * 100f)
                        alpha = layer.opacity
                    }
                    stream.getGlInterface().addFilter(filter)
                }

                LayerKind.IMAGE -> {
                    val bitmap = decodeLayerImage(layer.imageUri)
                        ?: error("La capa «${layer.label}» no tiene una imagen válida.")
                    val filter = ImageFilterRender().apply {
                        setImage(bitmap)
                        setScale(layer.width * 100f, layer.height * 100f)
                        setPosition(layer.x * 100f, layer.y * 100f)
                        alpha = layer.opacity
                    }
                    stream.getGlInterface().addFilter(filter)
                }

                LayerKind.CHAT -> {
                    val filter = TextFilterRender().apply {
                        setText(
                            "El chat aparecerá aquí al recibir mensajes.",
                            22f * density,
                            Color.WHITE,
                            Color.argb(150, 12, 12, 16),
                        )
                        setScale(layer.width * 100f, layer.height * 100f)
                        setPosition(layer.x * 100f, layer.y * 100f)
                        alpha = layer.opacity
                    }
                    chatFilters += filter
                    stream.getGlInterface().addFilter(filter)
                }
            }
        }

        cameraLayers.forEach { layer ->
            var cameraStarted = false
            val filter = SurfaceFilterRender { texture ->
                if (cameraStarted) return@SurfaceFilterRender
                cameraStarted = true
                cameraSources += CameraOverlaySource(
                    applicationContext,
                    if (layer.kind == LayerKind.CAMERA_FRONT) {
                        CameraCharacteristics.LENS_FACING_FRONT
                    } else {
                        CameraCharacteristics.LENS_FACING_BACK
                    },
                    STREAM_WIDTH,
                    STREAM_HEIGHT,
                    onError = ::setStreamError,
                ).also { source ->
                    source.start(texture)
                }
            }
            filter.setScale(layer.width * 100f, layer.height * 100f)
            filter.setPosition(layer.x * 100f, layer.y * 100f)
            filter.alpha = layer.opacity
            stream.getGlInterface().addFilter(filter)
        }
    }

    private fun decodeLayerImage(uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        val uri = Uri.parse(uriString)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        } ?: throw IOException("No se pudo abrir la imagen.")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("El archivo de imagen está vacío o no es compatible.")
        }
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_SIZE ||
            bounds.outHeight / sampleSize > MAX_IMAGE_SIZE
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        } ?: throw IOException("No se pudo volver a abrir la imagen.")
    }

    private fun parseLayers(raw: String): List<LayerEntity> {
        if (raw.isBlank()) return emptyList()
        val json = JSONArray(raw)
        return buildList {
            for (index in 0 until json.length()) {
                val item = json.getJSONObject(index)
                add(
                    LayerEntity(
                        id = item.optLong("id"),
                        sceneId = item.optLong("sceneId"),
                        kind = item.getString("kind"),
                        label = item.optString("label"),
                        content = item.optString("content"),
                        imageUri = item.optString("imageUri").takeIf(String::isNotBlank),
                        x = item.optDouble("x", 0.08).toFloat().coerceIn(0f, 1f),
                        y = item.optDouble("y", 0.08).toFloat().coerceIn(0f, 1f),
                        width = item.optDouble("width", 0.55).toFloat().coerceIn(0.05f, 1f),
                        height = item.optDouble("height", 0.18).toFloat().coerceIn(0.05f, 1f),
                        opacity = item.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                        textSizeSp = item.optDouble("textSizeSp", 24.0).toFloat().coerceIn(12f, 64f),
                        textColorHex = item.optString("textColorHex", "#FFFFFFFF"),
                        textBackgroundHex = item.optString("textBackgroundHex", "#00000000"),
                        textAlignment = item.optString("textAlignment", "start"),
                        zOrder = item.optInt("zOrder"),
                        visible = item.optBoolean("visible", true),
                        locked = item.optBoolean("locked", false),
                    ),
                )
            }
        }
    }

    fun updateChat(messages: List<Pair<String, String>>) {
        val filterText = messages.takeLast(MAX_CHAT_LINES)
            .joinToString("\n") { (name, body) -> "$name: $body" }
            .take(MAX_CHAT_TEXT_LENGTH)
        if (filterText.isBlank()) return
        mainHandler.post {
            chatFilters.forEach { filter ->
                filter.setText(
                    filterText,
                    22f * density,
                    Color.WHITE,
                    Color.argb(150, 12, 12, 16),
                )
            }
        }
    }

    private fun parseColor(value: String): Int =
        runCatching { Color.parseColor(value) }.getOrDefault(Color.WHITE)

    private fun setStreamError(message: String) {
        mainHandler.post {
            stateMutable.value = stateMutable.value.copy(error = message)
        }
    }

    private fun stopStreaming() {
        if (stopping) return
        val preserveError = stateMutable.value.status == StreamStatus.ERROR
        stopping = true
        if (!preserveError) {
            stateMutable.value = stateMutable.value.copy(status = StreamStatus.STOPPING)
        }
        cameraSources.forEach(CameraOverlaySource::close)
        cameraSources.clear()
        chatFilters.clear()
        runCatching { stream?.stopStream() }
        runCatching { stream?.release() }
        stream = null
        projectionCallback?.let { callback ->
            runCatching { mediaProjection?.unregisterCallback(callback) }
        }
        projectionCallback = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (!preserveError) {
            stateMutable.value = StreamUiState(status = StreamStatus.IDLE)
        }
    }

    override fun onDestroy() {
        if (!stopping) stopStreaming()
        if (activeInstance === this) activeInstance = null
        super.onDestroy()
    }

    override fun onConnectionStarted(url: String) {
        stateMutable.value = StreamUiState(status = StreamStatus.CONNECTING)
    }

    override fun onConnectionSuccess() {
        stateMutable.value = StreamUiState(status = StreamStatus.LIVE)
    }

    override fun onConnectionFailed(reason: String) {
        stateMutable.value = StreamUiState(status = StreamStatus.ERROR, error = reason)
        stopStreaming()
    }

    override fun onNewBitrate(bitrate: Long) {
        stateMutable.value = stateMutable.value.copy(bitrate = bitrate)
    }

    override fun onDisconnect() {
        if (!stopping) stopStreaming()
    }

    override fun onAuthError() {
        stateMutable.value = StreamUiState(
            status = StreamStatus.ERROR,
            error = "Twitch rechazó la clave de transmisión. Revísala en Creator Dashboard.",
        )
        stopStreaming()
    }

    override fun onAuthSuccess() = Unit

    @Suppress("DEPRECATION")
    private inline fun <reified T : android.os.Parcelable> Intent.parcelableExtra(key: String): T? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(key, T::class.java)
        } else {
            getParcelableExtra(key) as? T
        }

    private val density: Float
        get() = resources.displayMetrics.density

    companion object {
        private val stateMutable = MutableStateFlow(StreamUiState())
        val state: StateFlow<StreamUiState> = stateMutable.asStateFlow()

        fun startCapture(
            context: Context,
            resultCode: Int,
            data: Intent,
            sceneJson: String,
            hasCamera: Boolean,
        ) {
            stateMutable.value = StreamUiState(status = StreamStatus.REQUESTING_PERMISSION)
            val intent = Intent(context, StreamingService::class.java)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_PERMISSION_DATA, data)
                .putExtra(EXTRA_SCENE_JSON, sceneJson)
                .putExtra(EXTRA_HAS_CAMERA, hasCamera)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, StreamingService::class.java).setAction(ACTION_STOP))
        }

        fun reportStartError(reason: String) {
            stateMutable.value = StreamUiState(status = StreamStatus.ERROR, error = reason)
        }

        fun updateChat(messages: List<Pair<String, String>>) {
            StreamingService.activeInstance?.updateChat(messages)
        }

        private var activeInstance: StreamingService? = null

        private const val ACTION_STOP = "com.bobby.studio.streaming.STOP"
        private const val CHANNEL_ID = "bobby_stream"
        private const val NOTIFICATION_ID = 4107
        private const val STOP_REQUEST_CODE = 4108
        private const val EXTRA_RESULT_CODE = "projection_result_code"
        private const val EXTRA_PERMISSION_DATA = "projection_permission_data"
        private const val EXTRA_SCENE_JSON = "scene_composition"
        private const val EXTRA_HAS_CAMERA = "scene_has_camera"
        private const val TWITCH_INGEST = "rtmps://live.twitch.tv:443/app"
        private const val VIDEO_BITRATE = 3_500_000
        private const val STREAM_FPS = 30
        private const val STREAM_WIDTH = 1280
        private const val STREAM_HEIGHT = 720
        private const val AUDIO_SAMPLE_RATE = 44_100
        private const val AUDIO_BITRATE = 160_000
        private const val MAX_IMAGE_SIZE = 1024
        private const val MAX_CHAT_LINES = 5
        private const val MAX_CHAT_TEXT_LENGTH = 1000
        val STREAM_KEY_PATTERN = Regex("[A-Za-z0-9_-]{10,256}")
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
    }
}

private object LayerKind {
    const val TEXT = "text"
    const val IMAGE = "image"
    const val CHAT = "chat_overlay"
    const val CAMERA_FRONT = "camera_front"
    const val CAMERA_BACK = "camera_back"
}
