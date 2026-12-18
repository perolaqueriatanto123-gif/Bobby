package com.bobby.studio.ui

import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.media.projection.MediaProjectionManager
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bobby.studio.data.LayerEntity
import com.bobby.studio.data.SceneDocument
import com.bobby.studio.data.SceneEntity
import com.bobby.studio.data.RoomSceneRepository
import com.bobby.studio.twitch.TwitchChatMessage
import com.bobby.studio.twitch.TwitchConnectionStatus
import com.bobby.studio.twitch.TwitchUiState
import com.bobby.studio.streaming.StreamingService
import com.bobby.studio.twitch.StreamStatus
import com.bobby.studio.twitch.StreamUiState
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Background = Color(0xFF101012)
private val Panel = Color(0xFF1B1B20)
private val Accent = Color(0xFFFF3434)

private enum class Destination(val title: String) {
    HOME("Inicio"),
    SCENES("Escenas"),
    CHAT("Chat"),
    SETTINGS("Ajustes"),
}

@Composable
fun BobbyApp(viewModel: StudioViewModel) {
    val scenes by viewModel.scenes.collectAsState()
    val twitchState by viewModel.twitchState.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val streamState by viewModel.streamState.collectAsState()
    var destination by remember { mutableStateOf(Destination.HOME) }
    var selectedSceneId by remember { mutableStateOf<Long?>(null) }
    var selectedLayerId by remember { mutableStateOf<Long?>(null) }
    var dialog by remember { mutableStateOf<DialogState?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selectedScene = scenes.firstOrNull { it.scene.id == selectedSceneId }
        ?: scenes.firstOrNull()
    val selectedLayer = selectedScene?.layers?.firstOrNull { it.id == selectedLayerId }
    var continueCapture by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingCameraFacing by remember { mutableStateOf(com.bobby.studio.data.RoomSceneRepository.CAMERA_FRONT) }
    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val scene = selectedScene
        if (granted && scene != null) {
            val alreadyHasCamera = scene.layers.any {
                it.kind in setOf(RoomSceneRepository.CAMERA_FRONT, RoomSceneRepository.CAMERA_BACK)
            }
            if (alreadyHasCamera) {
                message = "Esta escena ya tiene una fuente de cámara. Cambia la cámara desde su capa."
            } else {
                viewModel.addCamera(scene, pendingCameraFacing) { message = it }
            }
        } else if (!granted) {
            message = "Se necesita permiso de cámara para añadir esta fuente. Puedes concederlo desde Ajustes."
        }
    }
    val audioPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            try {
                continueCapture?.invoke()
            } catch (error: Exception) {
                message = error.message ?: "No se pudo solicitar la captura de Android."
            }
        } else message = "Se necesita permiso de micrófono para transmitir audio a Twitch."
    }
    val streamCameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            try {
                continueCapture?.invoke()
            } catch (error: Exception) {
                message = error.message ?: "No se pudo solicitar la captura de Android."
            }
        } else message = "Concede permiso de cámara para incluirla en la transmisión."
    }
    val captureConsent = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val scene = selectedScene
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null && scene != null) {
            val hasCamera = scene.layers.any {
                it.visible && it.kind in setOf(
                    RoomSceneRepository.CAMERA_FRONT,
                    RoomSceneRepository.CAMERA_BACK,
                )
            }
            try {
                StreamingService.startCapture(
                    context = context,
                    resultCode = result.resultCode,
                    data = data,
                    sceneJson = scene.toCompositionJson(),
                    hasCamera = hasCamera,
                )
            } catch (error: Exception) {
                val reason = error.message ?: "Android no permitió iniciar el servicio de transmisión."
                StreamingService.reportStartError(reason)
                message = reason
            }
        } else if (result.resultCode != Activity.RESULT_OK) {
            message = "Android no concedió el permiso de captura. No se inició la transmisión."
        }
    }

    fun requestStreaming() {
        val scene = selectedScene
        if (scene == null) {
            message = "Crea una escena antes de iniciar la transmisión."
            return
        }
        if (!twitchState.hasStreamKey) {
            destination = Destination.SETTINGS
            message = "Guarda tu clave de transmisión de Twitch en Ajustes."
            return
        }
        continueCapture = {
            val hasCamera = scene.layers.any {
                it.visible && it.kind in setOf(
                    RoomSceneRepository.CAMERA_FRONT,
                    RoomSceneRepository.CAMERA_BACK,
                )
            }
            if (hasCamera &&
                context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
            ) {
                streamCameraPermission.launch(Manifest.permission.CAMERA)
            } else {
                val manager = context.getSystemService(MediaProjectionManager::class.java)
                captureConsent.launch(manager.createScreenCaptureIntent())
            }
        }
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            try {
                continueCapture?.invoke()
            } catch (error: Exception) {
                message = error.message ?: "No se pudo solicitar la captura de Android."
            }
        }
    }

    LaunchedEffect(chatMessages) {
        StreamingService.updateChat(chatMessages.map { it.displayName to it.text })
    }
    LaunchedEffect(streamState.status, streamState.error) {
        if (streamState.status == StreamStatus.ERROR && streamState.error.isNotBlank()) {
            message = streamState.error
        }
    }

    fun requestCamera(facing: String) {
        val scene = selectedScene
        if (scene?.layers?.any {
                it.kind == RoomSceneRepository.CAMERA_FRONT ||
                    it.kind == RoomSceneRepository.CAMERA_BACK
            } == true
        ) {
            message = "Esta escena ya tiene una fuente de cámara. Cambia la cámara desde su capa."
            dialog = null
            return
        }
        pendingCameraFacing = facing
        if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            scene?.let { viewModel.addCamera(it, facing) { message = it } }
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
        dialog = null
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = Panel,
            primary = Accent,
            secondary = Color(0xFFB8B8C2),
            onBackground = Color.White,
            onSurface = Color.White,
            onPrimary = Color.White,
        ),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Background) {
            Scaffold(
                containerColor = Background,
                bottomBar = {
                    NavigationBar(containerColor = Panel) {
                        Destination.entries.forEach { item ->
                            NavigationBarItem(
                                selected = destination == item,
                                onClick = {
                                    destination = item
                                    selectedLayerId = null
                                },
                                icon = {
                                    Text(
                                        when (item) {
                                            Destination.HOME -> "●"
                                            Destination.SCENES -> "▦"
                                            Destination.CHAT -> "☰"
                                            Destination.SETTINGS -> "⚙"
                                        },
                                    )
                                },
                                label = { Text(item.title) },
                            )
                        }
                    }
                },
                floatingActionButton = {
                    if (destination == Destination.SCENES && selectedScene == null) {
                        FloatingActionButton(
                            onClick = { dialog = DialogState.NewScene },
                            containerColor = Accent,
                            contentColor = Color.White,
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Crear escena")
                        }
                    }
                },
            ) { padding ->
                when (destination) {
                    Destination.HOME -> HomeScreen(
                        sceneCount = scenes.size,
                        twitchState = twitchState,
                        streamState = streamState,
                        onStartStreaming = ::requestStreaming,
                        onStopStreaming = { StreamingService.stop(context) },
                        onOpenScenes = { destination = Destination.SCENES },
                        onOpenChat = { destination = Destination.CHAT },
                        onOpenSettings = { destination = Destination.SETTINGS },
                        modifier = Modifier.padding(padding),
                    )

                    Destination.SCENES -> {
                        if (selectedScene == null || selectedSceneId == null) {
                            SceneList(
                                scenes = scenes,
                                onCreate = { dialog = DialogState.NewScene },
                                onSelect = { scene ->
                                    selectedSceneId = scene.id
                                    selectedLayerId = null
                                },
                                modifier = Modifier.padding(padding),
                            )
                        } else {
                            SceneEditor(
                                scene = selectedScene,
                                selectedLayer = selectedLayer,
                                onBack = {
                                    selectedSceneId = null
                                    selectedLayerId = null
                                },
                                onAddText = { dialog = DialogState.NewText },
                                onAddImage = { dialog = DialogState.ImagePicker },
                                onAddSource = { dialog = DialogState.SourcePicker },
                                chatMessages = chatMessages,
                                onSelectLayer = { selectedLayerId = it },
                                onUpdateLayer = { viewModel.updateLayer(it) { message = it } },
                                onDeleteLayer = { viewModel.deleteLayer(it) { message = it } },
                                onDuplicateLayer = { viewModel.duplicateLayer(it) { message = it } },
                                onMoveLayer = { layer, delta ->
                                    viewModel.moveLayer(selectedScene.scene.id, layer.id, delta) { message = it }
                                },
                                onRename = { dialog = DialogState.RenameScene(selectedScene.scene) },
                                onDeleteScene = {
                                    viewModel.deleteScene(selectedScene.scene) { message = it }
                                    selectedSceneId = null
                                },
                                modifier = Modifier.padding(padding),
                            )
                        }
                    }

                    Destination.CHAT -> TwitchChatScreen(
                        state = twitchState,
                        messages = chatMessages,
                        onSend = viewModel::sendChatMessage,
                        modifier = Modifier.padding(padding),
                    )

                    Destination.SETTINGS -> SettingsScreen(
                        state = twitchState,
                        onClientIdChanged = viewModel::saveTwitchClientId,
                        onSaveStreamKey = viewModel::saveTwitchStreamKey,
                        onConnect = viewModel::connectTwitch,
                        onDisconnect = viewModel::disconnectTwitch,
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }
    }

    when (val current = dialog) {
        DialogState.NewScene -> TextInputDialog(
            title = "Nueva escena",
            label = "Nombre",
            onDismiss = { dialog = null },
            onConfirm = { name ->
                viewModel.createScene(name) { message = it }
                dialog = null
            },
        )

        DialogState.NewText -> TextInputDialog(
            title = "Añadir texto",
            label = "Texto de la capa",
            onDismiss = { dialog = null },
            onConfirm = { text ->
                selectedScene?.let { viewModel.addText(it, text) { message = it } }
                dialog = null
            },
        )

        is DialogState.RenameScene -> TextInputDialog(
            title = "Cambiar nombre",
            label = "Nombre",
            initialValue = current.scene.name,
            onDismiss = { dialog = null },
            onConfirm = { name ->
                viewModel.renameScene(current.scene, name) { message = it }
                dialog = null
            },
        )

        DialogState.ImagePicker -> ImagePicker(onSelected = { uri ->
            val scene = selectedScene
            if (scene != null) {
                scope.launch {
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    } catch (_: SecurityException) {
                        message = "Android no permitió conservar el acceso a esta imagen. Elige otra ubicación."
                        dialog = null
                        return@launch
                    }
                    viewModel.addImage(scene, uri.toString(), uri.lastPathSegment ?: "Imagen") {
                        message = it
                    }
                }
            }
            dialog = null
        }, onDismiss = { dialog = null })

        DialogState.SourcePicker -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Añadir fuente") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceChoice("Cámara frontal", "Vista previa y transmisión; requiere permiso") {
                        requestCamera(com.bobby.studio.data.RoomSceneRepository.CAMERA_FRONT)
                    }
                    SourceChoice("Cámara trasera", "Vista previa y transmisión; requiere permiso") {
                        requestCamera(com.bobby.studio.data.RoomSceneRepository.CAMERA_BACK)
                    }
                    SourceChoice("Chat de Twitch", "Requiere conectar una cuenta de Twitch") {
                        selectedScene?.let { viewModel.addChatLayer(it) { message = it } }
                        dialog = null
                    }
                    SourceChoice("Compartir pantalla", "Se solicitará permiso de Android al iniciar el directo") {
                        dialog = null
                        requestStreaming()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialog = null }) { Text("Cerrar") }
            },
        )

        null -> Unit
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("No se pudo completar") },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = { message = null }) { Text("Aceptar") }
            },
        )
    }
}

private sealed interface DialogState {
    data object NewScene : DialogState
    data object NewText : DialogState
    data object ImagePicker : DialogState
    data object SourcePicker : DialogState
    data class RenameScene(val scene: SceneEntity) : DialogState
}

@Composable
private fun HomeScreen(
    sceneCount: Int,
    twitchState: TwitchUiState,
    streamState: StreamUiState,
    onStartStreaming: () -> Unit,
    onStopStreaming: () -> Unit,
    onOpenScenes: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("BOBBY", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        Text("Tu estudio móvil para Twitch", color = Color.LightGray)
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ESTADO DEL DIRECTO", color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
                Text(
                    when (streamState.status) {
                        StreamStatus.LIVE -> "EN VIVO · BOBBY"
                        StreamStatus.CONNECTING -> "Conectando con Twitch…"
                        StreamStatus.REQUESTING_PERMISSION -> "Esperando permiso de captura…"
                        StreamStatus.STOPPING -> "Finalizando transmisión…"
                        StreamStatus.ERROR -> "Error en la transmisión"
                        StreamStatus.IDLE -> when {
                        twitchState.isLive -> "EN VIVO · ${twitchState.viewerCount ?: 0} espectadores"
                        twitchState.status == TwitchConnectionStatus.CONNECTED -> "Conectado · ${twitchState.login}"
                        else -> "Twitch desconectado"
                        }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    when {
                        streamState.status == StreamStatus.LIVE ->
                            "RTMPS activo · ${(streamState.bitrate / 1000).coerceAtLeast(0)} kb/s"
                        streamState.error.isNotBlank() -> streamState.error
                        twitchState.isLive -> twitchState.streamTitle.ifBlank { "Canal en vivo" }
                        twitchState.status == TwitchConnectionStatus.CONNECTED ->
                            "Chat conectado · clave de emisión ${if (twitchState.hasStreamKey) "guardada" else "pendiente"}"
                        else -> "Conecta Twitch y guarda tu clave de emisión para iniciar."
                    },
                    color = Color(0xFFB8B8C2),
                )
            }
        }
        Button(
            onClick = if (streamState.status == StreamStatus.LIVE ||
                streamState.status == StreamStatus.CONNECTING
            ) {
                onStopStreaming
            } else {
                onStartStreaming
            },
            enabled = streamState.status !in setOf(
                StreamStatus.REQUESTING_PERMISSION,
                StreamStatus.STOPPING,
            ),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (streamState.status == StreamStatus.LIVE ||
                    streamState.status == StreamStatus.CONNECTING
                ) Color(0xFF4A2020) else Accent,
            ),
        ) {
            Text(
                if (streamState.status == StreamStatus.LIVE ||
                    streamState.status == StreamStatus.CONNECTING
                ) "Finalizar transmisión" else "Iniciar transmisión",
            )
        }
        OutlinedButton(onClick = onOpenChat, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Chat, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (twitchState.status == TwitchConnectionStatus.CONNECTED) "Abrir chat de Twitch" else "Configurar Twitch")
        }
        if (!twitchState.hasStreamKey) {
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text("Configurar clave de emisión")
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenScenes),
            colors = CardDefaults.cardColors(containerColor = Panel),
        ) {
            Row(
                Modifier.padding(20.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Mis escenas", fontWeight = FontWeight.Bold)
                    Text("$sceneCount guardadas", color = Color.LightGray)
                }
                Text("Abrir  ›", color = Accent)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "Android solicitará permiso de captura cada vez. Las ventanas de BOBBY no se excluyen automáticamente del video capturado.",
            color = Color.Gray,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun SourceChoice(title: String, description: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Panel),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(description, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SceneList(
    scenes: List<SceneDocument>,
    onCreate: () -> Unit,
    onSelect: (SceneEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text("Escenas", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        if (scenes.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(scenes, key = { it.scene.id }) { document ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(document.scene) },
                        colors = CardDefaults.cardColors(containerColor = Panel),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(document.scene.name, fontWeight = FontWeight.SemiBold)
                                Text("${document.layers.size} capas · Guardada localmente", color = Color.LightGray)
                            }
                            Text("›", color = Accent, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Crear escena")
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneEditor(
    scene: SceneDocument,
    selectedLayer: LayerEntity?,
    onBack: () -> Unit,
    onAddText: () -> Unit,
    onAddImage: () -> Unit,
    onAddSource: () -> Unit,
    chatMessages: List<TwitchChatMessage>,
    onSelectLayer: (Long) -> Unit,
    onUpdateLayer: (LayerEntity) -> Unit,
    onDeleteLayer: (LayerEntity) -> Unit,
    onDuplicateLayer: (LayerEntity) -> Unit,
    onMoveLayer: (LayerEntity, Int) -> Unit,
    onRename: () -> Unit,
    onDeleteScene: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Volver") }
            Column(Modifier.weight(1f)) {
                Text(scene.scene.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Editor de escena", color = Color.LightGray)
            }
            IconButton(onClick = onRename) { Icon(Icons.Default.Edit, contentDescription = "Cambiar nombre") }
            IconButton(onClick = onDeleteScene) { Icon(Icons.Default.Delete, contentDescription = "Eliminar escena") }
        }

        SceneCanvas(
            layers = scene.layers,
            selectedId = selectedLayer?.id,
            chatMessages = chatMessages,
            onSelect = onSelectLayer,
            onUpdateLayer = onUpdateLayer,
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAddText, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(" Texto")
            }
            OutlinedButton(onClick = onAddImage, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Image, contentDescription = null)
                Text(" Imagen")
            }
            OutlinedButton(onClick = onAddSource, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(" Fuente")
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("CAPAS", style = MaterialTheme.typography.labelLarge, color = Color.LightGray)
        Spacer(Modifier.height(6.dp))

        if (scene.layers.isEmpty()) {
            Text(
                "Añade texto, imagen, cámara o chat. Inicia el directo desde Inicio para capturar la pantalla.",
                color = Color.LightGray,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(scene.layers.sortedByDescending(LayerEntity::zOrder), key = { it.id }) { layer ->
                    LayerRow(
                        layer = layer,
                        selected = selectedLayer?.id == layer.id,
                        onSelect = { onSelectLayer(layer.id) },
                        onUpdate = onUpdateLayer,
                        onDuplicate = { onDuplicateLayer(layer) },
                        onDelete = { onDeleteLayer(layer) },
                        onMoveUp = { onMoveLayer(layer, 1) },
                        onMoveDown = { onMoveLayer(layer, -1) },
                    )
                }
            }
        }

        if (selectedLayer != null && !selectedLayer.locked) {
            Spacer(Modifier.height(8.dp))
            Text("Posición", color = Color.LightGray)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = {
                    onUpdateLayer(selectedLayer.copy(x = (selectedLayer.x - 0.025f).coerceAtLeast(0f)))
                }) { Text("←") }
                TextButton(onClick = {
                    onUpdateLayer(selectedLayer.copy(y = (selectedLayer.y - 0.025f).coerceAtLeast(0f)))
                }) { Text("↑") }
                TextButton(onClick = {
                    onUpdateLayer(selectedLayer.copy(y = (selectedLayer.y + 0.025f).coerceAtMost(0.9f)))
                }) { Text("↓") }
                TextButton(onClick = {
                    onUpdateLayer(selectedLayer.copy(x = (selectedLayer.x + 0.025f).coerceAtMost(0.9f)))
                }) { Text("→") }
                TextButton(onClick = {
                    val size = (selectedLayer.width - 0.04f).coerceAtLeast(0.1f)
                    onUpdateLayer(selectedLayer.copy(width = size, height = size))
                }) { Text("−") }
                TextButton(onClick = {
                    val size = (selectedLayer.width + 0.04f).coerceAtMost(0.9f)
                    onUpdateLayer(selectedLayer.copy(width = size, height = size))
                }) { Text("+") }
            }
            Text("Opacidad", color = Color.LightGray)
            Slider(
                value = selectedLayer.opacity,
                onValueChange = { onUpdateLayer(selectedLayer.copy(opacity = it)) },
                valueRange = 0f..1f,
            )
            if (selectedLayer.kind == "text") {
                Text("Tamaño del texto · ${selectedLayer.textSizeSp.toInt()} sp", color = Color.LightGray)
                Slider(
                    value = selectedLayer.textSizeSp,
                    onValueChange = { onUpdateLayer(selectedLayer.copy(textSizeSp = it)) },
                    valueRange = 12f..64f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("#FFFFFFFF", "#FFFF5252", "#FFFFD740", "#FF69F0AE").forEach { color ->
                        TextButton(onClick = { onUpdateLayer(selectedLayer.copy(textColorHex = color)) }) {
                            Text("●", color = parseColor(color))
                        }
                    }
                    TextButton(onClick = {
                        val next = when (selectedLayer.textAlignment) {
                            "start" -> "center"
                            "center" -> "end"
                            else -> "start"
                        }
                        onUpdateLayer(selectedLayer.copy(textAlignment = next))
                    }) {
                        Text(
                            when (selectedLayer.textAlignment) {
                                "center" -> "Centrar"
                                "end" -> "Derecha"
                                else -> "Izquierda"
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneCanvas(
    layers: List<LayerEntity>,
    selectedId: Long?,
    chatMessages: List<TwitchChatMessage>,
    onSelect: (Long) -> Unit,
    onUpdateLayer: (LayerEntity) -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).background(Color(0xFF070708)),
    ) {
        val canvasWidth = maxWidth
        val canvasHeight = maxHeight
        Text("VISTA PREVIA · 16:9", Modifier.align(Alignment.TopStart).padding(10.dp), color = Color.Gray)
        layers.sortedBy(LayerEntity::zOrder).filter(LayerEntity::visible).forEach { layer ->
            val selected = selectedId == layer.id
            val layerWidth = (canvasWidth * layer.width).coerceIn(44.dp, canvasWidth)
            val layerHeight = (canvasHeight * layer.height).coerceIn(30.dp, canvasHeight - 24.dp)
            val x = (canvasWidth * layer.x).coerceIn(0.dp, canvasWidth - layerWidth)
            val y = (canvasHeight * layer.y + 24.dp).coerceIn(24.dp, canvasHeight - layerHeight)
            val layerSurface = if (layer.kind == "image") {
                Modifier
            } else {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) Accent.copy(alpha = 0.24f) else Color(0xFF292930).copy(alpha = layer.opacity))
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = x, top = y)
                    .size(layerWidth, layerHeight)
                    .then(layerSurface)
                    .then(
                        if (layer.locked) Modifier else Modifier.pointerInput(
                            layer.id,
                            layer.x,
                            layer.y,
                            canvasWidth,
                            canvasHeight,
                        ) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val widthPx = canvasWidth.toPx().coerceAtLeast(1f)
                                val heightPx = (canvasHeight - 24.dp).toPx().coerceAtLeast(1f)
                                onUpdateLayer(
                                    layer.copy(
                                        x = (layer.x + dragAmount.x / widthPx)
                                            .coerceIn(0f, (1f - layer.width).coerceAtLeast(0f)),
                                        y = (layer.y + dragAmount.y / heightPx)
                                            .coerceIn(0f, (1f - layer.height).coerceAtLeast(0f)),
                                    ),
                                )
                            }
                        },
                    )
                    .clickable { onSelect(layer.id) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (layer.kind) {
                    "image" -> {
                    val image = rememberLayerImage(layer.imageUri)
                    if (image != null) {
                        Image(
                            bitmap = image,
                            contentDescription = layer.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                            alpha = layer.opacity,
                        )
                    } else {
                        Text(
                            if (layer.imageUri == null) "Imagen sin archivo" else "Imagen no disponible",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    }
                    RoomSceneRepository.CAMERA_FRONT, RoomSceneRepository.CAMERA_BACK -> {
                        CameraLayerPreview(layer.kind, Modifier.fillMaxSize())
                    }
                    RoomSceneRepository.CHAT_OVERLAY -> {
                        if (chatMessages.isEmpty()) {
                            Text(
                                "Conecta Twitch para mostrar el chat",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize().background(Color(0xAA111116))
                                    .padding(4.dp),
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                chatMessages.takeLast(4).forEach { message ->
                                    Text(
                                        "${message.displayName}: ${message.text}",
                                        color = if (message.isHighlighted) Accent else Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = layer.content,
                            color = parseColor(layer.textColorHex).copy(alpha = layer.opacity),
                            fontSize = layer.textSizeSp.sp,
                            textAlign = when (layer.textAlignment) {
                                "center" -> TextAlign.Center
                                "end" -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .background(parseColor(layer.textBackgroundHex).copy(alpha = layer.opacity)),
                        )
                    }
                }
            }
        }
        if (layers.none(LayerEntity::visible)) {
            Text("Lienzo vacío", Modifier.align(Alignment.Center), color = Color.Gray)
        }
    }
}

private fun parseColor(value: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrDefault(Color.White)

@Composable
private fun rememberLayerImage(uriString: String?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(uriString) { mutableStateOf<ImageBitmap?>(null) }
    var unavailable by remember(uriString) { mutableStateOf(false) }

    LaunchedEffect(uriString) {
        if (uriString != null) {
            try {
                bitmap = withContext(Dispatchers.IO) { decodeLayerImage(context, uriString) }
                unavailable = bitmap == null
            } catch (_: IOException) {
                unavailable = true
            } catch (_: SecurityException) {
                unavailable = true
            } catch (_: IllegalArgumentException) {
                unavailable = true
            }
        } else {
            unavailable = true
        }
    }

    return if (unavailable) null else bitmap
}

private fun decodeLayerImage(context: android.content.Context, uriString: String): ImageBitmap? {
    val uri = Uri.parse(uriString)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, bounds)
    } ?: throw IOException("No se pudo abrir la imagen.")

    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > 512 || bounds.outHeight / sampleSize > 512) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, options)?.asImageBitmap()
    } ?: throw IOException("No se pudo volver a abrir la imagen.")
}

private fun SceneDocument.toCompositionJson(): String = JSONArray().apply {
    layers.forEach { layer ->
        put(
            JSONObject()
                .put("id", layer.id)
                .put("sceneId", layer.sceneId)
                .put("kind", layer.kind)
                .put("label", layer.label)
                .put("content", layer.content)
                .put("imageUri", layer.imageUri)
                .put("x", layer.x)
                .put("y", layer.y)
                .put("width", layer.width)
                .put("height", layer.height)
                .put("opacity", layer.opacity)
                .put("textSizeSp", layer.textSizeSp)
                .put("textColorHex", layer.textColorHex)
                .put("textBackgroundHex", layer.textBackgroundHex)
                .put("textAlignment", layer.textAlignment)
                .put("zOrder", layer.zOrder)
                .put("visible", layer.visible)
                .put("locked", layer.locked),
        )
    }
}.toString()

@Composable
private fun LayerRow(
    layer: LayerEntity,
    selected: Boolean,
    onSelect: () -> Unit,
    onUpdate: (LayerEntity) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF302126) else Panel),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (layer.kind == "image") "▧" else "T", color = Accent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(layer.label, Modifier.weight(1f), maxLines = 1)
                IconButton(onClick = { onUpdate(layer.copy(visible = !layer.visible)) }) {
                    Icon(
                        if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (layer.visible) "Ocultar capa" else "Mostrar capa",
                    )
                }
                IconButton(onClick = { onUpdate(layer.copy(locked = !layer.locked)) }) {
                    Icon(
                        if (layer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (layer.locked) "Desbloquear capa" else "Bloquear capa",
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (layer.kind == com.bobby.studio.data.RoomSceneRepository.CAMERA_FRONT ||
                    layer.kind == com.bobby.studio.data.RoomSceneRepository.CAMERA_BACK
                ) {
                    TextButton(onClick = {
                        val switchToFront =
                            layer.kind == com.bobby.studio.data.RoomSceneRepository.CAMERA_BACK
                        onUpdate(
                            layer.copy(
                                kind = if (switchToFront) {
                                    com.bobby.studio.data.RoomSceneRepository.CAMERA_FRONT
                                } else {
                                    com.bobby.studio.data.RoomSceneRepository.CAMERA_BACK
                                },
                                label = if (switchToFront) "Cámara frontal" else "Cámara trasera",
                            ),
                        )
                    }) { Text("Cambiar cámara") }
                }
                TextButton(onClick = onMoveUp) { Text("Subir") }
                TextButton(onClick = onMoveDown) { Text("Bajar") }
                TextButton(onClick = onDuplicate) { Text("Duplicar") }
                TextButton(onClick = onDelete) { Text("Eliminar", color = Accent) }
            }
            if (layer.locked) {
                Text("Capa bloqueada", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    state: TwitchUiState,
    onClientIdChanged: (String) -> Unit,
    onSaveStreamKey: (String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    var streamKey by remember { mutableStateOf("") }
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Conectar Twitch", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (state.status == TwitchConnectionStatus.CONNECTED) {
                        "Conectado como ${state.login}"
                    } else {
                        "Autorización oficial de Twitch"
                    },
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Crea una aplicación en dev.twitch.tv/console/apps y pega aquí su Client ID público. BOBBY nunca pide tu contraseña ni un Client Secret.",
                    color = Color.LightGray,
                )
                OutlinedTextField(
                    value = state.clientId,
                    onValueChange = onClientIdChanged,
                    label = { Text("Client ID de Twitch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.status != TwitchConnectionStatus.WAITING_FOR_APPROVAL &&
                        state.status != TwitchConnectionStatus.REQUESTING_CODE,
                )
                Text(
                    if (state.hasStreamKey) {
                        "Clave de emisión guardada cifrada en este dispositivo."
                    } else {
                        "Añade la clave de emisión desde Twitch Creator Dashboard. Nunca se muestra ni se registra."
                    },
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = streamKey,
                    onValueChange = { streamKey = it.trim().take(256) },
                    label = { Text(if (state.hasStreamKey) "Reemplazar clave de emisión" else "Clave de emisión") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveStreamKey(streamKey)
                            streamKey = ""
                        },
                        enabled = streamKey.isNotBlank(),
                    ) {
                        Text("Guardar clave")
                    }
                    if (state.hasStreamKey) {
                        TextButton(onClick = { onSaveStreamKey("") }) {
                            Text("Eliminar clave")
                        }
                    }
                }
                when (state.status) {
                    TwitchConnectionStatus.CONNECTED -> Button(onClick = onDisconnect) {
                        Text("Desconectar Twitch")
                    }

                    TwitchConnectionStatus.WAITING_FOR_APPROVAL -> {
                        Text("En el navegador, confirma este código:", color = Color.LightGray)
                        Text(
                            state.deviceCode,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = Accent,
                        )
                        Button(onClick = {
                            val url = state.verificationUrl
                            if (url.startsWith("https://www.twitch.tv/") ||
                                url.startsWith("https://twitch.tv/")
                            ) {
                                uriHandler.openUri(url)
                            }
                        }) {
                            Text("Abrir página de autorización")
                        }
                        Text("Mantén BOBBY abierto mientras autorizas. El código vence automáticamente.")
                    }

                    TwitchConnectionStatus.REQUESTING_CODE,
                    TwitchConnectionStatus.CONNECTING_CHAT -> Text("Conectando con Twitch…")

                    TwitchConnectionStatus.DISCONNECTED,
                    TwitchConnectionStatus.ERROR -> Button(onClick = onConnect) {
                        Text("Conectar con Twitch")
                    }
                }
                if (state.error.isNotBlank()) {
                    Text(state.error, color = Accent)
                }
                if (state.status == TwitchConnectionStatus.CONNECTED) {
                    Text(
                        if (state.isLive) {
                            "En vivo · ${state.viewerCount ?: 0} espectadores · ${state.streamTitle}"
                        } else {
                            "Conectado · el canal no está en vivo"
                        },
                        color = Color.LightGray,
                    )
                }
            }
        }
        Text(
            "La captura se solicita a Android justo antes de transmitir. Solo se envían las capas visibles de texto, imagen, chat y una cámara; no se puede ocultar con garantía la interfaz de BOBBY dentro de MediaProjection.",
            color = Color.Gray,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun TwitchChatScreen(
    state: TwitchUiState,
    messages: List<TwitchChatMessage>,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    Column(
        modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("Chat de Twitch", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            if (state.status == TwitchConnectionStatus.CONNECTED) {
                "Conectado a #${state.login}"
            } else {
                "Conecta tu cuenta en Ajustes para leer y enviar mensajes."
            },
            color = Color.LightGray,
        )
        Spacer(Modifier.height(8.dp))
        if (state.error.isNotBlank()) {
            Text(state.error, color = Accent)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                val nameColor = remember(message.color) {
                    message.color?.let { hex ->
                        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
                    } ?: Accent
                }
                Column(
                    Modifier.fillMaxWidth()
                        .background(Panel, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        message.displayName,
                        color = nameColor,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(message.text, color = Color.White)
                }
            }
            if (messages.isEmpty()) {
                item {
                    Text(
                        "Todavía no hay mensajes.",
                        color = Color.Gray,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(500).replace("\n", "") },
                modifier = Modifier.weight(1f),
                label = { Text("Escribe al chat") },
                enabled = state.status == TwitchConnectionStatus.CONNECTED,
                singleLine = true,
            )
            Button(
                onClick = {
                    onSend(draft)
                    draft = ""
                },
                enabled = state.status == TwitchConnectionStatus.CONNECTED && draft.isNotBlank(),
            ) {
                Text("Enviar")
            }
        }
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(title, initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun ImagePicker(onSelected: (Uri) -> Unit, onDismiss: () -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onSelected(uri) else onDismiss()
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        picker.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
    }
}
