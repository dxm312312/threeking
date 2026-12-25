package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SitePickTest {
    private val cityAspect = MapMarks.CITY_ASPECT
    private val passAspect = MapMarks.PASS_ASPECT

    @Test
    fun citySpriteClicksHitTheCityEvenOffTheFootprint() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val atlas = HexAtlas(grid, sites)
        val misses = ArrayList<String>()
        for (site in sites) {
            val hex = atlas.hexOf(site.id) ?: continue
            val cell = grid.at(hex.q, hex.r) ?: continue
            assertEquals(site.id, pick(cell.x, cell.y, sites, atlas, grid)?.id)
            val (width, height) = SitePick.spriteSize(site, grid.size, cityAspect, passAspect)
            val samples = listOf(
                cell.x - width * 0.46f to cell.y,
                cell.x + width * 0.46f to cell.y,
                cell.x to cell.y - height * 0.46f,
                cell.x to cell.y + height * 0.46f,
                cell.x to cell.y - height / 2f - grid.size * 0.2f,
            )
            for ((x, y) in samples) {
                val owner = grid.atWorld(x, y)?.let { atlas.siteAt(it.q, it.r) }
                if (owner != null && owner != site.id) continue
                val picked = pick(x, y, sites, atlas, grid)
                if (picked?.id != site.id) misses += "${site.name} -> ${picked?.name} owner=$owner"
            }
        }
        assertTrue(misses.joinToString("\n"), misses.isEmpty())
        val home = sites.first { it.id == "xuchang" }
        val hex = atlas.hexOf(home.id)!!
        val cell = grid.at(hex.q, hex.r)!!
        val (width, height) = SitePick.spriteSize(home, grid.size, cityAspect, passAspect)
        assertEquals("xuchang", pick(cell.x + width * 0.4f, cell.y + height * 0.4f, sites, atlas, grid)?.id)
        val ordinary = sites.first { it.id == "xiaopei" }
        val smallHex = atlas.hexOf(ordinary.id)!!
        val small = grid.at(smallHex.q, smallHex.r)!!
        val smallSize = SitePick.spriteSize(ordinary, grid.size, cityAspect, passAspect)
        assertEquals(
            "xiaopei",
            pick(small.x, small.y - smallSize.second * 0.46f, sites, atlas, grid)?.id,
        )
    }

    @Test
    fun overviewClicksHitCitiesWithoutCombatCells() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        for (site in sites) {
            val picked = SitePick.overviewAt(
                site.x,
                site.y,
                sites,
                NationalOverview.MARK,
                cityAspect,
                passAspect,
            )
            assertEquals(site.name, site.id, picked?.id)
        }
    }

    private fun pick(
        x: Float,
        y: Float,
        sites: List<Site>,
        atlas: HexAtlas,
        grid: HexGrid,
    ) = SitePick.at(x, y, sites, atlas, grid, cityAspect, passAspect)
}
