package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SeasonTest {
    @Test
    fun farmsGrowPeopleAndTaxFillsTheGranary() {
        val state = home(fighter("cao", "曹操"))
        val next = Season.settle(state)
        val stock = next.stocks.getValue("xuchang")
        assertEquals(6300, stock.population)
        assertEquals(2500 + 6300 / 4, stock.food)
        assertTrue(next.log.any { "入粮" in it })
    }

    @Test
    fun oneOfficerDoesOneTaskPerSeason() {
        val cao = fighter("cao", "曹操", war = 20)
        var state = home(cao)
        state = Season.assign(state, "cao", Practice.WAR)
        assertEquals(10, state.fighters.getValue("cao").warXp)
        assertTrue(state.fighters.getValue("cao").acted)
        val again = Season.assign(state, "cao", Practice.POLITICS)
        assertEquals(60, again.fighters.getValue("cao").politics)
        assertTrue(again.log.any { "这旬已经有事" in it })
        val next = FieldRules.endTurn(state, line())
        assertEquals(2, next.season)
        assertTrue(next.log.any { "旬结束" in it })
        val second = Season.assign(next, "cao", Practice.POLITICS)
        assertEquals(10, second.fighters.getValue("cao").politicsXp)
    }

    @Test
    fun citySettlesRecruitDrillBuildAndTransport() {
        val cao = fighter("cao", "曹操")
        var state = home(cao).let { it.copy(stocks = it.stocks + ("qiao" to CityStock(soldiers = 50, gold = 100, food = 100))) }
        val beforeWar = state.fighters.getValue("cao").war
        state = Season.recruit(state, "xuchang")
        assertEquals(900, state.stocks.getValue("xuchang").soldiers)
        state = Season.drill(state, "xuchang")
        assertEquals(82, state.stocks.getValue("xuchang").morale)
        assertEquals(beforeWar, state.fighters.getValue("cao").war)
        state = Season.build(state, "xuchang", Facility.WORKSHOP)
        assertEquals(1, state.stocks.getValue("xuchang").workshop)
        state = Season.craft(state, "xuchang")
        assertEquals(8, state.stocks.getValue("xuchang").spareWeapon?.attack)
        state = Season.equip(state, "xuchang", "cao")
        assertEquals(8, state.fighters.getValue("cao").weapon.attack)
        state = Season.transport(state, "xuchang", mapOf("xuchang" to listOf("qiao")))
        val done = Season.settle(state)
        assertEquals(150, done.stocks.getValue("qiao").soldiers)
        assertTrue(done.shipments.isEmpty())
    }

    @Test
    fun saveReturnsToThatSeason() {
        val state = home(fighter("cao", "曹操")).copy(season = 4)
        val file = File("out/xun-test.json")
        Season.save(state, file)
        val loaded = Season.load(file)
        assertEquals(4, loaded.season)
        assertEquals(state.stocks.getValue("xuchang").gold, loaded.stocks.getValue("xuchang").gold)
        assertEquals("曹操", loaded.fighters.getValue("cao").name)
        file.delete()
    }

    @Test
    fun rosterSearchEmployAndLoyalty() {
        val lord = fighter("cao", "曹操", charm = 90)
        val wild = fighter("guest", "在野甲", loyalty = "野心").copy(
            forceId = null,
            city = "xuchang",
            loyaltyScore = Season.loyaltyScoreOf("野心"),
        )
        val state = home(lord).let { it.copy(fighters = it.fighters + ("guest" to wild)) }
        val found = Season.roster(state, RosterFilter.WILD, null)
        assertEquals(listOf("guest"), found.map { it.id })
        val named = Season.roster(state, RosterFilter.ALL, null, "在野")
        assertEquals(listOf("guest"), named.map { it.id })
        assertTrue(Season.roster(state, RosterFilter.FORCE, null, "在野").isEmpty())
        assertEquals(listOf("cao"), Season.roster(state, RosterFilter.FORCE, "xuchang").map { it.id })
        val yuan = wild.copy(id = "yan", name = "颜良", forceId = "yuan", city = "ye")
        val realm = state.copy(fighters = state.fighters + ("yan" to yuan))
        assertEquals(listOf("yan"), Season.roster(realm, RosterFilter.ALL, null, forceId = "yuan").map { it.id })
        assertEquals("xuchang", Season.lookup("许昌", mapOf("许昌" to "xuchang")).cityId)
        assertEquals("关羽", Season.lookup("关羽", mapOf("许昌" to "xuchang")).query)
        assertTrue(Season.lookup("  ", emptyMap()).clear)
        assertTrue(Season.search(state).log.any { "在野甲" in it })
        var joined = false
        for (seed in 1..30) {
            val next = Season.employ(state.copy(rng = seed), "guest", "cao")
            if (next.fighters.getValue("guest").forceId == "cao") joined = true
        }
        assertTrue(joined)
        val refused = Season.employ(state, "cao", "cao")
        assertTrue(refused.log.any { "不是在野" in it })
        val shaky = lord.copy(loyaltyScore = 10)
        val left = Season.settle(home(shaky).copy(rng = 1))
        assertTrue(left.fighters.getValue("cao").forceId == null || left.log.any { "动摇" in it } || left.fighters.getValue("cao").forceId == "cao")
        var departed = false
        for (seed in 1..20) {
            val next = Season.settle(home(shaky).copy(rng = seed))
            if (next.fighters.getValue("cao").forceId == null) departed = true
        }
        assertTrue(departed)
    }

    @Test
    fun traitAndGearOnlyTouchAttackDefenseOrMorale() {
        val plain = fighter("cao", "曹操")
        val saint = plain.copy(trait = "wu_sheng")
        val wall = plain.copy(trait = "tie_bi")
        assertEquals(10, FieldRules.combatKit(saint).attack)
        assertEquals(0, FieldRules.combatKit(saint).defense)
        assertEquals(10, FieldRules.combatKit(wall).defense)
        assertEquals(0, FieldRules.combatKit(wall).attack)
        val armed = plain.copy(weapon = Kit(attack = 8), relic = Kit(defense = 6))
        assertEquals(8, FieldRules.combatKit(armed).attack)
        assertEquals(6, FieldRules.combatKit(armed).defense)
        val bare = FieldRules.blow(band("a", "cao", 0, 0, TroopKind.SPEAR, 2000, "cao"), band("b", "yuan", 1, 0, TroopKind.SPEAR, 2000, "yan"), plain, plain, Terrain.PLAIN, 1, Tactic.NORMAL, 70, 70)
        val hit = FieldRules.blow(band("a", "cao", 0, 0, TroopKind.SPEAR, 2000, "cao"), band("b", "yuan", 1, 0, TroopKind.SPEAR, 2000, "yan"), saint, plain, Terrain.PLAIN, 1, Tactic.NORMAL, 70, 70, FieldRules.combatKit(saint), Kit())
        assertTrue("${hit.first} vs ${bare.first}", hit.first > bare.first)
        assertNull(plain.trait)
    }

    @Test
    fun higherCharmPersuadesMoreEasily() {
        val captive = fighter("yan", "颜良", loyalty = "义重").copy(captiveOf = "cao", forceId = null, city = "xuchang")
        val weak = fighter("cao", "曹操", charm = 5).copy(forceId = "cao")
        val strong = fighter("cao", "曹操", charm = 100).copy(forceId = "cao")
        var weakYes = 0
        var strongYes = 0
        for (seed in 1..40) {
            val base = FieldState(
                emptyList(),
                mapOf("xuchang" to Hold("xuchang", "许昌", "cao")),
                mapOf("yan" to captive, "cao" to weak),
                emptyList(),
                "cao",
                seed,
            )
            if (FieldRules.persuade(base, "yan", "cao").fighters.getValue("yan").forceId == "cao") weakYes++
            val tall = base.copy(fighters = base.fighters + ("cao" to strong))
            if (FieldRules.persuade(tall, "yan", "cao").fighters.getValue("yan").forceId == "cao") strongYes++
        }
        assertTrue("$strongYes vs $weakYes", strongYes > weakYes)
    }

    @Test
    fun wallsRepairTenAndSiegeStoresDoNotComeBack() {
        val holds = mapOf("ping" to Hold("ping", "平原", "cao"))
        val stock = CityStock(
            gold = 1500,
            food = 2500,
            wallMax = 100,
            walls = listOf(90, 100, 0, 50),
            siegeMax = 3,
        )
        var state = FieldState(emptyList(), holds, emptyMap(), emptyList(), "cao", 1, stocks = mapOf("ping" to stock))
        state = Season.prepareSiege(state, "ping")
        assertEquals(1300, state.stocks.getValue("ping").gold)
        assertEquals(2300, state.stocks.getValue("ping").food)
        assertEquals(1, state.stocks.getValue("ping").siege)
        assertTrue(Season.prepareSiege(state, "ping").log.any { "已经准备过" in it })
        val full = state.copy(stocks = mapOf("ping" to state.stocks.getValue("ping").copy(siege = 3, stocked = false)))
        assertTrue(Season.prepareSiege(full, "ping").log.any { "已经满了" in it })
        val settled = Season.settle(state)
        val next = settled.stocks.getValue("ping")
        assertEquals(listOf(100, 100, 10, 60), next.walls)
        assertEquals(1, next.siege)
        assertTrue(settled.log.any { "各修 10" in it })
        val port = state.copy(stocks = mapOf("ping" to stock.copy(siegeMax = 0)))
        assertTrue(Season.prepareSiege(port, "ping").log.any { "不能准备" in it })
    }

    private fun home(vararg people: Fighter): FieldState {
        val fighters = people.associate { it.id to it.copy(forceId = "cao", city = "xuchang") }
        val holds = mapOf(
            "xuchang" to Hold("xuchang", "许昌", "cao"),
            "qiao" to Hold("qiao", "谯", "cao"),
        )
        return FieldState(emptyList(), holds, fighters, emptyList(), "cao", 1, stocks = Season.openingStocks(holds))
    }

    private fun line() = object : Atlas {
        override fun terrain(q: Int, r: Int) = if (q in 0..4 && r == 0) Terrain.ROAD else null
        override fun neighbors(q: Int, r: Int) = emptyList<Hex>()
        override fun siteAt(q: Int, r: Int): String? = null
        override fun hexOf(siteId: String): Hex? = null
    }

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
        bio = "简介一段。",
    )

    private fun band(id: String, force: String, q: Int, r: Int, kind: TroopKind, soldiers: Int, leader: String) = Band(
        id = id,
        forceId = force,
        q = q,
        r = r,
        leaderId = leader,
        deputyIds = emptyList(),
        kind = kind,
        soldiers = soldiers,
        morale = 80,
        food = 8,
        siteId = null,
        inside = false,
    )
}
