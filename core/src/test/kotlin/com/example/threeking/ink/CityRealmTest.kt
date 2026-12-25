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
        val realm = CityRealm(sites)
        val startOwner = { siteId: String -> sites.first { it.id == siteId }.startForce }

        assertEquals("cao", forceNear(realm, sites, "许昌", startOwner))
        assertEquals("yuan", forceNear(realm, sites, "邺", startOwner))
        assertEquals("zhang", forceNear(realm, sites, "成都", startOwner))
        assertEquals("sun", forceNear(realm, sites, "吴郡", startOwner))
        assertEquals("biao", forceNear(realm, sites, "襄阳", startOwner))
        assertNull(forceNear(realm, sites, "下邳", startOwner))

        val xuchang = sites.first { it.name == "许昌" }
        val taken = realm.forceAt(xuchang.x, xuchang.y) { siteId ->
            if (siteId == xuchang.id) "yuan" else startOwner(siteId)
        }
        assertEquals("yuan", taken)
    }

    @Test
    fun foreignGrayLandIsNotPlayableGround() {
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
        val reset = scene.buttons.first { it.id == "reset" }
        assertEquals(CityRealm.LABEL, realm.label)
        assertEquals("领地", realm.label)
        assertTrue(scene.buttons.none { it.id == "hex" })
        assertTrue(scene.buttons.none { it.label == "格线" })
        assertTrue(realm.x + realm.w <= reset.x + 0.5f || reset.x + reset.w <= realm.x + 0.5f)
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
        sites: List<Site>,
        name: String,
        ownerOf: (String) -> String?,
    ): String? {
        val site = sites.first { it.name == name }
        assertNotNull(name, site)
        return realm.forceAt(site.x, site.y, ownerOf)
    }
}
