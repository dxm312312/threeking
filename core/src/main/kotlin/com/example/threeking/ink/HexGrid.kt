package com.example.threeking.ink

import kotlin.math.floor

data class HexCell(val q: Int, val r: Int, val x: Float, val y: Float, val terrain: Terrain)

/**
 * 正方形格子。q 向东，r 向南。邻格只有上下左右，斜向不算。
 * size 是一格的边长。整个 0..1 的图宽大约排 64 列。
 */
class HexGrid {
    val size: Float = 1f / 64f
    val originX = 0f
    val originY = 0f
    val cells: List<HexCell>
    private val index: Map<Long, HexCell>

    init {
        val found = ArrayList<HexCell>()
        val map = HashMap<Long, HexCell>()
        var r = -2
        while (r < 68) {
            var q = -2
            while (q < 68) {
                val point = axialToWorld(q, r)
                if (point.first in -0.02f..1.02f && point.second in -0.02f..1.02f && Geo.landAt(point.first, point.second)) {
                    val cell = HexCell(q, r, point.first, point.second, TerrainField.terrainAt(point.first, point.second))
                    found += cell
                    map[key(q, r)] = cell
                }
                q++
            }
            r++
        }
        cells = found
        index = map
    }

    fun axialToWorld(q: Int, r: Int): Pair<Float, Float> {
        val x = originX + (q + 0.5f) * size
        val y = originY + (r + 0.5f) * size
        return x to y
    }

    fun worldToAxial(x: Float, y: Float): Pair<Int, Int> {
        val q = floor((x - originX) / size).toInt()
        val r = floor((y - originY) / size).toInt()
        return q to r
    }

    fun at(q: Int, r: Int): HexCell? = index[key(q, r)]

    fun around(q: Int, r: Int): List<HexCell> {
        return NEIGHBORS.mapNotNull { (dq, dr) -> at(q + dq, r + dr) }
    }

    fun atWorld(x: Float, y: Float): HexCell? {
        val (q, r) = worldToAxial(x, y)
        return at(q, r)
    }

    private fun key(q: Int, r: Int): Long = q.toLong() shl 32 or (r.toLong() and 0xffffffffL)

    companion object {
        val NEIGHBORS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}
