package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class OpeningClockTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))

    @Test
    fun uncachedCachedAndFirstLocalMapAreTimed() {
        TerrainField.bindSites(sites)
        val bakeStart = System.nanoTime()
        val pixels = InkBake.raster(InkStyle.WASH, sites)
        val uncached = (System.nanoTime() - bakeStart) / 1_000_000_000.0
        assertEquals(InkBake.SIZE * InkBake.SIZE, pixels.size)
        assertTrue(uncached > 0.0)

        val dir = File("core/build/opening-clock-cache")
        dir.deleteRecursively()
        dir.mkdirs()
        val png = File(dir, MapCache.PNG_NAME)
        val image = BufferedImage(InkBake.SIZE, InkBake.SIZE, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, InkBake.SIZE, InkBake.SIZE, pixels, 0, InkBake.SIZE)
        ImageIO.write(image, "png", png)
        File(dir, MapCache.STAMP_NAME).writeText(MapCache.stamp(sites), Charsets.UTF_8)

        val cacheStart = System.nanoTime()
        val cachedImage = ImageIO.read(png)
        val stamp = File(dir, MapCache.STAMP_NAME).readText(Charsets.UTF_8)
        val cached = (System.nanoTime() - cacheStart) / 1_000_000_000.0
        assertEquals(InkBake.SIZE, cachedImage.width)
        assertEquals(MapCache.stamp(sites), stamp.trim())
        assertTrue(cached > 0.0)

        val site = sites.first { it.id == "xuchang" }
        val localStart = System.nanoTime()
        val map = LocalBattleMap.generate(site, sites)
        val local = (System.nanoTime() - localStart) / 1_000_000_000.0
        assertEquals(LocalBattleMap.SIZE * LocalBattleMap.SIZE, map.cells.size)
        assertTrue(local > 0.0)

        File("core/build/opening-clock-seconds.txt").writeText(
            "uncachedBakeSeconds=${"%.3f".format(uncached)}\n" +
                "cachedReadSeconds=${"%.3f".format(cached)}\n" +
                "xuchangLocalMapSeconds=${"%.3f".format(local)}\n",
            Charsets.UTF_8,
        )
        dir.deleteRecursively()
    }
}
