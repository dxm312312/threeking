package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class RoadMarchTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
    private val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
    private val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))

    @Test
    fun xuchangMarchToNeighborAppearsOnTheRoad() {
        val (state, atlas) = opening()
        val next = RoadMarch.depart(state, "xuchang", "xiaopei", sites, atlas)
        val army = next.bands.first { it.forceId == "cao" && !it.inside && !it.supply && RoadMarch.marching(it) }
        assertEquals("xuchang", army.marchFrom)
        assertEquals("xiaopei", army.marchTo)
        assertTrue(army.marchLeft >= 1)
        assertFalse(army.inside)
        val at = RoadMarch.drawAt(next, sites, army)!!
        val from = sites.first { it.id == "xuchang" }
        val to = sites.first { it.id == "xiaopei" }
        assertTrue(hypot(at.first - from.x, at.second - from.y) > 0.004f)
        assertTrue(hypot(at.first - to.x, at.second - to.y) > 0.004f)
        val span = hypot(to.x - from.x, to.y - from.y)
        val walked = hypot(at.first - from.x, at.second - from.y)
        assertTrue(walked < span)
        assertTrue(next.bands.any { it.supply && it.forceId == "cao" && RoadMarch.marching(it) && it.marchTo == "xiaopei" })
        assertFalse(NationalOverview.SHOW_GRID)
    }

    @Test
    fun neighborTakesAtLeastOneXunAndCavalryIsNotShorterThanOne() {
        TerrainField.bindSites(sites)
        val foot = RoadMarch.xunOf(sites, "xuchang", "xiaopei", TroopKind.SPEAR)
        val horse = RoadMarch.xunOf(sites, "xuchang", "xiaopei", TroopKind.CAVALRY)
        assertTrue(foot >= 1)
        assertEquals(foot, horse)
        assertTrue(horse >= 1)
        val far = RoadMarch.xunOf(sites, "xuchang", "ye", TroopKind.SPEAR)
        val farHorse = RoadMarch.xunOf(sites, "xuchang", "ye", TroopKind.CAVALRY)
        assertTrue(far >= foot)
        assertEquals((far - 1).coerceAtLeast(1), farHorse)
        assertTrue(farHorse >= 1)
    }

    @Test
    fun arrivingAtEnemyOrUnownedCityOpensLocalMap() {
        val (state, atlas) = opening()
        var current = RoadMarch.depart(state, "xuchang", "xiaopei", sites, atlas)
        val armyId = current.bands.first { RoadMarch.marching(it) && !it.supply && it.forceId == "cao" }.id
        val before = current
        repeat(current.bands.first { it.id == armyId }.marchLeft) {
            current = RoadMarch.advance(current, sites, atlas)
        }
        val arrived = current.bands.first { it.id == armyId }
        assertFalse(RoadMarch.marching(arrived))
        assertFalse(arrived.inside)
        assertEquals("xiaopei", arrived.siteId)
        assertEquals("liu", current.holds.getValue("xiaopei").forceId)
        assertEquals("xiaopei", RoadMarch.localToOpen(before, current, sites))
        val map = LocalBattleMap.generate(sites.first { it.id == "xiaopei" }, sites)
        assertEquals(LocalBattleMap.SIZE * LocalBattleMap.SIZE, map.cells.size)
        assertFalse(NationalOverview.SHOW_GRID)

        var port = RoadMarch.depart(state, "xuchang", "guandu", sites, atlas)
        val portArmy = port.bands.first { RoadMarch.marching(it) && !it.supply && it.forceId == "cao" }
        val portBefore = port
        repeat(portArmy.marchLeft) { port = RoadMarch.advance(port, sites, atlas) }
        assertNull(port.holds.getValue("guandu").forceId)
        assertEquals("guandu", RoadMarch.localToOpen(portBefore, port, sites))
    }

    @Test
    fun arrivingAtOwnCityEntersAndDoesNotOpenLocalMap() {
        val (state, atlas) = opening()
        var current = RoadMarch.depart(state, "xuchang", "chenliu", sites, atlas)
        val armyId = current.bands.first { RoadMarch.marching(it) && !it.supply && it.forceId == "cao" }.id
        val before = current
        repeat(current.bands.first { it.id == armyId }.marchLeft) {
            current = RoadMarch.advance(current, sites, atlas)
        }
        assertEquals("cao", current.holds.getValue("chenliu").forceId)
        assertTrue(current.bands.any { it.inside && it.siteId == "chenliu" && it.forceId == "cao" && it.soldiers > 0 })
        assertTrue(current.bands.none { it.id == armyId && !it.inside })
        assertNull(RoadMarch.localToOpen(before, current, sites))
        assertFalse(NationalOverview.SHOW_GRID)
    }

    @Test
    fun twoArmiesOnTheSameRoadAreDrawnApart() {
        val (state, atlas) = opening()
        val first = RoadMarch.depart(state, "xuchang", "xiaopei", sites, atlas)
        val lead = first.bands.first { it.forceId == "cao" && !it.supply && RoadMarch.marching(it) }
        val extra = lead.copy(id = lead.id + "-b")
        val second = first.copy(bands = first.bands + extra)
        val armies = second.bands.filter { it.forceId == "cao" && !it.supply && RoadMarch.marching(it) && it.marchTo == "xiaopei" }
        assertTrue(armies.size >= 2)
        val a = RoadMarch.drawAt(second, sites, armies[0])!!
        val b = RoadMarch.drawAt(second, sites, armies[1])!!
        assertNotEquals(a, b)
        assertTrue(hypot(a.first - b.first, a.second - b.second) > 0.004f)
    }

    @Test
    fun nationalMapCannotChipCityWalls() {
        val (state, atlas) = opening()
        val walls = state.stocks.getValue("xiaopei").walls
        assertTrue(walls.isNotEmpty())
        val hex = atlas.hexOf("xiaopei")!!
        assertTrue(RoadMarch.refuseNationalWall(atlas, hex.q, hex.r))
        var current = RoadMarch.depart(state, "xuchang", "xiaopei", sites, atlas)
        repeat(4) { current = FieldRules.endTurn(current, atlas, Season.linksOf(sites), sites) }
        assertEquals(walls, current.stocks.getValue("xiaopei").walls)
        assertEquals("liu", current.holds.getValue("xiaopei").forceId)
        val play = Hud.scene(1600f, 900f, false, true, "许昌", 3, "曹操", emptyList())
        assertTrue(play.buttons.none { it.id == "hex" || it.label == "格线" })
        assertEquals(RoadMarch.PICK_TARGET, Hud.pickTargetHint())
        assertEquals(RoadMarch.NATIONAL_WALL, "全国图上不能攻城。")
    }

    @Test
    fun pausedMarchDoesNotSpendAXun() {
        val (state, atlas) = opening()
        val started = RoadMarch.depart(state, "xuchang", "xiaopei", sites, atlas)
        val army = started.bands.first { RoadMarch.marching(it) && !it.supply && it.forceId == "cao" }
        val paused = RoadMarch.advance(started, sites, atlas, paused = true)
        val still = paused.bands.first { it.id == army.id }
        assertEquals(army.marchLeft, still.marchLeft)
        val stepped = RoadMarch.advance(started, sites, atlas, paused = false)
        val moved = stepped.bands.first { it.id == army.id }
        assertTrue(moved.marchLeft < army.marchLeft || !RoadMarch.marching(moved))
    }

    @Test
    fun logisticsFollowsTheSameRoadAndDoesNotOpenALocalMap() {
        val (state, atlas) = opening()
        var current = RoadMarch.depart(state, "xuchang", "chenliu", sites, atlas)
        val cartId = current.bands.first { it.supply && it.forceId == "cao" && RoadMarch.marching(it) }.id
        val army = current.bands.first { RoadMarch.marching(it) && !it.supply && it.forceId == "cao" }
        val cart = current.bands.first { it.id == cartId }
        assertEquals(army.marchFrom, cart.marchFrom)
        assertEquals(army.marchTo, cart.marchTo)
        val before = current
        repeat(cart.marchLeft) { current = RoadMarch.advance(current, sites, atlas) }
        val arrived = current.bands.first { it.id == cartId }
        assertFalse(RoadMarch.marching(arrived))
        assertEquals("chenliu", arrived.siteId)
        assertFalse(arrived.inside)
        assertNull(RoadMarch.localToOpen(before, current, sites))
        assertNotNull(RoadMarch.drawAt(current, sites, arrived))
    }

    private fun opening(): Pair<FieldState, HexAtlas> {
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val atlas = HexAtlas(grid, sites)
        val state = FieldPlay.scenario(officers, posts, sites, atlas).copy(humanId = "cao")
        return state to atlas
    }
}
