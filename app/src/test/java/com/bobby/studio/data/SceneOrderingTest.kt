package com.bobby.studio.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SceneOrderingTest {
    private val layers = listOf(
        LayerEntity(id = 10, sceneId = 1, kind = "text", label = "A", zOrder = 0),
        LayerEntity(id = 20, sceneId = 1, kind = "text", label = "B", zOrder = 1),
        LayerEntity(id = 30, sceneId = 1, kind = "image", label = "C", zOrder = 2),
    )

    @Test
    fun movingLayerUpChangesOrderAndNormalizesPositions() {
        val moved = SceneOrdering.move(layers, layerId = 20, delta = 1)

        assertEquals(listOf(10L, 30L, 20L), moved.map(LayerEntity::id))
        assertEquals(listOf(0, 1, 2), moved.map(LayerEntity::zOrder))
    }

    @Test
    fun movingFirstLayerDownChangesOrder() {
        val moved = SceneOrdering.move(layers, layerId = 20, delta = -1)

        assertEquals(listOf(20L, 10L, 30L), moved.map(LayerEntity::id))
    }

    @Test
    fun movingAtBoundaryOrUnknownLayerKeepsOrder() {
        assertEquals(layers, SceneOrdering.move(layers, layerId = 30, delta = 1))
        assertEquals(layers, SceneOrdering.move(layers, layerId = 999, delta = -1))
    }
}
