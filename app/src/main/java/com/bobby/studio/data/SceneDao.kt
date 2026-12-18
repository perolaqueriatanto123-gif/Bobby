package com.bobby.studio.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SceneDao {
    @Transaction
    @Query("SELECT * FROM scenes ORDER BY createdAt, id")
    fun observeScenes(): Flow<List<SceneWithLayers>>

    @Insert
    suspend fun insertScene(scene: SceneEntity): Long

    @Update
    suspend fun updateScene(scene: SceneEntity)

    @Delete
    suspend fun deleteScene(scene: SceneEntity)

    @Insert
    suspend fun insertLayer(layer: LayerEntity): Long

    @Update
    suspend fun updateLayer(layer: LayerEntity)

    @Delete
    suspend fun deleteLayer(layer: LayerEntity)

    @Query("SELECT * FROM scene_layers WHERE sceneId = :sceneId ORDER BY zOrder, id")
    suspend fun getLayers(sceneId: Long): List<LayerEntity>

    @Query("SELECT COUNT(*) FROM scenes")
    suspend fun sceneCount(): Int
}
