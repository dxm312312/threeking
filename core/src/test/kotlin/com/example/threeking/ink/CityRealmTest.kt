package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CityRealmTest {
    @Test
    fun nearestOwnedCityPaintsItsLandAndUnownedLandStaysClear() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val realm = CityRealm(grid, sites)
        val startOwner = { siteId: String -> sites.first { it.id == siteId }.startForce }

        assertEquals("cao", forceNear(realm, grid, sites, "许昌", startOwner))
        assertEquals("yuan", forceNear(realm, grid, sites, "邺", startOwner))
        assertEquals("zhang", forceNear(realm, grid, sites, "成都", startOwner))
        assertEquals("sun", forceNear(realm, grid, sites, "吴郡", startOwner))
        assertEquals("biao", forceNear(realm, grid, sites, "襄阳", startOwner))
        assertNull(forceNear(realm, grid, sites, "下邳", startOwner))

        val xuchang = sites.first { it.name == "许昌" }
        val cell = grid.atWorld(xuchang.x, xuchang.y)
        assertNotNull(cell)
        val taken = realm.forceAt(cell!!.q, cell.r) { siteId ->
            if (siteId == xuchang.id) "yuan" else startOwner(siteId)
        }
        assertEquals("yuan", taken)
    }

    @Test
    fun foreignGrayLandIsNotAPlayableCell() {
        assertTrue(Geo.neighborAt(0.50f, 0.01f))
        assertFalse(Geo.landAt(0.50f, 0.01f))
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        assertTrue(grid.cells.none { Geo.neighborAt(it.x, it.y) })
        assertTrue(grid.cells.all { Geo.landAt(it.x, it.y) })
    }

    @Test
    fun realmToggleSitsWithTheOtherMapButtons() {
        val scene = Hud.scene(1600f, 900f, false, true, "襄阳", 3, "刘表", emptyList())
        val realm = scene.buttons.first { it.id == CityRealm.BUTTON }
        val hex = scene.buttons.first { it.id == "hex" }
        assertEquals(CityRealm.LABEL, realm.label)
        assertEquals("领地", realm.label)
        assertTrue(realm.x + realm.w <= hex.x + 0.5f || hex.x + hex.w <= realm.x + 0.5f)
        assertTrue(scene.buttons.any { it.id == "reset" })
        assertTrue(scene.buttons.any { it.id == "turn" })
        for (button in scene.buttons) {
            assertTrue(button.x >= -0.5f && button.y >= -0.5f)
            assertTrue(button.x + button.w <= 1600.5f)
            assertTrue(button.y + button.h <= 900.5f)
        }
    }

    private fun forceNear(
        realm: CityRealm,
        grid: HexGrid,
        sites: List<Site>,
        name: String,
        ownerOf: (String) -> String?,
    ): String? {
        val site = sites.first { it.name == name }
        val cell = grid.atWorld(site.x, site.y)
        assertNotNull(name, cell)
        return realm.forceAt(cell!!.q, cell.r, ownerOf)
    }
}
