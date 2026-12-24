package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DiplomacyTest {
    @Test
    fun tributeMovesGoldAndFood() {
        val next = Diplomacy.tribute(realm(charm = 80), "xuchang", "cao", "yuan")
        assertEquals(1500 - Diplomacy.TRIBUTE_GOLD, next.stocks.getValue("xuchang").gold)
        assertEquals(2500 - Diplomacy.TRIBUTE_FOOD, next.stocks.getValue("xuchang").food)
        assertEquals(1500 + Diplomacy.TRIBUTE_GOLD, next.stocks.getValue("ye").gold)
        assertEquals(2500 + Diplomacy.TRIBUTE_FOOD, next.stocks.getValue("ye").food)
        assertTrue(next.fighters.getValue("cao").acted)
        assertTrue(next.log.any { "进贡" in it })
    }

    @Test
    fun highCharmMakesFriendAndLowCharmIsRefused() {
        val ok = Diplomacy.friend(realm(charm = 80), "xuchang", "cao", "yuan")
        assertEquals(1500 - Diplomacy.FRIEND_GOLD, ok.stocks.getValue("xuchang").gold)
        assertFalse(Diplomacy.wars(ok, "cao", "yuan"))
        assertTrue(ok.log.any { "结好" in it })
        val no = Diplomacy.friend(realm(charm = 40), "xuchang", "cao", "yuan")
        assertEquals(1500, no.stocks.getValue("xuchang").gold)
        assertTrue(Diplomacy.wars(no, "cao", "yuan"))
        assertTrue(no.fighters.getValue("cao").acted)
        assertTrue(no.log.any { "拒绝结好" in it })
    }

    @Test
    fun truceLastsSixSeasonsThenExpires() {
        var state = Diplomacy.truce(realm(charm = 60), "xuchang", "cao", "yuan")
        assertFalse(Diplomacy.wars(state, "cao", "yuan"))
        assertEquals(1500 - Diplomacy.TRUCE_GOLD, state.stocks.getValue("xuchang").gold)
        repeat(Diplomacy.TRUCE_SEASONS - 1) { state = Season.settle(state) }
        assertFalse(Diplomacy.wars(state, "cao", "yuan"))
        state = Season.settle(state)
        assertTrue(Diplomacy.wars(state, "cao", "yuan"))
        assertTrue(state.log.any { "停战到期" in it })
    }

    @Test
    fun friendsCannotStrikeEachOther() {
        val atlas = line()
        val self = band("cao-field", "cao", 0, 0, "cao")
        val foe = band("yuan-field", "yuan", 1, 0, "yan")
        val open = realm(charm = 80).copy(bands = listOf(self, foe))
        val allied = Diplomacy.friend(open, "xuchang", "cao", "yuan")
        val blocked = FieldRules.strike(allied, "cao-field", 1, 0, "yan", atlas)
        assertEquals(2000, blocked.bands.first { it.id == "yuan-field" }.soldiers)
        assertTrue(blocked.log.any { "没有敌军" in it })
        val fight = FieldRules.strike(open, "cao-field", 1, 0, "yan", atlas)
        assertTrue(fight.bands.first { it.id == "yuan-field" }.soldiers < 2000)
    }

    @Test
    fun computerDoesNotStrikeAnAlly() {
        val atlas = line()
        val self = band("cao-field", "cao", 1, 0, "cao")
        val foe = band("yuan-field", "yuan", 2, 0, "yan")
        val open = realm(charm = 80).copy(
            bands = listOf(
                band("g-xu", "cao", 0, 0, "cao", inside = true, siteId = "xuchang"),
                band("g-ye", "yuan", 6, 0, "yan", inside = true, siteId = "ye"),
                self,
                foe,
            ),
        )
        val allied = Diplomacy.friend(open, "xuchang", "cao", "yuan")
        val next = FieldRules.endTurn(allied, atlas)
        assertEquals(2000, next.bands.first { it.id == "cao-field" }.soldiers)
        assertTrue(next.holds.values.any { it.forceId == "cao" })
    }

    @Test
    fun saveKeepsPactsAndOldSaveStillLoads() {
        val allied = Diplomacy.friend(realm(charm = 80), "xuchang", "cao", "yuan")
        val file = File("out/xun-pact-test.json")
        Season.save(allied, file)
        val loaded = Season.load(file)
        assertFalse(Diplomacy.wars(loaded, "cao", "yuan"))
        file.writeText(
            """{"season":2,"humanId":"cao","rng":1,"log":[],"holds":[],"stocks":{},"shipments":[],"bands":[],"fighters":[]}""",
            Charsets.UTF_8,
        )
        val old = Season.load(file)
        assertTrue(old.pacts.isEmpty())
        file.delete()
    }

    private fun realm(charm: Int): FieldState {
        val holds = mapOf(
            "xuchang" to Hold("xuchang", "许昌", "cao"),
            "ye" to Hold("ye", "邺", "yuan"),
        )
        val stocks = holds.keys.associateWith {
            CityStock(gold = 1500, food = 2500, soldiers = 800, barracks = 1, population = 6000)
        }
        return FieldState(
            bands = listOf(
                band("g-xu", "cao", 0, 0, "cao", inside = true, siteId = "xuchang"),
            ),
            holds = holds,
            fighters = mapOf(
                "cao" to fighter("cao", "曹操", charm).copy(forceId = "cao", city = "xuchang"),
                "yan" to fighter("yan", "颜良", 60).copy(forceId = "yuan", city = "ye"),
            ),
            log = emptyList(),
            humanId = "cao",
            rng = 1,
            stocks = stocks,
        )
    }

    private fun line() = object : Atlas {
        private val cells = (0..6).associate { Hex(it, 0) to Terrain.ROAD }
        override fun terrain(q: Int, r: Int) = cells[Hex(q, r)]
        override fun neighbors(q: Int, r: Int) = HexGrid.NEIGHBORS.map { Hex(q + it.first, r + it.second) }.filter { it in cells }
        override fun siteAt(q: Int, r: Int) = when (Hex(q, r)) {
            Hex(0, 0) -> "xuchang"
            Hex(6, 0) -> "ye"
            else -> null
        }
        override fun hexOf(siteId: String) = when (siteId) {
            "xuchang" -> Hex(0, 0)
            "ye" -> Hex(6, 0)
            else -> null
        }
    }

    private fun fighter(id: String, name: String, charm: Int) = Fighter(
        id = id,
        name = name,
        lead = 70,
        war = 70,
        intellect = 60,
        politics = 60,
        charm = charm,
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
