package com.example.threeking.ink

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PortraitTest {
    @Test
    fun genericAndNamedPortraitsAreJpegFiles() {
        for (name in Portraits.generic) {
            assertJpeg("assets/portraits/$name.jpg")
        }
        val officers = JSONObject(File("internal/officers/officers.json").readText(Charsets.UTF_8)).getJSONArray("officers")
        var named = 0
        for (i in 0 until officers.length()) {
            val card = officers.getJSONObject(i)
            val portrait = card.optString("portrait")
            if (portrait.isEmpty()) continue
            named++
            assertEquals("${card.getString("id")}.jpg", portrait)
            assertJpeg("assets/portraits/$portrait")
        }
        assertEquals(50, named)
        assertTrue(File("assets/portraits/cao_cao.jpg").isFile)
        assertTrue(File("assets/portraits/guan_yu.jpg").isFile)
    }

    @Test
    fun emptyPortraitFallsBackByGenderAgeAndRole() {
        val woman = fighter("a", "女", born = 180, war = 40, politics = 50)
        val womanWar = fighter("b", "女", born = 180, war = 84, politics = 58)
        val old = fighter("c", "男", born = 140, war = 50, politics = 50)
        val youth = fighter("d", "男", born = 182, war = 70, politics = 60)
        val war = fighter("e", "男", born = 170, war = 90, politics = 40)
        val civil = fighter("f", "男", born = 170, war = 50, politics = 80)
        assertEquals("generic-woman", Portraits.fallback(woman))
        assertEquals("generic-woman-war", Portraits.fallback(womanWar))
        assertEquals("generic-old", Portraits.fallback(old))
        assertEquals("generic-youth", Portraits.fallback(youth))
        assertEquals("generic-war", Portraits.fallback(war))
        assertEquals("generic-civil", Portraits.fallback(civil))
        assertEquals("cao_cao.jpg", Portraits.fileName(civil.copy(portrait = "cao_cao.jpg")))
    }

    @Test
    fun parseOfficersReadsGenderAndPortrait() {
        val cards = FieldPlay.parseOfficers(File("internal/officers/officers.json").readText(Charsets.UTF_8))
        val cao = cards.first { it.id == "cao_cao" }
        val lady = cards.first { it.id == "sun_shangxiang" }
        val plain = cards.first { it.portrait.isEmpty() }
        assertEquals("男", cao.gender)
        assertEquals("cao_cao.jpg", cao.portrait)
        assertEquals("女", lady.gender)
        assertEquals("sun_shangxiang.jpg", lady.portrait)
        assertEquals("portraits/${Portraits.fallback(plain)}.jpg", Portraits.path(plain))
    }

    @Test
    fun rosterCardLeavesAPortraitSlot() {
        val scene = Hud.scene(
            1600f, 900f, false, true, "许昌", 1, "曹操", emptyList(), "menu-talent",
            info = listOf("名册：本势力，共 1 人。", "曹操  统92  武72  智91"),
            names = listOf("cao_cao" to "曹操"),
            showPortrait = true,
        )
        val slot = scene.portraitSlot
        assertTrue(slot != null && slot.w > 40f && slot.h > 50f)
        assertTrue(scene.lines.all { it.x > slot!!.x + slot.w })
        assertTrue(scene.buttons.any { it.id == "officer-cao_cao" })
    }

    private fun assertJpeg(path: String) {
        val file = File(path)
        assertTrue(path, file.isFile)
        val head = file.inputStream().use { input ->
            val bytes = ByteArray(2)
            assertEquals(2, input.read(bytes))
            bytes
        }
        assertEquals(0xFF.toByte(), head[0])
        assertEquals(0xD8.toByte(), head[1])
    }

    private fun fighter(id: String, gender: String, born: Int, war: Int, politics: Int) = Fighter(
        id, id, 50, war, 50, politics, 50, "C", "C", "C", "C", "稳健", 0,
        born = born, gender = gender,
    )
}
