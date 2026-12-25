package com.example.threeking.ink

/**
 * 屏幕上的按钮和提示。坐标是像素，y 向上。
 * 除结束回合外，命令都在右侧牌匾里：先见父级，点开才在左边展开子级。
 * 城池出内政、人才、军事、将领。自己的将领才出战斗。结束回合单独留在左下。
 * 底栏和牌匾都不透光。城池信息和将领信息分开放，不同时出现。
 */
data class HudButton(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val enabled: Boolean = true,
)

data class HudRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    fun contains(button: HudButton): Boolean {
        return button.x >= x - 0.5f && button.y >= y - 0.5f &&
            button.x + button.w <= x + w + 0.5f &&
            button.y + button.h <= y + h + 0.5f
    }
}

/** y 是第一行文字的基线。 */
data class HudText(
    val text: String,
    val x: Float,
    val y: Float,
    val wrapWidth: Float,
)

/** 左上年号。compact 时只写「建安五年」，对局里再写「官渡」。 */
data class YearHud(
    val plate: HudRect,
    val year: HudText,
    val scenario: HudText?,
    val titleSize: Float,
    val bodySize: Float,
    val titleDescent: Float,
    val bodyDescent: Float,
)

data class HudScene(
    val buttons: List<HudButton>,
    val panels: List<HudRect>,
    val hint: HudText?,
    val turnLine: HudText?,
    val cityTitle: HudText?,
    val logSlot: HudRect?,
    val scale: Float,
    val inPlay: Boolean,
    val lines: List<HudText> = emptyList(),
    val portraitSlot: HudRect? = null,
) {
    companion object {
        val EMPTY = HudScene(emptyList(), emptyList(), null, null, null, null, 1f, false)
    }
}

/** 点城之后哪些命令要先选将、哪些只要再点一次执行。 */
object CityOrder {
    val needsOfficer = setOf("govern", "recruit", "train", "search", "employ", "march", "drill", "stock", "envoy", "calm")
    val confirmOnly = setOf("save", "load", "haul", "build", "craft", "tech")

    fun waits(id: String) = id in needsOfficer || id in confirmOnly

    fun canRun(id: String, officerId: String?) = id !in needsOfficer || !officerId.isNullOrBlank()

    /** 还在这座城里的本方武将。已经出城的不算。 */
    fun present(state: FieldState, siteId: String, forceId: String): List<Fighter> {
        val away = state.bands.filter { !it.inside }.flatMap { it.members() }.toSet()
        val posted = state.bands
            .filter { it.inside && it.siteId == siteId && it.forceId == forceId }
            .flatMap { it.members() }
            .toSet()
        return state.fighters.values.filter { fighter ->
            fighter.alive && fighter.captiveOf == null && fighter.forceId == forceId && fighter.id !in away &&
                (fighter.id in posted || fighter.city == siteId)
        }.sortedWith(compareByDescending<Fighter> { it.lead }.thenBy { it.name })
    }
}

object Hud {
    const val PANEL_ALPHA = 1f

    data class CityGroup(val id: String, val label: String, val commands: List<Pair<String, String>>)

    data class SchemeButton(val id: String, val label: String, val enabled: Boolean = true)

    val cityGroups = listOf(
        CityGroup(
            "menu-civil",
            "内政",
            listOf(
                "govern" to "内政",
                "recruit" to "征兵",
                "calm" to "安民",
                "train" to "训练",
                "build" to "设施",
                "craft" to "工坊",
                "tech" to "技术",
                "haul" to "运输",
                "save" to "存档",
                "load" to "读档",
            ),
        ),
        CityGroup(
            "menu-talent",
            "人才",
            listOf(
                "search" to "寻访",
                "explore" to "探索",
                "employ" to "登用",
                "envoy" to "外交",
                "roster" to "名册",
                "find" to "查找",
                "next" to "下一位",
            ),
        ),
        CityGroup(
            "menu-war",
            "军事",
            listOf(
                "march" to "出征",
                "drill" to "练兵",
                "wagon" to "拨粮",
                "stock" to "守备",
                "drop" to "守城",
                "equip" to "装备",
            ),
        ),
        CityGroup(
            "menu-officers",
            "将领",
            emptyList(),
        ),
    )

    val battleGroups = listOf(
        CityGroup(
            "menu-battle",
            "战斗",
            listOf(
                "strike" to "攻击",
                "charge" to "冲锋",
                "siege" to "围攻",
                "sway" to "劝降",
            ),
        ),
    )

    val styleCommands = listOf(
        CityRealm.BUTTON to CityRealm.LABEL,
        "reset" to "复位",
    )

    fun playHint() = "点城或路上的部队，再点命令。"

    fun marchHint(cost: Int, left: Int) = "花费${cost}，还剩${left}。"

    fun pickTargetHint() = RoadMarch.PICK_TARGET

    fun logFilterLabel(season: Int?) = BattleLog.label(season)

    fun briefingTitle() = "操作说明"

    fun briefingClose() = "关闭"

    fun briefingLines() = listOf(
        "点城或路上的部队，再点命令。拖动平移，滚轮缩放。",
        "点城关看名字。",
        "点自己的城，再点内政、人才、军事或将领。",
        "先点一名在城武将，再点执行。",
        "点自己城外的部队，再点格子移动，或点敌军交战。",
        "城里的部队要先出征。上下左右算一步。",
        "骑兵一旬10点移动力，其他兵种8点。",
        "点结束回合后，其他势力会守城、出兵、占城。",
        "占有全部城关港算统一。一座城都不剩算败亡。",
        "存档、读档在内政里。",
    )

    fun awaitHint() = "选一方势力。选完会对准主公所在的城。"

    fun bakeHint() = "底图加载中。"

    fun bakeFailedHint() = "底图烘焙失败。"

    const val LOAD_CYCLE = 1.2f

    fun loadFill(clock: Float): Float {
        val cycle = LOAD_CYCLE
        var t = clock % cycle
        if (t < 0f) t += cycle
        return t / cycle
    }

    fun loadTrack(panel: HudRect, scale: Float): HudRect {
        val pad = 28f * scale
        val h = 12f * scale
        return HudRect(panel.x + pad, panel.y + 28f * scale, panel.w - pad * 2f, h)
    }

    fun browseHint() = "拖动平移，滚轮缩放。点城关看名字。"

    fun localHint() = "这张小地图只看城、墙和地形。点撤回全国图回去。"

    fun localFightHint() = AttackPick.HINT

    fun localTurnLabel() = "结束本场"

    fun turnLine(season: Int, forceName: String) = "第${season}旬，${forceName}的回合"

    fun cityTitle(cityName: String) = cityName

    fun uiScale(screenH: Float) = (screenH / 900f).coerceIn(0.9f, 1.35f)

    const val YEAR_TITLE = "建安五年"
    const val YEAR_SCENARIO = "官渡"
    const val YEAR_TITLE_SIZE = 34f
    const val YEAR_BODY_SIZE = 22f
    const val YEAR_TITLE_DESCENT = 6f
    const val YEAR_BODY_DESCENT = 4f
    private const val YEAR_MARGIN = 16f
    private const val YEAR_PAD_X = 16f
    private const val YEAR_PAD_TOP = 12f
    private const val YEAR_PAD_BOTTOM = 10f
    private const val YEAR_LINE_GAP = 8f

    /**
     * 年号牌和两行字用同一套边距。字的上沿离屏幕顶、牌的上沿都留出空隙。
     * showScenario 为真时写出「官渡」，并与年号左缘对齐。
     */
    fun yearHud(screenH: Float, showScenario: Boolean): YearHud {
        val scale = uiScale(screenH)
        val margin = YEAR_MARGIN * scale
        val padX = YEAR_PAD_X * scale
        val padTop = YEAR_PAD_TOP * scale
        val padBottom = YEAR_PAD_BOTTOM * scale
        val titleSize = YEAR_TITLE_SIZE * scale
        val bodySize = YEAR_BODY_SIZE * scale
        val titleDescent = YEAR_TITLE_DESCENT * scale
        val bodyDescent = YEAR_BODY_DESCENT * scale
        val lineGap = YEAR_LINE_GAP * scale
        val plateTop = screenH - margin
        val yearBaseline = plateTop - padTop - titleSize
        val year = HudText(YEAR_TITLE, margin + padX, yearBaseline, titleSize * YEAR_TITLE.length)
        val scenario = if (showScenario) {
            val baseline = yearBaseline - titleDescent - lineGap - bodySize
            HudText(YEAR_SCENARIO, year.x, baseline, bodySize * YEAR_SCENARIO.length)
        } else {
            null
        }
        val textBottom = if (scenario == null) {
            yearBaseline - titleDescent
        } else {
            scenario.y - bodyDescent
        }
        val plateBottom = textBottom - padBottom
        val plateW = padX * 2f + titleSize * YEAR_TITLE.length
        val plate = HudRect(margin, plateBottom, plateW, plateTop - plateBottom)
        return YearHud(plate, year, scenario, titleSize, bodySize, titleDescent, bodyDescent)
    }

    fun buttonWidth(label: String, scale: Float) = (24f + label.length * 28f) * scale

    fun buttonHeight(scale: Float) = 48f * scale

    const val PRESS_SECONDS = 0.22f

    /**
     * 按钮按下的位移。正值往下沉，负值往上抬。
     * pulseLeft 是松开后回弹还剩的秒数。
     */
    fun buttonSink(lip: Float, scale: Float, held: Boolean, hover: Boolean, pulseLeft: Float): Float {
        if (held) return lip * 0.78f
        if (pulseLeft > 0f) {
            val left = pulseLeft.coerceAtMost(PRESS_SECONDS)
            val t = (1f - left / PRESS_SECONDS).coerceIn(0f, 1f)
            val rebound = kotlin.math.sin((t * Math.PI).toFloat())
            return lip * (1f - t) * 0.55f - rebound * (lip * 0.55f + 2.2f * scale)
        }
        if (hover) return -1.8f * scale
        return 0f
    }

    fun requiredText(): String = buildString {
        append(playHint())
        append(marchHint(3, 5))
        append(logFilterLabel(null))
        append(logFilterLabel(12))
        append(briefingTitle())
        append(briefingClose())
        for (line in briefingLines()) append(line)
        append(awaitHint())
        append(bakeHint())
        append(bakeFailedHint())
        append(browseHint())
        append(localHint())
        append(localFightHint())
        append(localTurnLabel())
        append("移动")
        append("攻击")
        append(LocalFight.FIRE_LABEL)
        append(LocalFight.SCHEME_LABEL)
        append(LocalFight.FIRE_HINT)
        append(LocalBattleMap.LEAVE_LABEL)
        append(LocalFight.TITLE_FIELD)
        append(LocalFight.NEED_WALL)
        append("结束回合")
        append(turnLine(12, "你"))
        for (name in Names.force.values) append(turnLine(1, name))
        append(cityTitle("襄阳"))
        for (group in cityGroups + battleGroups) {
            append(group.label)
            for ((_, label) in group.commands) append(label)
        }
        for ((_, label) in styleCommands) append(label)
        append("所属人口粮草金钱士兵治安城墙设施守将兵力士气统率位置在无在城武将执行先点一名再")
        append("民夫兵马将领不带点一名看属性忠诚")
        append("计策火攻水攻埋伏夜袭邻水地形要贴河要林丘水上已交战后勤城外")
        append("0123456789")
        append("建安五年官渡")
        append(Verdict.title(Outcome.UNITED))
        append(Verdict.title(Outcome.FALLEN))
        append(Verdict.line(Outcome.UNITED))
        append(Verdict.line(Outcome.FALLEN))
        append("再开一局")
        append("读档")
        append("结好停战进贡往来还剩旬到期拒绝已经没有城池不能和自己往来先点一方势力")
        append("技术农桑铁器舟船学成已经花费先点一项入粮按三分之一武器攻击加到渡河减无")
        append("安民治安升到降到减半低于离开已经到顶")
        append(MiniMap.LABEL)
    }

    fun scene(
        screenW: Float,
        screenH: Float,
        awaitingForce: Boolean,
        inPlay: Boolean,
        cityName: String?,
        season: Int,
        forceName: String,
        seats: List<Pair<String, String>>,
        openMenu: String? = null,
        unitTitle: String? = null,
        info: List<String> = emptyList(),
        infoTitle: String? = null,
        warCommands: List<Pair<String, String>>? = null,
        schemeButtons: List<SchemeButton>? = null,
        siegeReady: Boolean = true,
        names: List<Pair<String, String>> = emptyList(),
        confirm: Boolean = false,
        confirmEnabled: Boolean = true,
        awaitingMap: Boolean = false,
        bakeFailed: Boolean = false,
        outcome: Outcome = Outcome.OPEN,
        briefing: Boolean = false,
        hintLine: String? = null,
        logFilter: String = "全部",
        showPortrait: Boolean = false,
        localOpen: Boolean = false,
        canOpenLocal: Boolean = false,
        localTitle: String? = null,
        localFight: Boolean = false,
        localSchemeOpen: Boolean = false,
    ): HudScene {
        if (awaitingMap || bakeFailed) return bakeWait(screenW, screenH, bakeFailed)
        if (awaitingForce) return forcePicker(screenW, screenH, seats)
        if (outcome != Outcome.OPEN) return resultBoard(screenW, screenH, outcome)
        if (briefing) return briefingBoard(screenW, screenH)
        val scale = uiScale(screenH)
        val gap = 8f * scale
        val margin = 16f * scale
        val buttons = ArrayList<HudButton>()
        val panels = ArrayList<HudRect>()
        if (localOpen) {
            val commands = if (localFight) {
                val base = mutableListOf(
                    LocalFight.MOVE to "移动",
                    LocalFight.ATTACK to "攻击",
                    LocalFight.FIRE to LocalFight.FIRE_LABEL,
                    LocalFight.SCHEME to LocalFight.SCHEME_LABEL,
                    LocalFight.END to localTurnLabel(),
                    "save" to "存档",
                    "load" to "读档",
                    LocalBattleMap.LEAVE to LocalBattleMap.LEAVE_LABEL,
                )
                if (localSchemeOpen) {
                    val tricks = schemeButtons ?: Scheme.entries.map { SchemeButton(it.id, it.label) }
                    base.addAll(tricks.map { it.id to it.label })
                }
                base
            } else {
                listOf(LocalBattleMap.LEAVE to LocalBattleMap.LEAVE_LABEL)
            }
            buttons += styleRow(
                screenW, screenH, scale, margin, gap, panels,
                commands = commands,
            )
            val hintH = 44f * scale
            val hint = HudText(if (localFight) localFightHint() else localHint(), margin, hintH - 12f * scale, screenW - margin * 2)
            panels += HudRect(0f, 0f, screenW, hintH)
            val title = localTitle?.let { HudText(it, margin, screenH - 128f * scale, screenW * 0.42f) }
            return HudScene(buttons, panels, hint, null, title, null, scale, localFight)
        }
        val style = if (canOpenLocal) styleCommands + (LocalBattleMap.OPEN to MiniMap.LABEL) else styleCommands
        buttons += styleRow(screenW, screenH, scale, margin, gap, panels, endTurn = inPlay, commands = style)
        if (!inPlay) {
            val hintH = 44f * scale
            val hint = HudText(browseHint(), margin, hintH - 12f * scale, screenW - margin * 2)
            panels += HudRect(0f, 0f, screenW, hintH)
            return HudScene(buttons, panels, hint, null, null, null, scale, false)
        }
        val playing = playBar(
            screenW, screenH, scale, margin, gap, cityName, openMenu, season, forceName, unitTitle, info, infoTitle,
            warCommands, schemeButtons, siegeReady, names, confirm, confirmEnabled, hintLine, logFilter, showPortrait,
        )
        buttons += playing.buttons
        panels += playing.panels
        return HudScene(
            buttons,
            panels,
            playing.hint,
            playing.turnLine,
            playing.cityTitle,
            playing.logSlot,
            scale,
            true,
            playing.lines,
            playing.portraitSlot,
        )
    }

    private data class PlayBar(
        val buttons: List<HudButton>,
        val panels: List<HudRect>,
        val hint: HudText,
        val turnLine: HudText,
        val cityTitle: HudText?,
        val logSlot: HudRect,
        val lines: List<HudText>,
        val portraitSlot: HudRect?,
    )

    private fun playBar(
        screenW: Float,
        screenH: Float,
        scale: Float,
        margin: Float,
        gap: Float,
        cityName: String?,
        openMenu: String?,
        season: Int,
        forceName: String,
        unitTitle: String?,
        info: List<String>,
        infoTitle: String?,
        warCommands: List<Pair<String, String>>?,
        schemeButtons: List<SchemeButton>?,
        siegeReady: Boolean,
        names: List<Pair<String, String>>,
        confirm: Boolean,
        confirmEnabled: Boolean,
        hintLine: String?,
        logFilter: String,
        showPortrait: Boolean,
    ): PlayBar {
        val buttons = ArrayList<HudButton>()
        val who = forceName.ifBlank { "你" }
        val turn = HudText(turnLine(season, who), margin, screenH - 128f * scale, screenW * 0.42f)
        val logW = (screenW * 0.42f).coerceAtMost(640f * scale)
        val hintH = 36f * scale
        val logH = (160f * scale).coerceIn(140f * scale, 180f * scale)
        val logSlot = HudRect(0f, hintH, logW, logH)
        val hint = HudText(hintLine ?: playHint(), margin, hintH - 12f * scale, screenW - margin * 2)
        val bar = logSlot
        val panels = arrayListOf(HudRect(0f, 0f, screenW, hintH), bar)
        val filterH = (36f * scale).coerceAtMost(logH * 0.28f)
        val filterW = buttonWidth(logFilter, scale).coerceAtMost(logW - 16f * scale)
        buttons += HudButton(
            "log-season",
            logFilter,
            logSlot.x + logSlot.w - filterW - 8f * scale,
            logSlot.y + logSlot.h - filterH - 6f * scale,
            filterW,
            filterH,
        )
        val city = if (warCommands == null) cityGroups else cityGroups.map { group ->
            if (group.id == "menu-war") group.copy(commands = warCommands) else group
        }
        val commands = battleGroups.map { group ->
            if (group.id != "menu-battle" || siegeReady) group
            else group.copy(commands = group.commands.map { (id, label) ->
                if (id == "siege") id to "围攻·无人" else id to label
            })
        }
        val battle = if (schemeButtons == null) {
            commands + CityGroup("menu-scheme", "计策", Scheme.entries.map { it.id to it.label })
        } else {
            commands + CityGroup("menu-scheme", "计策", schemeButtons.map { it.id to it.label })
        }
        val groups = when {
            unitTitle != null -> battle
            !cityName.isNullOrBlank() -> city
            else -> emptyList()
        }
        val heading = unitTitle ?: cityName ?: infoTitle
        val disabled = schemeButtons.orEmpty().filter { !it.enabled }.map { it.id }.toSet() +
            if (siegeReady) emptySet() else setOf("siege")
        val column = if (groups.isEmpty()) null else commandColumn(
            screenW, screenH, scale, margin, gap, groups, openMenu, margin, if (info.isEmpty()) heading else null, disabled,
        )
        if (column != null) {
            buttons += column.buttons
            panels += column.panel
        }
        val limit = column?.panel?.x ?: (screenW - margin)
        val facts = if (heading != null && (info.isNotEmpty() || groups.isEmpty())) {
            infoBlock(scale, margin, gap, bar.y + bar.h, limit, screenH - 152f * scale, heading, info, names, confirm, confirmEnabled, showPortrait)
        } else {
            null
        }
        if (facts != null) {
            buttons += facts.buttons
            panels += facts.panel
        }
        val title = facts?.title ?: column?.title
        return PlayBar(buttons, panels, hint, turn, title, logSlot, facts?.lines ?: emptyList(), facts?.portraitSlot)
    }

    private data class CommandColumn(val buttons: List<HudButton>, val panel: HudRect, val title: HudText?)

    private fun commandColumn(
        screenW: Float,
        screenH: Float,
        scale: Float,
        margin: Float,
        gap: Float,
        groups: List<CityGroup>,
        openMenu: String?,
        floor: Float,
        heading: String?,
        disabled: Set<String> = emptySet(),
    ): CommandColumn {
        val bh = buttonHeight(scale)
        val parentW = groups.maxOf { buttonWidth(it.label, scale) }
        val open = groups.find { it.id == openMenu }
        val childW = open?.commands?.maxOfOrNull { buttonWidth(it.second, scale) } ?: 0f
        val right = screenW - margin
        val parentX = right - parentW
        val childX = parentX - gap - childW
        val styleClear = screenH - margin - bh - 8f * scale
        val panelTop = styleClear - gap
        val titleBaseline = panelTop - 26f * scale
        val firstY = if (heading == null) panelTop - gap - bh else titleBaseline - 16f * scale - bh
        val buttons = ArrayList<HudButton>()
        groups.forEachIndexed { index, group ->
            val y = firstY - index * (bh + gap)
            buttons += HudButton(group.id, group.label, parentX, y, parentW, bh)
        }
        open?.commands?.forEachIndexed { index, (id, label) ->
            val y = firstY - index * (bh + gap)
            buttons += HudButton(id, label, childX, y, childW, bh, enabled = id !in disabled)
        }
        val lowest = buttons.minOf { it.y }
        val shift = if (lowest < floor + gap) floor + gap - lowest else 0f
        val placed = if (shift == 0f) buttons else buttons.map { it.copy(y = it.y + shift) }
        val pad = 10f * scale
        val left = placed.minOf { it.x } - pad
        val bottom = placed.minOf { it.y } - pad
        val top = panelTop + shift
        val panel = HudRect(left, bottom, right + pad - left, top - bottom)
        val title = heading?.let { HudText(it, left + pad, titleBaseline + shift, right - left) }
        return CommandColumn(placed, panel, title)
    }

    private data class InfoBlock(
        val panel: HudRect,
        val title: HudText?,
        val lines: List<HudText>,
        val buttons: List<HudButton>,
        val portraitSlot: HudRect? = null,
    )

    private fun infoBlock(
        scale: Float,
        margin: Float,
        gap: Float,
        floor: Float,
        leftLimit: Float,
        ceiling: Float,
        heading: String,
        info: List<String>,
        names: List<Pair<String, String>>,
        confirm: Boolean,
        confirmEnabled: Boolean,
        showPortrait: Boolean = false,
    ): InfoBlock {
        val room = (leftLimit - gap - margin).coerceAtLeast(180f * scale)
        val width = (340f * scale).coerceIn(300f * scale, 380f * scale).coerceAtMost(room)
        val face = if (showPortrait) 84f * scale else 0f
        val faceGap = if (showPortrait) 10f * scale else 0f
        val fullInner = width - 28f * scale
        val inner = fullInner - face - faceGap
        val textX = margin + 14f * scale + face + faceGap
        val per = (inner / (20f * scale)).toInt().coerceAtLeast(8)
        fun rows(text: String) = ((text.length + per - 1) / per).coerceAtLeast(1)
        var lineH = 30f * scale
        var count = rows(heading)
        for (line in info) count += rows(line)
        val cols = when {
            names.size > 8 -> 3
            names.size > 3 -> 2
            else -> 1
        }
        val nameRows = if (names.isEmpty()) 0 else (names.size + cols - 1) / cols
        val avail = (ceiling - floor - gap).coerceAtLeast(lineH)
        var textH = count * lineH + 20f * scale
        if (showPortrait) textH = textH.coerceAtLeast(face * 4f / 3f + 20f * scale)
        var nameH = buttonHeight(scale)
        fun namesBlock(h: Float) = if (nameRows == 0) 0f else nameRows * h + (nameRows - 1) * gap
        fun confirmBlock(h: Float) = if (confirm) h + gap else 0f
        var namesH = namesBlock(nameH)
        var confirmH = confirmBlock(nameH)
        var pad = if (namesH + confirmH > 0f) 12f * scale else 8f * scale
        if (textH + namesH + confirmH + pad > avail && (nameRows > 0 || confirm)) {
            val roomForButtons = (avail - textH - pad).coerceAtLeast(36f * scale)
            val rows = nameRows + if (confirm) 1 else 0
            nameH = ((roomForButtons - (rows - 1).coerceAtLeast(0) * gap) / rows.coerceAtLeast(1))
                .coerceIn(36f * scale, buttonHeight(scale))
            namesH = namesBlock(nameH)
            confirmH = confirmBlock(nameH)
            pad = if (namesH + confirmH > 0f) 12f * scale else 8f * scale
        }
        if (textH + namesH + confirmH + pad > avail) {
            val roomForText = (avail - namesH - confirmH - pad - 20f * scale).coerceAtLeast(count * 18f * scale)
            lineH = (roomForText / count).coerceIn(22f * scale, lineH)
            textH = count * lineH + 20f * scale
        }
        val height = (textH + namesH + confirmH + pad).coerceAtMost(avail)
        val bottom = floor + gap
        val panel = HudRect(margin, bottom, width, height)
        var baseline = bottom + height - 14f * scale
        val title = HudText(heading, textX, baseline, inner)
        baseline -= rows(heading) * lineH
        val lines = info.map { line ->
            val text = HudText(line, textX, baseline, inner)
            baseline -= rows(line) * lineH
            text
        }
        val portraitSlot = if (showPortrait) {
            val h = face * 4f / 3f
            HudRect(margin + 14f * scale, bottom + height - 14f * scale - h, face, h)
        } else {
            null
        }
        val buttons = ArrayList<HudButton>()
        val colW = if (cols == 1) fullInner else (fullInner - gap * (cols - 1)) / cols
        val nameBottom = bottom + 10f * scale + confirmH
        names.forEachIndexed { index, (id, label) ->
            val col = index % cols
            val row = index / cols
            val x = margin + 14f * scale + col * (colW + gap)
            val y = nameBottom + (nameRows - 1 - row) * (nameH + gap)
            if (y >= bottom && y + nameH <= bottom + height) {
                buttons += HudButton("officer-$id", label, x, y, colW, nameH)
            }
        }
        if (confirm) {
            buttons += HudButton(
                "city-go",
                "执行",
                margin + 14f * scale,
                bottom + 10f * scale,
                fullInner,
                nameH,
                enabled = confirmEnabled,
            )
        }
        return InfoBlock(panel, title, lines, buttons, portraitSlot)
    }

    private fun styleRow(
        screenW: Float,
        screenH: Float,
        scale: Float,
        margin: Float,
        gap: Float,
        panels: MutableList<HudRect>,
        endTurn: Boolean = false,
        commands: List<Pair<String, String>> = styleCommands,
    ): List<HudButton> {
        val bh = buttonHeight(scale)
        val buttons = ArrayList<HudButton>()
        var x = screenW - margin
        val y = screenH - margin - bh
        val row = if (endTurn) commands + ("turn" to "结束回合") else commands
        for ((id, label) in row.asReversed()) {
            val w = buttonWidth(label, scale)
            x -= w
            buttons += HudButton(id, label, x, y, w, bh)
            x -= gap
        }
        val left = buttons.minOf { it.x } - 8f * scale
        panels += HudRect(left, y - 8f * scale, screenW - margin - left + 8f * scale, bh + 16f * scale)
        return buttons
    }

    private fun bakeWait(screenW: Float, screenH: Float, failed: Boolean): HudScene {
        val scale = uiScale(screenH)
        val width = (420f * scale).coerceAtMost(screenW - 48f * scale)
        val height = 140f * scale
        val panel = HudRect((screenW - width) / 2f, (screenH - height) / 2f, width, height)
        val hint = HudText(
            if (failed) bakeFailedHint() else bakeHint(),
            panel.x + 28f * scale,
            panel.y + height - 40f * scale,
            width - 56f * scale,
        )
        return HudScene(emptyList(), listOf(panel), hint, null, null, null, scale, false)
    }

    private fun briefingBoard(screenW: Float, screenH: Float): HudScene {
        val scale = uiScale(screenH)
        val margin = 24f * scale
        val width = (720f * scale).coerceAtMost(screenW - margin * 2f)
        val inner = width - 36f * scale
        val bh = buttonHeight(scale)
        val lines = briefingLines()
        var lineH = 32f * scale
        val titleH = 40f * scale
        var height = titleH + lines.size * lineH + bh + 52f * scale
        val maxH = screenH - margin * 2f
        if (height > maxH) {
            lineH = ((maxH - titleH - bh - 52f * scale) / lines.size).coerceAtLeast(22f * scale)
            height = (titleH + lines.size * lineH + bh + 52f * scale).coerceAtMost(maxH)
        }
        val left = (screenW - width) / 2f
        val bottom = ((screenH - height) / 2f).coerceAtLeast(margin)
        val panel = HudRect(left, bottom, width, height)
        val title = HudText(briefingTitle(), left + 18f * scale, bottom + height - 28f * scale, inner)
        var baseline = title.y - titleH
        val texts = lines.map { line ->
            val text = HudText(line, left + 18f * scale, baseline, inner)
            baseline -= lineH
            text
        }
        val closeW = buttonWidth(briefingClose(), scale)
        val button = HudButton(
            "brief-close",
            briefingClose(),
            left + (width - closeW) / 2f,
            bottom + 16f * scale,
            closeW,
            bh,
        )
        return HudScene(listOf(button), listOf(panel), null, null, title, null, scale, false, texts)
    }

    private fun resultBoard(screenW: Float, screenH: Float, outcome: Outcome): HudScene {
        val scale = uiScale(screenH)
        val w = 168f * scale
        val h = 56f * scale
        val gap = 16f * scale
        val totalW = w * 2 + gap
        val left = (screenW - totalW) / 2f
        val bottom = (screenH - h) / 2f
        val buttons = listOf(
            HudButton("again", "再开一局", left, bottom, w, h),
            HudButton("load", "读档", left + w + gap, bottom, w, h),
        )
        val pad = 12f * scale
        val panel = HudRect(left - pad, bottom - pad, totalW + pad * 2, h + pad * 2 + 72f * scale)
        val hintH = 64f * scale
        val hintX = 196f
        val hint = HudText(
            Verdict.title(outcome) + "。" + Verdict.line(outcome),
            hintX,
            screenH - 28f * scale,
            screenW - hintX - 24f * scale,
        )
        val hintPanel = HudRect(0f, screenH - hintH, screenW, hintH)
        return HudScene(buttons, listOf(panel, hintPanel), hint, null, null, null, scale, false)
    }

    private fun forcePicker(screenW: Float, screenH: Float, seats: List<Pair<String, String>>): HudScene {
        val scale = uiScale(screenH)
        val columns = 4
        val gap = 16f * scale
        val w = 168f * scale
        val h = 56f * scale
        val rows = (seats.size + columns - 1) / columns
        val totalW = columns * w + (columns - 1) * gap
        val totalH = rows * h + (rows - 1) * gap
        val left = (screenW - totalW) / 2f
        val bottom = (screenH - totalH) / 2f
        val buttons = ArrayList<HudButton>()
        seats.forEachIndexed { index, (id, label) ->
            val col = index % columns
            val row = index / columns
            val x = left + col * (w + gap)
            val y = bottom + (rows - 1 - row) * (h + gap)
            buttons += HudButton("force-$id", label, x, y, w, h)
        }
        val pad = 12f * scale
        val panel = HudRect(left - pad, bottom - pad, totalW + pad * 2, totalH + pad * 2)
        val hintH = 64f * scale
        val hintX = 196f
        val hint = HudText(awaitHint(), hintX, screenH - 28f * scale, screenW - hintX - 24f * scale)
        val hintPanel = HudRect(0f, screenH - hintH, screenW, hintH)
        return HudScene(buttons, listOf(panel, hintPanel), hint, null, null, null, scale, false)
    }
}
