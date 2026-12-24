package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VerdictTest {
    @Test
    fun holdingEverySiteIsUnityAndHoldingNoneIsDefeat() {
        val open = FieldState(
            emptyList(),
            mapOf(
                "xu" to Hold("xu", "许昌", "cao"),
                "ye" to Hold("ye", "邺", "yuan"),
            ),
            emptyMap(),
            emptyList(),
            "cao",
            1,
        )
        assertEquals(Outcome.OPEN, Verdict.of(open))
        val united = open.copy(holds = open.holds.mapValues { it.value.copy(forceId = "cao") })
        assertEquals(Outcome.UNITED, Verdict.of(united))
        val fallen = open.copy(holds = open.holds.mapValues { it.value.copy(forceId = "yuan") })
        assertEquals(Outcome.FALLEN, Verdict.of(fallen))
        val leftover = united.copy(holds = united.holds + ("ping" to Hold("ping", "平原", null)))
        assertEquals(Outcome.OPEN, Verdict.of(leftover))
    }

    @Test
    fun emptyNeutralSiteCanBeTaken() {
        val cells = mapOf(Hex(0, 0) to Terrain.ROAD, Hex(1, 0) to Terrain.ROAD)
        val atlas = VerdictAtlas(cells, mapOf(Hex(1, 0) to "ping"))
        val army = Band("a", "cao", 0, 0, "cao", emptyList(), TroopKind.SPEAR, 1000, 100, 8, null, false)
        val state = FieldState(
            listOf(army),
            mapOf("ping" to Hold("ping", "平原", null)),
            mapOf("cao" to fighter()),
            emptyList(),
            "cao",
            1,
        )
        val next = FieldRules.strike(state, "a", 1, 0, "", atlas)
        assertEquals("cao", next.holds.getValue("ping").forceId)
        assertEquals(Outcome.UNITED, Verdict.of(next))
    }

    @Test
    fun resultBoardOffersRestartAndLoad() {
        val united = Hud.scene(
            1600f, 900f, false, true, null, 8, "曹操", emptyList(),
            outcome = Outcome.UNITED,
        )
        assertEquals("再开一局", united.buttons.first { it.id == "again" }.label)
        assertEquals("读档", united.buttons.first { it.id == "load" }.label)
        assertTrue(united.buttons.none { it.id == "turn" })
        assertTrue(united.hint!!.text.startsWith("统一"))
        val fallen = Hud.scene(
            1600f, 900f, false, true, null, 8, "曹操", emptyList(),
            outcome = Outcome.FALLEN,
        )
        assertTrue(fallen.hint!!.text.startsWith("败亡"))
        assertTrue(fallen.hint!!.text.contains("一座城都不剩"))
    }

    @Test
    fun openingStillHasSitesToTake() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
        val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))
        val atlas = HexAtlas(grid, sites)
        val state = FieldPlay.scenario(officers, posts, sites, atlas)
        assertEquals(Outcome.OPEN, Verdict.of(state))
        assertTrue(state.holds.values.any { it.forceId == "cao" })
        assertTrue(state.holds.values.any { it.forceId != "cao" })
    }

    private fun fighter() = Fighter(
        id = "cao",
        name = "曹操",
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
}

private class VerdictAtlas(
    private val cells: Map<Hex, Terrain>,
    private val sites: Map<Hex, String> = emptyMap(),
) : Atlas {
    override fun terrain(q: Int, r: Int): Terrain? = cells[Hex(q, r)]

    override fun neighbors(q: Int, r: Int): List<Hex> {
        return HexGrid.NEIGHBORS.map { Hex(q + it.first, r + it.second) }.filter { it in cells }
    }

    override fun siteAt(q: Int, r: Int): String? = sites[Hex(q, r)]

    override fun hexOf(siteId: String): Hex? = sites.entries.find { it.value == siteId }?.key
}
