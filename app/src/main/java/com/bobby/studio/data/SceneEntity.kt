package com.bobby.studio.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "scenes")
data class SceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "scene_layers",
    foreignKeys = [
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["sceneId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sceneId")],
)
data class LayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sceneId: Long,
    val kind: String,
    val label: String,
    val content: String = "",
    val imageUri: String? = null,
    val x: Float = 0.08f,
    val y: Float = 0.08f,
    val width: Float = 0.55f,
    val height: Float = 0.18f,
    val opacity: Float = 1f,
    val textSizeSp: Float = 24f,
    val textColorHex: String = "#FFFFFFFF",
    val textBackgroundHex: String = "#00000000",
    val textAlignment: String = "start",
    val zOrder: Int = 0,
    val visible: Boolean = true,
    val locked: Boolean = false,
)

data class SceneWithLayers(
    @androidx.room.Embedded val scene: SceneEntity,
    @androidx.room.Relation(parentColumn = "id", entityColumn = "sceneId")
    val layers: List<LayerEntity>,
)
