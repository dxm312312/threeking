package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CourtTest {
    @Test
    fun computerCityRecruitsAndShipsGrain() {
        val atlas = lineAtlas()
        val state = realm()
        val next = FieldRules.endTurn(state, atlas, links())
        val ye = next.stocks.getValue("ye")
        assertTrue(ye.recruited)
        assertTrue(ye.gold < 1500 + 150)
        assertTrue(next.shipments.any { it.from == "ye" && it.to == "nanpi" })
        assertEquals("cao", next.humanId)
    }

    @Test
    fun computerSortiesWhenFoodAndDeputiesAreReady() {
        val atlas = lineAtlas()
        val next = FieldRules.endTurn(realm(), atlas, links())
        assertTrue(next.bands.any { it.forceId == "yuan" && !it.inside && !it.supply && it.soldiers > 0 })
        assertTrue(next.bands.any { it.forceId == "yuan" && it.inside && it.siteId == "ye" && it.soldiers > 0 })
        assertTrue(next.log.any { "出征" in it })
    }

    @Test
    fun computerArmyMarchesTowardTheEnemyCity() {
        val cells = (0..6).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = LineAtlas(cells, mapOf(Hex(0, 0) to "xuchang", Hex(6, 0) to "ye"))
        val self = band("g-xu", "cao", 0, 0, inside = true, siteId = "xuchang", leader = "cao", deputy = "xun")
        val foe = band("yuan-field", "yuan", 5, 0, leader = "yan", deputy = "wen")
        val state = FieldState(
            bands = listOf(self, foe),
            holds = mapOf(
                "xuchang" to Hold("xuchang", "许昌", "cao"),
                "ye" to Hold("ye", "邺", "yuan"),
            ),
            fighters = people(),
            log = emptyList(),
            humanId = "cao",
            rng = 1,
            stocks = mapOf(
                "xuchang" to CityStock(gold = 1500, food = 2500, soldiers = 800, barracks = 1, population = 6000),
                "ye" to CityStock(gold = 1500, food = 2500, soldiers = 800, barracks = 1, population = 6000),
            ),
        )
        val next = FieldRules.endTurn(state, atlas)
        val moved = next.bands.first { it.id == "yuan-field" }
        assertTrue(moved.q < 5 || next.holds.getValue("xuchang").forceId != "cao" || moved.soldiers < 2000)
    }

    @Test
    fun computerCutsNearbySupply() {
        val cells = (0..4).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = LineAtlas(cells)
        val hunter = band("yuan-field", "yuan", 2, 0, leader = "yan")
        val cart = band("cart", "cao", 3, 0, soldiers = 0, leader = "cao").copy(supply = true, leaderId = null, food = 400)
        val army = band("cao-field", "cao", 0, 0, leader = "cao")
        val state = FieldState(
            bands = listOf(hunter, cart, army),
            holds = emptyMap(),
            fighters = people(),
            log = emptyList(),
            humanId = "cao",
            rng = 1,
        )
        val next = FieldRules.endTurn(state, atlas)
        assertTrue(next.bands.none { it.id == "cart" } || next.log.any { "车上的粮没了" in it })
    }

    @Test
    fun threatenedCityKeepsItsGuardAndPreparesStores() {
        val atlas = lineAtlas()
        val base = realm()
        val raid = band("raid", "cao", 5, 0, leader = "cao")
        val state = base.copy(bands = base.bands + raid)
        val next = FieldRules.endTurn(state, atlas, links())
        assertTrue(next.bands.any { it.forceId == "yuan" && it.inside && it.siteId == "ye" })
        assertTrue(next.bands.none { it.forceId == "yuan" && !it.inside && !it.supply && it.leaderId == "yan" && it.id.startsWith("f") })
        assertTrue((next.stocks["ye"]?.siege ?: 0) >= 1 || next.log.any { "守城" in it || "守备" in it })
    }

    @Test
    fun computerCanTakeACityAfterTheGuardFalls() {
        val cells = (0..3).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = LineAtlas(cells, mapOf(Hex(0, 0) to "xuchang", Hex(3, 0) to "ye"))
        val guard = band("g-xu", "cao", 0, 0, soldiers = 80, inside = true, siteId = "xuchang", leader = "cao")
        val foe = band("yuan-field", "yuan", 1, 0, soldiers = 4000, leader = "yan")
        val state = FieldState(
            bands = listOf(guard, foe),
            holds = mapOf(
                "xuchang" to Hold("xuchang", "许昌", "cao"),
                "ye" to Hold("ye", "邺", "yuan"),
            ),
            fighters = people(),
            log = emptyList(),
            humanId = "cao",
            rng = 3,
            stocks = mapOf(
                "xuchang" to CityStock(gold = 1500, food = 2500, soldiers = 800, barracks = 1, population = 6000, wallMax = 100, walls = listOf(100, 100, 100, 100)),
                "ye" to CityStock(gold = 1500, food = 2500, soldiers = 800, barracks = 1, population = 6000),
            ),
        )
        var current = state
        repeat(6) { current = FieldRules.endTurn(current, atlas) }
        assertTrue(
            current.holds.getValue("xuchang").forceId == "yuan" ||
                current.bands.none { it.inside && it.siteId == "xuchang" && it.soldiers > 0 } ||
                (current.bands.find { it.id == "g-xu" }?.soldiers ?: 0) < 80,
        )
    }

    @Test
    fun openingMapLetsOtherForcesLeaveTheirCities() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
        val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))
        val atlas = HexAtlas(grid, sites)
        var state = FieldPlay.scenario(officers, posts, sites, atlas)
        repeat(3) { state = FieldRules.endTurn(state, atlas, Season.linksOf(sites)) }
        assertEquals(4, state.season)
        assertEquals("cao", state.humanId)
        assertTrue(state.bands.any { it.forceId != "cao" && !it.inside && !it.supply && it.soldiers > 0 })
        assertTrue(state.stocks.values.any { it.recruited })
    }

    @Test
    fun severalComputerTurnsStayOnTheBoard() {
        val atlas = lineAtlas()
        var state = realm()
        repeat(12) { state = FieldRules.endTurn(state, atlas, links()) }
        assertEquals(13, state.season)
        assertTrue(state.holds.values.any { it.forceId == "yuan" })
        assertTrue(state.bands.all { it.soldiers >= 0 })
        assertEquals("cao", state.humanId)
    }

    private fun realm(): FieldState {
        val holds = mapOf(
            "xuchang" to Hold("xuchang", "许昌", "cao"),
            "ye" to Hold("ye", "邺", "yuan"),
            "nanpi" to Hold("nanpi", "南皮", "yuan"),
        )
        val bands = listOf(
            band("g-xu", "cao", 0, 0, inside = true, siteId = "xuchang", leader = "cao", deputy = "xun"),
            band("g-ye", "yuan", 6, 0, inside = true, siteId = "ye", leader = "yan", deputy = "wen"),
            band("g-nan", "yuan", 8, 0, inside = true, siteId = "nanpi", leader = "guo", deputy = "ju"),
        )
        val stocks = holds.keys.associateWith {
            CityStock(
                gold = 1500,
                food = if (it == "nanpi") 900 else 2500,
                soldiers = 800,
                barracks = 1,
                population = 6000,
                farm = 1,
                market = 1,
                siegeMax = 3,
                wallMax = 100,
                walls = listOf(100, 100, 100, 100),
            )
        }
        return FieldState(bands, holds, people(), emptyList(), "cao", 1, stocks = stocks)
    }

    private fun links() = mapOf(
        "xuchang" to listOf("ye"),
        "ye" to listOf("nanpi", "xuchang"),
        "nanpi" to listOf("ye"),
    )

    private fun lineAtlas(): Atlas {
        val cells = (0..8).associate { Hex(it, 0) to Terrain.ROAD }
        return LineAtlas(cells, mapOf(Hex(0, 0) to "xuchang", Hex(6, 0) to "ye", Hex(8, 0) to "nanpi"))
    }

    private fun people() = mapOf(
        "cao" to fighter("cao", "曹操"),
        "xun" to fighter("xun", "荀彧"),
        "yan" to fighter("yan", "颜良"),
        "wen" to fighter("wen", "文丑"),
        "guo" to fighter("guo", "郭图"),
        "ju" to fighter("ju", "沮授"),
    )

    private fun fighter(id: String, name: String) = Fighter(
        id = id,
        name = name,
        lead = 70,
        war = 70,
        intellect = 60,
        politics = 60,
        charm = 60,
        spear = "A",
        halberd = "B",
        bow = "C",
        cavalry = "A",
        loyalty = "义重",
        affinity = 10,
    )

    private fun band(
        id: String,
        force: String,
        q: Int,
        r: Int,
        soldiers: Int = 2000,
        leader: String,
        deputy: String? = null,
        inside: Boolean = false,
        siteId: String? = null,
    ) = Band(
        id = id,
        forceId = force,
        q = q,
        r = r,
        leaderId = leader,
        deputyIds = listOfNotNull(deputy),
        kind = TroopKind.SPEAR,
        soldiers = soldiers,
        morale = 100,
        food = 12,
        siteId = siteId,
        inside = inside,
    )
}

private class LineAtlas(
    private val cells: Map<Hex, Terrain>,
    private val sites: Map<Hex, String> = emptyMap(),
) : Atlas {
    override fun terrain(q: Int, r: Int): Terrain? = cells[Hex(q, r)]

    override fun neighbors(q: Int, r: Int): List<Hex> {
        val deltas = HexGrid.NEIGHBORS
        return deltas.map { Hex(q + it.first, r + it.second) }.filter { it in cells }
    }

    override fun siteAt(q: Int, r: Int): String? = sites[Hex(q, r)]

    override fun hexOf(siteId: String): Hex? = sites.entries.find { it.value == siteId }?.key
}
