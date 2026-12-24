package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FieldBattleTest {
    @Test
    fun roadGoesFartherAndMountainBlocks() {
        val cells = HashMap<Hex, Terrain>()
        for (q in 0..12) cells[Hex(q, 0)] = if (q == 6) Terrain.MOUNTAIN else Terrain.PLAIN
        for (q in 0..12) cells[Hex(q, 1)] = Terrain.ROAD
        val atlas = FlatAtlas(cells)
        val foot = band("a", "cao", 0, 1, TroopKind.SPEAR)
        val state = arena(listOf(foot))
        val reach = FieldRules.reachable(state, foot, atlas)
        assertTrue(Hex(4, 1) in reach)
        assertTrue(Hex(8, 1) in reach)
        assertFalse(Hex(6, 0) in reach)
        val plain = band("b", "cao", 0, 0, TroopKind.SPEAR)
        val onPlain = FieldRules.reachable(arena(listOf(plain)), plain, atlas)
        assertFalse(Hex(6, 0) in onPlain)
        assertTrue(Hex(3, 0) in onPlain)
        assertFalse(Hex(8, 1) in onPlain)
        val route = FieldRules.route(arena(listOf(plain)), plain, Hex(3, 0), atlas)
        assertEquals(Hex(0, 0), route!!.path.first())
        assertEquals(Hex(3, 0), route.path.last())
        assertEquals(onPlain.getValue(Hex(3, 0)), route.cost)
        for (i in 0 until route.path.size - 1) {
            val step = kotlin.math.abs(route.path[i].q - route.path[i + 1].q) + kotlin.math.abs(route.path[i].r - route.path[i + 1].r)
            assertEquals(1, step)
        }
        assertEquals(null, FieldRules.route(arena(listOf(plain)), plain, Hex(6, 0), atlas))
    }

    @Test
    fun enemyZoneStopsThePathButNotTheFirstStep() {
        val cells = (0..8).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = FlatAtlas(cells)
        // 这支敌军没有将领，不划势力范围，只测贴身控制区。
        val foe = band("foe", "yuan", 4, 0, TroopKind.SPEAR, soldiers = 1000).copy(leaderId = null)
        val self = band("self", "cao", 1, 0, TroopKind.CAVALRY, soldiers = 1000)
        val state = arena(listOf(self, foe))
        val reach = FieldRules.reachable(state, self, atlas)
        assertTrue(Hex(3, 0) in reach)
        assertFalse(Hex(5, 0) in reach)
        assertFalse(Hex(4, 0) in reach)
    }

    @Test
    fun flankingDoesNotChangeTheSoldierLoss() {
        val cells = mapOf(
            Hex(0, 0) to Terrain.PLAIN,
            Hex(1, 0) to Terrain.PLAIN,
            Hex(2, 0) to Terrain.PLAIN,
            Hex(3, 0) to Terrain.PLAIN,
            Hex(1, 1) to Terrain.PLAIN,
        )
        val atlas = FlatAtlas(cells)
        val foe = band("foe", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 8000, leader = "yan")
        val self = band("self", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val people = arrayOf(fighter("yan", "颜良", war = 70), fighter("cao", "曹操", war = 70), fighter("xia", "夏侯惇", war = 70))
        val lone = FieldRules.strike(arena(listOf(self, foe), rng = 3).withFighters(*people), "self", 1, 0, "yan", atlas)
        val loneLeft = lone.bands.first { it.id == "foe" }.soldiers
        assertTrue(8000 - loneLeft > 40)
        assertTrue(lone.log.none { "被围" in it })

        val flank = band("flank", "cao", 2, 0, TroopKind.SPEAR, soldiers = 500, leader = "xia").copy(acted = true)
        val two = FieldRules.strike(arena(listOf(self, foe, flank), rng = 3).withFighters(*people), "self", 1, 0, "yan", atlas)
        assertEquals(loneLeft, two.bands.first { it.id == "foe" }.soldiers)
        assertEquals(lone.bands.first { it.id == "self" }.soldiers, two.bands.first { it.id == "self" }.soldiers)
        assertTrue(two.log.none { "被围" in it })

        val third = band("third", "cao", 1, 1, TroopKind.SPEAR, soldiers = 500, leader = "xia").copy(acted = true)
        val three = FieldRules.strike(arena(listOf(self, foe, flank, third), rng = 3).withFighters(*people), "self", 1, 0, "yan", atlas)
        assertEquals(loneLeft, three.bands.first { it.id == "foe" }.soldiers)
        assertEquals(lone.bands.first { it.id == "self" }.soldiers, three.bands.first { it.id == "self" }.soldiers)

        val far = band("far", "yuan", 2, 0, TroopKind.SPEAR, soldiers = 8000, leader = "yan")
        val bow = band("bow", "cao", 0, 0, TroopKind.BOW, soldiers = 1000, leader = "cao")
        val shot = FieldRules.strike(arena(listOf(bow, far), rng = 3).withFighters(*people), "bow", 2, 0, "yan", atlas)
        val shotLeft = shot.bands.first { it.id == "far" }.soldiers
        assertTrue(shotLeft < 8000)
        val beside = band("beside", "cao", 1, 0, TroopKind.SPEAR, soldiers = 400, leader = "xia").copy(acted = true)
        val other = band("other", "cao", 3, 0, TroopKind.SPEAR, soldiers = 400, leader = "xia").copy(acted = true)
        val bowFlank = FieldRules.strike(arena(listOf(bow, far, beside, other), rng = 3).withFighters(*people), "bow", 2, 0, "yan", atlas)
        assertEquals(shotLeft, bowFlank.bands.first { it.id == "far" }.soldiers)
        assertEquals(shot.bands.first { it.id == "bow" }.soldiers, bowFlank.bands.first { it.id == "bow" }.soldiers)
    }

    @Test
    fun siegeRaisesDamageAndMoraleWhileAssistRollsWithoutSpendingTheMate() {
        assertEquals(25, Assault.bonus(1))
        assertEquals(50, Assault.bonus(2))
        assertEquals(50, Assault.bonus(5))
        assertEquals(2, Assault.MAX_MATES)
        assertEquals(Assault.ASSIST_BASE, Assault.assistChance(60, 60, 70, 70))
        assertEquals(Assault.ASSIST_BASE + 5 + 5, Assault.assistChance(70, 60, 80, 70))
        assertEquals(Assault.ASSIST_CEILING, Assault.assistChance(200, 0, 200, 0))
        assertEquals(Assault.ASSIST_FLOOR, Assault.assistChance(0, 200, 0, 200))

        val cells = mapOf(
            Hex(0, 0) to Terrain.PLAIN,
            Hex(1, 0) to Terrain.PLAIN,
            Hex(2, 0) to Terrain.PLAIN,
            Hex(1, 1) to Terrain.PLAIN,
            Hex(1, -1) to Terrain.PLAIN,
        )
        val atlas = FlatAtlas(cells)
        val self = band("self", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val foe = band("foe", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 8000, leader = "yan").copy(leaderId = null)
        val mate = band("a", "cao", 2, 0, TroopKind.SPEAR, soldiers = 1000, leader = "xia")
        val cao = fighter("cao", "曹操", war = 70)
        val xia = fighter("xia", "夏侯惇", war = 70)
        val people = arrayOf(cao, xia)
        val raw = FieldRules.blow(self, foe, cao, null, Terrain.PLAIN, 1, Tactic.NORMAL, cao.lead, 0).first

        val alone = FieldRules.strike(arena(listOf(self, foe)).withFighters(*people), "self", 1, 0, "", atlas)
        assertEquals(8000 - raw, alone.bands.first { it.id == "foe" }.soldiers)
        assertFalse(FieldRules.siegeReady(arena(listOf(self, foe)).withFighters(*people), self))

        val refused = FieldRules.strike(arena(listOf(self, foe)).withFighters(*people), "self", 1, 0, "", atlas, siege = true)
        assertEquals(8000, refused.bands.first { it.id == "foe" }.soldiers)
        assertFalse(refused.bands.first { it.id == "self" }.acted)
        assertTrue(refused.log.any { "旁边没有能一起打的部队" in it })

        val ready = arena(listOf(self, foe, mate.copy(moved = true))).withFighters(*people)
        assertTrue(FieldRules.siegeReady(ready, self))
        val sieged = FieldRules.strike(ready, "self", 1, 0, "", atlas, siege = true)
        val one = (raw.toLong() * (100 + Assault.bonus(1)) / 100).toInt()
        assertEquals(8000 - one, sieged.bands.first { it.id == "foe" }.soldiers)
        assertEquals(100 - Assault.HIT_MORALE - Assault.MORALE, sieged.bands.first { it.id == "foe" }.morale)
        assertTrue(sieged.bands.first { it.id == "self" }.acted)
        assertTrue(sieged.bands.first { it.id == "a" }.acted)
        assertTrue(sieged.bands.first { it.id == "self" }.soldiers in 1 until 1000)
        assertTrue(sieged.log.any { "围攻，多了 1 支，伤害加 ${Assault.bonus(1)}" in it })
        assertTrue(sieged.log.none { "协同" in it })

        val second = band("b", "cao", 1, 1, TroopKind.SPEAR, soldiers = 1000, leader = "xia")
        val third = band("c", "cao", 1, -1, TroopKind.SPEAR, soldiers = 1000, leader = "xia")
        val crowded = FieldRules.strike(
            arena(listOf(self, foe, mate, second, third)).withFighters(*people),
            "self", 1, 0, "", atlas, siege = true,
        )
        val two = (raw.toLong() * (100 + Assault.CAP) / 100).toInt()
        assertEquals(8000 - two, crowded.bands.first { it.id == "foe" }.soldiers)
        assertEquals(100 - Assault.HIT_MORALE - Assault.MORALE * 2, crowded.bands.first { it.id == "foe" }.morale)
        assertTrue(crowded.bands.first { it.id == "a" }.acted)
        assertTrue(crowded.bands.first { it.id == "b" }.acted)
        assertFalse(crowded.bands.first { it.id == "c" }.acted)

        val cart = band("cart", "yuan", 1, 0, TroopKind.SWORD, soldiers = 0).copy(supply = true, food = 400)
        val carts = FieldRules.strike(arena(listOf(self, cart, mate)).withFighters(*people), "self", 1, 0, "", atlas, siege = true)
        assertFalse(carts.bands.first { it.id == "self" }.acted)
        assertTrue(carts.log.any { "围攻不打后勤" in it })
        val city = FlatAtlas(mapOf(Hex(0, 0) to Terrain.PLAIN, Hex(1, 0) to Terrain.PLAIN), mapOf(Hex(1, 0) to "ye"))
        val walls = FieldRules.strike(
            arena(listOf(self, mate)).withFighters(*people).copy(holds = mapOf("ye" to Hold("ye", "邺", "yuan"))),
            "self", 1, 0, "", city, siege = true,
        )
        assertFalse(walls.bands.first { it.id == "self" }.acted)
        assertTrue(walls.log.any { "围攻不攻城" in it })

        val chance = Assault.assistChance(xia.intellect, 0, xia.lead, 0)
        val win = seedFor(chance, true)
        val plain = FieldRules.strike(arena(listOf(self, foe), win).withFighters(*people), "self", 1, 0, "", atlas)
        val helped = FieldRules.strike(arena(listOf(self, foe, mate), win).withFighters(*people), "self", 1, 0, "", atlas)
        val after = plain.bands.first { it.id == "foe" }
        val mateBlow = FieldRules.blow(mate, after, xia, null, Terrain.PLAIN, 1, Tactic.NORMAL, xia.lead, 0).first
        val extra = (mateBlow.toLong() * Assault.ASSIST_DAMAGE / 100).toInt()
        assertEquals(after.soldiers - extra, helped.bands.first { it.id == "foe" }.soldiers)
        assertFalse(helped.bands.first { it.id == "a" }.acted)
        assertTrue(helped.log.any { "协同，减兵 $extra" in it })

        val miss = seedFor(chance, false)
        val missed = FieldRules.strike(arena(listOf(self, foe, mate), miss).withFighters(*people), "self", 1, 0, "", atlas)
        assertEquals(after.soldiers, missed.bands.first { it.id == "foe" }.soldiers)
        assertFalse(missed.bands.first { it.id == "a" }.acted)
        assertTrue(missed.log.any { "协同未成" in it })
    }

    @Test
    fun enteringEnemyInfluenceStopsTheRestOfTheTurn() {
        val cells = HashMap((0..12).associate { Hex(it, 0) to Terrain.ROAD })
        val atlas = FlatAtlas(cells)
        val mover = band("m", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val open = FieldRules.reachable(arena(listOf(mover)), mover, atlas)
        assertEquals(6, open[Hex(6, 0)])
        assertEquals(7, open[Hex(7, 0)])

        val lord = band("e", "yuan", 10, 0, TroopKind.SPEAR, soldiers = 1000, leader = "yan")
        val zoned = FieldRules.reachable(arena(listOf(mover, lord)), mover, atlas)
        assertEquals(4, zoned[Hex(4, 0)])
        assertEquals(5, zoned[Hex(5, 0)])
        assertEquals(6, zoned[Hex(6, 0)])
        assertFalse(Hex(7, 0) in zoned)

        cells[Hex(10, 1)] = Terrain.ROAD
        val second = band("e2", "yuan", 10, 1, TroopKind.SPEAR, soldiers = 1000, leader = "wen")
        val overlapped = FieldRules.reachable(arena(listOf(mover, lord, second)), mover, FlatAtlas(cells))
        assertEquals(6, overlapped[Hex(6, 0)])
        assertFalse(Hex(7, 0) in overlapped)

        val friend = band("f", "cao", 10, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val friendly = FieldRules.reachable(arena(listOf(mover, friend)), mover, atlas)
        assertEquals(6, friendly[Hex(6, 0)])
        assertEquals(7, friendly[Hex(7, 0)])

        val cart = lord.copy(id = "cart", soldiers = 0, food = 100, leaderId = null, supply = true)
        val pastCart = FieldRules.reachable(arena(listOf(mover, cart)), mover, atlas)
        assertEquals(6, pastCart[Hex(6, 0)])
        assertEquals(7, pastCart[Hex(7, 0)])
        val ledCart = cart.copy(id = "led", leaderId = "yan", laborers = 100, escorts = 100)
        assertEquals(7, FieldRules.reachable(arena(listOf(mover, ledCart)), mover, atlas)[Hex(7, 0)])
        val mob = lord.copy(id = "mob", leaderId = null)
        assertEquals(7, FieldRules.reachable(arena(listOf(mover, mob)), mover, atlas)[Hex(7, 0)])

        val wagon = mover.copy(id = "wagon", soldiers = 0, food = 40, leaderId = null, supply = true, laborers = 40)
        val cartReach = FieldRules.reachable(arena(listOf(wagon, lord)), wagon, atlas)
        assertEquals(5, cartReach[Hex(5, 0)])
        assertEquals(6, cartReach[Hex(6, 0)])
        assertFalse(Hex(7, 0) in cartReach)

        val inside = mover.copy(q = 8)
        val leaving = FieldRules.reachable(arena(listOf(inside, lord)), inside, atlas)
        assertEquals(3, leaving[Hex(5, 0)])
        assertEquals(3, FieldRules.reachable(arena(listOf(inside)), inside, atlas)[Hex(5, 0)])
    }

    @Test
    fun aUnitThatCannotLeaveInfluenceMayMoveOnlyOneHex() {
        val forest = (0..6).associate { Hex(it, 0) to Terrain.FOREST }
        val lord = band("e", "yuan", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "yan")
        val trapped = band("m", "cao", 1, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val stuck = FieldRules.reachable(arena(listOf(trapped, lord)), trapped, FlatAtlas(forest))
        assertEquals(setOf(Hex(2, 0)), stuck.keys)

        val plains = (0..8).associate { Hex(it, 0) to Terrain.PLAIN }
        val heavy = trapped.copy(id = "wagon", q = 2, soldiers = 0, food = 10, leaderId = null, supply = true)
        val crawl = FieldRules.reachable(arena(listOf(heavy, lord)), heavy, FlatAtlas(plains))
        assertEquals(setOf(Hex(1, 0), Hex(3, 0)), crawl.keys)
        assertTrue(crawl.values.all { it > SupplyMarch.movePoints(heavy.laborers, heavy.escorts, heavy.food) })
    }

    @Test
    fun cityGroundWallsAndSiegeStores() {
        val open = { _: Int, _: Int -> true }
        assertEquals(5, CityWorks.hexes(SiteKind.CITY, 1, Hex(0, 0), open).size)
        assertEquals(listOf(Hex(0, 0), Hex(1, 0), Hex(-1, 0)), CityWorks.hexes(SiteKind.CITY, 2, Hex(0, 0), open))
        assertEquals(3, CityWorks.hexes(SiteKind.CITY, 3, Hex(0, 0), open).size)
        assertEquals(listOf(Hex(0, 0), Hex(1, 0), Hex(-1, 0)), CityWorks.hexes(SiteKind.PASS, 3, Hex(0, 0), open))
        assertEquals(3, CityWorks.hexes(SiteKind.PORT, 2, Hex(0, 0), open).size)
        val onlyEast = { q: Int, r: Int -> (q == 0 && r == 0) || (q == 1 && r == 0) }
        assertEquals(listOf(Hex(0, 0), Hex(1, 0)), CityWorks.hexes(SiteKind.CITY, 2, Hex(0, 0), onlyEast))
        assertEquals(listOf(Hex(0, 0)), CityWorks.hexes(SiteKind.PORT, 2, Hex(0, 0)) { q, r -> q == 0 && r == 0 })
        val wedge = { q: Int, r: Int -> (q == 0 && r == 0) || (q == 1 && r == 0) || (q == 0 && r == 1) }
        val wedged = CityWorks.hexes(SiteKind.PASS, 3, Hex(0, 0), wedge)
        assertEquals(3, wedged.size)
        assertTrue(Hex(1, 0) in wedged && Hex(0, 1) in wedged)
        assertFalse(Hex(1, 1) in wedged)
        assertEquals(2, FieldRules.hexDist(0, 0, 1, 1))
        assertEquals(1, FieldRules.hexDist(0, 0, 0, 1))
        assertEquals(160, CityWorks.wallMax(SiteKind.CITY, 1))
        assertEquals(100, CityWorks.wallMax(SiteKind.CITY, 2))
        assertEquals(60, CityWorks.wallMax(SiteKind.CITY, 3))
        assertEquals(80, CityWorks.wallMax(SiteKind.PASS, 3))
        assertEquals(0, CityWorks.wallMax(SiteKind.PORT, 2))
        val capital = CityWorks.hexes(SiteKind.CITY, 1, Hex(0, 0), open)
        val cityWalls = CityWorks.faces(capital, 4)
        assertEquals(setOf(0, 1, 2, 3), cityWalls.map { it.side }.toSet())
        assertTrue(cityWalls.any { it.side == 0 && it.q == 1 && it.r == 0 && it.edge == 0 })
        assertFalse(cityWalls.any { it.q == -1 && it.r == 0 && it.edge == 0 })
        val town = CityWorks.hexes(SiteKind.CITY, 2, Hex(0, 0), open)
        assertEquals(setOf(0, 1, 2, 3), CityWorks.faces(town, 4).map { it.side }.toSet())
        val pass = CityWorks.hexes(SiteKind.PASS, 3, Hex(0, 0), open)
        val passWall = CityWorks.faces(pass, 1)
        assertEquals(1, passWall.size)
        assertEquals(0, passWall.single().side)
        assertEquals(4, passWall.single().edge)
        assertEquals(0, passWall.single().q)
        val northSouth = CityWorks.hexes(SiteKind.PASS, 3, Hex(0, 0)) { q, _ -> q == 0 }
        assertEquals(5, CityWorks.faces(northSouth, 1).single().edge)
        assertEquals(4, CityWorks.passEdge(1f, 0.2f))
        assertEquals(5, CityWorks.passEdge(0.1f, 1f))
        assertTrue(CityWorks.faces(pass, 0).isEmpty())
        assertEquals(0, CityWorks.sideOf(Hex(0, 0), Hex(1, 0)))
        assertEquals(2, CityWorks.sideOf(Hex(0, 0), Hex(-1, 0)))
        assertEquals(60, CityWorks.covered(80, true))
        assertEquals(80, CityWorks.covered(80, false))

        val cells = HashMap<Hex, Terrain>()
        for (q in -1..3) cells[Hex(q, 0)] = Terrain.PLAIN
        cells[Hex(0, 1)] = Terrain.PLAIN
        cells[Hex(0, -1)] = Terrain.PLAIN
        val atlas = FlatAtlas(cells, mapOf(Hex(2, 0) to "ping"))
        val people = arrayOf(fighter("yan", "颜良", war = 70), fighter("cao", "曹操", war = 70))
        fun fight(walls: List<Int>?): FieldState {
            val foe = band("foe", "yuan", 2, 0, TroopKind.SPEAR, soldiers = 8000, leader = "yan", inside = true, siteId = "ping")
            val self = band("self", "cao", 1, 0, TroopKind.SPEAR, soldiers = 4000, leader = "cao")
            var state = arena(listOf(self, foe), rng = 4).withFighters(*people)
            state = state.copy(holds = mapOf("ping" to Hold("ping", "平原", "yuan")))
            if (walls != null) state = state.copy(stocks = mapOf("ping" to CityStock(wallMax = 160, walls = walls)))
            return FieldRules.strike(state, "self", 2, 0, "yan", atlas)
        }
        val bare = fight(null)
        val walled = fight(listOf(160, 160, 160, 160))
        assertEquals(bare.bands.first { it.id == "foe" }.soldiers, walled.bands.first { it.id == "foe" }.soldiers)
        assertTrue(walled.bands.first { it.id == "self" }.soldiers > bare.bands.first { it.id == "self" }.soldiers)
        assertEquals(150, walled.stocks.getValue("ping").walls[2])
        assertTrue(walled.log.any { "西墙耐久剩 150" in it })
        val broken = fight(listOf(160, 160, 0, 160))
        assertEquals(bare.bands.first { it.id == "self" }.soldiers, broken.bands.first { it.id == "self" }.soldiers)
        assertEquals(0, broken.stocks.getValue("ping").walls[2])

        val wide = FlatAtlas(
            mapOf(Hex(0, 0) to Terrain.PLAIN, Hex(1, 0) to Terrain.PLAIN, Hex(0, 1) to Terrain.PLAIN),
            mapOf(Hex(1, 0) to "ping", Hex(0, 1) to "ping"),
        )
        val left = band("left", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 30, leader = "yan", inside = true, siteId = "ping")
        val right = band("right", "yuan", 0, 1, TroopKind.SPEAR, soldiers = 30, leader = "chun", inside = true, siteId = "ping")
        val self = band("self", "cao", 0, 0, TroopKind.SPEAR, soldiers = 2000, leader = "cao")
        var siege = arena(listOf(self, left, right), rng = 2).withFighters(*people, fighter("chun", "淳于琼", war = 40))
        siege = siege.copy(holds = mapOf("ping" to Hold("ping", "平原", "yuan")))
        siege = FieldRules.strike(siege, "self", 1, 0, "yan", wide)
        assertEquals("yuan", siege.holds.getValue("ping").forceId)
        assertTrue(siege.bands.none { it.id == "left" && it.soldiers > 0 })
        siege = siege.copy(bands = siege.bands.map { if (it.id == "self") it.copy(acted = false, moved = false) else it })
        val through = FieldRules.strike(siege, "self", 1, 0, "chun", wide)
        assertTrue(through.log.none { "别的格子" in it })
        assertEquals("cao", through.holds.getValue("ping").forceId)
        assertTrue(through.bands.none { it.inside && it.siteId == "ping" && it.soldiers > 0 })

        val yard = FlatAtlas(mapOf(Hex(0, 0) to Terrain.ROAD, Hex(1, 0) to Terrain.ROAD), mapOf(Hex(1, 0) to "ye"))
        val guard = band("g", "cao", 1, 0, TroopKind.SPEAR, soldiers = 100, leader = "cao", inside = true, siteId = "ye")
        val mover = band("m", "cao", 0, 0, TroopKind.SPEAR, soldiers = 100, leader = "cao")
        val held = arena(listOf(mover, guard)).copy(holds = mapOf("ye" to Hold("ye", "邺", "cao")))
        assertFalse(Hex(1, 0) in FieldRules.reachable(held, mover, yard))
        val empty = arena(listOf(mover)).copy(holds = held.holds)
        assertTrue(Hex(1, 0) in FieldRules.reachable(empty, mover, yard))

        val gate = FlatAtlas(cells, mapOf(Hex(0, 0) to "ping"))
        val east = band("east", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 800, leader = "yan")
        val west = band("west", "yuan", -1, 0, TroopKind.SPEAR, soldiers = 800, leader = "chun")
        var city = arena(listOf(east, west), rng = 1).withFighters(*people, fighter("chun", "淳于琼"))
        city = city.copy(
            holds = mapOf("ping" to Hold("ping", "平原", "cao")),
            stocks = mapOf("ping" to CityStock(wallMax = 100, walls = listOf(100, 100, 100, 100), siege = 1, siegeMax = 3)),
        )
        val dropped = FieldRules.dropSiege(city, "ping", gate)
        assertEquals(400, dropped.bands.first { it.id == "east" }.soldiers)
        assertEquals(800, dropped.bands.first { it.id == "west" }.soldiers)
        assertEquals(0, dropped.stocks.getValue("ping").siege)
        assertTrue(dropped.log.any { "东墙" in it && "守城物资" in it })
        assertTrue(FieldRules.dropSiege(dropped, "ping", gate).log.any { "没有守城物资" in it })
        val sealed = city.copy(stocks = mapOf("ping" to city.stocks.getValue("ping").copy(walls = listOf(0, 100, 100, 100))))
        val quiet = FieldRules.dropSiege(sealed.copy(bands = listOf(east)), "ping", gate)
        assertEquals(1, quiet.stocks.getValue("ping").siege)
        assertEquals(800, quiet.bands.first { it.id == "east" }.soldiers)
    }

    @Test
    fun namedStrikeCutsSoldiersAndCanKillOrSpare() {
        var died = false
        var spared = false
        for (seed in 1..80) {
            val foe = band("foe", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 800, leader = "yan")
            val self = band("self", "cao", 0, 0, TroopKind.SPEAR, soldiers = 2000, leader = "cao")
            val state = arena(listOf(self, foe), rng = seed).withFighters(fighter("yan", "颜良", war = 70), fighter("cao", "曹操", war = 96))
            val next = FieldRules.strike(state, "self", 1, 0, "yan", FlatAtlas(line()))
            val left = next.bands.find { it.id == "foe" }?.soldiers
            if (left != null) assertTrue(left < 800)
            if (next.fighters.getValue("yan").alive) spared = true else died = true
            assertTrue(next.log.any { it.startsWith("点名颜良") })
        }
        assertTrue(died)
        assertTrue(spared)
    }

    @Test
    fun wipingACityDoesNotEndTheFieldFight() {
        val cells = HashMap<Hex, Terrain>()
        cells[Hex(0, 0)] = Terrain.PLAIN
        cells[Hex(1, 0)] = Terrain.PLAIN
        cells[Hex(0, 1)] = Terrain.PLAIN
        val sites = mapOf(Hex(1, 0) to "pingyuan")
        val atlas = FlatAtlas(cells, sites)
        val garrison = band("g", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 220, leader = "chun", inside = true, siteId = "pingyuan")
        val field = band("yan", "yuan", 0, 1, TroopKind.CAVALRY, soldiers = 1500, leader = "yan")
        val self = band("cao", "cao", 0, 0, TroopKind.SPEAR, soldiers = 3000, leader = "cao")
        var state = arena(listOf(garrison, field, self), rng = 2).withFighters(
            fighter("chun", "淳于琼"),
            fighter("yan", "颜良", war = 90),
            fighter("cao", "曹操", war = 90),
        )
        state = state.copy(holds = mapOf(Hold("pingyuan", "平原", "yuan").let { it.siteId to it }))
        val once = FieldRules.strike(state, "cao", 1, 0, "chun", atlas)
        assertEquals("yuan", once.holds.getValue("pingyuan").forceId)
        assertTrue(once.bands.any { it.id == "yan" && it.soldiers > 0 })
        var siege = once
        var guard = 0
        while (guard++ < 8 && siege.holds.getValue("pingyuan").forceId != "cao") {
            val attacker = siege.bands.first { it.id == "cao" }
            siege = siege.copy(bands = siege.bands.map { if (it.id == "cao") it.copy(acted = false, moved = false) else it })
            val garrison = siege.bands.find { it.id == "g" && it.soldiers > 0 } ?: break
            val named = garrison.leaderId ?: garrison.deputyIds.firstOrNull() ?: ""
            siege = FieldRules.strike(siege, attacker.id, 1, 0, named, atlas)
        }
        assertEquals("cao", siege.holds.getValue("pingyuan").forceId)
        assertTrue(siege.log.any { "城外仍在打" in it })
        val yan = siege.bands.first { it.id == "yan" }
        assertFalse(yan.inside)
        assertTrue(yan.soldiers > 0)
        val again = FieldRules.strike(
            siege.copy(bands = siege.bands.map { if (it.id == "cao") it.copy(acted = false, moved = false) else it }),
            "cao",
            0,
            1,
            "yan",
            atlas,
        )
        assertEquals("cao", again.holds.getValue("pingyuan").forceId)
        assertTrue(again.bands.any { it.id == "yan" })
        assertTrue(again.log.any { "不占城" in it })
    }

    @Test
    fun emptyCityFlipsWithoutClearingOtherBands() {
        val cells = mapOf(Hex(0, 0) to Terrain.PLAIN, Hex(1, 0) to Terrain.PLAIN, Hex(2, 0) to Terrain.PLAIN, Hex(3, 0) to Terrain.PLAIN)
        val wide = FlatAtlas(cells, mapOf(Hex(1, 0) to "ye"))
        val self = band("cao", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val other = band("other", "yuan", 3, 0, TroopKind.SPEAR, soldiers = 1000, leader = "other")
        var state = arena(listOf(self, other)).withFighters(fighter("cao", "曹操"), fighter("other", "袁绍"))
        state = state.copy(holds = mapOf("ye" to Hold("ye", "邺", "yuan")))
        val next = FieldRules.strike(state, "cao", 1, 0, "cao", wide)
        assertEquals("cao", next.holds.getValue("ye").forceId)
        assertTrue(next.bands.any { it.id == "other" && !it.inside })
        assertTrue(next.log.any { "城外仍在打" in it })
    }

    @Test
    fun persuadeCanSucceedOrFail() {
        var yes = false
        var no = false
        for (seed in 1..40) {
            val captive = fighter("yan", "颜良", charm = 80, loyalty = "反复").copy(captiveOf = "cao", forceId = null)
            val state = FieldState(emptyList(), mapOf("xuchang" to Hold("xuchang", "许昌", "cao")), mapOf("yan" to captive), emptyList(), "cao", seed)
            val next = FieldRules.persuade(state, "yan")
            if (next.fighters.getValue("yan").forceId == "cao") yes = true else no = true
        }
        assertTrue(yes)
        assertTrue(no)
    }

    @Test
    fun deployLeavesAGuardWhenThereIsADeputy() {
        val cells = mapOf(Hex(0, 0) to Terrain.PLAIN, Hex(1, 0) to Terrain.PLAIN)
        val atlas = FlatAtlas(cells, mapOf(Hex(0, 0) to "xuchang"))
        val home = band("g", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao", inside = true, siteId = "xuchang")
            .copy(deputyIds = listOf("xun"))
        val state = arena(listOf(home)).withFighters(fighter("cao", "曹操"), fighter("xun", "荀彧")).copy(
            holds = mapOf("xuchang" to Hold("xuchang", "许昌", "cao")),
        )
        val denied = FieldRules.deploy(state, "xuchang", atlas)
        assertTrue(denied.log.any { "没有粮" in it })
        assertTrue(denied.bands.none { !it.inside })
        val next = FieldRules.deploy(state.copy(stocks = mapOf("xuchang" to CityStock(food = 5000))), "xuchang", atlas)
        assertTrue(next.bands.any { it.inside && it.siteId == "xuchang" && it.soldiers > 0 })
        assertTrue(next.bands.any { !it.inside && !it.supply && it.leaderId == "cao" })
        val cart = next.bands.first { it.supply }
        assertEquals(2400, cart.food)
        assertEquals(2600, next.stocks.getValue("xuchang").food)
        assertNull(cart.leaderId)
    }

    @Test
    fun endTurnDoesNotClearTheField() {
        val cells = (0..6).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = FlatAtlas(cells)
        val self = band("self", "cao", 0, 0, TroopKind.SPEAR, soldiers = 2000, leader = "cao")
        val foe = band("foe", "yuan", 4, 0, TroopKind.SPEAR, soldiers = 2000, leader = "yan")
        val state = arena(listOf(self, foe)).withFighters(fighter("cao", "曹操"), fighter("yan", "颜良"))
        val next = FieldRules.endTurn(state, atlas)
        assertTrue(next.bands.any { it.leaderId == "cao" && it.soldiers > 0 })
        assertTrue(next.bands.any { it.leaderId == "yan" && it.soldiers > 0 })
        assertTrue(next.log.any { "城外的仗还在" in it })
        val foeAfter = next.bands.first { it.leaderId == "yan" }
        assertTrue(foeAfter.q < 4)
    }

    @Test
    fun rationsComeFromTheCartNotTheBand() {
        val cells = (0..1).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = FlatAtlas(cells)
        val spear = band("spear", "cao", 0, 0, TroopKind.SPEAR, soldiers = 10, leader = "cao").copy(food = 8)
        val cart = band("cart", "cao", 1, 0, TroopKind.SWORD, soldiers = 0, leader = "cao").copy(supply = true, leaderId = null, food = 100)
        val fed = FieldRules.endTurn(arena(listOf(spear, cart)).withFighters(fighter("cao", "曹操")), atlas)
        assertEquals(0, fed.bands.first { it.id == "spear" }.food)
        assertEquals(90, fed.bands.first { it.supply }.food)
        assertEquals(10, fed.bands.first { it.id == "spear" }.soldiers)
        val horse = band("horse", "cao", 0, 0, TroopKind.CAVALRY, soldiers = 10, leader = "cao")
        val stable = FieldRules.endTurn(arena(listOf(horse, cart)).withFighters(fighter("cao", "曹操")), atlas)
        assertEquals(70, stable.bands.first { it.supply }.food)
    }

    @Test
    fun outOfReachStarvesAfterThreeTurnsAndACutStarvesAtOnce() {
        val far = (0..6).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = FlatAtlas(far)
        val army = band("army", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val cart = band("cart", "cao", 6, 0, TroopKind.SWORD, soldiers = 0).copy(supply = true, leaderId = null, food = 9000)
        var state = arena(listOf(army, cart)).withFighters(fighter("cao", "曹操"))
        repeat(3) { state = FieldRules.endTurn(state, atlas) }
        val holding = state.bands.first { it.id == "army" }
        assertEquals(3, holding.dry)
        assertEquals(100, holding.morale)
        assertEquals(1000, holding.soldiers)
        state = FieldRules.endTurn(state, atlas)
        assertEquals(60, state.bands.first { it.id == "army" }.morale)
        assertTrue(state.bands.first { it.id == "army" }.starving)
        state = FieldRules.endTurn(state, atlas)
        assertEquals(500, state.bands.first { it.id == "army" }.soldiers)

        val line = (0..4).associate { Hex(it, 0) to Terrain.ROAD }
        val blocked = FlatAtlas(line, mapOf(Hex(2, 0) to "mid"))
        val near = band("near", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val wagon = band("wagon", "cao", 4, 0, TroopKind.SWORD, soldiers = 0).copy(supply = true, leaderId = null, food = 9000)
        val wall = band("wall", "yuan", 2, 0, TroopKind.SPEAR, soldiers = 400, leader = "yan", inside = true, siteId = "mid")
        val cut = arena(listOf(near, wagon, wall)).withFighters(fighter("cao", "曹操"), fighter("yan", "颜良")).copy(
            holds = mapOf("mid" to Hold("mid", "中路", "yuan")),
        )
        val snapped = FieldRules.endTurn(cut, blocked)
        val hit = snapped.bands.first { it.id == "near" }
        assertTrue(hit.starving)
        assertEquals(60, hit.morale)
        assertEquals(1000, hit.soldiers)
        assertEquals(9000, snapped.bands.first { it.id == "wagon" }.food)
    }

    @Test
    fun wreckedCartHalvesMoraleAndDropsSoldiers() {
        val cells = (0..2).associate { Hex(it, 0) to Terrain.PLAIN }
        val atlas = FlatAtlas(cells)
        val attacker = band("cao", "cao", 0, 0, TroopKind.SPEAR, soldiers = 2000, leader = "cao")
        val cart = band("cart", "yuan", 1, 0, TroopKind.SWORD, soldiers = 0).copy(supply = true, leaderId = null, food = 400)
        val dependent = band("dep", "yuan", 2, 0, TroopKind.SPEAR, soldiers = 1000, leader = "yan")
        val state = arena(listOf(attacker, cart, dependent)).withFighters(fighter("cao", "曹操"), fighter("yan", "颜良"))
        val next = FieldRules.strike(state, "cao", 1, 0, "", atlas)
        assertTrue(next.bands.none { it.supply })
        val left = next.bands.first { it.id == "dep" }
        assertEquals(50, left.morale)
        assertEquals(750, left.soldiers)
        assertTrue(next.log.any { "车上的粮没了" in it })
    }

    @Test
    fun year200UsesTheRosterAndSkipsTheDead() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val front = FieldPlay.open(sites, grid)
        assertTrue(front.state.fighters.size >= 650)
        assertFalse(front.state.bands.any { "bao_xin" in it.members() })
        assertTrue(front.state.bands.any { it.siteId == "xuchang" && "cao_cao" in it.members() })
        val frames = FieldPlay.reel(front.state, front.atlas)
        assertEquals(4, frames.size)
        assertEquals("cao", frames[2].state.holds.getValue("pingyuan").forceId)
        assertNotEquals("cao", frames[0].state.holds.getValue("pingyuan").forceId)
        assertTrue(frames[3].state.bands.any { it.leaderId == "yan_liang" && !it.inside && it.soldiers > 0 })
        assertTrue(frames[3].state.log.any { "不占城" in it })
    }

    @Test
    fun experienceRisesByTheSquareAndSkipsTheDead() {
        val fresh = fighter("a", "甲", war = 20).copy(lead = 20, politics = 80, intellect = 100)
        var state = FieldState(emptyList(), emptyMap(), mapOf("a" to fresh), emptyList(), "cao", 1)
        repeat(39) { state = FieldRules.train(state, "a") }
        assertEquals(20, state.fighters.getValue("a").war)
        assertEquals(390, state.fighters.getValue("a").warXp)
        state = FieldRules.train(state, "a")
        assertEquals(21, state.fighters.getValue("a").war)
        assertEquals(0, state.fighters.getValue("a").warXp)
        val almost = fresh.copy(politics = 80, politicsXp = 6390)
        val governed = FieldRules.govern(state.copy(fighters = mapOf("a" to almost)), "a")
        assertEquals(81, governed.fighters.getValue("a").politics)
        val capped = FieldRules.explore(state.copy(fighters = mapOf("a" to fresh.copy(intellect = 100))), "a")
        assertEquals(100, capped.fighters.getValue("a").intellect)
        assertEquals(0, capped.fighters.getValue("a").intellectXp)
        val dead = FieldRules.train(state.copy(fighters = mapOf("a" to fresh.copy(alive = false))), "a")
        assertEquals(20, dead.fighters.getValue("a").war)
        val captive = FieldRules.envoy(state.copy(fighters = mapOf("a" to fresh.copy(captiveOf = "yuan"))), "a")
        assertEquals(60, captive.fighters.getValue("a").charm)
    }

    @Test
    fun overCommandCutsAttackDefenseAndMorale() {
        val cao = fighter("cao", "曹操", war = 80).copy(lead = 50)
        val yan = fighter("yan", "颜良", war = 80).copy(lead = 50)
        val fat = band("fat", "cao", 0, 0, TroopKind.SPEAR, soldiers = 10000, leader = "cao")
        val foe = band("foe", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 5000, leader = "yan")
        val (penalized, _) = FieldRules.blow(fat, foe, cao, yan, Terrain.PLAIN, 1, Tactic.NORMAL, 50, 50)
        val (full, _) = FieldRules.blow(fat, foe, cao, yan, Terrain.PLAIN, 1, Tactic.NORMAL, 100, 50)
        assertTrue("$penalized vs $full", penalized < full)
        val (worse, _) = FieldRules.blow(foe, fat, yan, cao, Terrain.PLAIN, 1, Tactic.NORMAL, 50, 50)
        val (better, _) = FieldRules.blow(foe, fat, yan, cao, Terrain.PLAIN, 1, Tactic.NORMAL, 50, 100)
        assertTrue(worse > better)
        val heavy = FieldState(listOf(fat), emptyMap(), mapOf("cao" to cao), emptyList(), "cao", 1)
        assertEquals(50, FieldRules.effectiveMorale(heavy, fat.copy(morale = 100)))
    }

    @Test
    fun lowMoraleCausesLossButStillMoves() {
        val cells = (0..4).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = FlatAtlas(cells)
        val leader = fighter("cao", "曹操").copy(lead = 80)
        val shaky = band("self", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao").copy(morale = 30)
        val state = FieldState(listOf(shaky), emptyMap(), mapOf("cao" to leader), emptyList(), "cao", 1)
        assertTrue(FieldRules.reachable(state, shaky, atlas).isNotEmpty())
        val moved = FieldRules.move(state, "self", 1, 0, atlas)
        assertEquals(1, moved.bands.first().q)
        val after = FieldRules.endTurn(state, atlas)
        assertEquals(950, after.bands.first().soldiers)
        assertTrue(after.log.any { "逃兵" in it })
        val panic = shaky.copy(morale = 0)
        val panicked = FieldRules.endTurn(state.copy(bands = listOf(panic)), atlas)
        assertEquals(750, panicked.bands.first().soldiers)
        assertTrue(panicked.log.any { "哗变" in it })
        assertTrue(FieldRules.reachable(panicked, panicked.bands.first(), atlas).isNotEmpty())
    }

    @Test
    fun heavyLossRollsDeathRetreatOrStay() {
        val cells = mapOf(Hex(0, 0) to Terrain.PLAIN, Hex(1, 0) to Terrain.PLAIN, Hex(2, 0) to Terrain.PLAIN)
        val atlas = FlatAtlas(cells)
        var died = false
        var stayed = false
        for (seed in 1..40) {
            val next = heavy(atlas, seed, war = 0, intellect = 0)
            if (next.log.any { "阵亡" in it }) died = true
            if (next.fighters.getValue("boss").alive && next.log.none { "败退" in it || "阵亡" in it }) stayed = true
        }
        assertTrue(died)
        assertTrue(stayed)
        var fled = false
        var lived = false
        for (seed in 1..40) {
            val next = heavy(atlas, seed, war = 100, intellect = 100)
            if (next.log.any { "阵亡" in it }) lived = false
            if (next.log.any { "败退" in it }) {
                fled = true
                assertTrue(next.fighters.getValue("boss").alive)
                assertEquals(null, next.fighters.getValue("boss").captiveOf)
            }
            lived = lived || next.fighters.getValue("boss").alive
        }
        assertTrue(fled)
        assertTrue(lived)
        val calm = heavy(atlas, 1, war = 100, intellect = 0)
        assertTrue(calm.fighters.getValue("boss").alive)
        assertTrue(calm.log.none { "阵亡" in it || "败退" in it })
    }

    private fun heavy(atlas: Atlas, seed: Int, war: Int, intellect: Int): FieldState {
        val boss = fighter("boss", "主将", war = war).copy(lead = 80, intellect = intellect)
        val yan = fighter("yan", "颜良", war = 100).copy(lead = 40)
        val cao = fighter("cao", "曹操", war = 40).copy(lead = 80)
        val foe = band("foe", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 100, leader = "boss").copy(deputyIds = listOf("yan"))
        val self = band("self", "cao", 0, 0, TroopKind.SPEAR, soldiers = 4000, leader = "cao")
        val state = FieldState(
            listOf(self, foe),
            emptyMap(),
            mapOf("boss" to boss, "yan" to yan, "cao" to cao),
            emptyList(),
            "cao",
            seed,
        )
        return FieldRules.strike(state, "self", 1, 0, "yan", atlas)
    }

    private fun line(): Map<Hex, Terrain> = mapOf(Hex(0, 0) to Terrain.PLAIN, Hex(1, 0) to Terrain.PLAIN)

    private fun fighter(id: String, name: String, war: Int = 70, charm: Int = 60, loyalty: String = "义重") = Fighter(
        id = id,
        name = name,
        lead = 70,
        war = war,
        intellect = 60,
        politics = 60,
        charm = charm,
        spear = "A",
        halberd = "B",
        bow = "C",
        cavalry = "A",
        loyalty = loyalty,
        affinity = 10,
    )

    @Test
    fun troopMarksCountThousandsUpToTen() {
        assertEquals(1, TroopMark.pieces(0))
        assertEquals(1, TroopMark.pieces(999))
        assertEquals(1, TroopMark.pieces(1000))
        assertEquals(1, TroopMark.pieces(1999))
        assertEquals(5, TroopMark.pieces(5000))
        assertEquals(10, TroopMark.pieces(10000))
        assertEquals(10, TroopMark.pieces(15000))
        assertEquals(1, TroopMark.slots(1).size)
        assertEquals(5, TroopMark.slots(5).size)
        assertEquals(10, TroopMark.slots(10).size)
        assertEquals(5, TroopMark.slots(10).maxOf { it.first } + 1)
        val cart = band("cart", "cao", 1, 0, TroopKind.SWORD, soldiers = 0).copy(supply = true, food = 8000)
        assertEquals(1, TroopMark.marks(cart))
        assertEquals(2, TroopMark.marks(cart.copy(laborers = 2500)))
        assertEquals(2, TroopMark.marks(cart.copy(laborers = 1000, escorts = 1800)))
        assertEquals(5, TroopMark.marks(cart.copy(supply = false, soldiers = 5000, food = 8000)))
    }

    @Test
    fun overloadedGrainCutsSupplyMovementByTheCarryRatio() {
        val people = 1000
        val food = people * SupplyMarch.FOOD_PER_HEAD * 2
        assertEquals(SupplyMarch.MOVE / 2, SupplyMarch.movePoints(people, 0, food))
        assertEquals(
            SupplyMarch.MOVE * SupplyMarch.capacity(people, 0) / food,
            SupplyMarch.movePoints(people, 0, food),
        )
        assertEquals(SupplyMarch.MOVE, SupplyMarch.movePoints(food, 0, food))
        assertEquals(1, SupplyMarch.movePoints(0, 0, food))
        assertEquals(1, SupplyMarch.FOOD_PER_HEAD)
    }

    @Test
    fun dispatchTakesLaborersFromPopulationAndTroopsOnlyWithAGeneral() {
        val cells = mapOf(Hex(0, 0) to Terrain.PLAIN, Hex(1, 0) to Terrain.PLAIN)
        val atlas = FlatAtlas(cells, mapOf(Hex(0, 0) to "xuchang"))
        val home = band("g", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao", inside = true, siteId = "xuchang")
        val state = arena(listOf(home)).withFighters(fighter("cao", "曹操")).copy(
            holds = mapOf("xuchang" to Hold("xuchang", "许昌", "cao")),
            stocks = mapOf("xuchang" to CityStock(food = 2000, population = 3500, soldiers = 1800)),
        )
        val noPeople = FieldRules.dispatchSupply(state, "xuchang", atlas, 0, null, 0)
        assertTrue(noPeople.log.any { "民夫" in it })
        val refused = FieldRules.dispatchSupply(state, "xuchang", atlas, 2500, null, 500)
        assertTrue(refused.log.any { "不能带兵马" in it })
        assertEquals(3500, refused.stocks.getValue("xuchang").population)
        val sent = FieldRules.dispatchSupply(state, "xuchang", atlas, 2500, null, 0)
        val cart = sent.bands.first { it.supply }
        assertEquals(2500, cart.laborers)
        assertEquals(0, cart.escorts)
        assertEquals(0, cart.soldiers)
        assertNull(cart.leaderId)
        assertEquals(1000, sent.stocks.getValue("xuchang").population)
        assertEquals(1800, sent.stocks.getValue("xuchang").soldiers)
        assertEquals(2, TroopMark.marks(cart))
        val led = FieldRules.dispatchSupply(state, "xuchang", atlas, 1000, "cao", 1800)
        val wagon = led.bands.first { it.supply }
        assertEquals("cao", wagon.leaderId)
        assertEquals(1800, wagon.escorts)
        assertEquals(1000, wagon.laborers)
        assertEquals(0, wagon.soldiers)
        assertEquals(0, led.stocks.getValue("xuchang").soldiers)
        assertEquals(2500, led.stocks.getValue("xuchang").population)
        assertNull(led.bands.first { it.id == "g" }.leaderId)
        assertEquals(2, TroopMark.marks(wagon))
    }

    @Test
    fun schemeChanceUsesTheWrittenRatios() {
        assertEquals(10, FieldRules.movePoints(TroopKind.CAVALRY))
        assertEquals(8, FieldRules.movePoints(TroopKind.SPEAR))
        assertEquals(8, FieldRules.movePoints(TroopKind.SWORD))
        assertEquals(8, FieldRules.movePoints(TroopKind.HALBERD))
        assertEquals(8, FieldRules.movePoints(TroopKind.BOW))
        assertEquals(6, SupplyMarch.MOVE)
        assertEquals(80, Scheme.FIRE.damagePercent)
        assertEquals(70, Scheme.FLOOD.damagePercent)
        assertEquals(120, Scheme.AMBUSH.damagePercent)
        assertEquals(100, Scheme.NIGHT.damagePercent)
        assertEquals(SchemeRules.BASE, SchemeRules.chance(false, 40, 40))
        assertEquals(SchemeRules.BASE + SchemeRules.TERRAIN, SchemeRules.chance(true, 40, 40))
        assertEquals(SchemeRules.BASE + SchemeRules.INTELLECT_POINT, SchemeRules.chance(false, 41, 40))
        assertEquals(SchemeRules.BASE - SchemeRules.INTELLECT_POINT, SchemeRules.chance(false, 39, 40))
        assertEquals(SchemeRules.BASE + SchemeRules.INTELLECT_CAP, SchemeRules.chance(false, 100, 40))
        assertEquals(SchemeRules.BASE - SchemeRules.INTELLECT_CAP, SchemeRules.chance(false, 0, 80))
        assertEquals(SchemeRules.CEILING, SchemeRules.chance(true, 100, 0))
        assertEquals(SchemeRules.FLOOR, 5)
        assertEquals(SchemeRules.CEILING, 95)
        assertTrue(SchemeRules.chance(false, 0, 400) >= SchemeRules.FLOOR)
    }

    @Test
    fun schemeTerrainFollowsThePlan() {
        val dry = listOf(Terrain.PLAIN)
        assertTrue(SchemeRules.gate(Scheme.FIRE, Terrain.FOREST, dry, false).matched)
        assertTrue(SchemeRules.gate(Scheme.FIRE, Terrain.PLAIN, dry, false).allowed)
        assertFalse(SchemeRules.gate(Scheme.FIRE, Terrain.PLAIN, dry, false).matched)
        assertTrue(SchemeRules.gate(Scheme.FIRE, Terrain.GRASS, dry, false).allowed)
        assertFalse(SchemeRules.gate(Scheme.FIRE, Terrain.GRASS, dry, false).matched)
        assertFalse(SchemeRules.gate(Scheme.AMBUSH, Terrain.GRASS, dry, false).allowed)
        assertTrue(SchemeRules.gate(Scheme.FIRE, Terrain.HILL, dry, false).allowed)
        assertFalse(SchemeRules.gate(Scheme.FIRE, Terrain.HILL, dry, false).matched)
        assertFalse(SchemeRules.gate(Scheme.FIRE, Terrain.ROAD, dry, false).allowed)
        assertFalse(SchemeRules.gate(Scheme.FIRE, Terrain.FOREST, listOf(Terrain.WATER), false).allowed)
        assertFalse(SchemeRules.gate(Scheme.FIRE, Terrain.FORD, dry, false).allowed)
        assertFalse(SchemeRules.gate(Scheme.FIRE, Terrain.PLAIN, listOf(Terrain.SEA), false).allowed)
        assertTrue(SchemeRules.gate(Scheme.FLOOD, Terrain.FORD, dry, false).matched)
        assertTrue(SchemeRules.gate(Scheme.FLOOD, Terrain.PLAIN, listOf(Terrain.WATER), false).matched)
        assertFalse(SchemeRules.gate(Scheme.FLOOD, Terrain.PLAIN, dry, false).allowed)
        assertTrue(SchemeRules.gate(Scheme.AMBUSH, Terrain.FOREST, dry, false).matched)
        assertTrue(SchemeRules.gate(Scheme.AMBUSH, Terrain.HILL, dry, false).matched)
        assertTrue(SchemeRules.gate(Scheme.AMBUSH, Terrain.ROAD, dry, true).matched)
        assertFalse(SchemeRules.gate(Scheme.AMBUSH, Terrain.PLAIN, dry, false).allowed)
        assertFalse(SchemeRules.gate(Scheme.AMBUSH, Terrain.ROAD, dry, false).allowed)
        assertTrue(SchemeRules.gate(Scheme.NIGHT, Terrain.ROAD, dry, false).allowed)
        assertFalse(SchemeRules.gate(Scheme.NIGHT, Terrain.ROAD, dry, false).matched)
        assertTrue(SchemeRules.gate(Scheme.NIGHT, Terrain.FOREST, dry, false).matched)
        assertTrue(SchemeRules.gate(Scheme.NIGHT, Terrain.HILL, dry, false).matched)
        assertFalse(SchemeRules.gate(Scheme.NIGHT, Terrain.WATER, dry, false).allowed)
        assertFalse(SchemeRules.gate(Scheme.NIGHT, Terrain.SEA, dry, false).allowed)
    }

    @Test
    fun schemeSpendsTheFightAndChangesMorale() {
        val cells = mapOf(Hex(0, 0) to Terrain.FOREST, Hex(1, 0) to Terrain.PLAIN)
        val atlas = FlatAtlas(cells)
        val own = band("m", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val foe = band("e", "yuan", 1, 0, TroopKind.SPEAR, soldiers = 1000, leader = "yan")
        val people = arrayOf(fighter("cao", "曹操").copy(intellect = 60), fighter("yan", "颜良").copy(intellect = 60))
        val rate = SchemeRules.chance(true, 60, 60)
        val win = seedFor(rate, true)
        val loss = seedFor(rate, false)
        val struck = FieldRules.scheme(arena(listOf(own, foe), win).withFighters(*people), "m", 1, 0, Scheme.FIRE, atlas)
        val attacker = struck.bands.first { it.id == "m" }
        val defender = struck.bands.first { it.id == "e" }
        val (raw, _) = FieldRules.blow(own, foe, people[0], people[1], Terrain.PLAIN, 1, Tactic.NORMAL, 70, 70)
        assertEquals(raw * Scheme.FIRE.damagePercent / 100, 1000 - defender.soldiers)
        assertEquals(100 - SchemeRules.FOE_DOWN, defender.morale)
        assertEquals(100 + SchemeRules.OWN_UP, attacker.morale)
        assertEquals(Drag.HALF, defender.drag)
        assertTrue(attacker.acted && attacker.moved)
        assertTrue(attacker.soldiers < 1000)
        val missed = FieldRules.scheme(arena(listOf(own, foe), loss).withFighters(*people), "m", 1, 0, Scheme.FIRE, atlas)
        assertEquals(1000, missed.bands.first { it.id == "e" }.soldiers)
        assertEquals(100, missed.bands.first { it.id == "e" }.morale)
        assertEquals(100 - SchemeRules.OWN_DOWN, missed.bands.first { it.id == "m" }.morale)
        assertTrue(missed.bands.first { it.id == "m" }.acted)
        val ambush = FieldRules.scheme(arena(listOf(own, foe), win).withFighters(*people), "m", 1, 0, Scheme.AMBUSH, atlas)
        assertEquals(1000, ambush.bands.first { it.id == "m" }.soldiers)
        assertEquals(Drag.NONE, ambush.bands.first { it.id == "e" }.drag)
        val cart = foe.copy(id = "cart", soldiers = 0, supply = true, leaderId = null)
        val refused = FieldRules.scheme(arena(listOf(own, cart), win).withFighters(*people), "m", 1, 0, Scheme.FIRE, atlas)
        assertFalse(refused.bands.first { it.id == "m" }.acted)
        assertTrue(refused.log.any { "不能当目标" in it })
        val walked = FieldRules.scheme(arena(listOf(own.copy(moved = true), foe), win).withFighters(*people), "m", 1, 0, Scheme.FIRE, atlas)
        assertTrue(walked.bands.first { it.id == "m" }.acted)
        val blocked = FieldRules.move(walked, "m", 0, 0, atlas)
        assertTrue(blocked.log.any { "已经动过" in it || "不能移动" in it })
    }

    @Test
    fun schemeDragCutsTheNextMove() {
        val road = (0..8).associate { Hex(it, 0) to Terrain.ROAD }
        val atlas = FlatAtlas(road)
        val horse = band("m", "cao", 0, 0, TroopKind.CAVALRY, soldiers = 1000, leader = "cao")
        val halved = horse.copy(drag = Drag.HALF)
        assertEquals(5, FieldRules.moveBudget(halved))
        assertTrue(Hex(5, 0) in FieldRules.reachable(arena(listOf(halved)), halved, atlas))
        assertFalse(Hex(6, 0) in FieldRules.reachable(arena(listOf(halved)), halved, atlas))
        val crawled = horse.copy(drag = Drag.ONE)
        val crawl = FieldRules.reachable(arena(listOf(crawled)), crawled, atlas)
        assertEquals(setOf(Hex(1, 0)), crawl.keys)
        val rooted = horse.copy(drag = Drag.STOP)
        assertTrue(FieldRules.reachable(arena(listOf(rooted)), rooted, atlas).isEmpty())
        val lone = FlatAtlas(mapOf(Hex(0, 0) to Terrain.PLAIN))
        val stuck = band("e", "yuan", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "yan").copy(drag = Drag.HALF)
        assertEquals(Drag.HALF, FieldRules.endTurn(arena(listOf(stuck)), lone).bands.first().drag)
        assertEquals(Drag.NONE, FieldRules.endTurn(arena(listOf(stuck.copy(drag = Drag.STOP))), lone).bands.first().drag)
        assertEquals(Drag.NONE, FieldRules.endTurn(arena(listOf(stuck.copy(drag = Drag.ONE))), lone).bands.first().drag)
    }

    @Test
    fun fullSurroundDropsMoraleByTen() {
        val cells = listOf(Hex(0, 0), Hex(1, 0), Hex(-1, 0), Hex(0, 1), Hex(0, -1)).associateWith { Terrain.PLAIN }
        val atlas = FlatAtlas(cells)
        val center = band("m", "cao", 0, 0, TroopKind.SPEAR, soldiers = 1000, leader = "cao")
        val ring = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).mapIndexed { index, (q, r) ->
            band("e$index", "yuan", q, r, TroopKind.SPEAR, soldiers = 500, leader = "yan$index")
        }
        val boxed = arena(listOf(center) + ring)
        assertTrue(FieldRules.fullySurrounded(boxed, center, atlas))
        val dropped = FieldRules.applySurroundMorale(boxed, atlas)
        assertEquals(100 - FieldRules.SURROUND_DROP, dropped.bands.first { it.id == "m" }.morale)
        assertEquals(10, FieldRules.SURROUND_DROP)
        val open = arena(listOf(center) + ring.drop(1))
        assertFalse(FieldRules.fullySurrounded(open, center, atlas))
        assertEquals(100, FieldRules.applySurroundMorale(open, atlas).bands.first { it.id == "m" }.morale)
        val friend = ring.last().copy(id = "f", forceId = "cao", leaderId = "cao")
        val helped = arena(listOf(center) + ring.dropLast(1) + friend)
        assertFalse(FieldRules.fullySurrounded(helped, center, atlas))
        val cityAtlas = FlatAtlas(cells, mapOf(Hex(0, 1) to "ye"))
        val held = arena(listOf(center) + ring.filter { it.r != 1 }).copy(
            holds = mapOf("ye" to Hold("ye", "邺", "yuan")),
        )
        assertTrue(FieldRules.fullySurrounded(held, center, cityAtlas))
        val ours = held.copy(holds = mapOf("ye" to Hold("ye", "邺", "cao")))
        assertFalse(FieldRules.fullySurrounded(ours, center, cityAtlas))
        val edge = FlatAtlas(mapOf(Hex(0, 0) to Terrain.PLAIN, Hex(1, 0) to Terrain.PLAIN, Hex(0, 1) to Terrain.PLAIN))
        assertFalse(FieldRules.fullySurrounded(arena(listOf(center)), center, edge))
    }

    private fun seedFor(rate: Int, success: Boolean): Int {
        for (seed in 1..4000) {
            val roll = FieldRules.rollOf(seed)
            if ((roll < rate) == success) return seed
        }
        error("no seed")
    }

    private fun band(
        id: String,
        force: String,
        q: Int,
        r: Int,
        kind: TroopKind,
        soldiers: Int = 1000,
        leader: String = id,
        inside: Boolean = false,
        siteId: String? = null,
    ) = Band(id, force, q, r, leader, emptyList(), kind, soldiers, 100, 12, siteId, inside)

    private fun arena(bands: List<Band>, rng: Int = 1): FieldState {
        return FieldState(bands, emptyMap(), emptyMap(), emptyList(), "cao", rng)
    }

    private fun FieldState.withFighters(vararg people: Fighter): FieldState {
        return copy(fighters = fighters + people.associateBy { it.id })
    }
}

private class FlatAtlas(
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
