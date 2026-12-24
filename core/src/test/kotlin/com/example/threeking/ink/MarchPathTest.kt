package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MarchPathTest {
    @Test
    fun pathWalksOrthogonalCellsAndCapsDuration() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val fromCell = grid.cells.first { cell ->
            grid.around(cell.q, cell.r).size == 4
        }
        val toCell = grid.around(fromCell.q, fromCell.r).first()
        val path = MarchPath.between(grid, Hex(fromCell.q, fromCell.r), Hex(toCell.q, toCell.r))
        assertEquals(Hex(fromCell.q, fromCell.r), path.first())
        assertEquals(Hex(toCell.q, toCell.r), path.last())
        assertTrue(path.size >= 2)
        assertEquals(1.2f, MarchPath.duration(20))
        assertEquals(0.22f, MarchPath.duration(1))
    }

    @Test
    fun marchAnimMovesFromStartToEnd() {
        val anim = MarchAnim("a", listOf(Hex(0, 0), Hex(1, 0)), 0f, 1f)
        val point = { hex: Hex -> hex.q.toFloat() to hex.r.toFloat() }
        assertEquals(0f to 0f, anim.at(0f, point))
        assertEquals(1f to 0f, anim.at(1f, point))
        val mid = anim.at(0.5f, point)!!
        assertTrue(mid.first > 0.4f && mid.first < 0.6f)
    }

    @Test
    fun battleLogKeepsSeasonAndFindsTheCity() {
        val notes = BattleLog.sync(emptyList(), listOf("许昌入粮。", "旬结束。"), 2) { null }
        assertEquals(listOf(2, 2), notes.map { it.season })
        val kept = BattleLog.sync(notes, listOf("许昌入粮。", "旬结束。", "邺出征。"), 3) { null }
        assertEquals(listOf(2, 2, 3), kept.map { it.season })
        assertEquals(listOf("邺出征。"), BattleLog.shown(kept, 3).map { it.text })
        assertEquals(2, BattleLog.nextSeason(null, listOf(2, 3)))
        assertEquals(3, BattleLog.nextSeason(2, listOf(2, 3)))
        assertEquals(null, BattleLog.nextSeason(3, listOf(2, 3)))
        assertEquals("全部", BattleLog.label(null))
        assertEquals("第3旬", BattleLog.label(3))
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val grid = HexGrid()
        val atlas = HexAtlas(grid, sites)
        val hex = BattleLog.locate("许昌入粮。", sites, atlas)
        assertEquals(atlas.hexOf("xuchang"), hex)
    }
}
