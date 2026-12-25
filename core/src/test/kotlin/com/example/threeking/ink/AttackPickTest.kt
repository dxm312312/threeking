package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AttackPickTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
    private val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
    private val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))

    @Test
    fun battleMenuUsesAttackInsteadOfNaming() {
        val open = Hud.scene(
            1600f, 900f, false, true, null, 2, "曹操", emptyList(),
            openMenu = "menu-battle", unitTitle = "夏侯惇", info = listOf("兵力 3000"),
        )
        val labels = Hud.battleGroups.single().commands.map { it.second }
        assertEquals(listOf("攻击", "冲锋", "围攻", "劝降"), labels)
        assertTrue(open.buttons.any { it.id == "strike" && it.label == "攻击" })
        assertTrue(open.buttons.none { it.id == "name" || it.label == "点名" })
        val local = Hud.scene(
            1600f, 900f, false, true, "小沛", 3, "曹操", emptyList(),
            localOpen = true, localTitle = "小沛攻城", localFight = true,
        )
        assertTrue(local.buttons.any { it.id == LocalFight.ATTACK && it.label == "攻击" })
        assertTrue(local.hint!!.text.contains("亮"))
        assertFalse(Hud.requiredText().contains("点名"))
    }

    @Test
    fun attackRangeMarksEnemyTokensAndSkipsWalledGarrison() {
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val atlas = HexAtlas(grid, sites)
        var state = FieldPlay.scenario(officers, posts, sites, atlas).copy(humanId = "cao")
        state = RoadMarch.depart(state, "xuchang", "xiaopei", sites, atlas)
        val armyId = state.bands.first { RoadMarch.marching(it) && !it.supply && it.forceId == "cao" }.id
        repeat(state.bands.first { it.id == armyId }.marchLeft) {
            state = RoadMarch.advance(state, sites, atlas)
        }
        val map = LocalBattleMap.generate(sites.first { it.id == "xiaopei" }, sites, state.stocks["xiaopei"]?.walls)
        state = LocalFight.begin(state, map, sites)
        val army = state.bands.first { it.id == armyId }
        val garrison = state.bands.first { it.inside && it.siteId == "xiaopei" && it.soldiers > 0 }
        val far = AttackPick.localTargets(state, army, map)
        assertTrue(far.none { it.id == garrison.id })

        val beside = LocalFight.place(state, army.id, garrison.localQ!!, garrison.localR!! - 1)
        val blocked = AttackPick.localTargets(beside, beside.bands.first { it.id == army.id }, map)
        assertTrue(blocked.none { it.id == garrison.id })

        val opened = LocalFight.breachAll(beside, "xiaopei")
        val readyMap = map.withWalls(opened.stocks.getValue("xiaopei").walls)
        val ready = AttackPick.localTargets(opened, opened.bands.first { it.id == army.id }, readyMap)
        assertTrue(ready.any { it.id == garrison.id })
        assertTrue(AttackPick.flashing(garrison.id, ready))
        assertFalse(AttackPick.flashing(army.id, ready))
    }

    @Test
    fun targetTokensBlinkOverTime() {
        val a = AttackPick.blink(0f)
        val b = AttackPick.blink(AttackPick.BLINK / 4f)
        val c = AttackPick.blink(AttackPick.BLINK / 2f)
        assertTrue(a in 0.35f..1f)
        assertTrue(b in 0.35f..1f)
        assertTrue(c in 0.35f..1f)
        assertTrue(a != b || b != c)
        assertEquals(a, AttackPick.blink(AttackPick.BLINK), 0.001f)
    }
}
