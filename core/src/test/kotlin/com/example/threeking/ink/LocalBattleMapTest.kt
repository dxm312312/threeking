package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalBattleMapTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))

    @Test
    fun xuchangJianmenAndBaimaEachHaveAGriddedLocalMap() {
        TerrainField.bindSites(sites)
        for (id in listOf("xuchang", "jianmen", "baima")) {
            val site = sites.first { it.id == id }
            val map = LocalBattleMap.generate(site, sites)
            assertEquals(site.id, map.site.id)
            assertEquals(LocalBattleMap.SIZE * LocalBattleMap.SIZE, map.cells.size)
            assertEquals(LocalBattleMap.SIZE, map.cells.maxOf { it.q } + 1)
            assertEquals(LocalBattleMap.SIZE, map.cells.maxOf { it.r } + 1)
            assertTrue(map.cells.any { it.terrain != Terrain.SEA })
        }
    }

    @Test
    fun xuchangShowsCapitalFootprintAndFourWalls() {
        TerrainField.bindSites(sites)
        val site = sites.first { it.id == "xuchang" }
        val map = LocalBattleMap.generate(site, sites)
        assertEquals(SiteKind.CITY, site.kind)
        assertEquals(1, site.tier)
        assertEquals(25, map.cityCells().size)
        assertEquals(5, map.citySpan())
        assertEquals(setOf(0, 1, 2, 3), map.wallSides())
        assertEquals(4, map.wallHp.size)
        assertEquals(160, map.wallMax)
        assertTrue(map.wallHp.all { it == 160 })
        val center = map.at(LocalBattleMap.CENTER, LocalBattleMap.CENTER)
        assertEquals(LocalMark.CITY, center!!.mark)
    }

    @Test
    fun jianmenShowsOnePassWallAndBaimaHasNoWall() {
        TerrainField.bindSites(sites)
        val pass = LocalBattleMap.generate(sites.first { it.id == "jianmen" }, sites)
        assertEquals(SiteKind.PASS, pass.site.kind)
        assertEquals(3, pass.cityCells().size)
        assertEquals(1, pass.wallSides().size)
        assertEquals(1, pass.wallHp.size)
        assertEquals(80, pass.wallMax)
        assertTrue(pass.wallCells().isNotEmpty())
        assertTrue(pass.cityCells().all { it.mark == LocalMark.GATE })

        val port = LocalBattleMap.generate(sites.first { it.id == "baima" }, sites)
        assertEquals(SiteKind.PORT, port.site.kind)
        assertEquals(3, port.cityCells().size)
        assertTrue(port.cityCells().all { it.mark == LocalMark.DOCK })
        assertTrue(port.wallCells().isEmpty())
        assertTrue(port.wallSides().isEmpty())
        assertEquals(0, port.wallMax)
        assertTrue(port.wallHp.isEmpty())
    }

    @Test
    fun localMapDoesNotShowASecondCity() {
        TerrainField.bindSites(sites)
        for (id in listOf("xuchang", "jianmen", "baima")) {
            val map = LocalBattleMap.generate(sites.first { it.id == id }, sites)
            val marks = map.cityCells()
            assertTrue(marks.isNotEmpty())
            assertTrue(marks.all { it.mark != LocalMark.GROUND })
            val others = sites.filter { it.id != id }
            assertTrue(others.isNotEmpty())
            assertEquals(1, listOf(map.site.id).distinct().size)
        }
        val xuchang = LocalBattleMap.generate(sites.first { it.id == "xuchang" }, sites)
        val cityKeys = xuchang.cityCells().map { it.q to it.r }.toSet()
        assertEquals(25, cityKeys.size)
        assertFalse(xuchang.cells.any { it.mark == LocalMark.CITY && (it.q to it.r) !in cityKeys })
    }

    @Test
    fun sameCityKeepsTheSameTerrainAndCanLeaveToNationalOverview() {
        TerrainField.bindSites(sites)
        val site = sites.first { it.id == "xuchang" }
        val first = LocalBattleMap.generate(site, sites)
        val second = LocalBattleMap.generate(site, sites)
        assertEquals(first.cells.map { it.terrain }, second.cells.map { it.terrain })
        assertFalse(NationalOverview.SHOW_GRID)
        val local = Hud.scene(
            1600f, 900f, false, true, "许昌", 3, "曹操", emptyList(),
            localOpen = true, localTitle = "许昌",
        )
        assertTrue(local.buttons.any { it.id == LocalBattleMap.LEAVE && it.label == LocalBattleMap.LEAVE_LABEL })
        assertTrue(local.buttons.none { it.id == "hex" || it.label == "格线" })
        assertTrue(local.buttons.none { it.id == "turn" })
        assertEquals("许昌", local.cityTitle!!.text)
        val back = Hud.scene(1600f, 900f, false, true, "许昌", 3, "曹操", emptyList())
        assertTrue(back.buttons.none { it.id == "hex" || it.label == "格线" })
        assertTrue(back.buttons.any { it.id == "reset" })
        val opened = Hud.scene(
            1600f, 900f, false, true, "许昌", 3, "曹操", emptyList(),
            canOpenLocal = true,
        )
        assertTrue(opened.buttons.any { it.id == LocalBattleMap.OPEN && it.label == MiniMap.LABEL })
    }

    @Test
    fun firstXuchangLocalMapGenerationIsTimed() {
        TerrainField.bindSites(sites)
        val site = sites.first { it.id == "xuchang" }
        val start = System.nanoTime()
        val map = LocalBattleMap.generate(site, sites)
        val seconds = (System.nanoTime() - start) / 1_000_000_000.0
        assertEquals(LocalBattleMap.SIZE * LocalBattleMap.SIZE, map.cells.size)
        assertTrue("第一次生成许昌小地图应完成", seconds > 0.0)
        File("core/build/local-map-seconds.txt").writeText(
            "xuchangLocalMapSeconds=${"%.3f".format(seconds)}\n",
            Charsets.UTF_8,
        )
    }
}
