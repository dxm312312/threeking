package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TechTest {
    @Test
    fun farmRaisesFoodIncome() {
        val plain = Season.settle(home())
        val learned = Tech.learn(home(), "xuchang", TechKind.FARM.id)
        assertEquals(1500 - Tech.LEARN_GOLD, learned.stocks.getValue("xuchang").gold)
        assertTrue(Tech.has(learned, "cao", TechKind.FARM))
        val next = Season.settle(learned)
        assertEquals(2500 + 6300 / Tech.FOOD_DIVISOR, plain.stocks.getValue("xuchang").food)
        assertEquals(2500 + 6300 / Tech.FARM_DIVISOR, next.stocks.getValue("xuchang").food)
    }

    @Test
    fun ironRaisesCraftedWeaponAttack() {
        val plain = Season.craft(home().let { withWorkshop(it) }, "xuchang")
        assertEquals(Tech.WEAPON_ATTACK, plain.stocks.getValue("xuchang").spareWeapon?.attack)
        val learned = Tech.learn(withWorkshop(home()), "xuchang", TechKind.IRON.id)
        val crafted = Season.craft(learned, "xuchang")
        assertEquals(Tech.IRON_ATTACK, crafted.stocks.getValue("xuchang").spareWeapon?.attack)
    }

    @Test
    fun boatLowersFordCost() {
        val atlas = fordLine()
        val mover = band("cao-field", "cao", 0, 0, "cao")
        val open = home().copy(bands = listOf(mover))
        val before = FieldRules.reachable(open, mover, atlas)
        assertEquals(Tech.FORD_COST, before[Hex(1, 0)])
        val learned = Tech.learn(open, "xuchang", TechKind.BOAT.id)
        val after = FieldRules.reachable(learned, learned.bands.first(), atlas)
        assertEquals(Tech.BOAT_FORD, after[Hex(1, 0)])
        assertEquals(Tech.FORD_COST, FieldRules.stepCost(Terrain.FORD, TroopKind.SPEAR))
        assertEquals(Tech.BOAT_FORD, FieldRules.stepCost(Terrain.FORD, TroopKind.SPEAR, Tech.BOAT_FORD))
    }

    @Test
    fun cannotLearnTwiceOrWithoutGold() {
        val once = Tech.learn(home(), "xuchang", TechKind.FARM.id)
        val twice = Tech.learn(once, "xuchang", TechKind.FARM.id)
        assertEquals(once.stocks.getValue("xuchang").gold, twice.stocks.getValue("xuchang").gold)
        assertTrue(twice.log.any { "已经学成" in it })
        val poor = home().let { it.copy(stocks = it.stocks + ("xuchang" to it.stocks.getValue("xuchang").copy(gold = 100))) }
        val refused = Tech.learn(poor, "xuchang", TechKind.IRON.id)
        assertEquals(100, refused.stocks.getValue("xuchang").gold)
        assertFalse(Tech.has(refused, "cao", TechKind.IRON))
        assertTrue(refused.log.any { "金钱不够" in it })
    }

    @Test
    fun saveKeepsTechsAndOldSaveStillLoads() {
        val learned = Tech.learn(home(), "xuchang", TechKind.BOAT.id)
        val file = File("out/xun-tech-test.json")
        Season.save(learned, file)
        val loaded = Season.load(file)
        assertTrue(Tech.has(loaded, "cao", TechKind.BOAT))
        file.writeText(
            """{"season":2,"humanId":"cao","rng":1,"log":[],"holds":[],"stocks":{},"shipments":[],"bands":[],"fighters":[]}""",
            Charsets.UTF_8,
        )
        val old = Season.load(file)
        assertTrue(old.techs.isEmpty())
        file.delete()
    }

    @Test
    fun computerLearnsTheFirstMissingTech() {
        val atlas = fordLine()
        val next = FieldRules.endTurn(realm(), atlas)
        assertTrue(Tech.has(next, "yuan", TechKind.FARM))
        assertFalse(Tech.has(next, "cao", TechKind.FARM))
    }

    private fun home(): FieldState {
        val holds = mapOf("xuchang" to Hold("xuchang", "许昌", "cao"))
        return FieldState(
            bands = emptyList(),
            holds = holds,
            fighters = mapOf("cao" to fighter("cao", "曹操").copy(forceId = "cao", city = "xuchang")),
            log = emptyList(),
            humanId = "cao",
            rng = 1,
            stocks = Season.openingStocks(holds),
        )
    }

    private fun withWorkshop(state: FieldState): FieldState {
        val stock = state.stocks.getValue("xuchang")
        return state.copy(stocks = state.stocks + ("xuchang" to stock.copy(workshop = 1)))
    }

    private fun realm(): FieldState {
        val holds = mapOf(
            "xuchang" to Hold("xuchang", "许昌", "cao"),
            "ye" to Hold("ye", "邺", "yuan"),
        )
        val stocks = holds.keys.associateWith {
            CityStock(gold = 1500, food = 2500, soldiers = 800, barracks = 1, farm = 1, market = 1, population = 6000)
        }
        return FieldState(
            bands = listOf(
                band("g-xu", "cao", 0, 0, "cao", inside = true, siteId = "xuchang"),
                band("g-ye", "yuan", 2, 0, "yan", inside = true, siteId = "ye"),
            ),
            holds = holds,
            fighters = mapOf(
                "cao" to fighter("cao", "曹操").copy(forceId = "cao", city = "xuchang"),
                "yan" to fighter("yan", "颜良").copy(forceId = "yuan", city = "ye"),
            ),
            log = emptyList(),
            humanId = "cao",
            rng = 1,
            stocks = stocks,
        )
    }

    private fun fordLine() = object : Atlas {
        private val cells = mapOf(
            Hex(0, 0) to Terrain.ROAD,
            Hex(1, 0) to Terrain.FORD,
            Hex(2, 0) to Terrain.ROAD,
        )
        override fun terrain(q: Int, r: Int) = cells[Hex(q, r)]
        override fun neighbors(q: Int, r: Int) = HexGrid.NEIGHBORS.map { Hex(q + it.first, r + it.second) }.filter { it in cells }
        override fun siteAt(q: Int, r: Int) = when (Hex(q, r)) {
            Hex(0, 0) -> "xuchang"
            Hex(2, 0) -> "ye"
            else -> null
        }
        override fun hexOf(siteId: String) = when (siteId) {
            "xuchang" -> Hex(0, 0)
            "ye" -> Hex(2, 0)
            else -> null
        }
    }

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
        leader: String,
        inside: Boolean = false,
        siteId: String? = null,
    ) = Band(
        id = id,
        forceId = force,
        q = q,
        r = r,
        leaderId = leader,
        deputyIds = emptyList(),
        kind = TroopKind.SPEAR,
        soldiers = 2000,
        morale = 100,
        food = 12,
        siteId = siteId,
        inside = inside,
    )
}
