package com.example.threeking.ink

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class HudChromeTest {
    @Test
    fun cityCommandsStayWholeInsideTheBottomBar() {
        val scene = play(1600f, 900f, "襄阳", "刘表", 3)
        val labels = Hud.cityCommands.map { it.second }
        assertEquals(listOf("内政", "征兵", "训练", "寻访", "出征"), labels)
        val bar = bottomBar(scene)
        for ((id, label) in Hud.cityCommands) {
            val button = scene.buttons.first { it.id == id }
            assertEquals(label, button.label)
            assertTrue(button.label.length >= 2)
            assertTrue(button.w >= button.label.length * 22f)
            assertTrue(button.h >= 44f)
            assertTrue(bar.contains(button))
        }
        val end = scene.buttons.first { it.id == "turn" }
        assertEquals("结束回合", end.label)
        assertTrue(bar.contains(end))
        val turn = scene.turnLine
        assertNotNull(turn)
        assertEquals("第3旬，刘表的回合", turn!!.text)
        assertTrue(turn.x >= end.x + end.w - 1f)
        assertTrue(turn.y >= end.y && turn.y <= end.y + end.h)
        val hint = scene.hint!!.text
        assertEquals(Hud.playHint(), hint)
        assertTrue(hint.contains("内政、征兵、训练、寻访、出征"))
        assertTrue(hint.contains("点部队，再点格子移动"))
        assertTrue(hint.contains("城内兵被清光才占城"))
        assertTrue(hint.contains("点结束回合进入下一旬"))
        assertFalse(hint.contains("点，点格子"))
        assertTrue(scene.cityTitle!!.text.startsWith("襄阳。可以内政、征兵、训练、寻访、出征"))
        assertNoOverlap(scene.buttons)
        assertOnScreen(scene, 1600f, 900f)
        assertTrue(bar.h < 900f * 0.62f)
        assertEquals(1f, Hud.PANEL_ALPHA)
    }

    @Test
    fun endTurnStaysWhenNoCityIsSelected() {
        val scene = play(1600f, 900f, null, "曹操", 1)
        assertEquals("结束回合", scene.buttons.first { it.id == "turn" }.label)
        assertEquals("第1旬，曹操的回合", scene.turnLine!!.text)
        for (id in Hud.cityCommands.map { it.first }) {
            assertTrue(scene.buttons.none { it.id == id })
        }
        assertTrue(bottomBar(scene).contains(scene.buttons.first { it.id == "turn" }))
    }

    @Test
    fun commandsFitOnAPhoneAndDoNotCoverTheMap() {
        val scene = play(2400f, 1080f, "新野", "刘备", 8)
        assertOnScreen(scene, 2400f, 1080f)
        assertNoOverlap(scene.buttons)
        val bar = bottomBar(scene)
        assertTrue(bar.h < 1080f * 0.62f)
        assertEquals("寻访", scene.buttons.first { it.id == "search" }.label)
        assertEquals("第8旬，刘备的回合", scene.turnLine!!.text)
        for (button in scene.buttons) assertTrue(scene.panels.any { it.contains(button) })
    }

    @Test
    fun forcePickerUsesWholeNames() {
        val seats = Opening.seats.map { it.forceId to Names.forceOf(it.forceId) }
        val scene = Hud.scene(1600f, 900f, true, false, null, 1, "", seats)
        assertEquals(Hud.awaitHint(), scene.hint!!.text)
        assertTrue(scene.buttons.none { it.id == "turn" })
        assertEquals("曹操", scene.buttons.first { it.id == "force-cao" }.label)
        assertEquals("刘备", scene.buttons.first { it.id == "force-liu" }.label)
        for (button in scene.buttons) {
            assertTrue(button.label.length >= 2)
            assertTrue(scene.panels.any { it.contains(button) })
        }
    }

    @Test
    fun fontKeepsEveryCharacterTheButtonsSpeak() {
        val body = File("assets/fonts/body.txt").readText(Charsets.UTF_8)
        val cmap = cmapOf(File("assets/fonts/LXGWWenKai-Subset.ttf"))
        for (ch in Hud.requiredText()) {
            assertTrue("字体缺「$ch」", ch in body && ch.code in cmap)
        }
        for (ch in FieldPlay.GLYPHS) {
            if (ch.isISOControl() || ch.isWhitespace()) continue
            assertTrue("日志缺「$ch」", ch in body && ch.code in cmap)
        }
        val sites = JSONObject(File("assets/map/sites.json").readText(Charsets.UTF_8)).getJSONArray("sites")
        for (i in 0 until sites.length()) {
            for (ch in sites.getJSONObject(i).getString("name")) {
                assertTrue(ch.code in cmap)
            }
        }
        val officers = JSONObject(File("internal/officers/officers.json").readText(Charsets.UTF_8)).getJSONArray("officers")
        for (i in 0 until officers.length()) {
            val card = officers.getJSONObject(i)
            for (ch in card.getString("name") + card.optString("bio")) {
                if (ch.isWhitespace()) continue
                assertTrue("${card.getString("name")}缺「$ch」", ch.code in cmap && ch in body)
            }
        }
    }

    private fun play(width: Float, height: Float, city: String?, force: String, season: Int): HudScene {
        return Hud.scene(width, height, false, true, city, season, force, emptyList())
    }

    private fun bottomBar(scene: HudScene) = scene.panels.first { it.y == 0f && it.x == 0f }

    private fun assertOnScreen(scene: HudScene, width: Float, height: Float) {
        for (button in scene.buttons) {
            assertTrue(button.x >= -0.5f && button.y >= -0.5f)
            assertTrue(button.x + button.w <= width + 0.5f)
            assertTrue(button.y + button.h <= height + 0.5f)
            assertTrue(scene.panels.any { it.contains(button) })
        }
    }

    private fun assertNoOverlap(buttons: List<HudButton>) {
        for (i in buttons.indices) {
            for (j in i + 1 until buttons.size) {
                val a = buttons[i]
                val b = buttons[j]
                val separated = a.x + a.w <= b.x + 0.5f || b.x + b.w <= a.x + 0.5f ||
                    a.y + a.h <= b.y + 0.5f || b.y + b.h <= a.y + 0.5f
                assertTrue("${a.label} 和 ${b.label} 叠在一起", separated)
            }
        }
    }

    private fun cmapOf(file: File): Set<Int> {
        val data = file.readBytes()
        val tables = u16(data, 4)
        var cmapAt = -1
        for (i in 0 until tables) {
            val entry = 12 + i * 16
            val tag = String(data, entry, 4, Charsets.US_ASCII)
            if (tag == "cmap") cmapAt = u32(data, entry + 8)
        }
        check(cmapAt >= 0)
        val subtables = u16(data, cmapAt + 2)
        var format4 = -1
        var format12 = -1
        for (i in 0 until subtables) {
            val rec = cmapAt + 4 + i * 8
            val offset = cmapAt + u32(data, rec + 4)
            val format = u16(data, offset)
            if (format == 12) format12 = offset
            if (format == 4 && format4 < 0) format4 = offset
        }
        val chars = HashSet<Int>()
        if (format12 >= 0) {
            val groups = u32(data, format12 + 12)
            var pos = format12 + 16
            for (i in 0 until groups) {
                val start = u32(data, pos)
                val end = u32(data, pos + 4)
                pos += 12
                for (code in start..end) chars += code
            }
            return chars
        }
        val segCount = u16(data, format4 + 6) / 2
        val endBase = format4 + 14
        val startBase = endBase + segCount * 2 + 2
        val deltaBase = startBase + segCount * 2
        val rangeBase = deltaBase + segCount * 2
        for (i in 0 until segCount) {
            val end = u16(data, endBase + i * 2)
            val start = u16(data, startBase + i * 2)
            val delta = s16(data, deltaBase + i * 2)
            val range = u16(data, rangeBase + i * 2)
            for (code in start..end) {
                val glyph = if (range == 0) {
                    (code + delta) and 0xFFFF
                } else {
                    val glyphAt = rangeBase + i * 2 + range + (code - start) * 2
                    val raw = u16(data, glyphAt)
                    if (raw == 0) 0 else (raw + delta) and 0xFFFF
                }
                if (glyph != 0) chars += code
            }
        }
        return chars
    }

    private fun u16(data: ByteArray, offset: Int) =
        ByteBuffer.wrap(data, offset, 2).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xFFFF

    private fun s16(data: ByteArray, offset: Int) =
        ByteBuffer.wrap(data, offset, 2).order(ByteOrder.BIG_ENDIAN).short.toInt()

    private fun u32(data: ByteArray, offset: Int) =
        ByteBuffer.wrap(data, offset, 4).order(ByteOrder.BIG_ENDIAN).int
}
