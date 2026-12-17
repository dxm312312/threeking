package com.example.threeking.ink

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MapDataTest {
    @Test
    fun sitesStayOnLandAndHexesRoundTrip() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        assertEquals(60, sites.size)
        assertEquals(42, sites.count { it.kind == SiteKind.CITY })
        assertEquals(10, sites.count { it.kind == SiteKind.PASS })
        assertEquals(8, sites.count { it.kind == SiteKind.PORT })
        for (site in sites) assertTrue(site.name, Geo.landAt(site.x, site.y))

        val by = sites.associateBy { it.id }
        TerrainField.roads = sites.flatMap { site ->
            site.links.filter { it > site.id }.mapNotNull { link ->
                by[link]?.let { TerrainField.Seg(site.x, site.y, it.x, it.y) }
            }
        }
        TerrainField.ports = sites.filter { it.kind == SiteKind.PORT }.map { it.x to it.y }
        val grid = HexGrid()
        assertTrue("格子太少 ${grid.cells.size}", grid.cells.size in 2000..8000)
        assertTrue(grid.cells.any { it.terrain == Terrain.MOUNTAIN })
        assertTrue(grid.cells.any { it.terrain == Terrain.WATER })
        assertTrue(grid.cells.any { it.terrain == Terrain.FOREST })
        assertTrue(grid.cells.any { it.terrain == Terrain.PLANK })
        assertTrue(grid.cells.any { it.terrain == Terrain.FORD })
        val sample = grid.cells[grid.cells.size / 3]
        val (q, r) = grid.worldToAxial(sample.x, sample.y)
        assertEquals(sample.q, q)
        assertEquals(sample.r, r)
        assertEquals("cao", InkBake.realmOf(0.54f, 0.50f, sites))
        assertEquals("yuan", InkBake.realmOf(0.58f, 0.14f, sites))
        assertEquals("zhang", InkBake.realmOf(0.16f, 0.74f, sites))
        assertEquals("sun", InkBake.realmOf(0.74f, 0.62f, sites))
        assertEquals("biao", InkBake.realmOf(0.48f, 0.64f, sites))
    }

    @Test
    fun openingSeatsAreTheLordsCities() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        val byName = sites.associateBy { it.name }
        val placed = HashMap<String, JSONObject>()
        val officers = JSONObject(File("internal/officers/placement-200.json").readText(Charsets.UTF_8)).getJSONArray("officers")
        for (i in 0 until officers.length()) {
            val post = officers.getJSONObject(i)
            placed[post.getString("id")] = post
        }
        assertEquals(8, Opening.seats.size)
        for (seat in Opening.seats) {
            val site = byName.getValue(seat.city)
            assertEquals(seat.city, seat.siteId, site.id)
            val post = placed.getValue(seat.lordId)
            assertEquals("在职", post.getString("status"))
            assertEquals(seat.forceId, post.getString("forceId"))
            assertEquals(seat.city, post.getString("city"))
        }
    }
}
