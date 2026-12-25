package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalFightTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
    private val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
    private val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))

    @Test
    fun localMapLetsOwnTroopsWalkTheGrid() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        assertNotNull(army.localQ)
        assertNotNull(army.localR)
        val atlas = LocalFight.atlas(fight.map, fight.state)
        val reach = FieldRules.reachable(LocalFight.stage(fight.state), army.staged(), atlas)
        assertTrue(reach.isNotEmpty())
        val dest = reach.keys.minBy { FieldRules.hexDist(army.localQ!!, army.localR!!, it.q, it.r) }
        val moved = LocalFight.move(fight.state, fight.map, army.id, dest.q, dest.r)
        val there = moved.bands.first { it.id == army.id }
        assertEquals(dest.q, there.localQ)
        assertEquals(dest.r, there.localR)
        assertTrue(there.moved)
        assertTrue(moved.log.any { "沿格移动" in it })
        assertEquals(army.q, there.q)
        assertEquals(army.r, there.r)
    }

    @Test
    fun localAttackCutsEnemySoldiers() {
        val fight = siege("xiaopei")
        val foe = fight.state.bands.first { it.inside && it.siteId == "xiaopei" && it.soldiers > 0 }
        val army = fight.state.bands.first { it.id == fight.armyId }
        val opened = LocalFight.breachAll(fight.state, "xiaopei")
        val stand = beside(fight.map, foe.localQ!!, foe.localR!!)
        val placed = LocalFight.place(opened, army.id, stand.q, stand.r)
        val before = foe.soldiers
        val named = foe.leaderId ?: foe.deputyIds.first()
        val hit = LocalFight.strike(placed, fight.map.withWalls(placed.stocks.getValue("xiaopei").walls), army.id, foe.localQ!!, foe.localR!!, named)
        val left = hit.bands.find { it.id == foe.id }?.soldiers ?: 0
        assertTrue(left < before)
        assertTrue(hit.log.any { it.startsWith("减兵") })
        assertTrue(hit.bands.first { it.id == army.id }.acted)
        assertEquals("liu", hit.holds.getValue("xiaopei").forceId)
    }

    @Test
    fun localAttackChipsTheWallAndDoesNotTakeTheCity() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        val wall = fight.map.wallCells().first { it.wallSide != null }
        val stand = beside(fight.map, wall.q, wall.r)
        val placed = LocalFight.place(fight.state, army.id, stand.q, stand.r)
        val before = placed.stocks.getValue("xiaopei").walls
        val side = wall.wallSide!!
        val hit = LocalFight.strike(placed, fight.map, army.id, wall.q, wall.r, "")
        val after = hit.stocks.getValue("xiaopei").walls
        assertEquals(before[side] - CityWorks.WALL_HIT, after[side])
        assertEquals(10, CityWorks.WALL_HIT)
        assertTrue(hit.log.any { "耐久" in it || "破了" in it })
        assertEquals("liu", hit.holds.getValue("xiaopei").forceId)
        assertTrue(hit.bands.any { it.inside && it.siteId == "xiaopei" && it.soldiers > 0 })
        val scene = Hud.scene(
            1600f, 900f, false, true, "小沛", 3, "曹操", emptyList(),
            localOpen = true, localTitle = "小沛攻城", localFight = true,
        )
        assertTrue(scene.buttons.any { it.id == LocalFight.MOVE && it.label == "移动" })
        assertTrue(scene.buttons.any { it.id == LocalFight.ATTACK && it.label == "攻击" })
        assertTrue(scene.buttons.any { it.id == LocalFight.FIRE && it.label == LocalFight.FIRE_LABEL })
        assertTrue(scene.buttons.any { it.id == LocalBattleMap.LEAVE && it.label == LocalBattleMap.LEAVE_LABEL })
        assertEquals("小沛攻城", scene.cityTitle!!.text)
        assertTrue(scene.hint!!.text.contains("攻击"))
    }

    @Test
    fun wipingTheGarrisonAndWalkingToTheCenterTakesTheCity() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        val emptied = fight.state.copy(
            bands = fight.state.bands.map { band ->
                if (band.inside && band.siteId == "xiaopei") band.copy(soldiers = 0) else band
            }.filter { it.soldiers > 0 || it.supply },
        )
        val opened = LocalFight.breachAll(emptied, "xiaopei")
        val center = Hex(LocalBattleMap.CENTER, LocalBattleMap.CENTER)
        val stand = beside(fight.map, center.q, center.r)
        val placed = LocalFight.place(opened, army.id, stand.q, stand.r)
        val taken = LocalFight.move(placed, fight.map.withWalls(placed.stocks.getValue("xiaopei").walls), army.id, center.q, center.r)
        assertEquals("cao", taken.holds.getValue("xiaopei").forceId)
        assertTrue(taken.log.any { "易主" in it || "占" in it })
        assertTrue(taken.bands.none { it.localQ != null })
    }

    @Test
    fun emptyPortCanBeTakenByWalkingToTheCenter() {
        val (state, atlas) = opening()
        var current = RoadMarch.depart(state, "xuchang", "guandu", sites, atlas)
        val armyId = current.bands.first { RoadMarch.marching(it) && !it.supply && it.forceId == "cao" }.id
        repeat(current.bands.first { it.id == armyId }.marchLeft) {
            current = RoadMarch.advance(current, sites, atlas)
        }
        val map = LocalBattleMap.generate(sites.first { it.id == "guandu" }, sites)
        assertTrue(map.wallCells().isEmpty())
        current = LocalFight.begin(current, map, sites)
        val army = current.bands.first { it.id == armyId }
        assertNotNull(army.localQ)
        val emptied = current.copy(
            bands = current.bands.filter { !(it.inside && it.siteId == "guandu") },
        )
        val stand = beside(map, LocalBattleMap.CENTER, LocalBattleMap.CENTER)
        val placed = LocalFight.place(emptied, armyId, stand.q, stand.r)
        val taken = LocalFight.move(placed, map, armyId, LocalBattleMap.CENTER, LocalBattleMap.CENTER)
        assertEquals(LocalBattleMap.CENTER, taken.bands.first { it.id == armyId }.localQ ?: LocalBattleMap.CENTER)
        assertEquals("cao", taken.holds.getValue("guandu").forceId)
    }

    @Test
    fun fieldBattleAssertionsStillHoldOnLocalCoordinates() {
        val cells = HashMap<Hex, Terrain>()
        for (q in 0..12) cells[Hex(q, 0)] = if (q == 6) Terrain.MOUNTAIN else Terrain.PLAIN
        for (q in 0..12) cells[Hex(q, 1)] = Terrain.ROAD
        val atlas = LocalFight.flat(cells)
        val foot = band("a", "cao", 0, 1, TroopKind.SPEAR)
        val reach = FieldRules.reachable(arena(listOf(foot)), foot, atlas)
        assertTrue(Hex(4, 1) in reach)
        assertTrue(Hex(8, 1) in reach)
        assertFalse(Hex(6, 0) in reach)

        val foe = band("foe", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 800, leader = "yan")
        val self = band("self", "cao", 0, 0, TroopKind.SPEAR, soldiers = 2000, leader = "cao")
        val people = arena(listOf(self, foe), rng = 3).withFighters(
            fighter("yan", "颜良", war = 70),
            fighter("cao", "曹操", war = 96),
        )
        val struck = FieldRules.strike(people, "self", 1, 0, "yan", atlas)
        val left = struck.bands.find { it.id == "foe" }?.soldiers
        if (left != null) assertTrue(left < 800)
        assertTrue(struck.log.any { it.startsWith("减兵") })

        val bow = band("bow", "cao", 0, 0, TroopKind.BOW, soldiers = 1000, leader = "cao")
        val far = band("far", "yuan", 2, 0, TroopKind.SPEAR, soldiers = 8000, leader = "yan")
        val shot = FieldRules.strike(
            arena(listOf(bow, far), rng = 3).withFighters(fighter("yan", "颜良"), fighter("cao", "曹操")),
            "bow", 2, 0, "yan", atlas,
        )
        assertTrue(shot.bands.first { it.id == "far" }.soldiers < 8000)
        assertEquals(2, FieldRules.reachOf(TroopKind.BOW))
        assertEquals(1, FieldRules.reachOf(TroopKind.SPEAR))
        assertEquals(10, FieldRules.movePoints(TroopKind.CAVALRY))
        assertEquals(8, FieldRules.movePoints(TroopKind.SPEAR))
    }

    @Test
    fun localTurnClearsMovedFlagsWithoutAdvancingTheSeason() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        val atlas = LocalFight.atlas(fight.map, fight.state)
        val dest = FieldRules.reachable(LocalFight.stage(fight.state), army.staged(), atlas).keys.first()
        val moved = LocalFight.move(fight.state, fight.map, army.id, dest.q, dest.r)
        assertTrue(moved.bands.first { it.id == army.id }.moved)
        val season = moved.season
        val next = LocalFight.endTurn(moved, fight.map)
        assertEquals(season, next.season)
        assertFalse(next.bands.first { it.id == army.id }.moved)
        assertFalse(next.bands.first { it.id == army.id }.acted)
    }

    private data class Siege(val state: FieldState, val map: LocalBattleMap, val armyId: String)

    private fun siege(siteId: String): Siege {
        val (state, atlas) = opening()
        var current = RoadMarch.depart(state, "xuchang", siteId, sites, atlas)
        val armyId = current.bands.first { RoadMarch.marching(it) && !it.supply && it.forceId == "cao" }.id
        repeat(current.bands.first { it.id == armyId }.marchLeft) {
            current = RoadMarch.advance(current, sites, atlas)
        }
        val map = LocalBattleMap.generate(sites.first { it.id == siteId }, sites, current.stocks[siteId]?.walls)
        current = LocalFight.begin(current, map, sites)
        return Siege(current, map.withWalls(current.stocks[siteId]?.walls ?: map.wallHp), armyId)
    }

    private fun beside(map: LocalBattleMap, q: Int, r: Int): Hex {
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((dq, dr) in dirs) {
            val cell = map.at(q + dq, r + dr) ?: continue
            if (cell.mark == LocalMark.WALL) continue
            if (cell.mark == LocalMark.GROUND && FieldRules.stepCost(cell.terrain, TroopKind.SPEAR) == null) continue
            return Hex(cell.q, cell.r)
        }
        return Hex((q - 1).coerceAtLeast(0), r)
    }

    private fun opening(): Pair<FieldState, HexAtlas> {
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val atlas = HexAtlas(grid, sites)
        val state = FieldPlay.scenario(officers, posts, sites, atlas).copy(humanId = "cao")
        return state to atlas
    }

    private fun band(
        id: String,
        force: String,
        q: Int,
        r: Int,
        kind: TroopKind,
        soldiers: Int = 1000,
        leader: String = id,
    ) = Band(id, force, q, r, leader, emptyList(), kind, soldiers, 100, 12, null, false)

    private fun arena(bands: List<Band>, rng: Int = 1) =
        FieldState(bands, emptyMap(), emptyMap(), emptyList(), "cao", rng)

    private fun FieldState.withFighters(vararg people: Fighter) =
        copy(fighters = fighters + people.associateBy { it.id })

    private fun fighter(id: String, name: String, war: Int = 70) = Fighter(
        id = id, name = name, lead = 70, war = war, intellect = 60, politics = 60, charm = 60,
        spear = "A", halberd = "B", bow = "C", cavalry = "A", loyalty = "义重", affinity = 10,
    )

    private fun Band.staged() = copy(q = localQ ?: q, r = localR ?: r, inside = false)
}
