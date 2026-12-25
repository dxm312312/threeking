package com.example.threeking.ink

/**
 * 城关领地。全国概览按点离最近的城、关或港着色，不再按作战格铺。
 * 无主的近处不着色。境外灰地保持灰色。
 * 这和战斗里部队周围的势力范围不是同一件事。
 */
class CityRealm(private val sites: List<Site>) {
    fun siteAt(x: Float, y: Float): String? = nearestSite(x, y, sites)?.id

    fun forceAt(x: Float, y: Float, ownerOf: (String) -> String?): String? {
        val siteId = siteAt(x, y) ?: return null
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
}
