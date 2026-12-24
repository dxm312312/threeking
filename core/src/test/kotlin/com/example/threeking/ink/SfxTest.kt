package com.example.threeking.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SfxTest {
    @Test
    fun fiveCuesAreOggFilesInAssets() {
        assertEquals(5, Cue.entries.size)
        for (cue in Cue.entries) {
            val file = File("assets/${cue.path}")
            assertTrue(cue.path, file.isFile)
            val head = file.inputStream().use { input ->
                val bytes = ByteArray(4)
                assertEquals(4, input.read(bytes))
                String(bytes, Charsets.US_ASCII)
            }
            assertEquals("OggS", head)
        }
        assertTrue(File("assets/sfx/KENNEY-INTERFACE-LICENSE.txt").readText().contains("CC0"))
        assertTrue(File("assets/sfx/KENNEY-RPG-LICENSE.txt").readText().contains("CC0"))
    }

    @Test
    fun truncatedLogStillFindsTheNewLines() {
        val before = listOf("甲", "乙", "丙")
        assertEquals(listOf("丁"), Hear.fresh(before, listOf("甲", "乙", "丙", "丁")))
        assertEquals(listOf("丁"), Hear.fresh(before, listOf("乙", "丙", "丁")))
        assertEquals(emptyList<String>(), Hear.fresh(before, before))
    }

    @Test
    fun fightAndCaptureComeFromBattleLines() {
        assertEquals(listOf(Cue.STRIKE), Hear.cues(listOf("点名颜良，减兵 120。")))
        assertEquals(listOf(Cue.STRIKE), Hear.cues(listOf("火攻成功，减兵 80。")))
        assertEquals(listOf(Cue.STRIKE), Hear.cues(listOf("许昌从东面用了守城物资，减兵 40。")))
        assertEquals(listOf(Cue.CAPTURE), Hear.cues(listOf("许昌守军被打光，城关易主。")))
        assertEquals(listOf(Cue.STRIKE, Cue.CAPTURE), Hear.cues(listOf("减兵 90。", "许昌守军被打光，城关易主。城外仍在打。")))
        assertTrue(Hear.cues(listOf("曹仁部逃兵，减兵 10。")).isEmpty())
        assertTrue(Hear.cues(listOf("曹仁部哗变，减兵 20。")).isEmpty())
        assertFalse(Hear.fought("第 2 旬存档了。"))
    }
}
