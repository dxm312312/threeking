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

        TerrainField.bindSites(sites)
        val grid = HexGrid()
        assertTrue("格子太少 ${grid.cells.size}", grid.cells.size in 1700..8000)
        assertTrue(grid.cells.any { it.terrain == Terrain.MOUNTAIN })
        assertTrue(grid.cells.any { it.terrain == Terrain.WATER })
        assertTrue(grid.cells.any { it.terrain == Terrain.FOREST })
        assertTrue(grid.cells.any { it.terrain == Terrain.GRASS })
        assertTrue(grid.cells.any { it.terrain == Terrain.PLAIN })
        assertTrue(grid.cells.any { it.terrain == Terrain.PLANK })
        assertTrue(grid.cells.any { it.terrain == Terrain.FORD })
        assertTrue(grid.cells.any { it.terrain == Terrain.ROAD })
        assertTrue(grid.cells.any { it.terrain == Terrain.GRASS && it.x < 0.36f && it.y < 0.36f })
        assertTrue(grid.cells.any { it.terrain == Terrain.PLAIN && it.x in 0.48f..0.62f && it.y in 0.36f..0.50f })
        assertTrue(grid.cells.any { it.terrain == Terrain.FOREST && it.y > 0.70f })
        assertTrue(grid.cells.any { it.terrain == Terrain.WATER })
        val sample = grid.cells[grid.cells.size / 3]
        val (q, r) = grid.worldToAxial(sample.x, sample.y)
        assertEquals(sample.q, q)
        assertEquals(sample.r, r)
        assertEquals("cao", InkBake.realmOf(0.55f, 0.41f, sites))
        assertEquals("yuan", InkBake.realmOf(0.575f, 0.28f, sites))
        assertEquals("zhang", InkBake.realmOf(0.30f, 0.58f, sites))
        assertEquals("sun", InkBake.realmOf(0.73f, 0.57f, sites))
        assertEquals("biao", InkBake.realmOf(0.51f, 0.54f, sites))
        val atlas = HexAtlas(grid, sites)
        val claimed = HashSet<String>()
        for (site in sites) {
            val foot = atlas.footprint(site.id)
            val center = atlas.hexOf(site.id)
            if (center == null) continue
            assertEquals(site.id, center, foot.first())
            for (hex in foot) {
                val token = "${hex.q},${hex.r}"
                assertTrue("$token 被 ${site.id} 和别的城同时占了", claimed.add(token))
                assertEquals(site.id, atlas.siteAt(hex.q, hex.r))
            }
            val centerDist = foot.maxOf { FieldRules.hexDist(center.q, center.r, it.q, it.r) }
            assertTrue("${site.name} 占到了中心两格以外", centerDist <= 1)
            if (site.kind == SiteKind.CITY && site.tier <= 1) {
                assertEquals(site.name, 5, foot.size)
            } else {
                assertTrue("${site.name} 占了 ${foot.size} 格", foot.size in 1..3)
            }
        }
        val ordinary = sites.filter { it.kind != SiteKind.CITY || it.tier > 1 }
        val tiles = ordinary.sumOf { atlas.footprint(it.id).size }
        assertTrue("普通城、关、港应占出中心以外的格子", tiles > ordinary.size)
    }

    @Test
    fun sitesFollowThreeKingdomsGeography() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        val at = sites.associateBy { it.id }
        fun northOf(id: String, other: String) = assertTrue(id, at.getValue(id).y < at.getValue(other).y)
        fun westOf(id: String, other: String) = assertTrue(id, at.getValue(id).x < at.getValue(other).x)
        northOf("ye", "xuchang")
        northOf("jinyang", "changan")
        westOf("changan", "luoyang")
        westOf("changan", "xuchang")
        northOf("xuchang", "xiangyang")
        westOf("chengdu", "xiangyang")
        northOf("xiangyang", "chengdu")
        westOf("xiangyang", "wu")
        northOf("wu", "kuaiji")
        westOf("tianshui", "changan")
        northOf("tianshui", "changan")
        westOf("changan", "tongguan")
        westOf("tongguan", "luoyang")
        westOf("luoyang", "hulao")
        westOf("hulao", "chenliu")
        northOf("changan", "yangping")
        northOf("yangping", "hanzhong")
        northOf("hanzhong", "jianmen")
        northOf("jianmen", "chengdu")
        westOf("jianmen", "jiameng")
        westOf("changan", "wuguan")
        westOf("wuguan", "wan")
        westOf("tianshui", "sanguan")
        westOf("sanguan", "changan")
        northOf("tianshui", "qishan")
        westOf("yongan", "yiling")
        westOf("yiling", "jiangling")
        northOf("baima", "guandu")
        northOf("guandu", "xuchang")
        northOf("mengjin", "luoyang")
        assertTrue(Geo.distToChain(at.getValue("xiakou").x, at.getValue("xiakou").y, Geo.yangtze) < 0.012f)
        assertTrue(Geo.distToChain(at.getValue("xiakou").x, at.getValue("xiakou").y, Geo.han) < 0.012f)
        assertTrue(Geo.yellow.size >= 8)
        assertTrue(Geo.yangtze.size >= 8)
        assertTrue(Geo.han.size >= 3)
        assertTrue(Geo.peaks.size >= 12)
        assertTrue("山东半岛应在海里伸出", Geo.landAt(0.74f, 0.31f))
        assertTrue("辽东一带应包住襄平", Geo.landAt(0.81f, 0.16f))
        assertTrue("渤海应是海", !Geo.landAt(0.70f, 0.22f) && !Geo.neighborAt(0.70f, 0.22f))
        assertTrue("东海应在江东之外", !Geo.landAt(0.90f, 0.55f) && !Geo.neighborAt(0.90f, 0.55f))
        assertTrue("西边应接到图框", Geo.landAt(0.01f, 0.50f) || Geo.neighborAt(0.01f, 0.50f))
        assertTrue("北边应接到图框", Geo.neighborAt(0.50f, 0.01f) || Geo.landAt(0.50f, 0.01f))
        assertTrue("南边应接到图框", Geo.neighborAt(0.30f, 0.99f) || Geo.landAt(0.30f, 0.99f))
        assertTrue("西北角不能是海", Geo.landAt(0.02f, 0.02f) || Geo.neighborAt(0.02f, 0.02f))
        assertTrue("东北邻境应置灰且不能走", Geo.neighborAt(0.93f, 0.22f) && !Geo.landAt(0.93f, 0.22f))
        assertTrue("塞北应置灰", Geo.neighborAt(0.50f, 0.01f))
        assertTrue("黄河应折向渤海，不再伸进辽东", Geo.yellow.last().first < 0.76f)
        assertTrue(LandMask.SIZE == 128)
        val zhou = setOf("sili", "yu", "yan", "xu", "qing", "liang", "bing", "ji", "you", "yang", "jing", "yi", "jiao")
        assertEquals(zhou, sites.map { it.region }.toSet())
        assertEquals("qing", at.getValue("beihai").region)
        assertEquals("qing", at.getValue("pingyuan").region)
        assertEquals("yu", at.getValue("xiaopei").region)
        assertEquals("yan", at.getValue("baima").region)
        assertEquals("jing", at.getValue("wan").region)
        assertEquals("yi", at.getValue("hanzhong").region)
        assertEquals("yi", at.getValue("yunnan").region)
        assertEquals("you", at.getValue("xiangping").region)
        assertEquals("青州", Names.regionOf("qing"))
        assertEquals("司隶", Names.regionOf("sili"))
    }

    @Test
    fun cityLinksStayAndRoadsWearIntoTheGround() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        val at = sites.associateBy { it.id }
        TerrainField.bindSites(sites)
        val xuchang = at.getValue("xuchang")
        val guandu = at.getValue("guandu")
        assertTrue(xuchang.links.contains("guandu"))
        assertTrue(guandu.links.contains("xuchang"))
        val midX = (xuchang.x + guandu.x) / 2f
        val midY = (xuchang.y + guandu.y) / 2f
        assertTrue(TerrainField.roadDistance(midX, midY) < TerrainField.ROAD_HALF)
        assertEquals(Terrain.ROAD, TerrainField.terrainAt(midX, midY))
        var farX = midX
        var farY = midY
        var foundFar = false
        for (step in 1..12) {
            val x = midX + step * 0.012f
            val y = midY
            if (TerrainField.groundAt(x, y) == Terrain.PLAIN &&
                TerrainField.roadDistance(x, y) > TerrainField.ROAD_FADE
            ) {
                farX = x
                farY = y
                foundFar = true
                break
            }
        }
        assertTrue("许昌到官渡旁边应有不靠路的平原", foundFar)

        assertEquals(1024, InkBake.SIZE)
        val pixels = InkBake.raster(InkStyle.WASH, sites)
        assertEquals(InkBake.SIZE * InkBake.SIZE, pixels.size)
        val road = sample(pixels, midX, midY)
        val plain = sample(pixels, farX, farY)
        val roadLuma = luma(road)
        val plainLuma = luma(plain)
        assertTrue("路上应比旁边地面更深 $roadLuma $plainLuma", roadLuma < plainLuma)
    }

    private fun sample(pixels: IntArray, u: Float, v: Float): Int {
        val x = (u * (InkBake.SIZE - 1)).toInt().coerceIn(0, InkBake.SIZE - 1)
        val y = (v * (InkBake.SIZE - 1)).toInt().coerceIn(0, InkBake.SIZE - 1)
        return pixels[y * InkBake.SIZE + x]
    }

    private fun luma(rgb: Int): Int {
        val r = (rgb shr 16) and 255
        val g = (rgb shr 8) and 255
        val b = rgb and 255
        return r * 3 + g * 6 + b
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
