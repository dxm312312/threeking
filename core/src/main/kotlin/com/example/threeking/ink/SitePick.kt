package com.example.threeking.ink

import kotlin.math.hypot

/** 点城按画出来的城、关、港来算，不只看脚下那一格。格子已被别的城关占住时，仍归那一格的主人。 */
object SitePick {
    fun spriteSize(site: Site, gridSize: Float, cityAspect: Float, passAspect: Float): Pair<Float, Float> {
        return when (site.kind) {
            SiteKind.CITY -> {
                val width = gridSize * if (site.tier <= 1) 2.55f else 1.7f
                width to width * cityAspect
            }
            SiteKind.PASS -> {
                val width = gridSize * 1.36f
                width to width * passAspect
            }
            SiteKind.PORT -> gridSize * 1.15f to gridSize * 0.92f
        }
    }

    fun at(
        dataX: Float,
        dataY: Float,
        sites: List<Site>,
        atlas: Atlas,
        grid: HexGrid,
        cityAspect: Float,
        passAspect: Float,
    ): Site? {
        val byId = sites.associateBy { it.id }
        val cell = grid.atWorld(dataX, dataY)
        val hexSite = cell?.let { atlas.siteAt(it.q, it.r) }?.let { byId[it] }
        var best: Site? = null
        var bestD = Float.MAX_VALUE
        for (site in sites) {
            if (!covers(site, dataX, dataY, atlas, grid, cityAspect, passAspect)) continue
            val hex = atlas.hexOf(site.id) ?: continue
            val home = grid.at(hex.q, hex.r) ?: continue
            val distance = hypot(dataX - home.x, dataY - home.y)
            if (distance < bestD) {
                best = site
                bestD = distance
            }
        }
        if (hexSite != null && (best == null || covers(hexSite, dataX, dataY, atlas, grid, cityAspect, passAspect))) {
            return hexSite
        }
        return best ?: hexSite
    }

    /** 全国概览按城关记号来点，不经过作战格。 */
    fun overviewAt(
        dataX: Float,
        dataY: Float,
        sites: List<Site>,
        mark: Float,
        cityAspect: Float,
        passAspect: Float,
    ): Site? {
        var best: Site? = null
        var bestD = Float.MAX_VALUE
        for (site in sites) {
            if (!overviewCovers(site, dataX, dataY, mark, cityAspect, passAspect)) continue
            val distance = hypot(dataX - site.x, dataY - site.y)
            if (distance < bestD) {
                best = site
                bestD = distance
            }
        }
        return best
    }

    fun overviewCovers(
        site: Site,
        dataX: Float,
        dataY: Float,
        mark: Float,
        cityAspect: Float,
        passAspect: Float,
    ): Boolean {
        val (width, height) = spriteSize(site, mark, cityAspect, passAspect)
        val pad = mark * 0.08f
        val label = mark * 0.42f
        val halfW = width / 2f + pad
        val top = site.y - height / 2f - label
        val bottom = site.y + height / 2f + pad
        return dataX >= site.x - halfW && dataX <= site.x + halfW && dataY >= top && dataY <= bottom
    }

    fun covers(
        site: Site,
        dataX: Float,
        dataY: Float,
        atlas: Atlas,
        grid: HexGrid,
        cityAspect: Float,
        passAspect: Float,
    ): Boolean {
        val hex = atlas.hexOf(site.id) ?: return false
        val cell = grid.at(hex.q, hex.r) ?: return false
        val (width, height) = spriteSize(site, grid.size, cityAspect, passAspect)
        val pad = grid.size * 0.08f
        val label = grid.size * 0.42f
        val halfW = width / 2f + pad
        val top = cell.y - height / 2f - label
        val bottom = cell.y + height / 2f + pad
        return dataX >= cell.x - halfW && dataX <= cell.x + halfW && dataY >= top && dataY <= bottom
    }
}
