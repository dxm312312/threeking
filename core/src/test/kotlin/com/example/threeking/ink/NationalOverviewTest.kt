package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class NationalOverviewTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))

    @Test
    fun nationalMapHidesGridAndGridToggle() {
        assertFalse(NationalOverview.SHOW_GRID)
        assertFalse(NationalOverview.GRID_TOGGLE)
        assertEquals(0, NationalOverview.STARTUP_LAND_CELLS)
        assertEquals("陆地格 0", NationalOverview.startupLog())
        assertFalse(NationalOverview.showsTerrainOnEmptyClick())
        val play = Hud.scene(1600f, 900f, false, true, "许昌", 3, "曹操", emptyList())
        val browse = Hud.scene(1600f, 900f, false, false, null, 1, "", emptyList())
        assertTrue(play.buttons.none { it.id == "hex" || it.label == "格线" })
        assertTrue(browse.buttons.none { it.id == "hex" || it.label == "格线" })
        assertTrue(play.buttons.any { it.id == "reset" })
        assertEquals("点城或路上的部队，再点命令。", play.hint!!.text)
        assertEquals("拖动平移，滚轮缩放。点城关看名字。", browse.hint!!.text)
        assertFalse(play.hint!!.text.contains("格子"))
        assertFalse(browse.hint!!.text.contains("格子"))
    }

    @Test
    fun clickingACityStillOpensItAndEmptyLandDoesNotReportTerrain() {
        TerrainField.bindSites(sites)
        val xuchang = sites.first { it.id == "xuchang" }
        val picked = SitePick.overviewAt(
            xuchang.x,
            xuchang.y,
            sites,
            NationalOverview.MARK,
            MapMarks.CITY_ASPECT,
            MapMarks.PASS_ASPECT,
        )
        assertNotNull(picked)
        assertEquals("xuchang", picked!!.id)
        val empty = SitePick.overviewAt(
            0.50f,
            0.50f,
            sites,
            NationalOverview.MARK,
            MapMarks.CITY_ASPECT,
            MapMarks.PASS_ASPECT,
        )
        if (empty == null) {
            assertFalse(NationalOverview.showsTerrainOnEmptyClick())
        } else {
            assertTrue(sites.any { it.id == empty.id })
        }
        val sea = SitePick.overviewAt(
            0.92f,
            0.55f,
            sites,
            NationalOverview.MARK,
            MapMarks.CITY_ASPECT,
            MapMarks.PASS_ASPECT,
        )
        assertNull(sea)
    }

    @Test
    fun bakeIs1024AndOld2048CacheIsRejected() {
        assertEquals(1024, InkBake.SIZE)
        assertEquals(NationalOverview.BAKE_SIZE, InkBake.SIZE)
        val dir = File("core/build/overview-cache-test")
        dir.deleteRecursively()
        dir.mkdirs()
        val stamp = MapCache.stamp(sites)
        writePngHeader(File(dir, MapCache.PNG_NAME), 2048)
        File(dir, MapCache.STAMP_NAME).writeText(stamp, Charsets.UTF_8)
        assertEquals(2048, MapCache.pngEdge(File(dir, MapCache.PNG_NAME)))
        assertFalse(MapCache.ready(dir, stamp))
        writePngHeader(File(dir, MapCache.PNG_NAME), 1024)
        assertTrue(MapCache.ready(dir, stamp))
        dir.deleteRecursively()
    }

    @Test
    fun headlessBakeAndCacheReadsAreTimed() {
        TerrainField.bindSites(sites)
        val bakeStart = System.nanoTime()
        val pixels = InkBake.raster(InkStyle.WASH, sites)
        val bakeSeconds = (System.nanoTime() - bakeStart) / 1_000_000_000.0
        assertEquals(InkBake.SIZE * InkBake.SIZE, pixels.size)
        assertTrue("无缓存烘焙应完成", bakeSeconds > 0.0)

        val dir = File("core/build/overview-bake-cache")
        dir.deleteRecursively()
        dir.mkdirs()
        val png = File(dir, MapCache.PNG_NAME)
        val image = BufferedImage(InkBake.SIZE, InkBake.SIZE, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, InkBake.SIZE, InkBake.SIZE, pixels, 0, InkBake.SIZE)
        ImageIO.write(image, "png", png)
        File(dir, MapCache.STAMP_NAME).writeText(MapCache.stamp(sites), Charsets.UTF_8)
        assertTrue(MapCache.ready(dir, MapCache.stamp(sites)))

        val cacheStart = System.nanoTime()
        val cached = ImageIO.read(png)
        val stamp = File(dir, MapCache.STAMP_NAME).readText(Charsets.UTF_8)
        val cacheSeconds = (System.nanoTime() - cacheStart) / 1_000_000_000.0
        assertEquals(InkBake.SIZE, cached.width)
        assertEquals(InkBake.SIZE, cached.height)
        assertEquals(MapCache.stamp(sites), stamp.trim())
        assertTrue("有缓存读取应完成", cacheSeconds > 0.0)

        File("core/build/overview-bake-seconds.txt").writeText(
            "uncachedBakeSeconds=${"%.3f".format(bakeSeconds)}\ncachedReadSeconds=${"%.3f".format(cacheSeconds)}\n",
            Charsets.UTF_8,
        )
        dir.deleteRecursively()
    }

    private fun writePngHeader(file: File, edge: Int) {
        val header = ByteArray(24)
        header[0] = 0x89.toByte()
        header[1] = 'P'.code.toByte()
        header[2] = 'N'.code.toByte()
        header[3] = 'G'.code.toByte()
        header[4] = 0x0d
        header[5] = 0x0a
        header[6] = 0x1a
        header[7] = 0x0a
        header[11] = 13
        header[12] = 'I'.code.toByte()
        header[13] = 'H'.code.toByte()
        header[14] = 'D'.code.toByte()
        header[15] = 'R'.code.toByte()
        header[16] = (edge ushr 24).toByte()
        header[17] = (edge ushr 16).toByte()
        header[18] = (edge ushr 8).toByte()
        header[19] = edge.toByte()
        header[20] = (edge ushr 24).toByte()
        header[21] = (edge ushr 16).toByte()
        header[22] = (edge ushr 8).toByte()
        header[23] = edge.toByte()
        file.writeBytes(header)
    }
}
