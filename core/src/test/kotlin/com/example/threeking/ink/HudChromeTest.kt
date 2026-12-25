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
    fun yearPlateKeepsTitleInsideScreen() {
        assertYearHud(1600f, 900f, showScenario = false)
        assertYearHud(1600f, 900f, showScenario = true)
        assertYearHud(1280f, 720f, showScenario = false)
        assertYearHud(1280f, 720f, showScenario = true)
        assertYearHud(1920f, 1080f, showScenario = true)
    }

    @Test
    fun buttonSinkGivesPressFeel() {
        val lip = 8f
        val held = Hud.buttonSink(lip, 1f, held = true, hover = false, pulseLeft = 0f)
        val idle = Hud.buttonSink(lip, 1f, held = false, hover = false, pulseLeft = 0f)
        val hover = Hud.buttonSink(lip, 1f, held = false, hover = true, pulseLeft = 0f)
        val pop = Hud.buttonSink(lip, 1f, held = false, hover = false, pulseLeft = Hud.PRESS_SECONDS / 2f)
        assertTrue(held > lip * 0.5f)
        assertEquals(0f, idle)
        assertTrue(hover < 0f)
        assertTrue(pop < held)
        assertTrue(pop < 0f)
    }

    @Test
    fun cityMenuStartsWithParentsOnly() {
        val scene = play(1600f, 900f, "襄阳", "刘表", 3)
        assertEquals(listOf("内政", "人才", "军事", "将领"), Hud.cityGroups.map { it.label })
        val bar = bottomBar(scene)
        val parents = Hud.cityGroups.map { group -> scene.buttons.first { it.id == group.id } }
        assertColumn(parents)
        for (button in parents) {
            assertTrue(button.label.length >= 2)
            assertTrue(button.w >= button.label.length * 22f)
            assertTrue(button.h >= 44f)
            assertFalse(bar.contains(button))
            assertTrue(button.y >= bar.h - 0.5f)
            assertTrue(scene.panels.any { it != bar && it.contains(button) })
        }
        for (id in commandIds() + Hud.battleGroups.flatMap { it.commands.map { command -> command.first } }) {
            assertTrue(scene.buttons.none { it.id == id })
        }
        val end = scene.buttons.first { it.id == "turn" }
        assertEquals("结束回合", end.label)
        assertFalse(bar.contains(end))
        assertTrue(end.x + end.w >= 1600f - 17f)
        assertTrue(end.y + end.h >= 900f - 17f)
        assertTrue(parents.all { it.y + it.h <= end.y + 0.5f })
        val turn = scene.turnLine
        assertNotNull(turn)
        assertEquals("第3旬，刘表的回合", turn!!.text)
        assertTrue(turn.x < end.x)
        val hint = scene.hint!!.text
        assertEquals(Hud.playHint(), hint)
        assertEquals("点城或路上的部队，再点命令。", hint)
        assertFalse(hint.contains("先点内政、人才或军事"))
        assertEquals("襄阳", scene.cityTitle!!.text)
        assertNoOverlap(scene.buttons)
        assertOnScreen(scene, 1600f, 900f)
        assertTrue(bar.h < 900f * 0.62f)
        assertEquals(1f, Hud.PANEL_ALPHA)
    }

    @Test
    fun openingAParentShowsOnlyThatColumn() {
        val civil = play(1600f, 900f, "襄阳", "刘表", 3, "menu-civil")
        assertColumn(civil.buttons.filter { it.id in commandIds("menu-civil") })
        assertEquals(listOf("内政", "征兵", "安民", "训练", "设施", "工坊", "技术", "运输", "存档", "读档"), labels(civil, "menu-civil"))
        assertTrue(civil.buttons.none { it.id == "search" || it.id == "march" })
        val parent = civil.buttons.first { it.id == "menu-civil" }
        val child = civil.buttons.first { it.id == "govern" }
        assertTrue(child.x + child.w <= parent.x + 0.5f)
        assertTrue(child.label.length >= 2)
        assertTrue(child.w >= child.label.length * 22f)
        assertTrue(child.h >= 44f)
        val talent = play(1600f, 900f, "襄阳", "刘表", 3, "menu-talent")
        assertEquals(listOf("寻访", "探索", "登用", "外交", "名册", "查找", "下一位"), labels(talent, "menu-talent"))
        assertTrue(talent.buttons.none { it.id == "govern" || it.id == "march" })
        assertColumn(talent.buttons.filter { it.id in commandIds("menu-talent") })
        val war = play(1600f, 900f, "襄阳", "刘表", 3, "menu-war")
        assertEquals(listOf("出征", "练兵", "拨粮", "守备", "守城", "装备"), labels(war, "menu-war"))
        assertTrue(war.buttons.none { it.id == "search" || it.id == "govern" })
        assertColumn(war.buttons.filter { it.id in commandIds("menu-war") })
        val officers = play(1600f, 900f, "襄阳", "刘表", 3, "menu-officers")
        assertEquals("将领", officers.buttons.first { it.id == "menu-officers" }.label)
        assertTrue(officers.buttons.none { it.id == "search" || it.id == "govern" || it.id == "march" })
        assertTrue(officers.buttons.none { it.id in commandIds("menu-officers") })
        val end = war.buttons.first { it.id == "turn" }
        val bar = bottomBar(war)
        assertFalse(bar.contains(end))
        for (button in war.buttons.filter { it.id == "menu-war" || it.id in commandIds("menu-war") }) {
            assertFalse(bar.contains(button))
            assertTrue(button.y + button.h <= end.y + 0.5f)
            assertTrue(button.x >= bar.w - 0.5f)
        }
        assertNoOverlap(war.buttons)
        assertOnScreen(war, 1600f, 900f)
    }

    @Test
    fun endTurnStaysWhenNoCityIsSelected() {
        val scene = play(1600f, 900f, null, "曹操", 1)
        assertEquals("结束回合", scene.buttons.first { it.id == "turn" }.label)
        assertEquals("第1旬，曹操的回合", scene.turnLine!!.text)
        for (id in Hud.cityGroups.map { it.id } + commandIds() + battleIds()) {
            assertTrue(scene.buttons.none { it.id == id })
        }
        assertEquals(listOf("log-season"), scene.buttons.filter { bottomBar(scene).contains(it) }.map { it.id })
        val end = scene.buttons.first { it.id == "turn" }
        assertFalse(bottomBar(scene).contains(end))
        assertTrue(end.x + end.w >= 1600f - 17f)
        assertTrue(end.y + end.h >= 900f - 17f)
    }

    @Test
    fun battleCommandsAppearOnlyForTheSelectedOfficer() {
        val city = play(1600f, 900f, "襄阳", "刘表", 3, info = listOf("所属 刘表", "人口 1  粮草 2  金钱 3", "城墙 无", "设施 农田0 市场0 兵营0 工坊0", "守将关羽、兵力500"))
        assertEquals("襄阳", city.cityTitle!!.text)
        assertTrue(city.lines.any { it.text.startsWith("守将") && it.text.contains("兵力") })
        assertTrue(city.lines.none { it.text.contains("统率") || it.text.contains("士气") })
        assertTrue(city.buttons.none { it.id == "menu-battle" || it.id == "strike" || it.id == "charge" || it.id == "sway" })
        val log = city.logSlot!!
        assertTrue(city.lines.all { it.y > log.y + log.h })
        assertTrue(city.cityTitle!!.y > log.y + log.h)
        for (line in city.lines + listOf(city.cityTitle!!)) {
            for (button in city.buttons) {
                val beside = line.x + line.wrapWidth <= button.x + 0.5f || button.x + button.w <= line.x + 0.5f
                assertTrue("${line.text} 和 ${button.label} 叠在一起", beside || line.y > button.y + button.h || button.y > line.y + 28f)
            }
        }
        val unit = play(1600f, 900f, null, "曹操", 2, unitTitle = "夏侯惇", info = listOf("兵力 3000", "士气 80", "统率 90", "位置 许昌"))
        assertEquals("夏侯惇", unit.cityTitle!!.text)
        assertEquals(listOf("战斗"), unit.buttons.filter { it.id == "menu-battle" }.map { it.label })
        assertTrue(unit.buttons.none { it.id == "menu-civil" || it.id == "strike" || it.id == "march" || it.id == "govern" })
        assertTrue(unit.lines.none { it.text.contains("人口") || it.text.contains("粮草") })
        val open = play(1600f, 900f, null, "曹操", 2, "menu-battle", "夏侯惇", listOf("兵力 3000", "士气 80", "统率 90", "位置 许昌"))
        assertEquals(listOf("攻击", "冲锋", "围攻", "劝降"), labels(open, "menu-battle"))
        assertTrue(open.buttons.first { it.id == "siege" }.enabled)
        val graySiege = Hud.scene(
            1600f, 900f, false, true, null, 2, "曹操", emptyList(), "menu-battle", "夏侯惇",
            listOf("兵力 3000"), siegeReady = false,
        )
        assertEquals("围攻·无人", graySiege.buttons.first { it.id == "siege" }.label)
        assertFalse(graySiege.buttons.first { it.id == "siege" }.enabled)
        assertTrue(open.buttons.none { it.id == "menu-civil" || it.id == "save" || it.id == "roster" })
        val enemy = play(1600f, 900f, null, "曹操", 1, infoTitle = "邺", info = listOf("所属 袁绍", "人口 1  粮草 2  金钱 3"))
        assertEquals("邺", enemy.cityTitle!!.text)
        assertTrue(enemy.buttons.none { it.id == "menu-civil" || it.id == "menu-battle" || it.id == "strike" || it.id == "march" })
        assertEquals(listOf("log-season"), enemy.buttons.filter { bottomBar(enemy).contains(it) }.map { it.id })
        assertTrue(enemy.buttons.first { it.id == "turn" }.y > enemy.logSlot!!.y + enemy.logSlot!!.h)
        assertNoOverlap(open.buttons)
        assertOnScreen(open, 1600f, 900f)
    }

    @Test
    fun schemeMenuListsFourTricksAndCanGrayOne() {
        val open = play(1600f, 900f, null, "曹操", 2, "menu-scheme", "夏侯惇", listOf("兵力 3000", "士气 80"))
        assertEquals("计策", open.buttons.first { it.id == "menu-scheme" }.label)
        assertEquals(
            listOf("火攻", "水攻", "埋伏", "夜袭"),
            listOf("scheme-fire", "scheme-flood", "scheme-ambush", "scheme-night").map { id -> open.buttons.first { it.id == id }.label },
        )
        val gray = Hud.scene(
            1600f, 900f, false, true, null, 2, "曹操", emptyList(), "menu-scheme", "夏侯惇",
            listOf("兵力 3000"),
            schemeButtons = listOf(
                Hud.SchemeButton("scheme-fire", "火攻·邻水", false),
                Hud.SchemeButton("scheme-flood", "水攻", true),
                Hud.SchemeButton("scheme-ambush", "埋伏", true),
                Hud.SchemeButton("scheme-night", "夜袭", true),
            ),
        )
        assertFalse(gray.buttons.first { it.id == "scheme-fire" }.enabled)
        assertEquals("火攻·邻水", gray.buttons.first { it.id == "scheme-fire" }.label)
        assertTrue(gray.buttons.first { it.id == "scheme-flood" }.enabled)
        assertNoOverlap(gray.buttons)
        assertOnScreen(gray, 1600f, 900f)
    }

    @Test
    fun commandsFitOnAPhoneAndDoNotCoverTheMap() {
        val scene = play(2400f, 1080f, "新野", "刘备", 8, "menu-talent")
        assertOnScreen(scene, 2400f, 1080f)
        assertNoOverlap(scene.buttons)
        val bar = bottomBar(scene)
        assertTrue(bar.h < 1080f * 0.62f)
        assertEquals("寻访", scene.buttons.first { it.id == "search" }.label)
        assertTrue(scene.buttons.none { it.id == "march" })
        assertEquals("第8旬，刘备的回合", scene.turnLine!!.text)
        for (button in scene.buttons) assertTrue(scene.panels.any { it.contains(button) })
        val parent = scene.buttons.first { it.id == "menu-talent" }
        val column = scene.panels.first { it.contains(parent) }
        assertTrue(column.w < 2400f * 0.4f)
        assertFalse(bar.contains(parent))
    }

    @Test
    fun firstPlayShowsClosableBriefing() {
        val scene = Hud.scene(
            1600f, 900f, false, true, "许昌", 1, "曹操", emptyList(),
            briefing = true,
        )
        assertEquals(Hud.briefingTitle(), scene.cityTitle!!.text)
        assertEquals(Hud.briefingLines(), scene.lines.map { it.text })
        assertEquals(Hud.briefingClose(), scene.buttons.single().label)
        assertEquals("brief-close", scene.buttons.single().id)
        assertTrue(scene.buttons.none { it.id == "turn" || it.id == "menu-civil" })
        assertFalse(scene.inPlay)
        val close = scene.buttons.single()
        val panel = scene.panels.single()
        assertTrue(panel.contains(close))
        val last = scene.lines.last()
        assertTrue(last.y - 26f >= close.y + close.h - 0.5f)
        assertTrue(scene.cityTitle!!.y > scene.lines.first().y)
        assertTrue(scene.lines.all { it.x + it.wrapWidth <= panel.x + panel.w + 0.5f })
        assertOnScreen(scene, 1600f, 900f)
        val phone = Hud.scene(
            2400f, 1080f, false, true, "新野", 1, "刘备", emptyList(),
            briefing = true,
        )
        assertEquals("关闭", phone.buttons.single().label)
        assertOnScreen(phone, 2400f, 1080f)
        val lastPhone = phone.lines.last()
        val closePhone = phone.buttons.single()
        assertTrue(lastPhone.y - 26f >= closePhone.y + closePhone.h - 0.5f)
    }

    @Test
    fun bakeWaitHidesForcePicker() {
        val seats = Opening.seats.map { it.forceId to Names.forceOf(it.forceId) }
        val waiting = Hud.scene(1600f, 900f, true, false, null, 1, "", seats, awaitingMap = true)
        assertEquals(Hud.bakeHint(), waiting.hint!!.text)
        assertTrue(waiting.buttons.isEmpty())
        val board = waiting.panels.single()
        assertTrue(board.x > 200f && board.x + board.w < 1400f)
        assertTrue(board.y > 200f && board.y + board.h < 700f)
        val track = Hud.loadTrack(board, waiting.scale)
        assertTrue(board.contains(HudButton("load", "", track.x, track.y, track.w, track.h)))
        val failed = Hud.scene(1600f, 900f, true, false, null, 1, "", seats, bakeFailed = true)
        assertEquals(Hud.bakeFailedHint(), failed.hint!!.text)
        assertTrue(failed.buttons.none { it.id.startsWith("force-") })
    }

    @Test
    fun forcePickerUsesWholeNames() {
        val seats = Opening.seats.map { it.forceId to Names.forceOf(it.forceId) }
        val scene = Hud.scene(1600f, 900f, true, false, null, 1, "", seats)
        assertEquals(Hud.awaitHint(), scene.hint!!.text)
        assertTrue(scene.hint!!.x >= 180f)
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

    @Test
    fun cityCardKeepsInfoOnTheLeftAndWaitsToRun() {
        assertFalse(CityOrder.canRun("govern", null))
        assertTrue(CityOrder.canRun("govern", "cao"))
        assertTrue(CityOrder.canRun("haul", null))
        assertTrue(CityOrder.canRun("save", null))
        assertFalse(CityOrder.canRun("march", ""))
        val home = Fighter("cao", "曹操", 90, 80, 70, 60, 60, "A", "B", "C", "A", "义重", 10, city = "ye", forceId = "cao")
        val away = home.copy(id = "xia", name = "夏侯惇", city = "ye")
        val wild = home.copy(id = "wild", name = "张辽", forceId = null, city = "ye")
        val guard = Band("g", "cao", 0, 0, "cao", emptyList(), TroopKind.SPEAR, 1000, 100, 0, "ye", true)
        val marched = Band("f", "cao", 1, 0, "xia", emptyList(), TroopKind.SPEAR, 500, 100, 0, null, false)
        val state = FieldState(
            listOf(guard, marched),
            emptyMap(),
            mapOf(home.id to home, away.id to away, wild.id to wild),
            emptyList(),
            "cao",
            1,
        )
        assertEquals(listOf("cao"), CityOrder.present(state, "ye", "cao").map { it.id })
        val info = listOf("人口 1", "粮草 2", "金钱 3", "士兵 4", "城墙 无", "设施 农田1", "守将曹操、兵力1000", "在城武将")
        val scene = Hud.scene(
            1600f, 900f, false, true, "邺", 1, "曹操", emptyList(), "menu-civil",
            info = info,
            names = listOf("cao" to "曹操"),
            confirm = true,
            confirmEnabled = false,
        )
        val cityOnly = Hud.scene(
            1600f, 900f, false, true, "邺", 1, "曹操", emptyList(), "menu-war",
            info = listOf("所属 曹操", "人口 1", "粮草 2", "金钱 3", "士兵 4", "城墙 无", "设施 农田1", "守将曹操、兵力1000"),
        )
        assertTrue(cityOnly.buttons.none { it.id.startsWith("officer-") })
        assertTrue(cityOnly.lines.none { it.text.contains("在城武将") || it.text.contains("统") })
        val name = scene.buttons.first { it.id == "officer-cao" }
        val go = scene.buttons.first { it.id == "city-go" }
        val parent = scene.buttons.first { it.id == "menu-civil" }
        assertEquals("曹操", name.label)
        assertEquals("执行", go.label)
        assertFalse(go.enabled)
        assertTrue(name.x + name.w <= parent.x + 0.5f)
        assertTrue(go.x + go.w <= parent.x + 0.5f)
        assertTrue(scene.lines.any { it.text.startsWith("士兵") })
        assertTrue(scene.lines.all { it.x + it.wrapWidth <= parent.x + 0.5f })
        assertTrue(scene.cityTitle!!.x < parent.x)
        val log = scene.logSlot!!
        assertTrue(log.x <= 0.5f && log.y > 0.5f)
        assertTrue(log.h in 140f..180f)
        assertTrue(log.w < 1600f * 0.5f)
        assertTrue(scene.hint!!.y <= log.y + 0.5f)
        assertTrue(scene.hint!!.x < log.w)
        assertTrue(scene.lines.all { it.x + it.wrapWidth <= 16f + 380f + 0.5f })
        assertNoOverlap(scene.buttons)
        assertOnScreen(scene, 1600f, 900f)
        val ready = Hud.scene(
            1600f, 900f, false, true, "邺", 1, "曹操", emptyList(), "menu-civil",
            info = info,
            names = listOf("cao" to "曹操"),
            confirm = true,
            confirmEnabled = true,
        )
        assertTrue(ready.buttons.first { it.id == "city-go" }.enabled)
    }

    @Test
    fun crowdedCityCardKeepsTextAndNamesApart() {
        val info = listOf(
            "点一名将领看属性",
            "曹操 统96 武72 智91",
            "政94 魅96 忠诚100",
            "夏侯惇 统90 武80 智60",
            "政50 魅55 忠诚90",
            "夏侯渊 统88 武85 智62",
            "政48 魅52 忠诚88",
            "荀彧 统50 武30 智95",
            "政96 魅80 忠诚92",
            "郭嘉 统40 武20 智98",
            "政80 魅78 忠诚90",
        )
        val names = listOf(
            "cao" to "曹操",
            "xia" to "夏侯惇",
            "dun" to "夏侯渊",
            "yu" to "荀彧",
            "jia" to "郭嘉",
            "liao" to "张辽",
            "chu" to "许褚",
            "dian" to "典韦",
            "xu" to "徐晃",
            "huang" to "张郃",
        )
        val scene = Hud.scene(
            1600f, 900f, false, true, "许昌", 1, "曹操", emptyList(), "menu-officers",
            info = info,
            names = names,
            confirm = true,
            confirmEnabled = false,
        )
        val parent = scene.buttons.first { it.id == "menu-officers" }
        assertEquals(10, scene.buttons.count { it.id.startsWith("officer-") })
        assertEquals(info, scene.lines.map { it.text })
        assertTrue(scene.lines.all { it.x + it.wrapWidth <= parent.x + 0.5f })
        for (line in scene.lines + listOf(scene.cityTitle!!)) {
            for (button in scene.buttons.filter { it.id.startsWith("officer-") || it.id == "city-go" }) {
                val apart = line.y - 26f >= button.y + button.h - 0.5f || button.y >= line.y + 4f
                assertTrue("${line.text} 和 ${button.label} 叠在一起", apart)
            }
        }
        val turn = scene.turnLine!!
        assertTrue(turn.y <= 900f - 120f)
        assertNoOverlap(scene.buttons)
        assertOnScreen(scene, 1600f, 900f)
    }

    private fun assertYearHud(width: Float, height: Float, showScenario: Boolean) {
        val year = Hud.yearHud(height, showScenario)
        val plate = year.plate
        assertEquals("建安五年", year.year.text)
        assertTrue(plate.x >= 0f)
        assertTrue(plate.y >= 0f)
        assertTrue(plate.x + plate.w <= width + 0.5f)
        assertTrue(plate.y + plate.h <= height + 0.5f)
        assertTrue(year.year.y + year.titleSize <= height - 0.5f)
        assertTrue(year.year.y + year.titleSize <= plate.y + plate.h - 0.5f)
        assertTrue(year.year.y - year.titleDescent >= plate.y - 0.5f)
        assertTrue(year.year.x >= plate.x + 0.5f)
        assertTrue(year.year.x + year.year.wrapWidth <= plate.x + plate.w + 0.5f)
        if (showScenario) {
            val scenario = year.scenario
            assertNotNull(scenario)
            assertEquals("官渡", scenario!!.text)
            assertEquals(year.year.x, scenario.x)
            assertTrue(scenario.y + year.bodySize <= year.year.y - year.titleDescent + 0.5f)
            assertTrue(scenario.y - year.bodyDescent >= plate.y - 0.5f)
            assertTrue(scenario.x + scenario.wrapWidth <= plate.x + plate.w + 0.5f)
        } else {
            assertEquals(null, year.scenario)
        }
    }

    private fun play(
        width: Float,
        height: Float,
        city: String?,
        force: String,
        season: Int,
        openMenu: String? = null,
        unitTitle: String? = null,
        info: List<String> = emptyList(),
        infoTitle: String? = null,
    ): HudScene {
        return Hud.scene(width, height, false, true, city, season, force, emptyList(), openMenu, unitTitle, info, infoTitle)
    }

    private fun commandIds(groupId: String? = null): List<String> {
        val groups = if (groupId == null) Hud.cityGroups else (Hud.cityGroups + Hud.battleGroups).filter { it.id == groupId }
        return groups.flatMap { group -> group.commands.map { it.first } }
    }

    private fun battleIds(): List<String> = Hud.battleGroups.flatMap { group -> listOf(group.id) + group.commands.map { it.first } }

    private fun labels(scene: HudScene, groupId: String): List<String> {
        val ids = commandIds(groupId)
        return ids.map { id -> scene.buttons.first { it.id == id }.label }
    }

    private fun assertColumn(buttons: List<HudButton>) {
        assertTrue(buttons.size >= 2)
        val x = buttons.first().x
        for (button in buttons) assertEquals(x, button.x)
        for (index in 0 until buttons.size - 1) {
            assertTrue(buttons[index].y > buttons[index + 1].y)
        }
    }

    private fun bottomBar(scene: HudScene) = scene.logSlot ?: scene.panels.first { it.y == 0f && it.x == 0f }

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
