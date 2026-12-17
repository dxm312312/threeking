package com.example.threeking.ink

import kotlin.math.floor
import kotlin.math.sqrt

data class HexCell(val q: Int, val r: Int, val x: Float, val y: Float, val terrain: Terrain)

/**
 * 尖顶六角格。size 是中心到顶点的距离。
 * 整个 0..1 的图宽大约排 64 列。
 */
class HexGrid {
    val size: Float = 1f / (64f * sqrt(3f))
    val originX = -0.03f
    val originY = -0.03f
    val cells: List<HexCell>
    private val index: Map<Long, HexCell>

    init {
        val found = ArrayList<HexCell>()
        val map = HashMap<Long, HexCell>()
        var r = -6
        while (r < 120) {
            var q = -8
            while (q < 110) {
                val point = axialToWorld(q, r)
                if (point.first in -0.04f..1.04f && point.second in -0.04f..1.04f && Geo.landAt(point.first, point.second)) {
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
        val x = size * (SQRT3 * q + SQRT3 / 2f * r) + originX
        val y = size * (1.5f * r) + originY
        return x to y
    }

    fun worldToAxial(x: Float, y: Float): Pair<Int, Int> {
        val lx = x - originX
        val ly = y - originY
        val q = (SQRT3 / 3f * lx - 1f / 3f * ly) / size
        val r = (2f / 3f * ly) / size
        return roundAxial(q, r)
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
        private val SQRT3 = sqrt(3f)
        private val NEIGHBORS = listOf(1 to 0, 1 to -1, 0 to -1, -1 to 0, -1 to 1, 0 to 1)

        fun roundAxial(q: Float, r: Float): Pair<Int, Int> {
            val s = -q - r
            var rq = rint(q)
            var rr = rint(r)
            val rs = rint(s)
            val dq = kotlin.math.abs(rq - q)
            val dr = kotlin.math.abs(rr - r)
            val ds = kotlin.math.abs(rs - s)
            if (dq > dr && dq > ds) rq = -rr - rs
            else if (dr > ds) rr = -rq - rs
            return rq.toInt() to rr.toInt()
        }

        private fun rint(v: Float): Float = if (v >= 0f) floor(v + 0.5f) else kotlin.math.ceil(v - 0.5f)
    }
}
