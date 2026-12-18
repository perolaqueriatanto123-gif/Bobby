package com.bobby.studio.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SceneDocument(
    val scene: SceneEntity,
    val layers: List<LayerEntity>,
)

class RoomSceneRepository(private val dao: SceneDao) {
    val scenes: Flow<List<SceneDocument>> =
        dao.observeScenes().map { entries ->
            entries.map { entry ->
                SceneDocument(entry.scene, entry.layers.sortedBy(LayerEntity::zOrder))
            }
        }

    suspend fun ensureStarterScene() {
        if (dao.sceneCount() == 0) {
            dao.insertScene(SceneEntity(name = "Mi primera escena"))
        }
    }

    suspend fun createScene(name: String) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "El nombre de la escena no puede estar vacío." }
        dao.insertScene(SceneEntity(name = cleanName))
    }

    suspend fun renameScene(scene: SceneEntity, name: String) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "El nombre de la escena no puede estar vacío." }
        dao.updateScene(scene.copy(name = cleanName))
    }

    suspend fun deleteScene(scene: SceneEntity) = dao.deleteScene(scene)

    suspend fun addTextLayer(sceneId: Long, text: String): Long {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "El texto no puede estar vacío." }
        val layers = dao.getLayers(sceneId)
        return dao.insertLayer(
            LayerEntity(
                sceneId = sceneId,
                kind = "text",
                label = cleanText.take(28),
                content = cleanText,
                zOrder = layers.size,
            ),
        )
    }

    suspend fun addImageLayer(sceneId: Long, uri: String, displayName: String): Long {
        require(uri.isNotBlank()) { "La imagen seleccionada no tiene una dirección válida." }
        val layers = dao.getLayers(sceneId)
        return dao.insertLayer(
            LayerEntity(
                sceneId = sceneId,
                kind = "image",
                label = displayName.ifBlank { "Imagen" },
                imageUri = uri,
                zOrder = layers.size,
                width = 0.32f,
                height = 0.32f,
            ),
        )
    }

    suspend fun addCameraLayer(sceneId: Long, lensFacing: String): Long {
        require(lensFacing == CAMERA_FRONT || lensFacing == CAMERA_BACK) {
            "La cámara seleccionada no es válida."
        }
        val layers = dao.getLayers(sceneId)
        return dao.insertLayer(
            LayerEntity(
                sceneId = sceneId,
                kind = lensFacing,
                label = if (lensFacing == CAMERA_FRONT) "Cámara frontal" else "Cámara trasera",
                zOrder = layers.size,
                width = 0.32f,
                height = 0.32f,
            ),
        )
    }

    suspend fun addChatLayer(sceneId: Long): Long {
        val layers = dao.getLayers(sceneId)
        return dao.insertLayer(
            LayerEntity(
                sceneId = sceneId,
                kind = CHAT_OVERLAY,
                label = "Chat de Twitch",
                zOrder = layers.size,
                width = 0.48f,
                height = 0.44f,
            ),
        )
    }

    suspend fun updateLayer(layer: LayerEntity) = dao.updateLayer(layer)

    suspend fun deleteLayer(layer: LayerEntity) = dao.deleteLayer(layer)

    suspend fun duplicateLayer(layer: LayerEntity) {
        val layers = dao.getLayers(layer.sceneId)
        dao.insertLayer(
            layer.copy(
                id = 0,
                label = "${layer.label} copia",
                x = (layer.x + 0.04f).coerceAtMost(0.9f),
                y = (layer.y + 0.04f).coerceAtMost(0.9f),
                zOrder = layers.size,
            ),
        )
    }

    suspend fun reorderLayers(sceneId: Long, layerId: Long, delta: Int) {
        val current = dao.getLayers(sceneId).sortedBy(LayerEntity::zOrder)
        val reordered = SceneOrdering.move(current, layerId, delta)
        reordered.forEach { dao.updateLayer(it) }
    }

    companion object {
        const val CAMERA_FRONT = "camera_front"
        const val CAMERA_BACK = "camera_back"
        const val CHAT_OVERLAY = "chat_overlay"
    }
}
