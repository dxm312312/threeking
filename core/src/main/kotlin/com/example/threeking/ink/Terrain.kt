package com.example.threeking.ink

import kotlin.math.hypot
import kotlin.math.min

enum class Terrain(val label: String) {
    PLAIN("平原"),
    ROAD("道路"),
    FOREST("森林"),
    HILL("丘陵"),
    MOUNTAIN("高山"),
    WATER("水域"),
    FORD("渡口"),
    PLANK("栈道"),
    SEA("海洋"),
}

object TerrainField {
    data class Seg(val ax: Float, val ay: Float, val bx: Float, val by: Float)

    var roads: List<Seg> = emptyList()
    var ports: List<Pair<Float, Float>> = emptyList()

    private const val YELLOW_W = 0.012f
    private const val YANGTZE_W = 0.014f
    private const val HAN_W = 0.008f

    fun terrainAt(x: Float, y: Float): Terrain {
        if (!Geo.landAt(x, y)) return Terrain.SEA
        val yellow = Geo.distToChain(x, y, Geo.yellow)
        val yangtze = Geo.distToChain(x, y, Geo.yangtze)
        val han = Geo.distToChain(x, y, Geo.han)
        val wet = Geo.inLake(x, y) || yellow < YELLOW_W || yangtze < YANGTZE_W || han < HAN_W
        if (wet) {
            if (nearPort(x, y, 0.02f)) return Terrain.FORD
            return Terrain.WATER
        }
        val peak = nearestPeak(x, y)
        if (peak < 0.030f) {
            if (nearPlank(x, y)) return Terrain.PLANK
            return Terrain.MOUNTAIN
        }
        if (peak < 0.052f) return Terrain.HILL
        if (nearRoad(x, y)) return Terrain.ROAD
        if (forested(x, y)) return Terrain.FOREST
        return Terrain.PLAIN
    }

    private fun forested(x: Float, y: Float): Boolean {
        val south = y > Geo.chainY(Geo.yangtze, x) + 0.02f && Geo.noise(x * 28f, y * 28f) > 0.42f
        val shu = x < 0.30f && y > 0.60f && Geo.noise(x * 22f, y * 22f) > 0.48f
        return south || shu
    }

    private fun nearestPeak(x: Float, y: Float): Float {
        var best = 9f
        for (peak in Geo.peaks) {
            val d = hypot(x - peak.x, y - peak.y) / peak.scale
            best = min(best, d)
        }
        return best
    }

    private fun nearRoad(x: Float, y: Float): Boolean {
        for (seg in roads) {
            if (Geo.distToSeg(x, y, seg.ax, seg.ay, seg.bx, seg.by) < 0.008f) return true
        }
        return false
    }

    private fun nearPort(x: Float, y: Float, reach: Float): Boolean {
        for (port in ports) {
            if (hypot(x - port.first, y - port.second) < reach) return true
        }
        return false
    }

    private fun nearPlank(x: Float, y: Float): Boolean {
        for ((a, b) in Geo.plank) {
            if (Geo.distToSeg(x, y, a.first, a.second, b.first, b.second) < 0.018f) return true
        }
        return false
    }
}
