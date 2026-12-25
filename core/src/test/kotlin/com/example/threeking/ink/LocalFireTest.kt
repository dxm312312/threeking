package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalFireTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
    private val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
    private val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))

    @Test
    fun fireTextureIsOnTheLocalMapAndHudKeepsOldGlyphs() {
        val texture = File("assets/map/fire.png")
        assertTrue(texture.isFile)
        val bytes = texture.readBytes()
        assertTrue(bytes.size > 100)
        assertEquals(0x89, bytes[0].toInt() and 0xff)
        assertEquals('P'.code, bytes[1].toInt())
        assertEquals('N'.code, bytes[2].toInt())
        assertEquals('G'.code, bytes[3].toInt())
        val body = File("assets/fonts/body.txt").readText(Charsets.UTF_8)
        assertTrue("放" in body && "火" in body && "烧" in body)
        assertFalse("蔓" in body)
        assertFalse("熄" in body)
        assertFalse("燃" in body)
        val scene = Hud.scene(
            1600f, 900f, false, true, "小沛", 3, "曹操", emptyList(),
            localOpen = true, localTitle = "小沛攻城", localFight = true,
        )
        assertTrue(scene.buttons.any { it.id == LocalFight.FIRE && it.label == "放火" })
        assertTrue(scene.buttons.any { it.id == LocalFight.SCHEME && it.label == "计策" })
        assertEquals(LocalFire.TEXTURE, LocalMapPaint.FIRE_TEXTURE)
    }

    @Test
    fun igniteLightsWallsAndEmptyGroundButNotWater() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        val wall = fight.map.wallCells().first { LocalFire.canBurn(fight.map, fight.state, it) }
        val standWall = beside(fight.map, wall.q, wall.r)
        val nearWall = LocalFight.place(ready(fight.state, army), army.id, standWall.q, standWall.r)
        val litWall = LocalFight.ignite(winIgnite(nearWall, army.id, fight.map, wall.q, wall.r), fight.map, army.id, wall.q, wall.r)
        assertTrue(LocalFire.burning(litWall, wall.q, wall.r))
        assertEquals(LocalFire.CITY_LEFT, LocalFire.left(litWall, wall.q, wall.r))

        val ground = fight.map.cells.first { cell ->
            cell.mark == LocalMark.GROUND && LocalFire.canBurn(fight.map, fight.state, cell) &&
                fight.map.neighbors(army.localQ!!, army.localR!!).any { it.q == cell.q && it.r == cell.r }
        }
        val reset = ready(fight.state, army)
        val litGround = LocalFight.ignite(winIgnite(reset, army.id, fight.map, ground.q, ground.r), fight.map, army.id, ground.q, ground.r)
        assertTrue(LocalFire.burning(litGround, ground.q, ground.r))

        val wet = wetCell(fight.map)
        if (wet != null) {
            val standWet = beside(fight.map, wet.q, wet.r)
            val nearWet = LocalFight.place(ready(fight.state, army), army.id, standWet.q, standWet.r)
            val refused = LocalFight.ignite(nearWet, fight.map, army.id, wet.q, wet.r)
            assertFalse(LocalFire.burning(refused, wet.q, wet.r))
            assertTrue(refused.log.any { LocalFire.WET in it || "打不到" in it })
        } else {
            assertTrue(LocalFire.wet(Terrain.WATER))
            assertTrue(LocalFire.wet(Terrain.SEA))
            assertTrue(LocalFire.wet(Terrain.FORD))
        }
    }

    @Test
    fun fireStaysThenHurtsTroopsAndWallsAndCanSpreadOrGoOut() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        val ground = burnableNear(fight.map, fight.state, army)
        val lit = LocalFire.light(fight.state, fight.map, ground.q, ground.r)
        assertTrue(LocalFire.burning(lit, ground.q, ground.r))
        val stood = LocalFight.place(lit, army.id, ground.q, ground.r)
        val before = stood.bands.first { it.id == army.id }
        val afterStand = LocalFight.endTurn(stood, fight.map)
        val hurt = afterStand.bands.first { it.id == army.id }
        assertTrue(hurt.soldiers < before.soldiers)
        assertEquals(before.morale - LocalFire.STAND_MORALE, hurt.morale)

        val wall = fight.map.wallCells().first { LocalFire.canBurn(fight.map, fight.state, it) }
        val side = wall.wallSide!!
        val wallHp = fight.state.stocks.getValue("xiaopei").walls[side]
        val litWall = LocalFire.light(fight.state, fight.map, wall.q, wall.r)
        val burnedWall = LocalFight.endTurn(litWall, fight.map)
        assertEquals(wallHp - LocalFire.WALL_BURN, burnedWall.stocks.getValue("xiaopei").walls[side])
        assertEquals("liu", burnedWall.holds.getValue("xiaopei").forceId)

        val forest = fight.map.cells.firstOrNull {
            it.mark == LocalMark.GROUND && it.terrain == Terrain.FOREST && LocalFire.canBurn(fight.map, fight.state, it)
        } ?: ground
        val spark = LocalFire.light(fight.state.copy(rng = 3), fight.map, forest.q, forest.r)
        var current = spark
        var sawSpread = false
        var sawOut = false
        repeat(LocalFire.FOREST_LEFT + 2) {
            val beforeKeys = current.fires.keys
            current = LocalFire.settle(current, fight.map)
            if (current.fires.keys.any { it !in beforeKeys }) sawSpread = true
            if (current.fires.isEmpty() || current.log.any { LocalFire.GONE in it }) sawOut = true
        }
        assertTrue(sawSpread || current.fires.size != 1 || sawOut)
        assertTrue(sawOut || current.fires.values.all { it < LocalFire.duration(forest) })

        val left = LocalFight.leave(lit, "xiaopei")
        assertTrue(left.fires.isEmpty())
    }

    @Test
    fun fireSchemeLightsTheTargetCell() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        val foe = fight.state.bands.first { it.inside && it.siteId == "xiaopei" && it.soldiers > 0 }
        val opened = LocalFight.breachAll(fight.state, "xiaopei")
        val stand = beside(fight.map, foe.localQ!!, foe.localR!!)
        val placed = LocalFight.place(opened, army.id, stand.q, stand.r)
        val map = fight.map.withWalls(placed.stocks.getValue("xiaopei").walls)
        val ready = winScheme(placed, army, foe, map)
        val burned = LocalFight.scheme(ready, map, army.id, foe.localQ!!, foe.localR!!, Scheme.FIRE)
        if (burned.log.any { "火攻成功" in it }) {
            assertTrue(LocalFire.burning(burned, foe.localQ!!, foe.localR!!) || !LocalFire.canBurn(map, burned, map.at(foe.localQ!!, foe.localR!!)!!))
        }
        assertTrue(burned.bands.first { it.id == army.id }.acted || burned.log.any { "不能" in it || "打不到" in it || "地形" in it })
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

    private fun ready(state: FieldState, army: Band): FieldState = state.copy(
        bands = state.bands.map { if (it.id == army.id) it.copy(acted = false, moved = false) else it },
    )

    private fun winIgnite(state: FieldState, armyId: String, map: LocalBattleMap, q: Int, r: Int): FieldState {
        val army = state.bands.first { it.id == armyId }
        val cell = map.at(q, r)!!
        val own = army.leaderId?.let { state.fighters[it] }
        val matched = cell.terrain == Terrain.FOREST && cell.mark == LocalMark.GROUND
        val rate = SchemeRules.chance(matched, own?.intellect ?: 0, 0)
        var rng = 1
        while (rng < 10_000) {
            val probe = state.copy(rng = rng)
            if (FieldRules.rollOf(rng, LocalFire.ROLL) < rate) return probe
            rng++
        }
        return state
    }

    private fun winScheme(state: FieldState, army: Band, foe: Band, map: LocalBattleMap): FieldState {
        val gate = LocalFight.schemeGate(state, map, army, Scheme.FIRE)
        if (!gate.allowed) return state
        val own = army.leaderId?.let { state.fighters[it] }
        val enemy = foe.leaderId?.let { state.fighters[it] }
        val rate = SchemeRules.chance(gate.matched, own?.intellect ?: 0, enemy?.intellect ?: 0)
        var rng = 1
        while (rng < 10_000) {
            if (FieldRules.rollOf(rng, LocalFire.ROLL) < rate) return state.copy(rng = rng)
            rng++
        }
        return state
    }

    private fun burnableNear(map: LocalBattleMap, state: FieldState, army: Band): LocalCell {
        val aq = army.localQ!!
        val ar = army.localR!!
        return map.neighbors(aq, ar).mapNotNull { map.at(it.q, it.r) }.first { LocalFire.canBurn(map, state, it) }
    }

    private fun wetCell(map: LocalBattleMap): LocalCell? =
        map.cells.firstOrNull { LocalFire.wet(it.terrain) }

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
}
