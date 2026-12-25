package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class FieldMeetTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
    private val officers = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
    private val posts = FieldPlay.parsePosts(File("internal/officers/placement-200.json").readText(Charsets.UTF_8))

    @Test
    fun hostileArmiesOnTheSameRoadOpenAFieldMap() {
        val meet = clash()
        val opened = RoadMarch.meetToOpen(meet.state, sites)
        assertNotNull(opened)
        assertEquals(setOf("xuchang", "xiaopei"), setOf(opened!!.fromId, opened.toId))
        val map = LocalBattleMap.generateField(
            sites.first { it.id == opened.fromId },
            sites.first { it.id == opened.toId },
            sites,
        )
        assertTrue(map.field)
        assertEquals(LocalBattleMap.SIZE * LocalBattleMap.SIZE, map.cells.size)
        assertTrue(map.cityCells().isEmpty())
        assertTrue(map.wallCells().isEmpty())
        assertTrue(map.wallHp.isEmpty())
        val begun = LocalFight.beginField(meet.state, map, opened)
        val cao = begun.bands.first { it.id == meet.caoId }
        val liu = begun.bands.first { it.id == meet.liuId }
        assertNotNull(cao.localQ)
        assertNotNull(liu.localQ)
        assertTrue(cao.localQ!! < LocalBattleMap.CENTER)
        assertTrue(liu.localQ!! > LocalBattleMap.CENTER)
        assertEquals(LocalFight.TITLE_FIELD, LocalFight.titleOf(map, begun))
        assertTrue(begun.log.any { LocalFight.TITLE_FIELD in it })
        val scene = Hud.scene(
            1600f, 900f, false, true, "许昌", 3, "曹操", emptyList(),
            localOpen = true, localTitle = LocalFight.TITLE_FIELD, localFight = true,
        )
        assertEquals(LocalFight.TITLE_FIELD, scene.cityTitle!!.text)
        assertTrue(scene.buttons.any { it.id == LocalBattleMap.LEAVE && it.label == LocalBattleMap.LEAVE_LABEL })
        assertTrue(scene.buttons.any { it.id == LocalFight.MOVE && it.label == "移动" })
        assertTrue(scene.buttons.none { it.id == "hex" || it.label == "格线" })
        assertFalse(NationalOverview.SHOW_GRID)
        val body = File("assets/fonts/body.txt").readText(Charsets.UTF_8)
        assertTrue("遭" in body && "遇" in body)
        assertTrue(LocalFight.TITLE_FIELD in Hud.requiredText())
    }

    @Test
    fun leavingAFieldFightPutsBothArmiesBackOnTheSameRoad() {
        val meet = clash()
        val opened = RoadMarch.meetToOpen(meet.state, sites)!!
        val map = LocalBattleMap.generateField(
            sites.first { it.id == opened.fromId },
            sites.first { it.id == opened.toId },
            sites,
        )
        val begun = LocalFight.beginField(meet.state, map, opened)
        val left = LocalFight.leave(begun, map)
        val cao = left.bands.first { it.id == meet.caoId }
        val liu = left.bands.first { it.id == meet.liuId }
        assertNull(cao.localQ)
        assertNull(liu.localQ)
        assertTrue(RoadMarch.marching(cao))
        assertTrue(RoadMarch.marching(liu))
        assertEquals(meet.caoLeft, cao.marchLeft)
        assertEquals(meet.liuLeft, liu.marchLeft)
        assertEquals(
            setOf("xuchang", "xiaopei"),
            setOf(RoadMarch.hopOf(sites, cao)!!.first, RoadMarch.hopOf(sites, cao)!!.second),
        )
        assertEquals(RoadMarch.hopOf(sites, cao), RoadMarch.hopOf(sites, liu))
        val caoAt = RoadMarch.drawAt(left, sites, cao)!!
        val liuAt = RoadMarch.drawAt(left, sites, liu)!!
        val from = sites.first { it.id == "xuchang" }
        val to = sites.first { it.id == "xiaopei" }
        val span = hypot(to.x - from.x, to.y - from.y)
        assertTrue(hypot(caoAt.first - from.x, caoAt.second - from.y) < span)
        assertTrue(hypot(caoAt.first - to.x, caoAt.second - to.y) < span)
        assertTrue(hypot(liuAt.first - from.x, liuAt.second - from.y) < span)
        assertTrue(hypot(liuAt.first - to.x, liuAt.second - to.y) < span)
        assertNull(RoadMarch.meetToOpen(left, sites))
        assertFalse(NationalOverview.SHOW_GRID)
        val back = Hud.scene(1600f, 900f, false, true, "许昌", 3, "曹操", emptyList())
        assertTrue(back.buttons.none { it.id == "hex" || it.label == "格线" })
        assertTrue(back.buttons.none { it.id == LocalBattleMap.LEAVE })
    }

    @Test
    fun sameForceArmiesOnOneRoadDoNotOpenAFieldMap() {
        val (state, atlas) = opening()
        val first = RoadMarch.depart(state, "xuchang", "xiaopei", sites, atlas)
        val lead = first.bands.first { it.forceId == "cao" && !it.supply && RoadMarch.marching(it) }
        val pair = first.copy(bands = first.bands + lead.copy(id = lead.id + "-b"))
        assertNull(RoadMarch.meetToOpen(pair, sites))
    }

    @Test
    fun wipingOneSideEndsTheFieldFight() {
        val meet = clash()
        val opened = RoadMarch.meetToOpen(meet.state, sites)!!
        val map = LocalBattleMap.generateField(
            sites.first { it.id == opened.fromId },
            sites.first { it.id == opened.toId },
            sites,
        )
        val begun = LocalFight.beginField(meet.state, map, opened)
        val wiped = begun.copy(
            bands = begun.bands.map { band ->
                if (band.id == meet.liuId) band.copy(soldiers = 0) else band
            }.filter { it.soldiers > 0 || it.supply },
        )
        assertTrue(LocalFight.fieldSettled(wiped))
        val left = LocalFight.leave(wiped, map)
        assertTrue(left.bands.none { it.localQ != null })
        assertTrue(RoadMarch.marching(left.bands.first { it.id == meet.caoId }))
        assertFalse(NationalOverview.SHOW_GRID)
    }

    private data class Clash(
        val state: FieldState,
        val caoId: String,
        val liuId: String,
        val caoLeft: Int,
        val liuLeft: Int,
    )

    private fun clash(): Clash {
        val (state, atlas) = opening()
        val caoMarch = RoadMarch.depart(state, "xuchang", "xiaopei", sites, atlas)
        val liuMarch = RoadMarch.depart(caoMarch.copy(humanId = "liu"), "xiaopei", "xuchang", sites, atlas)
        val mixed = liuMarch.copy(humanId = "cao")
        val cao = mixed.bands.first { it.forceId == "cao" && !it.supply && RoadMarch.marching(it) && it.marchTo == "xiaopei" }
        val liu = mixed.bands.first { it.forceId == "liu" && !it.supply && RoadMarch.marching(it) && it.marchTo == "xuchang" }
        return Clash(mixed, cao.id, liu.id, cao.marchLeft, liu.marchLeft)
    }

    private fun opening(): Pair<FieldState, HexAtlas> {
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val atlas = HexAtlas(grid, sites)
        val state = FieldPlay.scenario(officers, posts, sites, atlas).copy(humanId = "cao")
        return state to atlas
    }
}
