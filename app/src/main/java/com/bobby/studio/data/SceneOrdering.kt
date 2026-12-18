package com.bobby.studio.data

object SceneOrdering {
    fun move(layers: List<LayerEntity>, layerId: Long, delta: Int): List<LayerEntity> {
        if (delta == 0) return layers
        val ordered = layers.sortedBy(LayerEntity::zOrder)
        val from = ordered.indexOfFirst { it.id == layerId }
        if (from < 0) return ordered
        val to = (from + delta.sign()).coerceIn(ordered.indices)
        if (from == to) return ordered

        val mutable = ordered.toMutableList()
        val moved = mutable.removeAt(from)
        mutable.add(to, moved)
        return mutable.mapIndexed { index, layer -> layer.copy(zOrder = index) }
    }

    private fun Int.sign(): Int = if (this > 0) 1 else -1
}
