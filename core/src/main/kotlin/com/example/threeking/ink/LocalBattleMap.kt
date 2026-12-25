package com.example.threeking.ink

enum class LocalMark {
    GROUND,
    CITY,
    GATE,
    DOCK,
    WALL,
}

data class LocalCell(
    val q: Int,
    val r: Int,
    val terrain: Terrain,
    val mark: LocalMark,
    val wallSide: Int? = null,
)

/**
 * 一座城、关或港的 24×24 小地图。同一座城每次地形相同。
 * 本场只出现目标这一处，邻近城关不画进来。
 */
class LocalBattleMap(
    val site: Site,
    val cells: List<LocalCell>,
    val wallHp: List<Int>,
    val wallMax: Int,
    val field: Boolean = false,
    val roadFrom: String? = null,
    val roadTo: String? = null,
) {
    private val index = cells.associateBy { key(it.q, it.r) }

    fun at(q: Int, r: Int): LocalCell? = index[key(q, r)]

    fun cityCells(): List<LocalCell> = cells.filter { it.mark == LocalMark.CITY || it.mark == LocalMark.GATE || it.mark == LocalMark.DOCK }

    fun wallCells(): List<LocalCell> = cells.filter { it.mark == LocalMark.WALL }

    fun wallSides(): Set<Int> = wallCells().mapNotNull { it.wallSide }.toSet()

    fun withWalls(hp: List<Int>): LocalBattleMap = LocalBattleMap(site, cells, hp, wallMax, field, roadFrom, roadTo)

    fun pick(dataX: Float, dataY: Float): LocalCell? {
        val q = (dataX * SIZE).toInt()
        val r = (dataY * SIZE).toInt()
        return at(q, r)
    }

    fun neighbors(q: Int, r: Int): List<Hex> {
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        return dirs.mapNotNull { (dq, dr) ->
            val nq = q + dq
            val nr = r + dr
            if (at(nq, nr) == null) null else Hex(nq, nr)
        }
    }

    fun citySpan(): Int {
        val city = cityCells()
        if (city.isEmpty()) return 0
        val wide = city.maxOf { it.q } - city.minOf { it.q } + 1
        val tall = city.maxOf { it.r } - city.minOf { it.r } + 1
        return maxOf(wide, tall)
    }

    companion object {
        const val SIZE = 24
        const val CENTER = 12
        const val SAMPLE_SPAN = 0.10f
        const val OPEN = "local-map"
        const val LEAVE = "leave-local"
        const val LEAVE_LABEL = "撤回全国图"
        const val FIELD_NAME = "官道"

        fun generate(site: Site, sites: List<Site>, wallsHp: List<Int>? = null): LocalBattleMap {
            TerrainField.bindSites(sites)
            val passEdge = if (site.kind == SiteKind.PASS) passEdgeOf(site, sites) else null
            val city = cityKeys(site, passEdge)
            val walls = wallKeys(site, city, passEdge)
            val cells = ArrayList<LocalCell>(SIZE * SIZE)
            for (r in 0 until SIZE) {
                for (q in 0 until SIZE) {
                    val terrain = sample(site, q, r)
                    val key = key(q, r)
                    val mark = when {
                        key in walls -> LocalMark.WALL
                        key in city && site.kind == SiteKind.PORT -> LocalMark.DOCK
                        key in city && site.kind == SiteKind.PASS -> LocalMark.GATE
                        key in city -> LocalMark.CITY
                        else -> LocalMark.GROUND
                    }
                    val side = if (mark == LocalMark.WALL) wallSideOf(q, r, city, passEdge) else null
                    cells += LocalCell(q, r, terrain, mark, side)
                }
            }
            val max = CityWorks.wallMax(site.kind, site.tier)
            val count = CityWorks.wallCount(site.kind)
            val hp = if (wallsHp != null && wallsHp.size == count) wallsHp else List(count) { max }
            return LocalBattleMap(site, cells, hp, max)
        }

        fun generateField(from: Site, to: Site, sites: List<Site>): LocalBattleMap {
            TerrainField.bindSites(sites)
            val midX = (from.x + to.x) / 2f
            val midY = (from.y + to.y) / 2f
            val roadFrom = if (from.id <= to.id) from.id else to.id
            val roadTo = if (from.id <= to.id) to.id else from.id
            val site = Site(
                id = "field:$roadFrom:$roadTo",
                name = FIELD_NAME,
                kind = SiteKind.PORT,
                x = midX,
                y = midY,
                region = from.region,
                tier = 3,
                startForce = null,
                note = "",
                links = emptyList(),
            )
            val cells = ArrayList<LocalCell>(SIZE * SIZE)
            for (r in 0 until SIZE) {
                for (q in 0 until SIZE) {
                    cells += LocalCell(q, r, sample(site, q, r), LocalMark.GROUND)
                }
            }
            return LocalBattleMap(site, cells, emptyList(), 0, field = true, roadFrom = roadFrom, roadTo = roadTo)
        }

        fun worldOf(q: Int, r: Int): Pair<Float, Float> {
            val size = 1f / SIZE
            return (q + 0.5f) * size to (r + 0.5f) * size
        }

        private fun sample(site: Site, q: Int, r: Int): Terrain {
            val step = SAMPLE_SPAN / SIZE
            val x = site.x + (q - CENTER + 0.5f) * step
            val y = site.y + (r - CENTER + 0.5f) * step
            return TerrainField.terrainAt(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        }

        private fun cityKeys(site: Site, passEdge: Int?): Set<Long> {
            val out = HashSet<Long>()
            when (site.kind) {
                SiteKind.CITY -> {
                    val half = if (site.tier <= 1) 2 else 1
                    for (dr in -half..half) {
                        for (dq in -half..half) {
                            out += key(CENTER + dq, CENTER + dr)
                        }
                    }
                }
                SiteKind.PASS -> {
                    if (passEdge == 5) {
                        for (dq in -1..1) out += key(CENTER + dq, CENTER)
                    } else {
                        for (dr in -1..1) out += key(CENTER, CENTER + dr)
                    }
                }
                SiteKind.PORT -> {
                    for (dq in -1..1) out += key(CENTER + dq, CENTER)
                }
            }
            return out
        }

        private fun wallKeys(site: Site, city: Set<Long>, passEdge: Int?): Set<Long> {
            val count = CityWorks.wallCount(site.kind)
            if (count <= 0) return emptySet()
            val out = HashSet<Long>()
            if (count == 1) {
                if (passEdge == 5) {
                    for (dq in -1..1) out += key(CENTER + dq, CENTER - 1)
                } else {
                    for (dr in -1..1) out += key(CENTER - 1, CENTER + dr)
                }
                return out
            }
            val dirs = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
            for (r in 0 until SIZE) {
                for (q in 0 until SIZE) {
                    if (key(q, r) !in city) continue
                    for ((dq, dr) in dirs) {
                        val nq = q + dq
                        val nr = r + dr
                        if (nq !in 0 until SIZE || nr !in 0 until SIZE) continue
                        if (key(nq, nr) !in city) out += key(nq, nr)
                    }
                }
            }
            return out
        }

        private fun wallSideOf(q: Int, r: Int, city: Set<Long>, passEdge: Int?): Int {
            if (passEdge != null) return passEdge
            val dirs = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
            for (side in dirs.indices) {
                val nq = q - dirs[side].first
                val nr = r - dirs[side].second
                if (key(nq, nr) in city) return side
            }
            return 0
        }

        private fun passEdgeOf(site: Site, sites: List<Site>): Int {
            val byId = sites.associateBy { it.id }
            val linked = site.links.mapNotNull { byId[it] }
            if (linked.size < 2) return 4
            val dx = linked.maxOf { it.x } - linked.minOf { it.x }
            val dy = linked.maxOf { it.y } - linked.minOf { it.y }
            return CityWorks.passEdge(dx, dy)
        }

        private fun key(q: Int, r: Int): Long = q.toLong() shl 32 or (r.toLong() and 0xffffffffL)
    }
}

/** 小地图上的颜色。只给画面和测试核对城、墙、地形。 */
object LocalMapPaint {
    fun terrainRgb(terrain: Terrain): Triple<Float, Float, Float> = when (terrain) {
        Terrain.PLAIN, Terrain.ROAD -> Triple(0.72f, 0.66f, 0.42f)
        Terrain.GRASS -> Triple(0.62f, 0.70f, 0.32f)
        Terrain.FOREST -> Triple(0.22f, 0.42f, 0.20f)
        Terrain.HILL -> Triple(0.58f, 0.52f, 0.32f)
        Terrain.MOUNTAIN -> Triple(0.42f, 0.38f, 0.30f)
        Terrain.WATER, Terrain.FORD -> Triple(0.28f, 0.48f, 0.62f)
        Terrain.PLANK -> Triple(0.50f, 0.40f, 0.26f)
        Terrain.SEA -> Triple(0.16f, 0.32f, 0.46f)
    }

    fun cityRgb() = Triple(0.62f, 0.48f, 0.28f)
    fun wallRgb() = Triple(0.38f, 0.28f, 0.18f)
    fun dockRgb() = Triple(0.46f, 0.40f, 0.28f)
    const val FIRE_TEXTURE = LocalFire.TEXTURE
}
