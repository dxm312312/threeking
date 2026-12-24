package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MapCacheTest {
    private val sites = SiteIO.parse(File("assets/map/sites.json").readText(Charsets.UTF_8))

    @Test
    fun sameSitesKeepTheSameStamp() {
        assertEquals(MapCache.stamp(sites), MapCache.stamp(sites))
        assertEquals(64, MapCache.stamp(sites).length)
    }

    @Test
    fun movingASiteChangesTheStamp() {
        val moved = sites.mapIndexed { index, site ->
            if (index == 0) site.copy(x = site.x + 0.01f) else site
        }
        assertNotEquals(MapCache.stamp(sites), MapCache.stamp(moved))
    }

    @Test
    fun missingOrStaleFilesAreNotReady() {
        val dir = File("core/build/map-cache-test")
        dir.deleteRecursively()
        dir.mkdirs()
        val stamp = MapCache.stamp(sites)
        assertFalse(MapCache.ready(dir, stamp))
        File(dir, MapCache.PNG_NAME).writeBytes(byteArrayOf(1, 2, 3))
        File(dir, MapCache.STAMP_NAME).writeText("old", Charsets.UTF_8)
        assertFalse(MapCache.ready(dir, stamp))
        File(dir, MapCache.STAMP_NAME).writeText(stamp, Charsets.UTF_8)
        assertTrue(MapCache.ready(dir, stamp))
        dir.deleteRecursively()
    }

    @Test
    fun loadFillLoopsAndStaysInsideTheTrack() {
        assertEquals(0f, Hud.loadFill(0f), 0.001f)
        val mid = Hud.loadFill(Hud.LOAD_CYCLE / 2f)
        assertTrue(mid > 0.4f && mid < 0.6f)
        assertEquals(0f, Hud.loadFill(Hud.LOAD_CYCLE), 0.001f)
        assertTrue(Hud.loadFill(Hud.LOAD_CYCLE * 1.25f) > 0.2f)
    }
}
