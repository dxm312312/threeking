package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OrderTest {
    @Test
    fun recruitDropsOrderAndCalmRaisesIt() {
        val cao = fighter("cao", "曹操")
        var state = home(cao)
        assertEquals(Order.START, state.stocks.getValue("xuchang").order)
        state = Season.recruit(state, "xuchang")
        assertEquals(Order.START - Order.RECRUIT_DROP, state.stocks.getValue("xuchang").order)
        assertTrue(state.log.any { "治安降到" in it })
        state = Season.calm(state, "xuchang", "cao")
        assertEquals(Order.START - Order.RECRUIT_DROP + Order.CALM_GAIN, state.stocks.getValue("xuchang").order)
        assertTrue(state.fighters.getValue("cao").acted)
        assertTrue(state.log.any { "安民" in it })
        val again = Season.calm(state, "xuchang", "cao")
        assertEquals(state.stocks.getValue("xuchang").order, again.stocks.getValue("xuchang").order)
        assertTrue(again.log.any { "已经有事" in it || "已经安过民" in it })
    }

    @Test
    fun lowOrderHalvesIncome() {
        val full = Season.settle(home(fighter("cao", "曹操")))
        val low = home(fighter("cao", "曹操")).let {
            it.copy(stocks = it.stocks + ("xuchang" to it.stocks.getValue("xuchang").copy(order = Order.LOW - 1)))
        }
        val next = Season.settle(low)
        assertEquals(2500 + 6300 / 4, full.stocks.getValue("xuchang").food)
        assertEquals(1500 + 150, full.stocks.getValue("xuchang").gold)
        assertEquals(2500 + (6300 / 4) / 2, next.stocks.getValue("xuchang").food)
        assertEquals(1500 + 150 / 2, next.stocks.getValue("xuchang").gold)
    }

    @Test
    fun lowOrderMakesLeavingMoreLikely() {
        assertEquals(60, Order.leaveChance(10, Order.START))
        assertEquals(80, Order.leaveChance(10, Order.LEAVE - 1))
        val shaky = fighter("cao", "曹操").copy(loyaltyScore = 10, city = "xuchang")
        var highLeft = 0
        var lowLeft = 0
        for (seed in 1..40) {
            val high = home(shaky).copy(rng = seed)
            if (Season.settle(high).fighters.getValue("cao").forceId == null) highLeft++
            val low = high.copy(
                stocks = high.stocks + ("xuchang" to high.stocks.getValue("xuchang").copy(order = Order.LEAVE - 1)),
            )
            if (Season.settle(low).fighters.getValue("cao").forceId == null) lowLeft++
        }
        assertTrue(lowLeft > highLeft)
    }

    @Test
    fun saveKeepsOrderAndOldSaveStartsAtSeventy() {
        val recruited = Season.recruit(home(fighter("cao", "曹操")), "xuchang")
        val file = File("out/xun-order-test.json")
        Season.save(recruited, file)
        val loaded = Season.load(file)
        assertEquals(Order.START - Order.RECRUIT_DROP, loaded.stocks.getValue("xuchang").order)
        file.writeText(
            """{"season":2,"humanId":"cao","rng":1,"log":[],"holds":[{"siteId":"xuchang","name":"许昌","forceId":"cao"}],"stocks":{"xuchang":{"gold":1500,"food":2500,"soldiers":800,"morale":70,"farm":1,"market":1,"barracks":1,"workshop":0}},"shipments":[],"bands":[],"fighters":[]}""",
            Charsets.UTF_8,
        )
        val old = Season.load(file)
        assertEquals(Order.START, old.stocks.getValue("xuchang").order)
        assertFalse(old.stocks.getValue("xuchang").calmed)
        file.delete()
    }

    @Test
    fun computerCalmsAfterRecruiting() {
        val next = FieldRules.endTurn(realm(), line())
        val ye = next.stocks.getValue("ye")
        assertTrue(ye.recruited)
        assertTrue(ye.order >= Order.START - Order.RECRUIT_DROP)
        assertTrue(ye.calmed || ye.order >= Order.START)
    }

    private fun home(person: Fighter): FieldState {
        val holds = mapOf("xuchang" to Hold("xuchang", "许昌", "cao"))
        return FieldState(
            bands = emptyList(),
            holds = holds,
            fighters = mapOf(person.id to person.copy(forceId = "cao", city = "xuchang")),
            log = emptyList(),
            humanId = "cao",
            rng = 1,
            stocks = Season.openingStocks(holds),
        )
    }

    private fun realm(): FieldState {
        val holds = mapOf(
            "xuchang" to Hold("xuchang", "许昌", "cao"),
            "ye" to Hold("ye", "邺", "yuan"),
        )
        val stocks = holds.keys.associateWith {
            CityStock(gold = 1500, food = 2500, soldiers = 800, barracks = 1, farm = 1, market = 1, population = 6000, order = Order.START)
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

    private fun line() = object : Atlas {
        private val cells = mapOf(Hex(0, 0) to Terrain.ROAD, Hex(1, 0) to Terrain.ROAD, Hex(2, 0) to Terrain.ROAD)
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
