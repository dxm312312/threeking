package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MiniMapTest {
    @Test
    fun slotSitsRightOfTheLogAndStaysOnScreen() {
        val scene = Hud.scene(
            1600f, 900f, false, true, "襄阳", 3, "刘表", emptyList(), "menu-civil",
            info = listOf("所属 刘表", "人口 1", "粮草 2", "金钱 3", "士兵 4", "治安 70", "城墙 无"),
        )
        val log = scene.logSlot!!
        val slot = MiniMap.slot(1600f, 900f, scene.scale, log)
        assertTrue(slot.x >= log.x + log.w)
        assertTrue(slot.y >= log.y)
        assertTrue(slot.x + slot.w <= 1600f)
        assertTrue(slot.y + slot.h <= 900f)
        assertFalse(overlaps(slot, log))
        for (panel in scene.panels) {
            if (panel.y == 0f && panel.x == 0f) continue
            assertFalse("小地图和面板叠在一起", overlaps(slot, panel))
        }
    }

    private fun overlaps(a: HudRect, b: HudRect): Boolean {
        return a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y
    }

    @Test
    fun clickCenterLooksAtTheMiddleAndCornersKeepMapAxes() {
        val slot = HudRect(100f, 40f, 160f, 160f)
        val mid = MiniMap.worldAt(slot, 180f, 120f)
        assertEquals(0.5f, mid.first, 0.001f)
        assertEquals(0.5f, mid.second, 0.001f)
        val southWest = MiniMap.worldAt(slot, 100f, 40f)
        assertEquals(0f, southWest.first, 0.001f)
        assertEquals(0f, southWest.second, 0.001f)
        val northEast = MiniMap.worldAt(slot, 260f, 200f)
        assertEquals(1f, northEast.first, 0.001f)
        assertEquals(1f, northEast.second, 0.001f)
        assertTrue(MiniMap.contains(slot, 180f, 120f))
        assertFalse(MiniMap.contains(slot, 90f, 120f))
    }

    @Test
    fun viewBoxShrinksWhenZoomedInAndCityDotsKeepSiteCoordinates() {
        val slot = HudRect(0f, 0f, 100f, 100f)
        val wide = MiniMap.viewBox(slot, 0.5f, 0.5f, 1f, 1f)
        val close = MiniMap.viewBox(slot, 0.5f, 0.5f, 0.4f, 0.3f)
        assertEquals(100f, wide.w, 0.001f)
        assertEquals(40f, close.w, 0.001f)
        assertEquals(30f, close.h, 0.001f)
        assertEquals(30f, close.x, 0.001f)
        assertEquals(35f, close.y, 0.001f)
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        val xuchang = sites.first { it.name == "许昌" }
        val (x, y) = MiniMap.cityAt(slot, xuchang.x, xuchang.y)
        assertEquals(xuchang.x * 100f, x, 0.001f)
        assertEquals((1f - xuchang.y) * 100f, y, 0.001f)
        assertTrue(x in 0f..100f && y in 0f..100f)
    }
}
