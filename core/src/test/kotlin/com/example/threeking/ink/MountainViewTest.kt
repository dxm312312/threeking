package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MountainViewTest {
    @Test
    fun stampsStayOffOnTheFullMapAndAppearAfterZoom() {
        assertFalse(MountainView.stampsVisible(1f))
        assertFalse(MountainView.stampsVisible(MountainView.STAMP_BELOW_ZOOM))
        assertTrue(MountainView.stampsVisible(0.42f))
        assertTrue(MountainView.stampsVisible(0.10f))
    }

    @Test
    fun bakedPeakIsDarkerThanNearbyPlain() {
        val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))
        TerrainField.bindSites(sites)
        val peak = Geo.peaks.first { it.x == 0.34f && it.y == 0.44f }
        assertEquals(Terrain.MOUNTAIN, TerrainField.groundAt(peak.x, peak.y))
        val grid = HexGrid()
        val plain = grid.cells.first {
            it.terrain == Terrain.PLAIN && TerrainField.peakDistance(it.x, it.y) > TerrainField.HILL_REACH
        }
        val pixels = InkBake.raster(InkStyle.WASH, sites)
        val peakLuma = luma(sample(pixels, peak.x, peak.y))
        val plainLuma = luma(sample(pixels, plain.x, plain.y))
        assertTrue("山影应比旁边平原更深 $peakLuma $plainLuma", peakLuma < plainLuma)
    }

    private fun sample(pixels: IntArray, u: Float, v: Float): Int {
        val x = (u * (InkBake.SIZE - 1)).toInt().coerceIn(0, InkBake.SIZE - 1)
        val y = (v * (InkBake.SIZE - 1)).toInt().coerceIn(0, InkBake.SIZE - 1)
        return pixels[y * InkBake.SIZE + x]
    }

    private fun luma(rgb: Int): Int {
        val r = (rgb shr 16) and 255
        val g = (rgb shr 8) and 255
        val b = rgb and 255
        return r * 3 + g * 6 + b
    }
}
