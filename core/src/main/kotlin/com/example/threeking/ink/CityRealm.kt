package com.example.threeking.ink

/**
 * 城关领地。每格归离它最近的城、关或港。
 * 无主的近处不着色。境外灰地不在格子里，保持灰色。
 * 这和战斗里部队周围的势力范围不是同一件事。
 */
class CityRealm(grid: HexGrid, sites: List<Site>) {
    private val nearest = HashMap<Long, String>()

    init {
        for (cell in grid.cells) {
            val site = nearestSite(cell.x, cell.y, sites) ?: continue
            nearest[key(cell.q, cell.r)] = site.id
        }
    }

    fun siteAt(q: Int, r: Int): String? = nearest[key(q, r)]

    fun forceAt(q: Int, r: Int, ownerOf: (String) -> String?): String? {
        val siteId = siteAt(q, r) ?: return null
        return ownerOf(siteId)
    }

    companion object {
        const val ALPHA = 0.16f
        const val LABEL = "领地"
        const val BUTTON = "realm"

        fun nearestSite(x: Float, y: Float, sites: List<Site>): Site? {
            var best: Site? = null
            var bestD = Float.POSITIVE_INFINITY
            for (site in sites) {
                val dx = x - site.x
                val dy = y - site.y
                val distance = dx * dx + dy * dy
                if (distance < bestD) {
                    bestD = distance
                    best = site
                }
            }
            return best
        }
    }

    private fun key(q: Int, r: Int): Long = q.toLong() shl 32 or (r.toLong() and 0xffffffffL)
}
