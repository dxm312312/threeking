package com.example.threeking

import com.example.threeking.domain.CityKind
import com.example.threeking.domain.Command
import com.example.threeking.domain.Content
import com.example.threeking.domain.Field
import com.example.threeking.domain.MapBoard
import com.example.threeking.domain.Phase
import com.example.threeking.domain.Plan
import com.example.threeking.domain.armyMoveRange
import com.example.threeking.domain.blockedFor
import com.example.threeking.domain.cell
import com.example.threeking.domain.cityState
import com.example.threeking.domain.dateLabel
import com.example.threeking.domain.isAllied
import com.example.threeking.domain.newGame
import com.example.threeking.domain.officerState
import com.example.threeking.domain.reduce
import com.example.threeking.domain.relKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    @Test
    fun rosterAndCalendar() {
        assertEquals(40, Content.cities.size)
        assertEquals(7, Content.cities.count { it.kind == CityKind.PASS })
        assertEquals(225, Content.officers.size)
        assertEquals("建安五年 · 春", dateLabel(200, 0))
        val state = playing()
        assertEquals(Phase.PLAY, state.phase)
        assertEquals(3, state.actionsLeft)
        assertEquals(200, state.year)
    }

    @Test
    fun mapRoadsSymmetricAndPassesNarrow() {
        val ids = Content.cities.map { it.id }.toSet()
        for (city in Content.cities) {
            assertTrue(city.links.isNotEmpty())
            for (link in city.links) {
                assertTrue(link in ids)
                assertTrue(city.id in Content.city(link).links)
            }
            if (city.isPass) {
                assertTrue(city.links.size in 1..3)
                assertTrue(city.passBonus > 0)
                assertTrue(city.incomeScale < 1f)
            }
        }
        assertTrue("luoyang" in Content.city("hulao").links)
        assertTrue("changan" in Content.city("tongguan").links)
        assertTrue("hanzhong" in Content.city("yangping").links)
        assertTrue("chengdu" in Content.city("jianmen").links)
        assertFalse("chengdu" in Content.city("hanzhong").links)
        assertFalse("jiangling" in Content.city("hanzhong").links)
    }

    @Test
    fun developSpendsGoldAndAction() {
        val state = reduce(playing(), Command.Develop("xuchang", Field.AGRI))
        val city = state.cityState("xuchang")
        assertEquals(62, city.agri)
        assertEquals(705, city.gold)
        assertEquals(2, state.actionsLeft)
        assertFalse(state.rejected)
    }

    @Test
    fun fourthOrderIsRejected() {
        var state = playing()
        repeat(3) { state = reduce(state, Command.Develop("xuchang", Field.COMMERCE)) }
        val commerce = state.cityState("xuchang").commerce
        state = reduce(state, Command.Develop("xuchang", Field.COMMERCE))
        assertTrue(state.rejected)
        assertEquals(commerce, state.cityState("xuchang").commerce)
    }

    @Test
    fun searchAndEmploySimaYi() {
        var state = playing("cao")
        state = reduce(state, Command.Search("xuchang"))
        assertTrue("sima_yi" in state.discovered)
        state = reduce(state, Command.Employ("xuchang", "sima_yi"))
        assertEquals("cao", state.officerState("sima_yi").forceId)
        assertEquals(1, state.actionsLeft)
    }

    @Test
    fun allianceBlocksAttack() {
        var state = playing("cao")
        state = state.copy(relations = state.relations + (relKey("cao", "yuan") to 70))
        state = reduce(state, Command.Propose("yuan"))
        assertTrue(state.isAllied("yuan"))
        val pingyuan = state.cityState("pingyuan").forceId
        state = reduce(state, Command.March("puyang", "pingyuan", listOf("xu_chu"), 400, Plan.ASSAULT, false))
        assertTrue(state.rejected)
        assertEquals(pingyuan, state.cityState("pingyuan").forceId)
    }

    @Test
    fun mapGridCoversCitiesPassesAndRoads() {
        assertEquals(22, MapBoard.COLS)
        assertEquals(14, MapBoard.ROWS)
        assertEquals(Content.cities.size, MapBoard.cityCell.size)
        assertEquals(Content.cities.size, MapBoard.cityCell.values.toSet().size)
        assertFalse(MapBoard.adjacent(MapBoard.Cell(0, 0), MapBoard.Cell(1, 1)))
        assertTrue(MapBoard.adjacent(MapBoard.Cell(0, 0), MapBoard.Cell(1, 0)))
        for (city in Content.cities) {
            assertTrue(MapBoard.cellOf(city.id) in MapBoard.walkable)
            for (link in city.links) {
                assertTrue("${city.id}-${link}", MapBoard.roadClear(city.id, link))
            }
        }
    }

    @Test
    fun friendlyMarchStillTransfers() {
        var state = playing("cao")
        val sent = 400
        val from = state.cityState("puyang").troops
        val to = state.cityState("chenliu").troops
        state = reduce(state, Command.March("puyang", "chenliu", listOf("xu_chu"), sent, Plan.ASSAULT, false))
        assertEquals(Phase.PLAY, state.phase)
        assertTrue(state.armies.isEmpty())
        assertEquals(from - sent, state.cityState("puyang").troops)
        assertEquals(to + sent, state.cityState("chenliu").troops)
        assertEquals("chenliu", state.officerState("xu_chu").cityId)
    }

    @Test
    fun weakCityCanBeTaken() {
        var state = playing("liu")
        state = state.copy(cities = state.cities.map { city ->
            when (city.id) {
                "xiaopei" -> city.copy(troops = 6000)
                "puyang" -> city.copy(troops = 120)
                else -> city
            }
        })
        state = reduce(state, Command.March("xiaopei", "puyang", listOf("zhang_fei"), 4000, Plan.ASSAULT, false))
        assertEquals(Phase.FIELD, state.phase)
        assertEquals("cao", state.cityState("puyang").forceId)
        assertEquals(1, state.armies.size)
        val armyId = state.armies.single().id
        state = siege(state, armyId, "puyang")
        assertFalse(state.rejected)
        assertEquals("liu", state.cityState("puyang").forceId)
        assertEquals(0, state.cityState("puyang").troops)
        assertTrue(state.officerState("xu_chu").alive)
        assertEquals("cao", state.officerState("xu_chu").forceId)
        assertTrue(state.officerState("zhang_fei").alive)
        assertEquals("liu", state.officerState("zhang_fei").forceId)
        assertNotNull(state.armies.find { it.id == armyId })
        state = stepToward(state, armyId, MapBoard.cellOf("puyang"))
        assertEquals(MapBoard.cellOf("puyang"), state.armies.first { it.id == armyId }.cell())
        state = reduce(state, Command.FieldGarrison(armyId))
        assertEquals("puyang", state.officerState("zhang_fei").cityId)
        assertTrue(state.cityState("puyang").troops > 0)
        assertTrue(state.armies.none { it.id == armyId })
    }

    @Test
    fun allCitiesWinUnification() {
        var state = playing("cao")
        state = state.copy(cities = state.cities.map { it.copy(forceId = "cao") })
        state = reduce(state, Command.Develop("xuchang", Field.AGRI))
        assertEquals(Phase.END, state.phase)
        assertEquals(true, state.queuedEnding?.victory)
        assertEquals("天下一统", state.queuedEnding?.title)
    }

    @Test
    fun passBlocksSearchAndCapsEconomyDevelop() {
        var state = playing("cao")
        state = reduce(state, Command.Search("hulao"))
        assertTrue(state.rejected)
        state = playing("cao")
        repeat(20) {
            if (state.actionsLeft <= 0) return@repeat
            state = reduce(state, Command.Develop("hulao", Field.AGRI))
        }
        assertTrue(state.cityState("hulao").agri <= 50)
    }

    @Test
    fun namedGeneralSurvivesCityFall() {
        var state = playing("liu")
        state = state.copy(
            actingId = "cao",
            cities = state.cities.map { city ->
                when (city.id) {
                    "xiaopei" -> city.copy(troops = 80)
                    "xuchang" -> city.copy(troops = 9000)
                    else -> city
                }
            },
        )
        state = reduce(state, Command.March("xuchang", "xiaopei", listOf("cao_cao"), 5000, Plan.ASSAULT, false))
        assertEquals(Phase.PLAY, state.phase)
        assertEquals("cao", state.cityState("xiaopei").forceId)
        assertTrue(state.armies.isEmpty())
        assertTrue(state.officerState("liu_bei").alive)
        assertEquals("liu", state.officerState("liu_bei").forceId)
        assertTrue(state.queuedEnding?.title != "君主战死")
    }

    @Test
    fun scriptedYearsKillYuanShao() {
        var state = playing("liu")
        state = state.copy(cities = state.cities.map { city ->
            if (city.forceId == "liu") city else city.copy(troops = 2500)
        })
        repeat(11) {
            check(state.phase == Phase.PLAY)
            state = reduce(state, Command.EndSeason)
            var guard = 0
            while (state.phase != Phase.PLAY && state.phase != Phase.END && guard < 20) {
                state = reduce(state, Command.Ack)
                guard++
            }
        }
        assertEquals(11, state.turn)
        assertTrue("wuchao" in state.fired)
        assertTrue("yuan_death" in state.fired)
        assertTrue("jia_xu_word" in state.fired)
        assertTrue("yang_song_bribe" in state.fired)
        assertTrue("pang_tong_word" in state.fired)
        assertTrue("wolong_word" in state.fired)
        assertTrue("lu_bu_word" in state.fired)
        assertTrue("zhang_song_offer" in state.fired)
        assertTrue("wei_yan_word" in state.fired)
        assertFalse(state.officerState("yuan_shao").alive)
        assertEquals(null, state.officerState("xu_you").forceId)
        assertEquals("xuchang", state.officerState("xu_you").cityId)
        assertTrue("xu_you" in state.discovered)
        assertTrue(state.cities.all { it.troops >= 0 && it.gold >= 0 && it.food >= 0 })
        assertTrue(state.officers.all { it.loyalty in 0..100 })
        assertTrue(state.officerState("yang_song").loyalty < 48)
        assertTrue(state.officerState("zhang_song").loyalty < Content.officer("zhang_song").loyalty)
    }

    @Test
    fun wuchaoLetsCaoDiscoverXuYou() {
        var state = playing("cao")
        state = reduce(state, Command.EndSeason)
        var guard = 0
        while (state.phase != Phase.PLAY && guard < 12) {
            state = reduce(state, Command.Ack)
            guard++
        }
        state = reduce(state, Command.EndSeason)
        guard = 0
        while (state.phase != Phase.PLAY && guard < 12) {
            state = reduce(state, Command.Ack)
            guard++
        }
        state = reduce(state, Command.EndSeason)
        guard = 0
        while (state.phase != Phase.PLAY && state.phase != Phase.END && guard < 12) {
            state = reduce(state, Command.Ack)
            guard++
        }
        assertTrue("wuchao" in state.fired)
        assertEquals(null, state.officerState("xu_you").forceId)
        assertTrue("xu_you" in state.discovered)
    }

    @Test
    fun batchOneRosterPlacements() {
        assertEquals("cao", Content.officer("xiahou_yuan").forceId)
        assertEquals("chenliu", Content.officer("xiahou_yuan").cityId)
        assertEquals("cao", Content.officer("cao_ren").forceId)
        assertEquals(null, Content.officer("jia_xu").forceId)
        assertEquals("wan", Content.officer("jia_xu").cityId)
        assertEquals("yuan", Content.officer("tian_feng").forceId)
        assertEquals("yuan", Content.officer("shen_pei").forceId)
        assertEquals("liu", Content.officer("jian_yong").forceId)
        assertEquals("liu", Content.officer("mi_zhu").forceId)
        assertEquals("sun", Content.officer("cheng_pu").forceId)
        assertEquals("sun", Content.officer("han_dang").forceId)
        assertEquals("biao", Content.officer("wen_pin").forceId)
        assertEquals("lu", Content.officer("yang_song").forceId)
        assertEquals(48, Content.officer("yang_song").loyalty)
        assertEquals("lu", Content.officer("yang_ang").forceId)
        assertEquals("zhang", Content.officer("li_yan").forceId)
        assertEquals(null, Content.officer("pang_tong").forceId)
        assertEquals("jiangling", Content.officer("pang_tong").cityId)
    }

    @Test
    fun novelRosterHasKeyFigures() {
        assertEquals(null, Content.officer("zhuge_liang").forceId)
        assertEquals("xiangyang", Content.officer("zhuge_liang").cityId)
        assertEquals(null, Content.officer("lu_bu").forceId)
        assertEquals("xiapi", Content.officer("lu_bu").cityId)
        assertEquals(null, Content.officer("lu_xun").forceId)
        assertEquals("cao", Content.officer("cheng_yu").forceId)
        assertEquals("sun", Content.officer("lu_meng").forceId)
        assertTrue(Content.officers.count { it.forceId == null } >= 80)
        assertEquals(225, Content.officers.map { it.id }.toSet().size)
    }

    @Test
    fun storyBalancePassShapesRoster() {
        assertEquals(null, Content.officer("hao_zhao").forceId)
        assertEquals(null, Content.officer("cao_zhen").forceId)
        assertEquals("cao", Content.officer("yue_jin").forceId)
        assertEquals(82, Content.officer("yue_jin").war)
        assertTrue(Content.officers.count { it.forceId == "cao" } <= 30)
        assertTrue(Content.officers.count { it.troop == com.example.threeking.domain.Troop.BOW } >= 20)
        assertEquals("BOW", Content.officer("wen_pin").troop.name)
        assertEquals(44, Content.officer("zhang_song").loyalty)
        assertEquals(46, Content.officer("xu_you").loyalty)
    }

    @Test
    fun batchThreeFemaleOfficers() {
        assertEquals("sun", Content.officer("sun_shangxiang").forceId)
        assertEquals("jianye", Content.officer("sun_shangxiang").cityId)
        assertTrue(Content.officer("sun_shangxiang").war <= 86)
        assertEquals(null, Content.officer("xiao_qiao").forceId)
        assertEquals("jianye", Content.officer("xiao_qiao").cityId)
        assertEquals(null, Content.officer("zhen_ji").forceId)
        assertEquals("ye", Content.officer("zhen_ji").cityId)
        assertEquals(null, Content.officer("zhu_rong").forceId)
        assertEquals("hepu", Content.officer("zhu_rong").cityId)
        assertTrue(Content.officer("zhu_rong").war <= 82)
    }

    @Test
    fun skillsAndUniqueEquipmentOnNewGame() {
        val skilled = Content.officers.count { it.skillIds.isNotEmpty() }
        assertTrue(skilled in 20..35)
        assertEquals(listOf("wu_sheng"), Content.officer("guan_yu").skillIds)
        val state = playing("liu")
        val guan = state.officerState("guan_yu")
        assertEquals("qinglong", guan.weaponId)
        assertEquals("zhangba", state.officerState("zhang_fei").weaponId)
        assertEquals("longdan", state.officerState("zhao_yun").weaponId)
        assertEquals("shuangdao", state.officerState("sun_shangxiang").weaponId)
        assertEquals("baiyu", state.officerState("zhuge_liang").treasureId)
        assertEquals("fangtian", state.officerState("lu_bu").weaponId)
        assertEquals("chitu", state.officerState("lu_bu").horseId)
    }

    @Test
    fun skillTriggerAppearsInBattleLog() {
        var state = playing("liu")
        state = state.copy(cities = state.cities.map { city ->
            when (city.id) {
                "xiaopei" -> city.copy(troops = 6000)
                "puyang" -> city.copy(troops = 200)
                else -> city
            }
        })
        state = reduce(state, Command.March("xiaopei", "puyang", listOf("guan_yu"), 4000, Plan.ASSAULT, false))
        assertEquals(Phase.FIELD, state.phase)
        val armyId = state.armies.single().id
        state = stepToward(state, armyId, MapBoard.cellOf("puyang"))
        val army = state.armies.first { it.id == armyId }
        val city = MapBoard.cellOf("puyang")
        check(MapBoard.adjacent(army.cell(), city))
        state = reduce(state, Command.FieldAttack(armyId, city.col, city.row))
        assertTrue(state.battle?.lines?.any { "武圣" in it } == true)
        assertTrue(state.officerState("guan_yu").alive)
        assertEquals("cao", state.cityState("puyang").forceId)
    }

    @Test
    fun oneStrikeDoesNotOccupyByItself() {
        var state = playing("liu")
        state = state.copy(cities = state.cities.map { city ->
            when (city.id) {
                "xiaopei" -> city.copy(troops = 6000)
                "puyang" -> city.copy(troops = 180)
                else -> city
            }
        })
        state = reduce(state, Command.March("xiaopei", "puyang", listOf("zhang_fei"), 4000, Plan.ASSAULT, false))
        val armyId = state.armies.single().id
        state = stepToward(state, armyId, MapBoard.cellOf("puyang"))
        val cell = MapBoard.cellOf("puyang")
        state = reduce(state, Command.FieldAttack(armyId, cell.col, cell.row))
        assertEquals("cao", state.cityState("puyang").forceId)
        assertTrue(state.cityState("puyang").troops in 1..179)
    }

    @Test
    fun fieldFightDoesNotCaptureAndCaptureKeepsTheOtherArmy() {
        var state = playing("liu")
        state = state.copy(cities = state.cities.map { city ->
            when (city.id) {
                "xiaopei" -> city.copy(troops = 8000)
                "puyang" -> city.copy(troops = 2000)
                else -> city
            }
        })
        state = reduce(state, Command.March("xiaopei", "puyang", listOf("zhang_fei"), 5000, Plan.ASSAULT, false))
        val player = state.armies.single()
        state = reduce(state, Command.FieldEnd)
        val sally = state.armies.first { it.forceId != "liu" }
        assertEquals("cao", state.cityState("puyang").forceId)
        assertTrue(state.cityState("puyang").troops > 0)
        assertTrue(sally.troops > 0)
        var current = state
        var guard = 0
        while (current.armies.any { it.id == sally.id } && guard < 16) {
            val foe = current.armies.first { it.id == sally.id }
            val mine = current.armies.first { it.id == player.id }
            if (MapBoard.adjacent(mine.cell(), foe.cell())) {
                current = reduce(current, Command.FieldAttack(player.id, foe.col, foe.row))
                if (current.armies.none { it.id == sally.id }) break
                current = reduce(current, Command.FieldEnd)
            } else {
                current = stepToward(current, player.id, foe.cell())
            }
            guard++
        }
        assertTrue(current.armies.none { it.id == sally.id })
        assertEquals("cao", current.cityState("puyang").forceId)
        assertTrue(current.cityState("puyang").troops > 0)
        val far = MapBoard.walkable
            .filter { MapBoard.cityAt(it) == null }
            .maxBy { MapBoard.manhattan(it, MapBoard.cellOf("puyang")) }
        val parked = current.armies.first { it.id == player.id }.copy(
            id = "parked-cao",
            forceId = "cao",
            officerIds = emptyList(),
            troops = 300,
            col = far.col,
            row = far.row,
            originCityId = "chenliu",
            targetCityId = "xiaopei",
        )
        current = current.copy(
            armies = current.armies + parked,
            cities = current.cities.map { if (it.id == "puyang") it.copy(troops = 1) else it },
        )
        current = stepToward(current, player.id, MapBoard.cellOf("puyang"))
        val city = MapBoard.cellOf("puyang")
        current = reduce(current, Command.FieldAttack(player.id, city.col, city.row))
        assertEquals("liu", current.cityState("puyang").forceId)
        val still = current.armies.find { it.id == "parked-cao" }
        assertNotNull(still)
        assertEquals("cao", still!!.forceId)
        assertTrue(still.troops > 0)
        assertTrue(current.officerState("xu_chu").alive)
        assertEquals("cao", current.officerState("xu_chu").forceId)
    }
}

private fun siege(state: com.example.threeking.domain.GameState, armyId: String, cityId: String): com.example.threeking.domain.GameState {
    var current = state
    val goal = MapBoard.cellOf(cityId)
    var guard = 0
    while (guard < 20) {
        val army = current.armies.find { it.id == armyId } ?: return current
        val city = current.cityState(cityId)
        if (city.forceId == army.forceId && city.troops == 0) return current
        current = if (MapBoard.adjacent(army.cell(), goal)) {
            if (army.attacked) reduce(current, Command.FieldEnd) else reduce(current, Command.FieldAttack(armyId, goal.col, goal.row))
        } else {
            val stepped = stepToward(current, armyId, goal)
            if (stepped == current) return current
            stepped
        }
        if (current.rejected || current.phase == Phase.END) return current
        guard++
    }
    return current
}

private fun stepToward(
    state: com.example.threeking.domain.GameState,
    armyId: String,
    goal: MapBoard.Cell,
): com.example.threeking.domain.GameState {
    var current = state
    repeat(6) {
        if (current.phase != Phase.FIELD) return current
        val army = current.armies.find { it.id == armyId } ?: return current
        if (army.cell() == goal) return current
        if (army.moved || army.attacked) {
            current = reduce(current, Command.FieldEnd)
            return@repeat
        }
        val dest = MapBoard.approach(army.cell(), goal, current.armyMoveRange(army), current.blockedFor(army)) ?: return current
        val next = reduce(current, Command.FieldMove(armyId, dest.col, dest.row))
        if (next.rejected) return next
        current = next
    }
    return current
}

private fun playing(force: String = "cao"): com.example.threeking.domain.GameState {
    var state = newGame(force)
    var guard = 0
    while (state.phase != Phase.PLAY && guard < 5) {
        state = reduce(state, Command.Ack)
        guard++
    }
    check(state.phase == Phase.PLAY)
    return state
}
