package com.example.threeking.ink

import kotlin.math.hypot
import kotlin.math.min

enum class Terrain(val label: String) {
    PLAIN("平原"),
    GRASS("草原"),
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
        set(value) {
            field = value
            roadBuckets = null
        }
    var ports: List<Pair<Float, Float>> = emptyList()
    private var roadBuckets: Array<MutableList<Seg>>? = null

    private const val YELLOW_W = 0.012f
    private const val YANGTZE_W = 0.014f
    private const val HAN_W = 0.008f
    private const val ROAD_GRID = 48
    const val ROAD_HALF = 0.008f
    const val ROAD_FADE = 0.013f
    private const val ROAD_PAD = 0.016f
    const val PEAK_REACH = 0.030f
    const val HILL_REACH = 0.052f

    fun bindSites(sites: List<Site>) {
        val byId = sites.associateBy { it.id }
        roads = sites.flatMap { site ->
            site.links.filter { it > site.id }.mapNotNull { link ->
                byId[link]?.let { Seg(site.x, site.y, it.x, it.y) }
            }
        }
        ports = sites.filter { it.kind == SiteKind.PORT }.map { it.x to it.y }
    }

    fun terrainAt(x: Float, y: Float): Terrain {
        val ground = groundAt(x, y)
        if (ground == Terrain.PLAIN || ground == Terrain.GRASS || ground == Terrain.FOREST) {
            if (nearRoad(x, y)) return Terrain.ROAD
        }
        return ground
    }

    /** 不含道路覆盖的地面，给底图上色用。 */
    fun groundAt(x: Float, y: Float): Terrain {
        if (!Geo.landAt(x, y)) return Terrain.SEA
        val yellow = Geo.distToChain(x, y, Geo.yellow)
        val yangtze = Geo.distToChain(x, y, Geo.yangtze)
        val han = Geo.distToChain(x, y, Geo.han)
        val wet = Geo.inLake(x, y) || yellow < YELLOW_W || yangtze < YANGTZE_W || han < HAN_W
        if (wet) {
            if (nearPort(x, y, 0.02f)) return Terrain.FORD
            return Terrain.WATER
        }
        val peak = peakDistance(x, y)
        if (peak < PEAK_REACH) {
            if (nearPlank(x, y)) return Terrain.PLANK
            return Terrain.MOUNTAIN
        }
        if (peak < HILL_REACH) return Terrain.HILL
        return coverAt(x, y)
    }

    /** 山和丘底下的地面，给底图上色，避免再画出圆斑。 */
    fun coverAt(x: Float, y: Float): Terrain {
        if (forested(x, y)) return Terrain.FOREST
        if (grassland(x, y)) return Terrain.GRASS
        return Terrain.PLAIN
    }

    private fun forested(x: Float, y: Float): Boolean {
        val south = y > Geo.chainY(Geo.yangtze, x) + 0.02f && Geo.noise(x * 28f, y * 28f) > 0.42f
        val shu = x < 0.38f && y > 0.52f && Geo.noise(x * 22f, y * 22f) > 0.48f
        return south || shu
    }

    /** 凉州、河套和北边塞外是草原。河北、中原仍是平原。 */
    private fun grassland(x: Float, y: Float): Boolean {
        val west = x < 0.36f && y < 0.40f
        val ordos = x in 0.28f..0.50f && y < Geo.chainY(Geo.yellow, x) - 0.012f
        val frontier = y < 0.16f && x > 0.46f
        if (!west && !ordos && !frontier) return false
        return Geo.noise(x * 10f, y * 10f) > 0.30f
    }

    fun peakDistance(x: Float, y: Float): Float {
        var best = 9f
        for (peak in Geo.peaks) {
            val d = hypot(x - peak.x, y - peak.y) / peak.scale
            best = min(best, d)
        }
        return best
    }

    fun roadDistance(x: Float, y: Float): Float {
        val buckets = roadBuckets ?: buildRoadBuckets().also { roadBuckets = it }
        val qx = (x * ROAD_GRID).toInt().coerceIn(0, ROAD_GRID - 1)
        val qy = (y * ROAD_GRID).toInt().coerceIn(0, ROAD_GRID - 1)
        var best = 9f
        for (dy in -1..1) {
            for (dx in -1..1) {
                val ix = qx + dx
                val iy = qy + dy
                if (ix !in 0 until ROAD_GRID || iy !in 0 until ROAD_GRID) continue
                for (seg in buckets[iy * ROAD_GRID + ix]) {
                    best = min(best, Geo.distToSeg(x, y, seg.ax, seg.ay, seg.bx, seg.by))
                }
            }
        }
        return best
    }

    private fun nearRoad(x: Float, y: Float): Boolean = roadDistance(x, y) < ROAD_HALF

    private fun buildRoadBuckets(): Array<MutableList<Seg>> {
        val buckets = Array(ROAD_GRID * ROAD_GRID) { mutableListOf<Seg>() }
        for (seg in roads) {
            val minX = minOf(seg.ax, seg.bx) - ROAD_PAD
            val maxX = maxOf(seg.ax, seg.bx) + ROAD_PAD
            val minY = minOf(seg.ay, seg.by) - ROAD_PAD
            val maxY = maxOf(seg.ay, seg.by) + ROAD_PAD
            val x0 = (minX * ROAD_GRID).toInt().coerceIn(0, ROAD_GRID - 1)
            val x1 = (maxX * ROAD_GRID).toInt().coerceIn(0, ROAD_GRID - 1)
            val y0 = (minY * ROAD_GRID).toInt().coerceIn(0, ROAD_GRID - 1)
            val y1 = (maxY * ROAD_GRID).toInt().coerceIn(0, ROAD_GRID - 1)
            for (iy in y0..y1) {
                for (ix in x0..x1) buckets[iy * ROAD_GRID + ix] += seg
            }
        }
        return buckets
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
