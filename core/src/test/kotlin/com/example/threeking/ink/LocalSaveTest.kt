package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalSaveTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
    private val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
    private val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))

    @Test
    fun midBattleSaveRestoresLocalMapFireAndWalls() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        val wall = fight.map.wallCells().first { it.wallSide != null }
        val stand = beside(fight.map, wall.q, wall.r)
        val placed = LocalFight.place(fight.state, army.id, stand.q, stand.r)
        val chipped = LocalFight.strike(placed, fight.map, army.id, wall.q, wall.r, "")
        val lit = LocalFire.light(chipped, fight.map, wall.q, wall.r)
        val walls = lit.stocks.getValue("xiaopei").walls
        val fireLeft = LocalFire.left(lit, wall.q, wall.r)
        assertTrue(fireLeft > 0)
        val file = File("out/local-save-test.json")
        Season.save(lit, file)
        val loaded = Season.load(file, sites)
        file.delete()
        assertEquals("xiaopei", loaded.localSiteId)
        assertTrue(LocalFight.fighting(loaded))
        val backArmy = loaded.bands.first { it.id == army.id }
        assertEquals(stand.q, backArmy.localQ)
        assertEquals(stand.r, backArmy.localR)
        assertEquals(walls, loaded.stocks.getValue("xiaopei").walls)
        assertEquals(fireLeft, LocalFire.left(loaded, wall.q, wall.r))
        val map = LocalFight.restoreMap(loaded, sites)
        assertNotNull(map)
        assertEquals("xiaopei", map!!.site.id)
        assertFalse(map.field)
        assertEquals(LocalBattleMap.SIZE * LocalBattleMap.SIZE, map.cells.size)
        val scene = Hud.scene(
            1600f, 900f, false, true, "小沛", 3, "曹操", emptyList(),
            localOpen = true, localTitle = "小沛攻城", localFight = true,
        )
        assertTrue(scene.buttons.any { it.id == "save" && it.label == "存档" })
        assertTrue(scene.buttons.any { it.id == "load" && it.label == "读档" })
    }

    @Test
    fun oldNationalSaveStillLoadsAndStrandedArmyAsksToRestart() {
        val (state, _) = opening()
        val file = File("out/old-save-test.json")
        Season.save(state, file)
        val loaded = Season.load(file, sites)
        file.delete()
        assertEquals(state.season, loaded.season)
        assertTrue(loaded.bands.none { it.localQ != null })
        assertEquals("cao", loaded.humanId)

        val hexArmy = state.bands.first { it.inside && it.siteId == "xuchang" }.copy(
            id = "old-field",
            inside = false,
            siteId = null,
            q = 3,
            r = 3,
            marchFrom = null,
            marchTo = null,
            marchLeft = 0,
        )
        val stranded = state.copy(bands = state.bands + hexArmy)
        val resumed = Season.resume(stranded, sites)
        val kept = resumed.bands.find { it.id == "old-field" }
        val restarted = resumed.log.any { Season.OLD_SAVE in it }
        assertTrue(kept == null || RoadMarch.marching(kept) || kept.siteId != null || restarted)
        if (kept != null && !RoadMarch.marching(kept) && kept.siteId == null) {
            assertTrue(restarted)
        }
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
}
