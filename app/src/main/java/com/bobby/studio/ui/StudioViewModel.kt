package com.bobby.studio.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import com.bobby.studio.data.LayerEntity
import com.bobby.studio.data.RoomSceneRepository
import com.bobby.studio.data.SceneDocument
import com.bobby.studio.data.SceneEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StudioViewModel(private val repository: RoomSceneRepository) : ViewModel() {
    val scenes = repository.scenes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    init {
        viewModelScope.launch { repository.ensureStarterScene() }
    }

    fun createScene(name: String, onError: (String) -> Unit) = launchSafely(onError) {
        repository.createScene(name)
    }

    fun renameScene(scene: SceneEntity, name: String, onError: (String) -> Unit) =
        launchSafely(onError) { repository.renameScene(scene, name) }

    fun deleteScene(scene: SceneEntity, onError: (String) -> Unit) =
        launchSafely(onError) { repository.deleteScene(scene) }

    fun addText(scene: SceneDocument, text: String, onError: (String) -> Unit) =
        launchSafely(onError) { repository.addTextLayer(scene.scene.id, text) }

    fun addImage(scene: SceneDocument, uri: String, label: String, onError: (String) -> Unit) =
        launchSafely(onError) { repository.addImageLayer(scene.scene.id, uri, label) }

    fun updateLayer(layer: LayerEntity, onError: (String) -> Unit = {}) =
        launchSafely(onError) { repository.updateLayer(layer) }

    fun deleteLayer(layer: LayerEntity, onError: (String) -> Unit = {}) =
        launchSafely(onError) { repository.deleteLayer(layer) }

    fun duplicateLayer(layer: LayerEntity, onError: (String) -> Unit = {}) =
        launchSafely(onError) { repository.duplicateLayer(layer) }

    fun moveLayer(sceneId: Long, layerId: Long, delta: Int, onError: (String) -> Unit = {}) =
        launchSafely(onError) { repository.reorderLayers(sceneId, layerId, delta) }

    private fun launchSafely(onError: (String) -> Unit, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onError(error.message ?: "No se pudo completar la operación.")
            }
        }
    }

    class Factory(private val repository: RoomSceneRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(StudioViewModel::class.java))
            return StudioViewModel(repository) as T
        }
    }
}
