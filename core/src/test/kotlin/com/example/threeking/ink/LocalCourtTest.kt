package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalCourtTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
    private val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
    private val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))

    @Test
    fun computerGuardHitsNearbyAttackerAndCanIgnite() {
        val fight = siege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        val guard = fight.state.bands.first { it.inside && it.siteId == "xiaopei" && it.soldiers > 0 }
        val opened = LocalFight.breachAll(fight.state, "xiaopei")
        val stand = beside(fight.map, guard.localQ!!, guard.localR!!)
        val placed = LocalFight.place(opened, army.id, stand.q, stand.r)
        val before = placed.bands.first { it.id == army.id }.soldiers
        val afterHit = LocalFight.endTurn(placed, fight.map.withWalls(placed.stocks.getValue("xiaopei").walls))
        val left = afterHit.bands.find { it.id == army.id }?.soldiers ?: 0
        assertTrue(left < before)
        assertTrue(afterHit.log.any { it.startsWith("减兵") })

        val wall = fight.map.wallCells().first { LocalFire.canBurn(fight.map, fight.state, it) }
        val outside = outsideWall(fight.map, wall)
        val nearWall = LocalFight.place(readyGuard(fight.state, guard), army.id, outside.q, outside.r)
        val lit = LocalFight.endTurn(winGuardFire(nearWall, guard.id), fight.map)
        assertTrue(lit.fires.isNotEmpty() || lit.log.any { LocalFire.LIT in it })
        assertEquals("liu", lit.holds.getValue("xiaopei").forceId)
    }

    @Test
    fun computerAttackerEntersLocalMapAndChipsWallOrGuard() {
        val fight = computerSiege("xiaopei")
        val army = fight.state.bands.first { it.id == fight.armyId }
        assertTrue(army.localQ != null)
        assertEquals("cao", army.forceId)
        val wallsBefore = fight.state.stocks.getValue("xiaopei").walls
        val guardBefore = fight.state.bands.first { it.inside && it.siteId == "xiaopei" && it.soldiers > 0 }.soldiers
        var current = fight.state
        var map = fight.map
        repeat(16) {
            current = LocalFight.endTurn(current, map)
            map = map.withWalls(current.stocks["xiaopei"]?.walls ?: map.wallHp)
            if (!LocalFight.stillOpen(map, current)) return@repeat
        }
        val wallsAfter = current.stocks.getValue("xiaopei").walls
        val guardAfter = current.bands.find { it.siteId == "xiaopei" && it.forceId == "liu" && it.soldiers > 0 }?.soldiers ?: 0
        assertTrue(wallsAfter.zip(wallsBefore).any { it.first < it.second } || guardAfter < guardBefore)
        assertTrue(current.bands.none { it.localQ != null } || LocalFight.fighting(current))
    }

    @Test
    fun computerSiegeDoesNotStickOnTheLocalMap() {
        val (base, atlas) = opening()
        val hex = atlas.hexOf("xiaopei")!!
        val guest = base.fighters.values.first { it.forceId == "yuan" && it.alive }
        val raid = Band(
            id = "yuan-raid",
            forceId = "yuan",
            q = hex.q,
            r = hex.r,
            leaderId = guest.id,
            deputyIds = emptyList(),
            kind = TroopKind.SPEAR,
            soldiers = 2400,
            morale = 100,
            food = 12,
            siteId = "xiaopei",
            inside = false,
        )
        var state = base.copy(bands = base.bands + raid, humanId = "cao")
        val wallsBefore = state.stocks.getValue("xiaopei").walls
        val guardBefore = state.bands.first { it.inside && it.siteId == "xiaopei" && it.soldiers > 0 }.soldiers
        repeat(8) { state = FieldRules.endTurn(state, atlas, Season.linksOf(sites), sites) }
        assertEquals(9, state.season)
        assertTrue(state.bands.none { it.localQ != null })
        assertTrue(state.bands.all { it.soldiers >= 0 })
        assertFalse(LocalFight.fighting(state))
        assertTrue(state.holds.containsKey("xiaopei"))
        val wallsAfter = state.stocks.getValue("xiaopei").walls
        val guardAfter = state.bands.find { it.siteId == "xiaopei" && it.forceId == "liu" && it.soldiers > 0 }?.soldiers ?: 0
        val raidLeft = state.bands.find { it.id == "yuan-raid" }?.soldiers ?: 0
        assertTrue(
            wallsAfter.zip(wallsBefore).any { it.first < it.second } ||
                guardAfter < guardBefore ||
                raidLeft < 2400 ||
                state.holds.getValue("xiaopei").forceId != "liu",
        )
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

    private fun computerSiege(siteId: String): Siege {
        val fight = siege(siteId)
        val asGuard = fight.state.copy(humanId = "liu")
        return fight.copy(state = asGuard)
    }

    private fun readyGuard(state: FieldState, guard: Band): FieldState = state.copy(
        bands = state.bands.map {
            when (it.id) {
                guard.id -> it.copy(kind = TroopKind.SPEAR, acted = false, moved = false)
                else -> it.copy(acted = false, moved = false)
            }
        },
    )

    private fun winGuardFire(state: FieldState, guardId: String): FieldState {
        val guard = state.bands.first { it.id == guardId }
        val own = guard.leaderId?.let { state.fighters[it] }
        val rate = SchemeRules.chance(false, own?.intellect ?: 0, 0)
        var rng = 1
        while (rng < 10_000) {
            if (FieldRules.rollOf(rng, LocalFire.ROLL) < rate) return state.copy(rng = rng)
            rng++
        }
        return state
    }

    private fun outsideWall(map: LocalBattleMap, wall: LocalCell): Hex {
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((dq, dr) in dirs) {
            val cell = map.at(wall.q + dq, wall.r + dr) ?: continue
            if (cell.mark != LocalMark.GROUND) continue
            if (FieldRules.stepCost(cell.terrain, TroopKind.SPEAR) == null) continue
            return Hex(cell.q, cell.r)
        }
        return beside(map, wall.q, wall.r)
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
